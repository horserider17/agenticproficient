package com.example.courseregistration.service;

import com.example.courseregistration.model.Course;
import com.example.courseregistration.model.CourseSummary;
import com.example.courseregistration.model.Enrollment;
import com.example.courseregistration.model.EnrollmentResult;
import com.example.courseregistration.model.Student;
import com.example.courseregistration.repository.InMemoryEnrollmentRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class CourseEnrollmentService {
    private enum Operation {
        ENROLL,
        DROP
    }

    private final InMemoryEnrollmentRepository repository;
    private final Map<String, Object> courseLocks;

    public CourseEnrollmentService(InMemoryEnrollmentRepository repository) {
        this.repository = repository;
        Map<String, Object> locks = new HashMap<>();
        repository.coursesSnapshot().forEach(course -> locks.put(course.courseId(), new Object()));
        this.courseLocks = Map.copyOf(locks);
    }

    public EnrollmentResult enroll(String courseId, String learnerId, Boolean prerequisitesMet) {
        Course course = repository.findCourse(courseId);
        if (course == null) {
            return courseNotFound(courseId, learnerId);
        }
        if (!validId(learnerId) || prerequisitesMet == null) {
            return EnrollmentResult.invalid(courseId, learnerId,
                    "learnerId must be non-empty and prerequisitesMet is required");
        }
        if (!prerequisitesMet) {
            return EnrollmentResult.of(EnrollmentResult.Status.INELIGIBLE,
                    courseId, learnerId, "prerequisites are not satisfied");
        }
        return updateEnrollment(courseId, learnerId, Operation.ENROLL,
                new Student(learnerId, true), null);
    }

    public EnrollmentResult drop(String courseId, String learnerId, Map<String, Boolean> eligibility) {
        if (repository.findCourse(courseId) == null) {
            return courseNotFound(courseId, learnerId);
        }
        if (!validId(learnerId)) {
            return EnrollmentResult.invalid(courseId, learnerId, "learnerId must be a non-empty string");
        }
        if (!validEligibility(eligibility)) {
            return EnrollmentResult.invalid(courseId, learnerId,
                    "eligibility must map non-empty learner IDs to booleans");
        }
        return updateEnrollment(courseId, learnerId, Operation.DROP, null, eligibility);
    }

    private EnrollmentResult updateEnrollment(
            String courseId,
            String learnerId,
            Operation operation,
            Student student,
            Map<String, Boolean> eligibility) {
        Course course = repository.findCourse(courseId);
        if (course == null) {
            return courseNotFound(courseId, learnerId);
        }

        synchronized (courseLocks.get(courseId)) {
            if (operation == Operation.ENROLL) {
                return enrollLocked(course, learnerId, student);
            }
            return dropLocked(course, learnerId, eligibility);
        }
    }

    private EnrollmentResult enrollLocked(Course course, String learnerId, Student student) {
        String courseId = course.courseId();
        if (repository.isEnrolled(courseId, learnerId)) {
            return EnrollmentResult.of(EnrollmentResult.Status.ALREADY_ENROLLED,
                    courseId, learnerId, "learner is already enrolled");
        }
        if (repository.isWaitlisted(courseId, learnerId)) {
            return EnrollmentResult.of(EnrollmentResult.Status.ALREADY_WAITLISTED,
                    courseId, learnerId, "learner is already waitlisted");
        }

        if (!repository.waitlistSnapshot(courseId).isEmpty()) {
            repository.addWaitlisted(courseId, new Enrollment(student, Enrollment.State.WAITLISTED));
            if (repository.enrolledCount(courseId) < course.capacity()) {
                List<Student> promoted = promoteEligibleWaiters(course);
                if (promoted.stream().anyMatch(candidate -> candidate.learnerId().equals(learnerId))) {
                    return EnrollmentResult.of(EnrollmentResult.Status.ENROLLED,
                            courseId, learnerId, "enrolled from the waitlist after earlier eligible learners");
                }
            }
            return EnrollmentResult.of(EnrollmentResult.Status.WAITLISTED,
                    courseId, learnerId, "learner added behind existing waitlist");
        }

        if (tryAddToEnrolled(course, student)) {
            return EnrollmentResult.of(EnrollmentResult.Status.ENROLLED,
                    courseId, learnerId, "enrollment confirmed");
        }
        repository.addWaitlisted(courseId, new Enrollment(student, Enrollment.State.WAITLISTED));
        return EnrollmentResult.of(EnrollmentResult.Status.WAITLISTED,
                courseId, learnerId, "course is full; learner added to waitlist");
    }

    private EnrollmentResult dropLocked(Course course, String learnerId, Map<String, Boolean> eligibility) {
        String courseId = course.courseId();
        if (!repository.removeEnrolled(courseId, learnerId)) {
            return EnrollmentResult.of(EnrollmentResult.Status.NOT_ENROLLED,
                    courseId, learnerId, "learner is not enrolled");
        }

        repository.updateWaitlistEligibility(courseId, eligibility);
        List<Student> promoted = promoteEligibleWaiters(course);
        if (!promoted.isEmpty()) {
            Student firstPromoted = promoted.get(0);
            return EnrollmentResult.of(EnrollmentResult.Status.DROPPED_PROMOTED,
                    courseId, firstPromoted.learnerId(),
                    learnerId + " dropped; " + firstPromoted.learnerId() + " promoted");
        }
        return EnrollmentResult.of(EnrollmentResult.Status.DROPPED,
                courseId, learnerId, "learner dropped; no eligible waitlisted learner");
    }

    public List<CourseSummary> getCourseSummaries() {
        return repository.coursesSnapshot().stream()
                .map(course -> getCourseSummary(course.courseId()).orElseThrow())
                .toList();
    }

    public Optional<CourseSummary> getCourseSummary(String courseId) {
        Course course = repository.findCourse(courseId);
        if (course == null) {
            return Optional.empty();
        }
        synchronized (courseLocks.get(courseId)) {
            return Optional.of(buildCourseSummary(course));
        }
    }

    private CourseSummary buildCourseSummary(Course course) {
        List<String> enrolled = repository.enrolledSnapshot(course.courseId()).stream()
                .map(enrollment -> enrollment.student().learnerId()).toList();
        List<String> waitlist = repository.waitlistSnapshot(course.courseId()).stream()
                .map(enrollment -> enrollment.student().learnerId()).toList();
        return new CourseSummary(course.courseId(), course.capacity(),
                course.capacity() - enrolled.size(), enrolled, waitlist);
    }

    private boolean tryAddToEnrolled(Course course, Student student) {
        if (repository.enrolledCount(course.courseId()) >= course.capacity()) {
            return false;
        }
        repository.addEnrolled(course.courseId(), new Enrollment(student, Enrollment.State.ENROLLED));
        return true;
    }

    private List<Student> promoteEligibleWaiters(Course course) {
        String courseId = course.courseId();
        List<Enrollment> waiting = new ArrayList<>(repository.waitlistSnapshot(courseId));
        List<Student> promoted = new ArrayList<>();

        int index = 0;
        while (index < waiting.size() && repository.enrolledCount(courseId) < course.capacity()) {
            Student candidate = waiting.get(index).student();
            if (candidate.prerequisitesMet()
                    && tryAddToEnrolled(course, candidate)) {
                repository.removeWaitlistedAt(courseId, index);
                waiting.remove(index);
                promoted.add(candidate);
            } else {
                index++;
            }
        }
        return List.copyOf(promoted);
    }

    private static EnrollmentResult courseNotFound(String courseId, String learnerId) {
        return EnrollmentResult.of(EnrollmentResult.Status.COURSE_NOT_FOUND,
                courseId, learnerId, "course is not configured");
    }

    private static boolean validId(String id) {
        return id != null && !id.isBlank();
    }

    private static boolean validEligibility(Map<String, Boolean> eligibility) {
        return eligibility != null && eligibility.entrySet().stream()
                .allMatch(entry -> validId(entry.getKey()) && entry.getValue() != null);
    }
}

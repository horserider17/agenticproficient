package com.example.courseregistration.repository;

import com.example.courseregistration.model.Course;
import com.example.courseregistration.model.Enrollment;
import com.example.courseregistration.model.Student;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class InMemoryEnrollmentRepository {
    private final Map<String, Course> courses = new LinkedHashMap<>();
    private final Map<String, CourseEnrollments> enrollmentsByCourse = new LinkedHashMap<>();

    public InMemoryEnrollmentRepository() {
        this(List.of(new Course("CS101", 2), new Course("CS102", 3)));
    }

    public InMemoryEnrollmentRepository(List<Course> configuredCourses) {
        if (configuredCourses == null || configuredCourses.isEmpty()) {
            throw new IllegalArgumentException("At least one course must be configured");
        }
        for (Course course : configuredCourses) {
            if (course == null || courses.putIfAbsent(course.courseId(), course) != null) {
                throw new IllegalArgumentException("Courses must be non-null and have unique IDs");
            }
            enrollmentsByCourse.put(course.courseId(), new CourseEnrollments());
        }
    }

    public Course findCourse(String courseId) {
        return courses.get(courseId);
    }

    public List<Course> coursesSnapshot() {
        return List.copyOf(courses.values());
    }

    public boolean isEnrolled(String courseId, String learnerId) {
        return state(courseId).enrolled.containsKey(learnerId);
    }

    public boolean isWaitlisted(String courseId, String learnerId) {
        return state(courseId).waitlist.stream()
                .anyMatch(enrollment -> enrollment.student().learnerId().equals(learnerId));
    }

    public int enrolledCount(String courseId) {
        return state(courseId).enrolled.size();
    }

    public void addEnrolled(String courseId, Enrollment enrollment) {
        state(courseId).enrolled.put(enrollment.student().learnerId(), enrollment);
    }

    public void addWaitlisted(String courseId, Enrollment enrollment) {
        state(courseId).addWaitlisted(enrollment);
    }

    public boolean removeEnrolled(String courseId, String learnerId) {
        return state(courseId).enrolled.remove(learnerId) != null;
    }

    public List<Enrollment> enrolledSnapshot(String courseId) {
        return List.copyOf(state(courseId).enrolled.values());
    }

    public List<Enrollment> waitlistSnapshot(String courseId) {
        return List.copyOf(state(courseId).waitlist);
    }

    public void updateWaitlistEligibility(String courseId, Map<String, Boolean> eligibility) {
        CourseEnrollments courseState = state(courseId);
        for (int index = 0; index < courseState.waitlist.size(); index++) {
            Enrollment enrollment = courseState.waitlist.get(index);
            String learnerId = enrollment.student().learnerId();
            Student updatedStudent = new Student(learnerId, eligibility.getOrDefault(learnerId, false));
            courseState.waitlist.set(index, new Enrollment(updatedStudent, enrollment.state()));
        }
    }

    public Student removeWaitlistedAt(String courseId, int index) {
        CourseEnrollments courseState = state(courseId);
        return courseState.waitlist.remove(index).student();
    }

    private CourseEnrollments state(String courseId) {
        CourseEnrollments state = enrollmentsByCourse.get(courseId);
        if (state == null) {
            throw new IllegalArgumentException("Course is not configured: " + courseId);
        }
        return state;
    }

    private static class CourseEnrollments {
        private final Map<String, Enrollment> enrolled = new LinkedHashMap<>();
        private final List<Enrollment> waitlist = new ArrayList<>();

        private void addWaitlisted(Enrollment enrollment) {
            waitlist.add(enrollment);
        }
    }
}

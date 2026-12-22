package com.example.courseregistration.service;

import com.example.courseregistration.model.Course;
import com.example.courseregistration.model.CourseSummary;
import com.example.courseregistration.model.EnrollmentResult;
import com.example.courseregistration.repository.InMemoryEnrollmentRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.example.courseregistration.model.EnrollmentResult.Status.*;
import static org.junit.jupiter.api.Assertions.*;

class EnrollmentServiceTest {
    private static final String COURSE = "test-course";

    @Test
    void enrollsWhenCapacityIsAvailable() {
        EnrollmentService service = service(1);
        assertEquals(ENROLLED, service.enroll(COURSE, "A", true).status());
        assertEquals(0, service.getCourseSummary(COURSE).orElseThrow().availableSeats());
    }

    @Test
    void fullCourseWaitlistsEligibleLearner() {
        EnrollmentService service = service(1);
        service.enroll(COURSE, "A", true);
        assertEquals(WAITLISTED, service.enroll(COURSE, "B", true).status());
        assertEquals(List.of("B"), summary(service).waitlist());
    }

    @Test
    void duplicateEnrollmentAndWaitlistRequestsDoNotDuplicateRecords() {
        EnrollmentService service = service(1);
        service.enroll(COURSE, "A", true);
        service.enroll(COURSE, "B", true);
        assertEquals(ALREADY_ENROLLED, service.enroll(COURSE, "A", true).status());
        assertEquals(ALREADY_WAITLISTED, service.enroll(COURSE, "B", true).status());
        assertEquals(List.of("A"), summary(service).enrolled());
        assertEquals(List.of("B"), summary(service).waitlist());
    }

    @Test
    void dropPromotesEarliestEligibleAndRetainsEarlierIneligibleLearner() {
        EnrollmentService service = service(1);
        service.enroll(COURSE, "A", true);
        service.enroll(COURSE, "B", true);
        service.enroll(COURSE, "C", true);
        EnrollmentResult result = service.drop(COURSE, "A", Map.of("B", false, "C", true));
        assertEquals(DROPPED_PROMOTED, result.status());
        assertEquals("C", result.learnerId());
        assertEquals(List.of("C"), summary(service).enrolled());
        assertEquals(List.of("B"), summary(service).waitlist());
    }

    @Test
    void prerequisiteFailureDoesNotEnrollOrWaitlist() {
        EnrollmentService service = service(0);
        assertEquals(INELIGIBLE, service.enroll(COURSE, "A", false).status());
        assertTrue(summary(service).enrolled().isEmpty());
        assertTrue(summary(service).waitlist().isEmpty());
    }

    @Test
    void noEligibleWaiterLeavesSeatOpenAndQueueIntact() {
        EnrollmentService service = service(1);
        service.enroll(COURSE, "A", true);
        service.enroll(COURSE, "B", true);
        assertEquals(DROPPED, service.drop(COURSE, "A", Map.of("B", false)).status());
        assertEquals(1, summary(service).availableSeats());
        assertEquals(List.of("B"), summary(service).waitlist());
    }

    @Test
    void invalidAndRepeatedDropsDoNotMutateCapacityOrEnrollment() {
        EnrollmentService service = service(1);
        service.enroll(COURSE, "A", true);
        assertEquals(INVALID, service.drop(COURSE, " ", Map.of()).status());
        assertEquals(NOT_ENROLLED, service.drop(COURSE, "missing", Map.of()).status());
        assertEquals(DROPPED, service.drop(COURSE, "A", Map.of()).status());
        assertEquals(NOT_ENROLLED, service.drop(COURSE, "A", Map.of()).status());
        assertTrue(summary(service).enrolled().isEmpty());
        assertEquals(1, summary(service).availableSeats());
    }

    @Test
    void coursesKeepIndependentEnrollmentAndWaitlists() {
        EnrollmentService service = service(Map.of("course-a", 1, "course-b", 1));
        assertEquals(ENROLLED, service.enroll("course-a", "A", true).status());
        assertEquals(WAITLISTED, service.enroll("course-a", "B", true).status());
        assertEquals(ENROLLED, service.enroll("course-b", "A", true).status());

        assertEquals(DROPPED_PROMOTED,
                service.drop("course-a", "A", Map.of("B", true)).status());
        assertEquals(List.of("B"), service.getCourseSummary("course-a").orElseThrow().enrolled());
        assertTrue(service.getCourseSummary("course-a").orElseThrow().waitlist().isEmpty());
        assertEquals(List.of("A"), service.getCourseSummary("course-b").orElseThrow().enrolled());
        assertTrue(service.getCourseSummary("course-b").orElseThrow().waitlist().isEmpty());
    }

    @Test
    void newLearnerJoinsBehindWaitlistAndDoesNotBypassItsEligibilityOrder() {
        EnrollmentService service = service(1);
        service.enroll(COURSE, "A", true);
        service.enroll(COURSE, "B", true);
        assertEquals(DROPPED, service.drop(COURSE, "A", Map.of("B", false)).status());

        assertEquals(ENROLLED, service.enroll(COURSE, "C", true).status());
        assertEquals(List.of("C"), summary(service).enrolled());
        assertEquals(List.of("B"), summary(service).waitlist());
    }

    @Test
    void unknownCourseReturnsNotFoundAndHasNoSummary() {
        EnrollmentService service = service(1);
        assertEquals(COURSE_NOT_FOUND, service.enroll("missing-course", "A", true).status());
        assertTrue(service.getCourseSummary("missing-course").isEmpty());
    }

    @Test
    void concurrentEnrollmentCannotExceedCourseCapacity() throws Exception {
        EnrollmentService service = service(1);
        Thread first = new Thread(() -> service.enroll(COURSE, "A", true));
        Thread second = new Thread(() -> service.enroll(COURSE, "B", true));
        first.start();
        second.start();
        first.join();
        second.join();
        assertEquals(1, summary(service).enrolled().size());
        assertEquals(1, summary(service).waitlist().size());
    }

    private static CourseSummary summary(EnrollmentService service) {
        return service.getCourseSummary(COURSE).orElseThrow();
    }

    private static EnrollmentService service(int capacity) {
        return service(Map.of(COURSE, capacity));
    }

    private static EnrollmentService service(Map<String, Integer> capacities) {
        List<Course> courses = capacities.entrySet().stream()
                .map(entry -> new Course(entry.getKey(), entry.getValue()))
                .toList();
        return new EnrollmentService(new InMemoryEnrollmentRepository(courses));
    }
}

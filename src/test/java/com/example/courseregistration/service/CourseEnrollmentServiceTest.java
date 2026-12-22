package com.example.courseregistration.service;

import com.example.courseregistration.model.Course;
import com.example.courseregistration.model.EnrollmentResult;
import com.example.courseregistration.repository.InMemoryEnrollmentRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.example.courseregistration.model.EnrollmentResult.Status.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CourseEnrollmentServiceTest {
    @Test
    void enrollAndDropUseTheSharedPerCourseUpdate() {
        CourseEnrollmentService service = service();

        assertEquals(ENROLLED, service.enroll("CS101", "A", true).status());
        assertEquals(WAITLISTED, service.enroll("CS101", "B", true).status());

        EnrollmentResult drop = service.drop("CS101", "A", Map.of("B", true));

        assertEquals(DROPPED_PROMOTED, drop.status());
        assertEquals(List.of("B"), service.getCourseSummary("CS101").orElseThrow().enrolled());
        assertEquals(List.of(), service.getCourseSummary("CS101").orElseThrow().waitlist());
    }

    @Test
    void sameLearnerHasIndependentStatePerCourse() {
        CourseEnrollmentService service = service();

        assertEquals(ENROLLED, service.enroll("CS101", "A", true).status());
        assertEquals(ENROLLED, service.enroll("CS102", "A", true).status());
        assertEquals(List.of("A"), service.getCourseSummary("CS101").orElseThrow().enrolled());
        assertEquals(List.of("A"), service.getCourseSummary("CS102").orElseThrow().enrolled());
    }

    private static CourseEnrollmentService service() {
        InMemoryEnrollmentRepository repository = new InMemoryEnrollmentRepository(List.of(
                new Course("CS101", 1),
                new Course("CS102", 2)));
        return new CourseEnrollmentService(repository);
    }
}

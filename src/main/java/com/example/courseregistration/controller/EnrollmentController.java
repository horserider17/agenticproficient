package com.example.courseregistration.controller;

import com.example.courseregistration.model.EnrollmentResult;
import com.example.courseregistration.model.DropRequest;
import com.example.courseregistration.model.EnrollRequest;
import com.example.courseregistration.model.CourseSummary;
import com.example.courseregistration.service.EnrollmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/course")
public class EnrollmentController {
    private final EnrollmentService enrollmentService;

    public EnrollmentController(EnrollmentService enrollmentService) {
        this.enrollmentService = enrollmentService;
    }

    @PostMapping("/enroll")
    public ResponseEntity<EnrollmentResult> enroll(@Valid @RequestBody EnrollRequest request) {
        EnrollmentResult result = enrollmentService.enroll(
                request.courseId(), request.learnerId(), request.prerequisitesMet());
        return toResponse(result);
    }

    @PostMapping("/drop")
    public ResponseEntity<EnrollmentResult> drop(@Valid @RequestBody DropRequest request) {
        EnrollmentResult result = enrollmentService.drop(
                request.courseId(), request.learnerId(), request.eligibility());
        return toResponse(result);
    }

    @GetMapping
    public List<CourseSummary> getCourses() {
        return enrollmentService.getCourseSummaries();
    }

    @GetMapping("/{courseId}")
    public ResponseEntity<CourseSummary> getCourseSummary(@PathVariable String courseId) {
        return enrollmentService.getCourseSummary(courseId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private static ResponseEntity<EnrollmentResult> toResponse(EnrollmentResult result) {
        HttpStatus httpStatus = switch (result.status()) {
            case ENROLLED, WAITLISTED, DROPPED, DROPPED_PROMOTED -> HttpStatus.OK;
            case INVALID -> HttpStatus.BAD_REQUEST;
            case COURSE_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case INELIGIBLE -> HttpStatus.UNPROCESSABLE_ENTITY;
            case ALREADY_ENROLLED, ALREADY_WAITLISTED, NOT_ENROLLED -> HttpStatus.CONFLICT;
        };
        return ResponseEntity.status(httpStatus).body(result);
    }
}

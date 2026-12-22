package com.example.courseregistration.model;

public record EnrollmentResult(Status status, String courseId, String learnerId, String message) {
    public enum Status {
        ENROLLED,
        WAITLISTED,
        INELIGIBLE,
        ALREADY_ENROLLED,
        ALREADY_WAITLISTED,
        INVALID,
        COURSE_NOT_FOUND,
        NOT_ENROLLED,
        DROPPED,
        DROPPED_PROMOTED
    }

    public static EnrollmentResult of(Status status, String courseId, String learnerId, String message) {
        return new EnrollmentResult(status, courseId, learnerId, message);
    }

    public static EnrollmentResult invalid(String courseId, String learnerId, String message) {
        return of(Status.INVALID, courseId, learnerId, message);
    }
}

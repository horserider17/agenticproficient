package com.example.courseregistration.model;

public record Enrollment(Student student, State state) {
    public enum State {
        ENROLLED,
        WAITLISTED
    }

    public Enrollment {
        if (student == null || state == null) {
            throw new IllegalArgumentException("student and state are required");
        }
    }
}

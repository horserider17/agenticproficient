package com.example.courseregistration.model;

public record Course(String courseId, int capacity) {
    public Course {
        if (courseId == null || courseId.isBlank()) {
            throw new IllegalArgumentException("courseId must be non-empty");
        }
        if (capacity < 0) {
            throw new IllegalArgumentException("capacity must be non-negative");
        }
    }
}

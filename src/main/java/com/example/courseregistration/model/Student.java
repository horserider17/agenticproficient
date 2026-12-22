package com.example.courseregistration.model;

public record Student(String learnerId, boolean prerequisitesMet) {
    public Student {
        if (learnerId == null || learnerId.isBlank()) {
            throw new IllegalArgumentException("learnerId must be non-empty");
        }
    }
}

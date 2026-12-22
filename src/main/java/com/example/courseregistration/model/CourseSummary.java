package com.example.courseregistration.model;

import java.util.List;

public record CourseSummary(
        String courseId,
        int capacity,
        int availableSeats,
        List<String> enrolled,
        List<String> waitlist) {
}

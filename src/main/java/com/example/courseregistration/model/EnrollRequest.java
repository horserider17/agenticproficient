package com.example.courseregistration.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record EnrollRequest(
        @NotBlank String courseId,
        @NotBlank String learnerId,
        @NotNull Boolean prerequisitesMet) {
}

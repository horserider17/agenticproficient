package com.example.courseregistration.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record DropRequest(
        @NotBlank String courseId,
        @NotBlank String learnerId,
        @NotNull Map<@NotBlank String, @NotNull Boolean> eligibility) {
}

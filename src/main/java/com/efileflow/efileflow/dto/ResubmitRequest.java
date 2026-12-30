package com.efileflow.efileflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResubmitRequest(
        @NotBlank @Size(max = 200) String subject,
        @NotBlank String description) {
}
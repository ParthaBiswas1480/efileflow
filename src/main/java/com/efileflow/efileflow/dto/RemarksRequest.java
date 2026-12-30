package com.efileflow.efileflow.dto;

import jakarta.validation.constraints.Size;

public record RemarksRequest(@Size(max = 500) String remarks) {
}
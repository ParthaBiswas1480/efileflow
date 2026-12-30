package com.efileflow.efileflow.dto;

import java.time.LocalDateTime;

import com.efileflow.efileflow.enums.FileStatus;

public record FileResponse(
        Long id,
        String trackingId,
        String subject,
        String description,
        FileStatus status,
        String createdBy,
        String assignedOfficer,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
package com.efileflow.efileflow.dto;

import java.time.LocalDateTime;

import com.efileflow.efileflow.enums.FileAction;
import com.efileflow.efileflow.enums.FileStatus;

public record FileHistoryResponse(
        FileAction action,
        FileStatus previousStatus,
        FileStatus newStatus,
        String performedBy,
        String remarks,
        LocalDateTime createdAt) {
}
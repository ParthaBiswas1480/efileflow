package com.efileflow.efileflow.dto;

import java.util.List;

public record FileDetailsResponse(FileResponse file, List<FileHistoryResponse> history) {
}
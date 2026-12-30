package com.efileflow.efileflow.dto;

public record LoginResponse(
        String token,
        String username,
        String fullName,
        String role) {
}
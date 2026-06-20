package com.cpsubmission.monitor.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequestDto(
    @NotBlank(message = "Username is required")
    String userName,

    @NotBlank(message = "Password is required")
    String password
) {}

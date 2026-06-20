package com.cpsubmission.monitor.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record SignupRequestDto(
    @NotBlank(message = "Email is required")
    @Email(message = "Enter a valid email address")
    String email,

    @NotBlank(message = "Username is required")
    @Pattern(regexp = "^[a-z0-9_]{3,30}$", message = "Username must be 3-30 characters and contain only letters, numbers, or underscores")
    String userName,

    @NotBlank(message = "Password is required")
    @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,72}$", message = "Password must be 8-72 characters with uppercase, lowercase, and a number")
    String password
) {}

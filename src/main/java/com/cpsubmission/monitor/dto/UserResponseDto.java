package com.cpsubmission.monitor.dto;

import com.cpsubmission.monitor.model.User;

public record UserResponseDto(
    String id,
    String userName,
    String email,
    String codeforcesHandle,
    String activeCodeforcesProfile
) {
    public static UserResponseDto fromEntity(User user) {
        if (user == null) return null;
        return new UserResponseDto(
            user.getId(),
            user.getUserName(),
            user.getEmail(),
            user.getCodeforces() != null ? user.getCodeforces().getHandle() : null,
            user.getActiveCodeforcesProfile()
        );
    }
}

package com.smartrecover.smartrecover.dto;

import com.smartrecover.smartrecover.entity.User;

import java.time.LocalDateTime;

/**
 * Full profile DTO returned ONLY to the authenticated owner (/api/users/me) or ADMIN (/api/users/**).
 */
public record UserProfileDto(
        Long id,
        String name,
        String email,
        String regNo,
        String phone,
        String role,
        String profileImageUrl,
        LocalDateTime createdAt
) {
    public static UserProfileDto from(User user) {
        if (user == null) return null;
        return new UserProfileDto(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRegNo(),
                user.getPhone(),
                user.getRole(),
                user.getProfileImageUrl(),
                user.getCreatedAt()
        );
    }
}

package com.smartrecover.smartrecover.dto;

import com.smartrecover.smartrecover.entity.User;

/**
 * Minimal user representation safe to embed in item/match responses visible to other campus users.
 * Never exposes password, email, phone, regNo, or role.
 */
public record PublicUserDto(
        Long id,
        String name,
        String profileImageUrl
) {
    public static PublicUserDto from(User user) {
        if (user == null) return null;
        return new PublicUserDto(user.getId(), user.getName(), user.getProfileImageUrl());
    }
}

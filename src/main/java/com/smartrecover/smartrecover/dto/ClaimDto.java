package com.smartrecover.smartrecover.dto;

import com.smartrecover.smartrecover.entity.Claim;

import java.time.LocalDateTime;

public record ClaimDto(
        Long id,
        Object claimant,
        FoundItemDto foundItem,
        String verificationDetails,
        String status,
        String adminRemarks,
        LocalDateTime createdAt,
        LocalDateTime resolvedAt
) {
    /** Safe view for students (only public claimant info). */
    public static ClaimDto from(Claim claim) {
        return from(claim, false);
    }

    /** Full claimant details only when requested by ADMIN for verification. */
    public static ClaimDto from(Claim claim, boolean includeClaimantContact) {
        if (claim == null) return null;
        Object claimantDto = includeClaimantContact
                ? UserProfileDto.from(claim.getClaimant())
                : PublicUserDto.from(claim.getClaimant());
        return new ClaimDto(
                claim.getId(),
                claimantDto,
                FoundItemDto.from(claim.getFoundItem()),
                claim.getVerificationDetails(),
                claim.getStatus(),
                claim.getAdminRemarks(),
                claim.getCreatedAt(),
                claim.getResolvedAt()
        );
    }
}

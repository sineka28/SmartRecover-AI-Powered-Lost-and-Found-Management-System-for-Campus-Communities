package com.smartrecover.smartrecover.dto;

import com.smartrecover.smartrecover.entity.Match;

import java.time.LocalDateTime;

public record MatchDto(
        Long id,
        Double matchPercentage,
        Double aiConfidenceScore,
        String status,
        String matchReason,
        LostItemDto lostItem,
        FoundItemDto foundItem,
        LocalDateTime createdAt
) {
    public static MatchDto from(Match match) {
        if (match == null) return null;
        return new MatchDto(
                match.getId(),
                match.getMatchPercentage(),
                match.getAiConfidenceScore(),
                match.getStatus(),
                match.getMatchReason(),
                LostItemDto.from(match.getLostItem()),
                FoundItemDto.from(match.getFoundItem()),
                match.getCreatedAt()
        );
    }
}

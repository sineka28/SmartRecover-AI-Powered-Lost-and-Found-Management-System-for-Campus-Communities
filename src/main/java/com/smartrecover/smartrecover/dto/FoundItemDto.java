package com.smartrecover.smartrecover.dto;

import com.smartrecover.smartrecover.entity.FoundItem;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record FoundItemDto(
        Long id,
        String itemName,
        String description,
        String location,
        LocalDate foundDate,
        String status,
        String category,
        String color,
        String imageUrl,
        String aiDescription,
        PublicUserDto reportedBy,
        LocalDateTime createdAt
) {
    public static FoundItemDto from(FoundItem item) {
        if (item == null) return null;
        return new FoundItemDto(
                item.getId(),
                item.getItemName(),
                item.getDescription(),
                item.getLocation(),
                item.getFoundDate(),
                item.getStatus(),
                item.getCategory(),
                item.getColor(),
                item.getImageUrl(),
                item.getAiDescription(),
                PublicUserDto.from(item.getReportedBy()),
                item.getCreatedAt()
        );
    }
}

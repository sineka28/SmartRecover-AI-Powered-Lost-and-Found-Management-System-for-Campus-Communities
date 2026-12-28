package com.smartrecover.smartrecover.dto;

import com.smartrecover.smartrecover.entity.LostItem;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record LostItemDto(
        Long id,
        String itemName,
        String description,
        String location,
        LocalDate lostDate,
        String status,
        String category,
        String color,
        String imageUrl,
        String aiDescription,
        PublicUserDto reportedBy,
        LocalDateTime createdAt
) {
    public static LostItemDto from(LostItem item) {
        if (item == null) return null;
        return new LostItemDto(
                item.getId(),
                item.getItemName(),
                item.getDescription(),
                item.getLocation(),
                item.getLostDate(),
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

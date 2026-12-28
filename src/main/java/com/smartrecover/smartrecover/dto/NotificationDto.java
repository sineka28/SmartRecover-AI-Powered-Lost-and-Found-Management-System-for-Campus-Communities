package com.smartrecover.smartrecover.dto;

import com.smartrecover.smartrecover.entity.Notification;

import java.time.LocalDateTime;

public record NotificationDto(
        Long id,
        String message,
        String type,
        Boolean isRead,
        String link,
        LocalDateTime createdAt
) {
    public static NotificationDto from(Notification n) {
        if (n == null) return null;
        return new NotificationDto(
                n.getId(),
                n.getMessage(),
                n.getType(),
                n.getIsRead(),
                n.getLink(),
                n.getCreatedAt()
        );
    }
}

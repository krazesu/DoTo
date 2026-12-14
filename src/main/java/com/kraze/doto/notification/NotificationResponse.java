package com.kraze.doto.notification;

import com.kraze.doto.common.dto.UserSummary;

import java.time.Instant;

public record NotificationResponse (
        Long id,
        NotificationType type,
        Long workspaceId,
        Long taskId,
        String message,
        UserSummary actor,
        boolean read,
        Instant createdAt
){}

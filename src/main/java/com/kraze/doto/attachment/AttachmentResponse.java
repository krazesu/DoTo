package com.kraze.doto.attachment;

import com.kraze.doto.common.dto.UserSummary;

import java.time.Instant;

public record AttachmentResponse (
        Long id,
        Long taskId,
        String fileName,
        String contentType,
        long size,
        UserSummary uploader,
        Instant createdAt
){}

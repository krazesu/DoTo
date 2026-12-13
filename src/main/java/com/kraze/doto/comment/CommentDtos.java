package com.kraze.doto.comment;

import com.kraze.doto.common.dto.UserSummary;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class CommentDtos {
    private CommentDtos() {}

    public record CreateCommentRequest(@NotBlank @Size(max=2000) String body){}

    public record UpdateCommentRequest(@NotBlank @Size(max=2000) String body){}

    public record CommentResponse(
            Long id,
            Long taskId,
            String body,
            UserSummary author,
            boolean edited, //true when body has changed after posting
            Instant createdAt,
            Instant updatedAt
    ){}
}

package com.aly.ticketing.dto.response;

import com.aly.ticketing.domain.entity.Comment;

import java.time.Instant;

/** A single comment as returned by the API (TASK-008). */
public record CommentResponse(
        Long id,
        String body,
        UserSummaryResponse author,
        Instant createdAt
) {

    public static CommentResponse from(Comment comment) {
        return new CommentResponse(
                comment.getId(),
                comment.getBody(),
                UserSummaryResponse.from(comment.getAuthor()),
                comment.getCreatedAt()
        );
    }
}

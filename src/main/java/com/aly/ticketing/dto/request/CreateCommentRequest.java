package com.aly.ticketing.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Payload for {@code POST /api/v1/tickets/{id}/comments} (TASK-008). */
public record CreateCommentRequest(

        @NotBlank(message = "Comment body is required")
        @Size(min = 1, max = 2000, message = "Comment must be between 1 and 2000 characters")
        String body
) {
}

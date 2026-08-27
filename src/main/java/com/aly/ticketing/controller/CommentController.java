package com.aly.ticketing.controller;

import com.aly.ticketing.dto.request.CreateCommentRequest;
import com.aly.ticketing.dto.response.CommentResponse;
import com.aly.ticketing.security.AppUserPrincipal;
import com.aly.ticketing.service.CommentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Comments on a ticket (TASK-008).
 *
 * <p>The path is nested — {@code /tickets/{ticketId}/comments} — because a comment has no
 * existence independent of its ticket. The URL structure states that relationship, so a reader
 * of the API knows the ownership rule without consulting the documentation.
 */
@RestController
@RequestMapping("/api/v1/tickets/{ticketId}/comments")
@RequiredArgsConstructor
@Tag(name = "Comments", description = "Discussion thread on a ticket")
@SecurityRequirement(name = "bearerAuth")
public class CommentController {

    private final CommentService commentService;

    @PostMapping
    @Operation(summary = "Add a comment to a ticket")
    public ResponseEntity<CommentResponse> addComment(
            @PathVariable Long ticketId,
            @Valid @RequestBody CreateCommentRequest request,
            @AuthenticationPrincipal AppUserPrincipal principal) {

        CommentResponse created = commentService.addComment(ticketId, request, principal.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    @Operation(summary = "List the comments on a ticket, oldest first")
    public ResponseEntity<List<CommentResponse>> getComments(
            @PathVariable Long ticketId,
            @AuthenticationPrincipal AppUserPrincipal principal) {

        return ResponseEntity.ok(commentService.getComments(ticketId, principal.getId()));
    }
}

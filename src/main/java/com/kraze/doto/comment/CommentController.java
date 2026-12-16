package com.kraze.doto.comment;

import com.kraze.doto.common.dto.PageResponse;
import com.kraze.doto.security.AuthenticatedUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import static com.kraze.doto.comment.CommentDtos.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class CommentController {
    private final CommentService service;

    @PostMapping("/tasks/{taskId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse addComment(@AuthenticationPrincipal AuthenticatedUser user,
                                      @PathVariable("taskId") Long taskId,
                                      @Valid @RequestBody CreateCommentRequest req){

        return service.addComment(taskId, user.id(), req);
    }

    @GetMapping("/tasks/{taskId}/comments")
    public PageResponse<CommentResponse> list(@AuthenticationPrincipal AuthenticatedUser user,
                                              @PathVariable("taskId") Long taskId,
                                              @RequestParam(name = "page", defaultValue = "0") int page,
                                              @RequestParam(name = "size", defaultValue = "20") int size){

        return service.list(taskId, user.id(), page, size);
    }

    @PatchMapping("/comments/{commentId}")
    public CommentResponse updateComment(@AuthenticationPrincipal AuthenticatedUser user,
                                         @PathVariable("commentId") Long commentId,
                                         @Valid @RequestBody UpdateCommentRequest req){

        return service.updateComment(commentId, user.id(), req);
    }

    @DeleteMapping("/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteComment(@AuthenticationPrincipal AuthenticatedUser user,
                              @PathVariable("commentId") Long commentId){

        service.deleteComment(commentId, user.id());
    }
}

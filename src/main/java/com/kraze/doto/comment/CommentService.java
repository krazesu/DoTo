package com.kraze.doto.comment;

import com.kraze.doto.activity.ActivityAction;
import com.kraze.doto.activity.ActivityService;
import com.kraze.doto.common.dto.PageResponse;
import com.kraze.doto.common.dto.UserSummary;
import com.kraze.doto.common.exception.ForbiddenException;
import com.kraze.doto.common.exception.ResourceNotFoundException;
import com.kraze.doto.notification.NotificationService;
import com.kraze.doto.realtime.RealtimeEvents.CollaborationChangedEvent;
import com.kraze.doto.realtime.RealtimeEvents.CollaborationEventType;
import com.kraze.doto.task.Task;
import com.kraze.doto.task.TaskRepository;
import com.kraze.doto.user.User;
import com.kraze.doto.user.UserRepository;
import com.kraze.doto.workspace.WorkspaceAccessService;
import com.kraze.doto.workspace.WorkspaceMember;
import com.kraze.doto.workspace.WorkspaceRole;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.kraze.doto.comment.CommentDtos.*;

@Service
@RequiredArgsConstructor
public class CommentService {
    private final CommentRepository comments;
    private final TaskRepository tasks;
    private final UserRepository users;
    private final WorkspaceAccessService access;
    private final ActivityService activity;
    private final NotificationService notifications;
    private final ApplicationEventPublisher events;

    @Transactional
    public CommentResponse addComment(Long taskId, Long userId, CreateCommentRequest req){
        Task task = findTask(taskId);
        access.requireMember(task.getWorkspaceId(), userId);

        Comment comment = new Comment();
        comment.setTaskId(taskId);
        comment.setAuthorId(userId);
        comment.setBody(req.body().trim());
        comments.save(comment);

        activity.record(task.getWorkspaceId(), userId, ActivityAction.COMMENT_ADDED, "COMMENT", comment.getId(),
                "Commented on \"" + task.getTitle() + "\"");

        notifications.notifyComment(task, comment.getBody(), userId);

        CommentResponse view = toResponses(List.of(comment)).get(0);
        publish(CollaborationEventType.COMMENT_ADDED, task, userId, comment.getId(), view);
        return view;
    }

    @Transactional(readOnly = true)
    public PageResponse<CommentResponse> list(Long taskId, Long userId, int page, int size) {
        Task task = findTask(taskId);
        access.requireMember(task.getWorkspaceId(), userId);

        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id")));

        Page<Comment> result = comments.findByTaskId(taskId, pageable);
        return PageResponse.of(toResponses(result.getContent()), result);
    }

    @Transactional
    public CommentResponse updateComment(Long commentId, Long userId, UpdateCommentRequest req){
        Comment comment = findComment(commentId);
        Task task = findTask(comment.getTaskId());
        access.requireMember(task.getWorkspaceId(), userId);

        if(!comment.getAuthorId().equals(userId)){
            throw new ForbiddenException("You can only edit your own comments");
        }

        String newBody = req.body().trim();
        if(newBody.equals(comment.getBody())){
            return toResponses(List.of(comment)).get(0);
        }
        comment.setBody(newBody);
        comments.saveAndFlush(comment);

        activity.record(task.getWorkspaceId(), userId, ActivityAction.COMMENT_UPDATED, "COMMENT", comment.getId(),
                "Edited a comment on \"" + task.getTitle() + "\"");
        CommentResponse view = toResponses(List.of(comment)).get(0);
        publish(CollaborationEventType.COMMENT_UPDATED, task, userId, comment.getId(), view);
        return view;
    }

    @Transactional
    public void deleteComment(Long commentId, Long userId) {
        Comment comment = findComment(commentId);
        Task task = findTask(comment.getTaskId());
        WorkspaceMember me = access.requireMember(task.getWorkspaceId(), userId);

        boolean isAuthor = comment.getAuthorId().equals(userId);
        if(!isAuthor && !me.getRole().atLeast(WorkspaceRole.ADMIN)){
            throw new ForbiddenException("Only the author, an admin, or the owner can delete this comment");
        }

        comments.delete(comment);
        publish(CollaborationEventType.COMMENT_DELETED, task, userId, comment.getId(), null);
    }

    //Helper Functions

    private void publish(CollaborationEventType type, Task task, Long actorId, Long commentId, CommentResponse view){
        events.publishEvent(new CollaborationChangedEvent(type, task.getWorkspaceId(), task.getId(), actorId, commentId, view, null));
    }

    //Builds responsees for a list of comments
    private List<CommentResponse> toResponses(List<Comment> comments){
        Set<Long> authorIds = comments.stream().map(Comment::getAuthorId).collect(Collectors.toSet());
        Map<Long, UserSummary> authors = authorIds.isEmpty()? Map.of()
                : users.findAllById(authorIds).stream().collect(Collectors.toMap(User::getId,
                u -> new UserSummary(u.getId(), u.getUsername(), u.getDisplayName())));

        return comments.stream()
                .map(c -> new CommentResponse(c.getId(), c.getTaskId(), c.getBody(), authors.get(c.getAuthorId()),
                        c.getCreatedAt() != null && c.getUpdatedAt() != null && c.getUpdatedAt().isAfter(c.getCreatedAt()),
                        c.getCreatedAt(), c.getUpdatedAt()))
                .toList();
    }

    private Task findTask(Long taskId){
        return tasks.findById(taskId).orElseThrow(() -> new ResourceNotFoundException("Task not found"));
    }

    private Comment findComment(Long commentId){
        return comments.findById(commentId).orElseThrow(() -> new ResourceNotFoundException("Comment not found"));
    }
}

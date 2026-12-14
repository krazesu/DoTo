package com.kraze.doto.realtime;

import com.kraze.doto.attachment.AttachmentResponse;
import com.kraze.doto.comment.CommentDtos.CommentResponse;
import com.kraze.doto.notification.NotificationResponse;

import com.kraze.doto.common.dto.UserSummary;
import com.kraze.doto.task.TaskDtos.TaskResponse;
import com.kraze.doto.user.User;
import com.kraze.doto.workspace.WorkspaceRole;

import java.time.Instant;

public class RealtimeEvents {
    private RealtimeEvents(){}

    public enum TaskEventType{
        TASK_CREATED,
        TASK_UPDATED,
        TASK_STATUS_CHANGED,
        TASK_ASSIGNED,
        TASK_DELETED,
        SUBTASK_CHANGED;
    }

    public enum WorkspaceEventType{
        MEMBER_JOINED,
        MEMBER_LEFT,
        MEMBER_REMOVED,
        ROLE_CHANGED,
        WORKSPACE_UPDATED,
        WORKSPACE_DELETED
    }

    public enum CollaborationEventType{
        COMMENT_ADDED,
        COMMENT_UPDATED,
        COMMENT_DELETED,
        ATTACHMENT_ADDED,
        ATTACHMENT_DELETED
    }

    public record TaskChangedEvent(TaskEventType type,
                                   Long workspaceId,
                                   Long taskId,
                                   Long actorId,
                                   TaskResponse task){}

    public record WorkspaceChangedEvent(WorkspaceEventType type,
                                        Long workspaceId,
                                        Long actorId,
                                        Long affectedUserId,
                                        WorkspaceRole role,
                                        String name){}

    public record CollaborationChangedEvent(CollaborationEventType type,
                                            Long workspaceId,
                                            Long taskId,
                                            Long actorId,
                                            Long targetId,
                                            CommentResponse comment,
                                            AttachmentResponse attachment){}

    public record NotificationCreatedEvent(Long userId,
                                           NotificationResponse notification){}

    public record TaskEvent(TaskEventType type,
                            Long workspaceId,
                            Long taskId,
                            TaskResponse task,
                            UserSummary actor,
                            Instant occurredAt){}

    public record WorkspaceEvent(WorkspaceEventType type,
                                 Long workspaceId,
                                 UserSummary user,
                                 WorkspaceRole role,
                                 String name,
                                 UserSummary actor,
                                 Instant occurredAt){}

    public record CollaborationEvent(CollaborationEventType type,
                                     Long workspaceId,
                                     Long taskId,
                                     Long targetId,
                                     CommentResponse comment,
                                     AttachmentResponse attachment,
                                     UserSummary actor,
                                     Instant occuredAt){}

    public record NotificationPush(NotificationResponse notification,
                                   long unreadCount){}
}

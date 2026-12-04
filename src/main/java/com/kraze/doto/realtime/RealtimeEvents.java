package com.kraze.doto.realtime;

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
}

package com.kraze.doto.realtime;

import com.kraze.doto.notification.NotificationService;
import com.kraze.doto.realtime.RealtimeEvents.*;
import com.kraze.doto.common.dto.UserSummary;
import com.kraze.doto.progress.ProgressService;
import com.kraze.doto.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;

@Slf4j
@Component
@RequiredArgsConstructor
public class RealtimeEventListener {
    private final SimpMessagingTemplate messaging;
    private final UserRepository users;
    private final ProgressService progress;
    private final SubscriptionRegistry registry;
    private final NotificationService notificationService;

    /** Pushes the task change, then a fresh progress summary, to everyone in the workspace. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTaskChanged(TaskChangedEvent event) {
        log.info("Broadcasting {} for task {} to workspace {}", event.type(), event.taskId(), event.workspaceId());
        safely("task event " + event.type(), () -> {
            messaging.convertAndSend(Topics.tasks(event.workspaceId()),
                    new TaskEvent(event.type(), event.workspaceId(), event.taskId(),event.task(), summary(event.actorId()), Instant.now()));

            messaging.convertAndSend(Topics.progress(event.workspaceId()), progress.snapshot(event.workspaceId()));
        });
    }

    /** Pushes membership and workspace changes, and keeps subscription access in sync. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onWorkspaceChanged(WorkspaceChangedEvent event) {
        safely("workspace event " + event.type(), () -> {
            WorkspaceEvent payload = new WorkspaceEvent(event.type(), event.workspaceId(), summary(event.affectedUserId()), event.role(), event.name(), summary(event.actorId()), Instant.now());

            boolean memberLeft = event.type() == WorkspaceEventType.MEMBER_REMOVED || event.type() == WorkspaceEventType.MEMBER_LEFT;

            // Update access first, so a removed member stops receiving workspace topics immediately.
            if(memberLeft){
                registry.revoke(event.workspaceId(), event.affectedUserId());
            }
            else if (event.type() == WorkspaceEventType.MEMBER_JOINED){
                registry.restore(event.workspaceId(), event.affectedUserId());
            }

            messaging.convertAndSend(Topics.workspaces(event.workspaceId()), payload);

            if(event.affectedUserId() != null && event.type() != WorkspaceEventType.WORKSPACE_UPDATED && event.type() != WorkspaceEventType.WORKSPACE_DELETED){
                messaging.convertAndSendToUser(String.valueOf(event.affectedUserId()), Topics.MEMBERSHIP_QUEUE_SERVER, payload);
            }

            if(memberLeft){
                messaging.convertAndSend(Topics.progress(event.workspaceId()), progress.snapshot(event.workspaceId()));
            }
        });
    }

    /** Pushes a comment or attachment change to everyone in the workspace*/
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCollaboration(CollaborationChangedEvent event) {
        safely("collaboration event " + event.type(),
                () -> messaging.convertAndSend(Topics.collaboration(event.workspaceId()),
                        new CollaborationEvent(event.type(), event.workspaceId(), event.taskId(), event.targetId(), event.comment(), event.attachment(), summary(event.actorId()), Instant.now())));
    }

    /** Pushes a new notification, with the recepient's unread total, to that user's personal queue only*/
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onNotificationCreated(NotificationCreatedEvent event) {
        safely("notification for user " + event.userId(),
                () -> messaging.convertAndSendToUser(String.valueOf(event.userId()), Topics.NOTIFICATIONS_QUEUE_SERVER,
                        new NotificationPush(event.notification(), notificationService.unreadCount(event.userId()))));
    }

    //Helper functions
    private UserSummary summary(Long userId) {
        if(userId == null) return null;

        return users.findById(userId)
                .map(u -> new UserSummary(u.getId(), u.getUsername(), u.getDisplayName()))
                .orElse(null);
    }

    private void safely(String what, Runnable action){
        try{
            action.run();
        } catch (RuntimeException e) {
            log.error("Failed to broadcast {}",what, e);
        }
    }
}

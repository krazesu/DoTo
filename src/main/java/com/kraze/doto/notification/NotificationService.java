package com.kraze.doto.notification;

import com.kraze.doto.common.dto.PageResponse;
import com.kraze.doto.common.dto.UserSummary;
import com.kraze.doto.common.exception.ResourceNotFoundException;
import com.kraze.doto.realtime.RealtimeEvents;
import com.kraze.doto.task.Task;
import com.kraze.doto.task.TaskRepository;
import com.kraze.doto.task.TaskStatus;
import com.kraze.doto.user.User;
import com.kraze.doto.user.UserRepository;
import com.kraze.doto.workspace.WorkspaceMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import com.kraze.doto.realtime.RealtimeEvents.NotificationCreatedEvent;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/*
* Creates, stores, lists, and marks notifications
*
* A notification is saved only if the action that caused it succeeds. Each saved notification publishes a
* NotificationCreatedEvent, which the real-time listener pushes to the recipient after commit.
* */
@Service
@RequiredArgsConstructor
public class NotificationService {

    // "@name" not directly preceded by a letter or digit, so e-mail addresses are not mentions.
    private static final Pattern MENTION = Pattern.compile("(?<![A-Za-z0-9_])@([A-Za-z0-9_]{3,30})");
    private static final int MAX_MENTIONS = 10;

    private final NotificationRepository notifications;
    private final TaskRepository tasks;
    private final UserRepository users;
    private final WorkspaceMemberRepository members;
    private final ApplicationEventPublisher events;

    // ----------Triggers (called by other services)

    //Tells the new assignee. Ignores unassignment (null) and people assigning themselves.
    public void notifyAssigned(Task task, Long actorId, Long assigneeId){
        if(assigneeId == null || assigneeId.equals(actorId)){
            return;
        }

        create(assigneeId, task.getWorkspaceId(), NotificationType.TASK_ASSIGNED, task.getId(), actorId,
                nameOf(actorId) + " assigned you \"" + shorten(task.getTitle()) + "\"", null);
    }

    //notifies mentioned members and the task's assignee and creator
    public void notifyComment(Task task, String commentBody, Long authorId){
        String author = nameOf(authorId);
        String title = shorten(task.getTitle());

        Set<Long> mentioned = mentionedMembers(task.getWorkspaceId(), commentBody);
        mentioned.remove(authorId);
        for(Long id : mentioned){
            create(id, task.getWorkspaceId(), NotificationType.MENTION, task.getId(), authorId, author + " mentioned you in \"" + title + "\"", null);
        }

        Set<Long> others = new LinkedHashSet<>();
        others.add(task.getAssigneeId());
        others.add(task.getCreatedBy());
        others.remove(null);
        others.remove(authorId);
        others.removeAll(mentioned);
        for(Long id : others){
            if(members.existsByWorkspaceIdAndUserId(task.getWorkspaceId(), id)){
                create(id, task.getWorkspaceId(), NotificationType.COMMENT_ADDED, task.getId(), authorId, author + " commented on \"" + title + "\"", null);
            }
        }
    }

    //Reminds assignees of unfinished tasks due today or tomorrow
    //returns how many notifications were created
    @Transactional
    public int createDueSoonNotifications(LocalDate today){
        int created = 0;
        List<Task> due = tasks.findByAssigneeIdIsNotNullAndStatusNotAndDueDateBeforeBetween(TaskStatus.DONE, today, today.plusDays(1));

        for(Task task : due){
            String when = task.getDueDate().equals(today) ? "today" : "tomorrow";
            boolean made = create(task.getAssigneeId(), task.getWorkspaceId(), NotificationType.DUE_SOON, task.getId(), null,
                    "\"" + shorten(task.getTitle()) + "\" is due " + when,
                    "DUE_SOON:" + task.getId() + ":" + task.getDueDate());

            if(made){
                created++;
            }
        }

        return created;
    }

    // ----------REST Operations

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> list(Long userId, boolean unreadOnly, int page, int size){
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));

        Page<Notification> result = unreadOnly
                ? notifications.findByUserdIdAndSeenFalse(userId, pageable)
                : notifications.findByUserId(userId, pageable);

        return PageResponse.of(toResponses(result.getContent()), result);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public long unreadCount(Long userId){
        return notifications.countByUserIdAndSeenFalse(userId);
    }

    @Transactional
    public NotificationResponse markRead(Long notificationId, Long userId){
        Notification notification = notifications.findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));

        notification.setSeen(true);
        return toResponses(List.of(notification)).get(0);
    }

    @Transactional
    public int markAllRead(Long userId){
        return notifications.markAllSeen(userId);
    }

    // ----------Internal functions

    //workspace members named with "@username" in the text
    private Set<Long> mentionedMembers(Long workspaceId, String body){
        Set<String> names = new LinkedHashSet<>();
        Matcher m = MENTION.matcher(body == null? "" : body);
        while(m.find() && names.size() < MAX_MENTIONS){
            names.add(m.group(1).toLowerCase(Locale.ROOT));
        }

        Set<Long> ids = new LinkedHashSet<>();
        if(names.isEmpty()){
            return ids;
        }

        for(User user : users.findByUsernameIn(names)){
            if(members.existsByWorkspaceIdAndUserId(workspaceId, user.getId())){
                ids.add(user.getId());
            }
        }

        return ids;
    }

    //saves one notification and announces it
    boolean create(Long userId, Long workspaceId, NotificationType type, Long taskId, Long actorId, String message, String dedupeKey){
        if(dedupeKey == null && notifications.existsByUserIdAndDedupeKey(userId, dedupeKey)){
            return false;
        }

        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setWorkspaceId(workspaceId);
        notification.setActorId(actorId);
        notification.setType(type);
        notification.setMessage(message.length() > 300 ? message.substring(0, 300) : message);
        notification.setDedupeKey(dedupeKey);
        notifications.save(notification);

        events.publishEvent(new NotificationCreatedEvent(userId, toResponses(List.of(notification)).get(0)));
        return true;
    }

    private List<NotificationResponse> toResponses(List<Notification> notifications){
        Set<Long> actorIds = notifications.stream().map(Notification::getActorId)
                .filter(Objects::nonNull).collect(Collectors.toSet());

        Map<Long, UserSummary> actors = actorIds.isEmpty()? Map.of()
                : users.findAllById(actorIds).stream().collect(Collectors.toMap(User::getId,
                u -> new UserSummary(u.getId(), u.getUsername(), u.getDisplayName())));

        return notifications.stream()
                .map(n -> new NotificationResponse(n.getId(), n.getType(), n.getWorkspaceId(), n.getTaskId(), n.getMessage(), n.getActorId() == null ? null : actors.get(n.getActorId()),
                        n.isSeen(), n.getCreatedAt()))
                .toList();
    }

    private String nameOf(Long userId){
        if(userId == null){
            return "Someone";
        }
        return users.findById(userId).map(User::getDisplayName).orElse("Someone");
    }

    private static String shorten(String text){
        return text.length() > 80 ? text.substring(0, 77) + "..." : text;
    }
}

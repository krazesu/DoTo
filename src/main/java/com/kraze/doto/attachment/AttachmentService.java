package com.kraze.doto.attachment;

import com.kraze.doto.activity.ActivityAction;
import com.kraze.doto.activity.ActivityService;
import com.kraze.doto.common.dto.UserSummary;
import com.kraze.doto.common.exception.BadRequestException;
import com.kraze.doto.common.exception.ForbiddenException;
import com.kraze.doto.common.exception.ResourceNotFoundException;
import com.kraze.doto.common.exception.StorageException;
import com.kraze.doto.realtime.RealtimeEvents.CollaborationEventType;
import com.kraze.doto.realtime.RealtimeEvents.CollaborationChangedEvent;
import com.kraze.doto.storage.FileStorage;
import com.kraze.doto.task.Task;
import com.kraze.doto.task.TaskRepository;
import com.kraze.doto.user.User;
import com.kraze.doto.user.UserRepository;
import com.kraze.doto.workspace.WorkspaceAccessService;
import com.kraze.doto.workspace.WorkspaceMember;
import com.kraze.doto.workspace.WorkspaceRole;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AttachmentService {
    static final long MAX_BYTES = 10L * 1024 * 1024;
    static final int MAX_PER_TASK = 20;

    // Allow-list of file types. Anything else is rejected, rather than trying to block "bad" types.
    private static final Set<String> ALLOWED_TYPES = Set.of(
            "image/png", "image/jpeg", "image/gif", "image/webp",
            "application/pdf", "text/plain", "text/csv",
            "application/zip", "application/x-zip-compressed",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-excel",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.ms-powerpoint",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation");

    private final AttachmentRepository attachments;
    private final TaskRepository tasks;
    private final UserRepository users;
    private final WorkspaceAccessService access;
    private final ActivityService activity;
    private final FileStorage storage;
    private final ApplicationEventPublisher events;

    public record Download(
            Resource resource,
            String fileName,
            String contentType,
            long size) {}

    @Transactional
    public AttachmentResponse uploadFile(Long taskId, Long userId, MultipartFile file) {
        Task task = findTask(taskId);
        access.requireMember(task.getWorkspaceId(), userId);

        if(file.isEmpty() || file == null) {
            throw new BadRequestException("The file is empty");
        }
        if(file.getSize() > MAX_BYTES) {
            throw new BadRequestException("The file size is too large");
        }

        String contentType = file.getContentType();
        if(!ALLOWED_TYPES.contains(contentType)) {
            throw new BadRequestException("The file type is not allowed");
        }
        if(attachments.countByTaskId(taskId) >= MAX_PER_TASK) {
            throw new BadRequestException("A task can have at most " + MAX_PER_TASK + " attachments");
        }

        //Write the file first, then the row in database.
        String key = UUID.randomUUID().toString();
        try (InputStream in = file.getInputStream()) {
            storage.store(key, in);
        } catch (IOException e) {
            throw new StorageException("Could not read the uploaded file", e);
        }

        try{
            Attachment attachment = new Attachment();
            attachment.setTaskId(taskId);
            attachment.setUploaderId(userId);
            attachment.setFileName(sanitizeFileName(file.getOriginalFilename()));
            attachment.setContentType(contentType);
            attachment.setSizeBytes(file.getSize());
            attachment.setStorageKey(key);
            attachments.save(attachment);

            activity.record(task.getWorkspaceId(), userId, ActivityAction.ATTACHMENT_ADDED, "ATTACHMENT",
                    attachment.getId(), "Attached \"" + attachment.getFileName() + "\" to \"" + task.getTitle() + "\"");

            AttachmentResponse view = toResponses(List.of(attachment)).get(0);
            publish(CollaborationEventType.ATTACHMENT_ADDED, task, userId, attachment.getId(), view);
            return view;
        }
        catch (RuntimeException e) {
            //remove key in storage if unsuccessful saving row in database
            storage.delete(key);
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public List<AttachmentResponse> list(Long taskId, Long userId) {
        Task task = findTask(taskId);
        access.requireMember(task.getWorkspaceId(), userId);
        return toResponses(attachments.findByTaskIdOrderByIdAsc(taskId));
    }

    @Transactional(readOnly = true)
    public Download downloadFile(Long attachmentId, Long userId) {
        Attachment attachment = findAttachment(attachmentId);
        Task task = findTask(attachment.getTaskId());
        access.requireMember(task.getWorkspaceId(), userId);
        return new Download(storage.load(attachment.getStorageKey()), attachment.getFileName(), attachment.getContentType(), attachment.getSizeBytes());
    }

    @Transactional
    public void delete(Long attachmentId, Long userId) {
        Attachment attachment = findAttachment(attachmentId);
        Task task = findTask(attachment.getTaskId());
        WorkspaceMember me = access.requireMember(task.getWorkspaceId(), userId);

        boolean isUploader = attachment.getUploaderId().equals(userId);
        if(!isUploader && !me.getRole().atLeast(WorkspaceRole.ADMIN)) {
            throw new ForbiddenException("Only the uploader, an admin, or the owner can delete this file");
        }

        activity.record(task.getWorkspaceId(), userId, ActivityAction.ATTACHMENT_DELETED, "ATTACHMENT", attachment.getId(), "Removed \"" + attachment.getFileName() + "\" from \"" + task.getTitle() + "\"");
        attachments.delete(attachment);
        events.publishEvent(new FilesToDeleteEvent(List.of(attachment.getStorageKey())));
        publish(CollaborationEventType.ATTACHMENT_DELETED, task, userId, attachment.getId(), null);
    }

    //Helper functions
    /*
    * Makes a client-supplied file name safe to store
    * segment, replaces everything except letters, digits, dot, underscore, space and hypen,
    * removes leading dots, and caps the length.
    * */
    static String sanitizeFileName(String original) {
        String name = original == null ? "" : original;
        int cut = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));

        if(cut >= 0){
            name = name.substring(cut + 1);
        }

        name = name.replaceAll("[^A-Za-z0-9._ -]", "_").trim();
        name = name.replaceAll("^\\.+", "");
        if (name.length() > 200) {
            name = name.substring(0, 200);
        }
        return name.isBlank() ? "file" : name;
    }

    //Lower-cases the type and drops parameters such as "; charset=utf-8
    private static String normalizeType(String contentType) {
        if(contentType == null || contentType.isBlank()){
            return "application/octet-stream";
        }
        return contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
    }

    private void publish(CollaborationEventType type, Task task, Long actorId, Long attachmentId, AttachmentResponse view){
        events.publishEvent(new CollaborationChangedEvent(type, task.getWorkspaceId(), task.getId(), actorId, attachmentId, null, view));
    }

    //response builder for a list of attachments
    private List<AttachmentResponse> toResponses(List<Attachment> list){
        Set<Long> uploaderIds = list.stream().map(Attachment::getUploaderId).collect(Collectors.toSet());
        Map<Long, UserSummary> uploaders = uploaderIds.isEmpty() ? Map.of()
                : users.findAllById(uploaderIds).stream().collect(Collectors.toMap(User::getId,
                u -> new UserSummary(u.getId(), u.getUsername(), u.getDisplayName())));

        return list.stream()
                .map(a -> new AttachmentResponse(a.getId(), a.getTaskId(), a.getFileName(), a.getContentType(), a.getSizeBytes(), uploaders.get(a.getUploaderId()), a.getCreatedAt()))
                .toList();
    }

    private Task findTask(Long id){
        return tasks.findById(id).orElseThrow(() -> new ResourceNotFoundException("Task not found"));
    }

    private Attachment findAttachment(Long id){
        return attachments.findById(id).orElseThrow(() -> new ResourceNotFoundException("Attachment not found"));
    }
}

[1mdiff --git a/src/main/java/com/kraze/doto/attachment/AttachmentService.java b/src/main/java/com/kraze/doto/attachment/AttachmentService.java[m
[1mindex 7b43da4..d8cb3b3 100644[m
[1m--- a/src/main/java/com/kraze/doto/attachment/AttachmentService.java[m
[1m+++ b/src/main/java/com/kraze/doto/attachment/AttachmentService.java[m
[36m@@ -49,7 +49,7 @@[m [mpublic class AttachmentService {[m
 [m
     private final AttachmentRepository attachments;[m
     private final TaskRepository tasks;[m
[31m-    private UserRepository users;[m
[32m+[m[32m    private final UserRepository users;[m
     private final WorkspaceAccessService access;[m
     private final ActivityService activity;[m
     private final FileStorage storage;[m
[36m@@ -136,7 +136,7 @@[m [mpublic class AttachmentService {[m
 [m
         boolean isUploader = attachment.getUploaderId().equals(userId);[m
         if(!isUploader && !me.getRole().atLeast(WorkspaceRole.ADMIN)) {[m
[31m-            throw new ForbiddenException("Only the uploade, an admin, or the owner can delete this file");[m
[32m+[m[32m            throw new ForbiddenException("Only the uploader, an admin, or the owner can delete this file");[m
         }[m
 [m
         activity.record(task.getWorkspaceId(), userId, ActivityAction.ATTACHMENT_DELETED, "ATTACHMENT", attachment.getId(), "Removed \"" + attachment.getFileName() + "\" from \"" + task.getTitle() + "\"");[m
[36m@@ -182,7 +182,7 @@[m [mpublic class AttachmentService {[m
     //response builder for a list of attachments[m
     private List<AttachmentResponse> toResponses(List<Attachment> list){[m
         Set<Long> uploaderIds = list.stream().map(Attachment::getUploaderId).collect(Collectors.toSet());[m
[31m-        Map<Long, UserSummary> uploaders = uploaderIds.isEmpty()? Map.of()[m
[32m+[m[32m        Map<Long, UserSummary> uploaders = uploaderIds.isEmpty() ? Map.of()[m
                 : users.findAllById(uploaderIds).stream().collect(Collectors.toMap(User::getId,[m
                 u -> new UserSummary(u.getId(), u.getUsername(), u.getDisplayName())));[m
 [m

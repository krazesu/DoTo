package com.kraze.doto.attachment;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Component;

import java.util.List;

/*
* Used by TaskService and WorkspaceService before a task or workspace is deleted
* database removes the related attachments by cascade, so storage keys are read and files are removed from
* local disk after transaction commits
* */

@Component
@RequiredArgsConstructor
public class AttachmentCleanup {
    private final AttachmentRepository attachments;
    private final ApplicationEventPublisher events;

    //Called before deleting the task
    public void scheduleForTask(Long taskId){
        publish(attachments.storageKeysByTask(taskId));
    }

    public void scheduleForWorkspace(Long workspaceId){
        publish(attachments.storageKeysByWorkspace(workspaceId));
    }

    //Helper functions
    private void publish(List<String> keys){
        if(!keys.isEmpty()){
            events.publishEvent(new FilesToDeleteEvent(keys));
        }
    }
}

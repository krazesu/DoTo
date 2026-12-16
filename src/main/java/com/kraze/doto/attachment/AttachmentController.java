package com.kraze.doto.attachment;

import com.kraze.doto.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AttachmentController {
    private final AttachmentService service;

    @PostMapping("/tasks/{taskId}/attachments")
    @ResponseStatus(HttpStatus.CREATED)
    public AttachmentResponse uploadFile(@AuthenticationPrincipal AuthenticatedUser user,
                                 @PathVariable("taskId") Long taskId,
                                 @RequestParam("file") MultipartFile file){

        return service.uploadFile(taskId, user.id(), file);
    }

    @GetMapping("/tasks/{taskId}/attachments")
    public List<AttachmentResponse> list(@AuthenticationPrincipal AuthenticatedUser user,
                                         @PathVariable("taskId") Long taskId){

        return  service.list(taskId, user.id());
    }

    @GetMapping("/attachments/{id}/download")
    public ResponseEntity<Resource> downloadFile(@AuthenticationPrincipal AuthenticatedUser user,
                                                 @PathVariable("id") Long attachmentId) {

        AttachmentService.Download downloadedFile = service.downloadFile(attachmentId, user.id());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(downloadedFile.contentType()))
                .contentLength(downloadedFile.size())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(downloadedFile.fileName(), StandardCharsets.UTF_8).build().toString())
                .body(downloadedFile.resource());
    }

    @DeleteMapping("/attachments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteFile(@AuthenticationPrincipal AuthenticatedUser user,
                          @PathVariable("id") Long attachmentId) {

        service.delete(attachmentId, user.id());
    }
}

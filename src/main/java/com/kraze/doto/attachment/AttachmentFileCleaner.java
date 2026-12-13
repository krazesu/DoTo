package com.kraze.doto.attachment;

import com.kraze.doto.storage.FileStorage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class AttachmentFileCleaner {
    private final FileStorage storage;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onFilesToDelete(FilesToDeleteEvent event){
        event.storageKeys().forEach(storage::delete);
    }
}

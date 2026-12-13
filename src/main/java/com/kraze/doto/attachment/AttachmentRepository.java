package com.kraze.doto.attachment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    List<Attachment> findByTaskIdOrderByIdAsc(Long taskId);

    long countByTaskId(Long taskId);

    @Query("""
                SELECT a.storageKey
                FROM Attachment AS a
                WHERE a.taskId = :taskId
            """)
    List<String> storageKeysByTask(@Param("taskId") Long taskId);

    @Query("""
                SELECT a.storageKey
                FROM Attachment AS a
                WHERE a.taskId IN (
                    SELECT t.id
                    FROM Task as t
                    WHERE t.workspaceId = :workspaceId
                )
            """)
    List<String> storageKeysByWorkspace(@Param("workspaceId") Long workspaceId);
}

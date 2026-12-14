package com.kraze.doto.notification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface NotificationRepository  extends JpaRepository<Notification, Long> {
    Page<Notification> findByUserId(Long userId, Pageable pageable);

    Page<Notification> findByUserdIdAndSeenFalse(Long userId, Pageable pageable);

    long countByUserIdAndSeenFalse(Long userId);

    boolean existsByUserIdAndDedupeKey(Long userId, String dedupeKey);

    Optional<Notification> findByIdAndUserId(Long id, Long userId);

    @Modifying
    @Query("""
            UPDATE Notification n
            SET n.seen = true
            WHERE n.userId = :userId AND n.seen = false
            """)
    int markAllSeen(@Param("userId") Long userId);

    @Modifying
    @Query("""
            DELETE
            FROM Notification n
            WHERE n.workspaceId = :workspaceId AND n.userId := userId
            """)
    int deleteForMember(@Param("workspaceId") Long workspaceId, @Param("userId") Long userId);
}

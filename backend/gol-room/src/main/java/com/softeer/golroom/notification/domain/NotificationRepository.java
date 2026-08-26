package com.softeer.golroom.notification.domain;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    @Query("select n.recipientId from Notification n where n.eventId = :eventId")
    List<Long> findRecipientIdsByEventId(@Param("eventId") String eventId);

    long countByRecipientIdAndReadAtIsNull(Long recipientId);

    Optional<Notification> findByIdAndRecipientId(Long id, Long recipientId);

    List<Notification> findByRecipientIdAndReadAtIsNull(Long recipientId);

    // 첫 페이지 (커서 없음)
    List<Notification> findByRecipientIdOrderByCreatedAtDescIdDesc(Long recipientId, Pageable pageable);

    // 이후 페이지: (createdAt, id) 내림차순 커서보다 이전 항목
    @Query("""
            select n from Notification n
            where n.recipientId = :recipientId
              and (n.createdAt < :cursorCreatedAt
                   or (n.createdAt = :cursorCreatedAt and n.id < :cursorId))
            order by n.createdAt desc, n.id desc
            """)
    List<Notification> findByRecipientIdBeforeCursor(
            @Param("recipientId") Long recipientId,
            @Param("cursorCreatedAt") LocalDateTime cursorCreatedAt,
            @Param("cursorId") Long cursorId,
            Pageable pageable);
}

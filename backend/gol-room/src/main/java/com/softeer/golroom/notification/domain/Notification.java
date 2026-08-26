package com.softeer.golroom.notification.domain;

import com.softeer.golroom.common.domain.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "notifications",
        uniqueConstraints = @UniqueConstraint(name = "uk_notifications_recipient_event",
                columnNames = {"recipient_id", "event_id"}),
        indexes = {
                @Index(name = "idx_notifications_recipient_created_id",
                        columnList = "recipient_id, created_at, id"),
                @Index(name = "idx_notifications_recipient_read_at",
                        columnList = "recipient_id, read_at")
        })
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notification extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recipient_id", nullable = false)
    private Long recipientId;

    // 클라이언트로 나가는 모든 골룸방 식별자는 code 다 (내부 PK boardId 는 API에 노출하지 않는다)
    @Column(name = "board_code", nullable = false)
    private String boardCode;

    @Column(name = "actor_id", nullable = false)
    private Long actorId;

    @Column(name = "actor_name", nullable = false)
    private String actorName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationType type;

    @Column(name = "vote_id")
    private Long voteId;

    @Column(name = "candidate_id")
    private Long candidateId;

    @Column(name = "event_id", nullable = false)
    private String eventId;

    @Column(name = "read_at")
    private LocalDateTime readAt;

    private Notification(Long recipientId, String boardCode, Long actorId, String actorName,
            NotificationType type, Long voteId, Long candidateId, String eventId) {
        this.recipientId = recipientId;
        this.boardCode = boardCode;
        this.actorId = actorId;
        this.actorName = actorName;
        this.type = type;
        this.voteId = voteId;
        this.candidateId = candidateId;
        this.eventId = eventId;
    }

    public static Notification of(Long recipientId, String boardCode, Long actorId, String actorName,
            NotificationType type, Long voteId, Long candidateId, String eventId) {
        return new Notification(recipientId, boardCode, actorId, actorName, type, voteId, candidateId, eventId);
    }

    public void markRead() {
        if (readAt != null) {
            return;
        }
        this.readAt = LocalDateTime.now();
    }

    public boolean isRead() {
        return readAt != null;
    }
}

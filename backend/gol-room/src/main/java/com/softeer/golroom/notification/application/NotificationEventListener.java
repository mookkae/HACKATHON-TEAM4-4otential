package com.softeer.golroom.notification.application;

import com.softeer.golroom.board.domain.event.MemberJoined;
import com.softeer.golroom.infrastructure.candidate.CandidateAdded;
import com.softeer.golroom.vote.domain.event.VoteEnded;
import com.softeer.golroom.vote.domain.event.VoteStarted;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

// 원인 이벤트를 커밋 후에만 받는다 (§4.2). NotificationCreator 와 다른 빈이어야
// REQUIRES_NEW 가 self-invocation 으로 우회되지 않는다 (VoteRealtimeSender 와 VoteService 분리와 같은 이유).
@Component
@RequiredArgsConstructor
public class NotificationEventListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventListener.class);

    private final NotificationCreator notificationCreator;

    // 알림 저장 실패가 이미 커밋된 원본 트랜잭션에 영향을 주면 안 되므로 여기서 끝까지 삼킨다
    // (VoteRealtimeSender.onVoteSnapshotChanged 와 같은 패턴, §3.1).
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMemberJoined(MemberJoined event) {
        try {
            notificationCreator.createForMemberJoined(event);
        } catch (Exception e) {
            log.warn("MemberJoined 알림 생성 실패 eventId={}, boardId={}", event.eventId(), event.boardId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCandidateAdded(CandidateAdded event) {
        try {
            notificationCreator.createForCandidateAdded(event);
        } catch (Exception e) {
            log.warn("CandidateAdded 알림 생성 실패 eventId={}, boardId={}", event.eventId(), event.boardId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onVoteStarted(VoteStarted event) {
        try {
            notificationCreator.createForVoteStarted(event);
        } catch (Exception e) {
            log.warn("VoteStarted 알림 생성 실패 eventId={}, boardId={}", event.eventId(), event.roomId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onVoteEnded(VoteEnded event) {
        try {
            notificationCreator.createForVoteEnded(event);
        } catch (Exception e) {
            log.warn("VoteEnded 알림 생성 실패 eventId={}, boardId={}", event.eventId(), event.roomId(), e);
        }
    }
}

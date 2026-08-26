package com.softeer.golroom.notification.application;

import com.softeer.golroom.board.domain.Board;
import com.softeer.golroom.board.domain.BoardMember;
import com.softeer.golroom.board.domain.BoardMemberRepository;
import com.softeer.golroom.board.domain.BoardRepository;
import com.softeer.golroom.board.domain.event.MemberJoined;
import com.softeer.golroom.common.domain.event.CauseEvent;
import com.softeer.golroom.infrastructure.candidate.CandidateAdded;
import com.softeer.golroom.notification.domain.Notification;
import com.softeer.golroom.notification.domain.NotificationRepository;
import com.softeer.golroom.notification.domain.NotificationType;
import com.softeer.golroom.notification.domain.event.NotificationCreated;
import com.softeer.golroom.vote.domain.event.VoteEnded;
import com.softeer.golroom.vote.domain.event.VoteStarted;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

// 원인 이벤트(참여·후보 등록·투표 시작·종료) 트랜잭션과 알림 저장 트랜잭션을 분리한다 (§4.2).
// NotificationEventListener 와 반드시 다른 빈이어야 한다 — 같은 빈이면 self-invocation 으로
// REQUIRES_NEW 프록시가 우회돼 새 트랜잭션이 열리지 않는다.
@Service
@RequiredArgsConstructor
public class NotificationCreator {

    private static final Logger log = LoggerFactory.getLogger(NotificationCreator.class);

    private final BoardRepository boardRepository;
    private final BoardMemberRepository boardMemberRepository;
    private final NotificationRepository notificationRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void createForMemberJoined(MemberJoined event) {
        create(event, NotificationType.MEMBER_JOINED, null, null);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void createForCandidateAdded(CandidateAdded event) {
        create(event, NotificationType.CANDIDATE_ADDED, null, event.candidateId());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void createForVoteStarted(VoteStarted event) {
        create(event, NotificationType.VOTE_STARTED, event.voteId(), null);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void createForVoteEnded(VoteEnded event) {
        create(event, NotificationType.VOTE_ENDED, event.voteId(), null);
    }

    private void create(CauseEvent event, NotificationType type, Long voteId, Long candidateId) {
        Long boardId = event.boardId();
        Long actorId = event.actorId();
        String actorName = event.actorName();
        String eventId = event.eventId();

        Board board = boardRepository.findById(boardId)
                .orElseThrow(() -> new IllegalStateException("Board not found for id=" + boardId));
        String boardCode = board.getCode();

        List<BoardMember> members = boardMemberRepository.findAllByBoardOrderByIdAsc(board);
        Set<Long> alreadyNotifiedRecipientIds = new HashSet<>(notificationRepository.findRecipientIdsByEventId(eventId));

        for (BoardMember member : members) {
            Long recipientId = member.getUser().getId();
            if (recipientId.equals(actorId)) {
                continue;
            }
            if (alreadyNotifiedRecipientIds.contains(recipientId)) {
                continue;
            }

            // 한 명 저장이 실패해도 이 안에서만 잡아야 REQUIRES_NEW 트랜잭션 전체가
            // 롤백되지 않는다 — 이미 저장된 다른 수신자의 알림까지 같이 사라지는 걸 막는다
            try {
                Notification notification = notificationRepository.save(Notification.of(
                        recipientId, boardCode, actorId, actorName, type, voteId, candidateId, eventId));

                eventPublisher.publishEvent(new NotificationCreated(
                        notification.getId(), recipientId, boardCode, type, actorId, actorName,
                        voteId, candidateId, event.occurredAt()));
            } catch (Exception e) {
                log.warn("알림 저장 실패: recipientId={}, eventId={}", recipientId, eventId, e);
            }
        }
    }
}

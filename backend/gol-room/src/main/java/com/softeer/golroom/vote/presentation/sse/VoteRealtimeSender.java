package com.softeer.golroom.vote.presentation.sse;

import com.softeer.golroom.common.presentation.sse.SseSubscriberRegistry;
import com.softeer.golroom.vote.application.VoteService;
import com.softeer.golroom.vote.domain.event.VoteSnapshotChanged;
import com.softeer.golroom.vote.presentation.response.VoteResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

// 투표별 SseEmitter 구독자를 인메모리로만 관리한다 (§4.3, 단일 인스턴스 MVP).
@Component
@RequiredArgsConstructor
public class VoteRealtimeSender {

    private static final Logger log = LoggerFactory.getLogger(VoteRealtimeSender.class);

    private final VoteService voteService;

    private final SseSubscriberRegistry registry = new SseSubscriberRegistry();
    private final SseSubscriberRegistry boardRegistry = new SseSubscriberRegistry();

    public SseEmitter subscribe(Long voteId) {
        return registry.subscribe(voteId);
    }

    public SseEmitter subscribeBoard(Long boardId) {
        return boardRegistry.subscribe(boardId);
    }

    public void broadcast(Long voteId, VoteResponse snapshot) {
        registry.broadcast(voteId, "vote-snapshot", snapshot);
    }

    // DB 커밋 후에만 브로드캐스트한다 (§4.2). 트랜잭션 안에서 직접 호출하지 않는다.
    // AFTER_COMMIT 리스너가 던진 예외는 이미 커밋된 트랜잭션을 호출자(컨트롤러)까지 그대로
    // 전파시킨다. SSE 전송 실패는 무시해야 하므로(§4.2) 여기서 끝까지 삼킨다.
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onVoteSnapshotChanged(VoteSnapshotChanged event) {
        try {
            if (!registry.hasSubscribers(event.voteId()) && !boardRegistry.hasSubscribers(
                    voteService.getSnapshot(event.voteId()).boardId())) {
                return;
            }
            VoteResponse snapshot = VoteResponse.from(voteService.getSnapshot(event.voteId()));
            broadcast(event.voteId(), snapshot);
            boardRegistry.broadcast(snapshot.boardId(), "vote-updated", snapshot);
        } catch (Exception e) {
            log.warn("투표 {} 스냅샷 브로드캐스트 실패", event.voteId(), e);
        }
    }

    // 유휴 커넥션이 프록시·브라우저에 의해 끊기지 않도록 주기적으로 하트비트 주석을 보낸다
    @Scheduled(fixedRate = 15_000L)
    public void heartbeat() {
        registry.heartbeatAll();
        boardRegistry.heartbeatAll();
    }
}

package com.softeer.golroom.candidate.presentation.sse;

import com.softeer.golroom.board.domain.BoardRepository;
import com.softeer.golroom.common.presentation.sse.SseSubscriberRegistry;
import com.softeer.golroom.candidate.domain.event.CandidateAdded;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Component
@RequiredArgsConstructor
public class CandidateRealtimeSender {

    private final SseSubscriberRegistry registry = new SseSubscriberRegistry();
    private final BoardRepository boardRepository;

    public SseEmitter subscribe(Long boardId) {
        return registry.subscribe(boardId);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCandidateAdded(CandidateAdded event) {
        boardRepository.findById(event.boardId()).ifPresent(board ->
                registry.broadcast(event.boardId(), "candidate-updated",
                        new CandidateRefreshResponse(board.getCode())));
    }

    // 유휴 커넥션이 프록시·브라우저에 의해 끊기지 않도록 주기적으로 하트비트 주석을 보낸다
    @Scheduled(fixedRate = 15_000L)
    public void heartbeat() {
        registry.heartbeatAll();
    }

    private record CandidateRefreshResponse(String boardCode) {
    }
}

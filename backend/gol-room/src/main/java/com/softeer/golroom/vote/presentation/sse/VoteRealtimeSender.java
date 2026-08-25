package com.softeer.golroom.vote.presentation.sse;

import com.softeer.golroom.vote.application.VoteService;
import com.softeer.golroom.vote.domain.event.VoteSnapshotChanged;
import com.softeer.golroom.vote.presentation.response.VoteResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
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
    private static final long SUBSCRIPTION_TIMEOUT_MILLIS = 30 * 60 * 1000L;

    private final VoteService voteService;

    private final Map<Long, List<SseEmitter>> subscribersByVoteId = new ConcurrentHashMap<>();

    public SseEmitter subscribe(Long voteId) {
        SseEmitter emitter = new SseEmitter(SUBSCRIPTION_TIMEOUT_MILLIS);
        // computeIfAbsent(리스트 얻기) 뒤에 별도로 add 하면, unsubscribe 쪽의
        // computeIfPresent(비면 키 제거)와 경합해 이미 맵에서 떨어진 리스트에 add 하는
        // 레이스가 생긴다. 조회와 추가를 compute 하나로 묶어 같은 voteId 키에 대해
        // unsubscribe 와 상호 배제되게 한다.
        subscribersByVoteId.compute(voteId, (key, existing) -> {
            List<SseEmitter> subscribers = existing != null ? existing : new CopyOnWriteArrayList<>();
            subscribers.add(emitter);
            return subscribers;
        });

        emitter.onCompletion(() -> unsubscribe(voteId, emitter));
        emitter.onTimeout(() -> unsubscribe(voteId, emitter));
        emitter.onError(throwable -> unsubscribe(voteId, emitter));

        return emitter;
    }

    public void broadcast(Long voteId, VoteResponse snapshot) {
        List<SseEmitter> subscribers = subscribersByVoteId.get(voteId);
        if (subscribers == null || subscribers.isEmpty()) {
            return;
        }

        for (SseEmitter emitter : subscribers) {
            try {
                emitter.send(SseEmitter.event().name("vote-snapshot").data(snapshot));
            } catch (IOException | IllegalStateException e) {
                unsubscribe(voteId, emitter);
            }
        }
    }

    // DB 커밋 후에만 브로드캐스트한다 (§4.2). 트랜잭션 안에서 직접 호출하지 않는다.
    // AFTER_COMMIT 리스너가 던진 예외는 이미 커밋된 트랜잭션을 호출자(컨트롤러)까지 그대로
    // 전파시킨다. SSE 전송 실패는 무시해야 하므로(§4.2) 여기서 끝까지 삼킨다.
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onVoteSnapshotChanged(VoteSnapshotChanged event) {
        try {
            List<SseEmitter> subscribers = subscribersByVoteId.get(event.voteId());
            if (subscribers == null || subscribers.isEmpty()) {
                return;
            }
            VoteResponse snapshot = VoteResponse.from(voteService.getSnapshot(event.voteId()));
            broadcast(event.voteId(), snapshot);
        } catch (Exception e) {
            log.warn("투표 {} 스냅샷 브로드캐스트 실패", event.voteId(), e);
        }
    }

    // 유휴 커넥션이 프록시·브라우저에 의해 끊기지 않도록 주기적으로 하트비트 주석을 보낸다
    @Scheduled(fixedRate = 15_000L)
    public void heartbeat() {
        subscribersByVoteId.forEach((voteId, subscribers) -> {
            for (SseEmitter emitter : subscribers) {
                try {
                    emitter.send(SseEmitter.event().comment("heartbeat"));
                } catch (IOException | IllegalStateException e) {
                    unsubscribe(voteId, emitter);
                }
            }
        });
    }

    private void unsubscribe(Long voteId, SseEmitter emitter) {
        subscribersByVoteId.computeIfPresent(voteId, (key, subscribers) -> {
            subscribers.remove(emitter);
            return subscribers.isEmpty() ? null : subscribers;
        });
    }
}

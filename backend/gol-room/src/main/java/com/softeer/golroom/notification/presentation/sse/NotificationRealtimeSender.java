package com.softeer.golroom.notification.presentation.sse;

import com.softeer.golroom.common.presentation.sse.SseSubscriberRegistry;
import com.softeer.golroom.notification.domain.event.NotificationCreated;
import com.softeer.golroom.notification.presentation.response.NotificationResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

// 사용자별 SseEmitter 구독자를 인메모리로만 관리한다 (§4.3, 단일 인스턴스 MVP).
@Component
@RequiredArgsConstructor
public class NotificationRealtimeSender {

    private static final Logger log = LoggerFactory.getLogger(NotificationRealtimeSender.class);

    private final SseSubscriberRegistry registry = new SseSubscriberRegistry();

    public SseEmitter subscribe(Long userId) {
        return registry.subscribe(userId);
    }

    public void broadcast(Long userId, NotificationResponse notification) {
        registry.broadcast(userId, "notification", notification);
    }

    // DB 커밋 후에만 브로드캐스트한다 (§3.3). 트랜잭션 안에서 직접 호출하지 않는다.
    // AFTER_COMMIT 리스너가 던진 예외는 이미 커밋된 트랜잭션을 호출자(NotificationCreator 호출부)까지
    // 그대로 전파시킨다. SSE 전송 실패는 무시해야 하므로(§3.3) 여기서 끝까지 삼킨다.
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onNotificationCreated(NotificationCreated event) {
        try {
            NotificationResponse response = new NotificationResponse(
                    event.notificationId(), event.boardCode(), event.actorId(), event.actorName(),
                    event.type(), event.voteId(), event.candidateId(), false, event.occurredAt());
            broadcast(event.recipientId(), response);
        } catch (Exception e) {
            log.warn("알림 {} 브로드캐스트 실패", event.notificationId(), e);
        }
    }

    // 유휴 커넥션이 프록시·브라우저에 의해 끊기지 않도록 주기적으로 하트비트 주석을 보낸다
    @Scheduled(fixedRate = 15_000L)
    public void heartbeat() {
        registry.heartbeatAll();
    }
}

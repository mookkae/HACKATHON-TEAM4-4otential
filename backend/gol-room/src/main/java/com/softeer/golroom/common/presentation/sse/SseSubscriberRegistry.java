package com.softeer.golroom.common.presentation.sse;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

// Long 키(투표는 voteId, 알림은 userId) 기준으로 SseEmitter 구독자를 인메모리로만 관리한다
// (§4.3, 단일 인스턴스 MVP). 도메인별 RealtimeSender가 각자 인스턴스를 소유하며,
// 도메인 간 구독자 목록을 공유하지 않는다.
public class SseSubscriberRegistry {

    public static final long SUBSCRIPTION_TIMEOUT_MILLIS = 30 * 60 * 1000L;

    private final Map<Long, List<SseEmitter>> subscribersByKey = new ConcurrentHashMap<>();

    public SseEmitter subscribe(Long key) {
        SseEmitter emitter = new SseEmitter(SUBSCRIPTION_TIMEOUT_MILLIS);
        // computeIfAbsent(리스트 얻기) 뒤에 별도로 add 하면, unsubscribe 쪽의
        // computeIfPresent(비면 키 제거)와 경합해 이미 맵에서 떨어진 리스트에 add 하는
        // 레이스가 생긴다. 조회와 추가를 compute 하나로 묶어 같은 key 에 대해
        // unsubscribe 와 상호 배제되게 한다.
        subscribersByKey.compute(key, (k, existing) -> {
            List<SseEmitter> subscribers = existing != null ? existing : new CopyOnWriteArrayList<>();
            subscribers.add(emitter);
            return subscribers;
        });

        emitter.onCompletion(() -> unsubscribe(key, emitter));
        emitter.onTimeout(() -> unsubscribe(key, emitter));
        emitter.onError(throwable -> unsubscribe(key, emitter));

        return emitter;
    }

    public boolean hasSubscribers(Long key) {
        List<SseEmitter> subscribers = subscribersByKey.get(key);
        return subscribers != null && !subscribers.isEmpty();
    }

    public void broadcast(Long key, String eventName, Object payload) {
        List<SseEmitter> subscribers = subscribersByKey.get(key);
        if (subscribers == null || subscribers.isEmpty()) {
            return;
        }

        for (SseEmitter emitter : subscribers) {
            try {
                emitter.send(SseEmitter.event().name(eventName).data(payload));
            } catch (IOException | IllegalStateException e) {
                unsubscribe(key, emitter);
            }
        }
    }

    // 유휴 커넥션이 프록시·브라우저에 의해 끊기지 않도록 주기적으로 하트비트 주석을 보낸다
    public void heartbeatAll() {
        subscribersByKey.forEach((key, subscribers) -> {
            for (SseEmitter emitter : subscribers) {
                try {
                    emitter.send(SseEmitter.event().comment("heartbeat"));
                } catch (IOException | IllegalStateException e) {
                    unsubscribe(key, emitter);
                }
            }
        });
    }

    private void unsubscribe(Long key, SseEmitter emitter) {
        subscribersByKey.computeIfPresent(key, (k, subscribers) -> {
            subscribers.remove(emitter);
            return subscribers.isEmpty() ? null : subscribers;
        });
    }
}

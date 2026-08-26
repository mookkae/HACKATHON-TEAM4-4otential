package com.softeer.golroom.common.domain.event;

import java.time.LocalDateTime;

public interface CauseEvent {

    String eventId();

    Long boardId();

    Long actorId();

    String actorName();

    LocalDateTime occurredAt();
}

package com.softeer.golroom.board.domain.event;

import com.softeer.golroom.common.domain.event.CauseEvent;
import java.time.LocalDateTime;

public record MemberJoined(String eventId, Long boardId, Long actorId, String actorName,
                            LocalDateTime occurredAt) implements CauseEvent {}

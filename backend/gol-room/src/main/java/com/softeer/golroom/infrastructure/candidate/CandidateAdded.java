package com.softeer.golroom.infrastructure.candidate;

import com.softeer.golroom.common.domain.event.CauseEvent;
import java.time.LocalDateTime;

public record CandidateAdded(String eventId, Long boardId, Long candidateId, Long actorId,
                              String actorName, LocalDateTime occurredAt) implements CauseEvent {}

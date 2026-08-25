package com.softeer.golroom.vote.domain.event;

import java.time.LocalDateTime;

// chat-notification-design.md §8.1 계약. roomId 필드명은 그대로 쓰되 실제 값은 Board.id 다.
public record VoteStarted(String eventId, Long roomId, Long voteId, Long actorId, String actorName,
                           LocalDateTime occurredAt) {}

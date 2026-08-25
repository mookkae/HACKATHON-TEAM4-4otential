package com.softeer.golroom.vote.domain.event;

// SSE 브로드캐스트 전용 내부 이벤트. chat-notification 연동용 VoteStarted/VoteEnded와는 별개다.
public record VoteSnapshotChanged(Long voteId) {}

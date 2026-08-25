package com.softeer.golroom.comment.domain;

// 후보 카드에 노출할 코멘트 수. 후보 목록을 조립하는 쪽에서 CommentService 를 통해 가져다 쓴다
public record CandidateCommentCount(Long candidateId, long count) {
}

package com.softeer.golroom.comment.application.dto;

import com.softeer.golroom.board.domain.BoardMember;
import com.softeer.golroom.comment.domain.Comment;
import java.time.LocalDateTime;

// JPA 엔티티를 응용 계층 밖으로 내보내지 않기 위한 읽기 전용 표현이다
public record CommentInfo(
        Long id,
        Long writerUserId,
        String nickname,
        String content,
        LocalDateTime createdAt
) {

    public static CommentInfo from(Comment comment) {
        BoardMember writer = comment.getWriter();

        return new CommentInfo(
                comment.getId(),
                writer.getUser().getId(),
                writer.getNickname(),
                comment.getContent(),
                comment.getCreatedAt());
    }
}

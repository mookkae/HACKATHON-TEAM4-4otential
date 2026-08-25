package com.softeer.golroom.comment.presentation.response;

import com.softeer.golroom.comment.application.dto.CommentInfo;
import java.time.LocalDateTime;

public record CommentResponse(
        Long id,
        String nickname,
        String content,
        LocalDateTime createdAt,
        boolean mine
) {

    public static CommentResponse of(CommentInfo info, Long requesterId) {
        return new CommentResponse(
                info.id(),
                info.nickname(),
                info.content(),
                info.createdAt(),
                info.writerUserId().equals(requesterId));
    }
}

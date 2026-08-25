package com.softeer.golroom.comment.presentation.request;

import com.softeer.golroom.comment.domain.Comment;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CommentContentRequest(

        @NotBlank(message = "코멘트 내용은 필수입니다.")
        @Size(max = Comment.MAX_CONTENT_LENGTH, message = "코멘트는 500자를 넘을 수 없습니다.")
        String content
) {
}

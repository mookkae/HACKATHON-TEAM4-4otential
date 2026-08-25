package com.softeer.golroom.comment.domain;

import com.softeer.golroom.board.domain.BoardMember;
import com.softeer.golroom.common.domain.BaseTimeEntity;
import com.softeer.golroom.user.domain.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 닉네임이 방마다 다르므로 작성자를 사용자가 아니라 참여에 붙인다
@Getter
@Entity
@Table(name = "comments",
        indexes = @Index(name = "idx_comments_candidate", columnList = "candidate_id"))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Comment extends BaseTimeEntity {

    public static final int MAX_CONTENT_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "board_member_id")
    private BoardMember writer;

    // 후보 엔티티가 #23 에서 교체될 예정이라 연관관계 대신 식별자만 들고 있다
    @Column(nullable = false)
    private Long candidateId;

    @Column(nullable = false, length = MAX_CONTENT_LENGTH)
    private String content;

    private Comment(BoardMember writer, Long candidateId, String content) {
        this.writer = writer;
        this.candidateId = candidateId;
        this.content = content;
    }

    public static Comment of(BoardMember writer, Long candidateId, String content) {
        return new Comment(writer, candidateId, content);
    }

    public void updateContent(String content) {
        this.content = content;
    }

    public boolean isWrittenBy(User user) {
        return writer.getUser().getId().equals(user.getId());
    }
}

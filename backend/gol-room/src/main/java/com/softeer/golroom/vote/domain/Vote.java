package com.softeer.golroom.vote.domain;

import com.softeer.golroom.board.domain.Board;
import com.softeer.golroom.common.domain.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "votes",
        uniqueConstraints = @UniqueConstraint(name = "uk_votes_share_code", columnNames = "share_code"))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Vote extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "board_id")
    private Board board;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private VoteStatus status;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "share_code")
    private String shareCode;

    // SSE는 최선노력 전달(순서·재전송 보장 없음)이라 스냅샷 내용이 바뀔 때마다 증가시켜,
    // 클라이언트가 낡거나 중복된 알림을 받았을 때 재조회가 필요한지 값싸게 판단하게 한다.
    @Column(nullable = false)
    private long version;

    private Vote(Board board) {
        this.board = board;
        this.status = VoteStatus.OPEN;
        this.version = 1;
    }

    public static Vote open(Board board) {
        return new Vote(board);
    }

    public boolean isCastable() {
        return status == VoteStatus.OPEN;
    }

    public void close(String shareCode) {
        this.status = VoteStatus.CLOSED;
        this.closedAt = LocalDateTime.now();
        this.shareCode = shareCode;
    }

    public void bumpVersion() {
        this.version++;
    }
}

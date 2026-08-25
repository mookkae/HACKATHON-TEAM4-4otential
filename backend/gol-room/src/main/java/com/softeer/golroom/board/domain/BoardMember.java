package com.softeer.golroom.board.domain;

import com.softeer.golroom.common.domain.BaseTimeEntity;
import com.softeer.golroom.user.domain.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 닉네임이 사용자가 아니라 참여에 붙는다
// 사용자에 붙이면 이미 같은 닉네임이 있는 방에 들어갈 방법이 영영 없어진다
@Getter
@Entity
@Table(name = "board_members",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_board_members_board_user",
                        columnNames = {"board_id", "user_id"}),
                @UniqueConstraint(name = "uk_board_members_board_nickname",
                        columnNames = {"board_id", "nickname"})
        })
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BoardMember extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "board_id")
    private Board board;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(nullable = false, length = 10)
    private String nickname;

    private BoardMember(Board board, User user, String nickname) {
        this.board = board;
        this.user = user;
        this.nickname = nickname;
    }

    public static BoardMember of(Board board, User user, String nickname) {
        return new BoardMember(board, user, nickname);
    }

    public void changeNickname(String nickname) {
        this.nickname = nickname;
    }
}

package com.softeer.golroom.board.domain;

import com.softeer.golroom.board.exception.BoardErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.user.domain.User;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// 정원과 닉네임 판정을 서비스에서 저장소에 세 번 다르게 물으면 잠글 것도 세 개가 된다
public record BoardMembers(List<BoardMember> values) {

    public BoardMembers {
        values = List.copyOf(values);
    }

    public static BoardMembers of(List<BoardMember> members) {
        return new BoardMembers(members);
    }

    public int size() {
        return values.size();
    }

    public Optional<BoardMember> findBy(User user) {
        return values.stream()
                .filter(member -> member.getUser().getId().equals(user.getId()))
                .findFirst();
    }

    // 후보 카드에 등록자 닉네임만 뜨므로 같은 닉네임이 둘이면 누가 올렸는지 구분되지 않는다
    public void ensureNicknameFree(String nickname) {
        boolean taken = values.stream()
                .anyMatch(member -> member.getNickname().equals(nickname));
        if (taken) {
            throw new BusinessException(BoardErrorCode.DUPLICATE_NICKNAME);
        }
    }

    // 참여 응답에 새 참여자가 들어가야 하는데, 방금 저장한 것을 다시 조회할 이유가 없다
    public BoardMembers plus(BoardMember member) {
        List<BoardMember> added = new ArrayList<>(values);
        added.add(member);
        return new BoardMembers(added);
    }
}

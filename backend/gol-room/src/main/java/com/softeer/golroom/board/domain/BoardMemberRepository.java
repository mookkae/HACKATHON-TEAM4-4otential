package com.softeer.golroom.board.domain;

import com.softeer.golroom.user.domain.User;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BoardMemberRepository extends JpaRepository<BoardMember, Long> {

    Optional<BoardMember> findByBoardAndUser(Board board, User user);

    // 참여자 판정을 마친 뒤 작성자로 붙일 참여를 얻는다. 방과 사용자 엔티티를 먼저 부르지 않아도 된다
    Optional<BoardMember> findByBoard_CodeAndUser_Id(String boardCode, Long userId);

    boolean existsByBoardAndUser(Board board, User user);

    boolean existsByBoardAndNickname(Board board, String nickname);

    long countByBoard(Board board);

    // 참여자 목록은 들어온 순서대로 보여준다
    List<BoardMember> findAllByBoardOrderByIdAsc(Board board);

    // 재방문 진입 화면은 최근에 들어간 방을 위에 둔다
    List<BoardMember> findAllByUserOrderByIdDesc(User user);
}

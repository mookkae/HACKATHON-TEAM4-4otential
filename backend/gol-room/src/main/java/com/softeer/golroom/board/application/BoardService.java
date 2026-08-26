package com.softeer.golroom.board.application;

import com.softeer.golroom.board.application.dto.BoardCreateCommand;
import com.softeer.golroom.board.application.dto.BoardInfo;
import com.softeer.golroom.board.application.dto.BoardSettingsCommand;
import com.softeer.golroom.board.application.dto.BoardSummaryInfo;
import com.softeer.golroom.board.domain.*;
import com.softeer.golroom.board.domain.event.MemberJoined;
import com.softeer.golroom.board.exception.BoardErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.user.application.UserService;
import com.softeer.golroom.user.domain.User;
import com.softeer.golroom.vote.application.VoteQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BoardService {

    // 32의 12제곱 공간이라 충돌이 거의 없지만 확률이 0 은 아니다
    private static final int CODE_ATTEMPTS = 5;

    private final BoardRepository boardRepository;
    private final BoardMemberRepository boardMemberRepository;
    private final UserService userService;
    private final ApplicationEventPublisher eventPublisher;
    private final VoteQueryService voteQueryService;
    private final Clock clock;

    @Transactional
    public BoardInfo create(Long userId, BoardCreateCommand command) {
        User owner = userService.getById(userId);

        Board board = boardRepository.save(Board.of(
                issueCode(), command.name(),
                TravelPeriod.of(command.startDate(), command.endDate()),
                command.headcount(), owner, LocalDate.now(clock)));

        // 만든 사람이 참여자 목록에 없으면 방을 만들자마자 참여자가 0 명으로 보인다
        boardMemberRepository.save(BoardMember.of(board, owner, owner.getNickname()));
        return info(board);
    }

    public BoardInfo find(String code) {
        return info(findByCode(code));
    }

    // 초대 링크를 두 번 눌러도 실패로 끝나지 않는다
    // 이미 참여한 사람은 인원 상한을 다시 세지 않는다. 자기 자리를 자기가 막게 된다
    //
    // 격리 수준을 낮추지 않으면 락이 헛돈다. MySQL 기본값인 REPEATABLE READ 에서 평문 조회는
    // 트랜잭션의 첫 평문 조회 시점 스냅샷을 읽어, 락을 잡은 뒤에도 방금 커밋된 참여를 못 본다
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BoardInfo join(String code, Long userId, String nickname) {
        Board board = findByCodeForUpdate(code);
        User user = userService.getById(userId);
        BoardMembers members = members(board);
        String resolved = nickname == null || nickname.isBlank() ? user.getNickname() : nickname;

        Optional<BoardMember> joined = members.findBy(user);
        if (joined.isPresent()) {
            rename(members, joined.get(), resolved);
            return info(board, members);
        }

        board.ensureHasRoomFor(members);
        members.ensureNicknameFree(resolved);
        BoardMember member = boardMemberRepository.save(BoardMember.of(board, user, resolved));
        eventPublisher.publishEvent(new MemberJoined(
                UUID.randomUUID().toString(), board.getId(), user.getId(), resolved, LocalDateTime.now()));
        return info(board, members.plus(member));
    }

    // 방마다 정하는 이름이므로 다시 들어와 고칠 수 있어야 한다
    private void rename(BoardMembers members, BoardMember member, String nickname) {
        if (nickname.equals(member.getNickname())) {
            return;
        }
        members.ensureNicknameFree(nickname);
        member.changeNickname(nickname);
    }

    // 후보 등록·삭제도 참여자만 할 수 있어 같은 검사가 candidate 도메인에서 다시 필요하다.
    // BoardMember 를 밖으로 내보내지 않고 여기서 판정한 뒤 BoardInfo 만 돌려준다
    public BoardInfo findAsMember(String code, Long userId) {
        return memberView(findByCode(code), userId);
    }

    // 여행이 끝난 방은 조회만 된다. 지난 날짜로 숙소 조회 URL 을 만들면 플랫폼이 오류 대신
    // 그럴듯한 가격을 돌려주기 때문에, 외부를 다시 읽는 경로는 여기서 먼저 막는다
    public BoardInfo findOngoingAsMember(String code, Long userId) {
        Board board = findByCode(code);
        // 참여자 검사가 먼저다. 참여하지 않은 사람에게 방의 일정 상태까지 알려주지 않는다
        BoardInfo info = memberView(board, userId);

        board.ensureOngoingOn(LocalDate.now(clock));
        return info;
    }

    private BoardInfo memberView(Board board, Long userId) {
        return memberView(board, members(board), userId);
    }

    private BoardInfo memberView(Board board, BoardMembers members, Long userId) {
        BoardInfo info = info(board, members);

        if (!info.hasMember(userId)) {
            throw new BusinessException(BoardErrorCode.NOT_A_MEMBER);
        }
        return info;
    }

    // 정원 하향과 참여가 겹치면 정원보다 많은 참여자가 남는다. join 과 같은 잠금·격리를 쓴다
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BoardInfo changeSettings(String code, Long userId, BoardSettingsCommand command) {
        Board board = findByCodeForUpdate(code);
        BoardMembers members = members(board);
        // 참여자 검사가 먼저다. 참여하지 않은 사람에게 방장이 누구인지까지 알려주지 않는다
        ensureHost(memberView(board, members, userId), userId);

        // 투표 중에는 후보도 못 지운다. 날짜와 인원은 그 후보들의 가격 전제라 같이 막는다
        if (voteQueryService.hasOpenVote(code)) {
            throw new BusinessException(BoardErrorCode.SETTINGS_LOCKED_BY_VOTE);
        }

        board.changeSettings(
                TravelPeriod.of(command.startDate(), command.endDate()),
                command.headcount(), LocalDate.now(clock), members);
        return info(board, members);
    }

    // 외부 사이트를 다시 읽는 경로라 여행이 끝난 방은 막는다
    public BoardInfo findOngoingAsHost(String code, Long userId) {
        BoardInfo info = findOngoingAsMember(code, userId);
        return ensureHost(info, userId);
    }

    public BoardInfo findAsHost(String code, Long userId) {
        return ensureHost(findAsMember(code, userId), userId);
    }

    private BoardInfo ensureHost(BoardInfo info, Long userId) {
        if (!info.ownerId().equals(userId)) {
            throw new BusinessException(BoardErrorCode.NOT_HOST);
        }
        return info;
    }

    @Transactional
    public BoardInfo changePaymentMethods(String code, Long userId,
                                          Collection<PaymentMethod> methods) {
        findAsMember(code, userId);
        Board board = findByCode(code);

        board.changePaymentMethods(methods);
        return info(board);
    }

    public List<BoardSummaryInfo> joinedBy(Long userId) {
        User user = userService.getById(userId);

        return boardMemberRepository.findAllByUserOrderByIdDesc(user).stream()
                .map(BoardMember::getBoard)
                .map(BoardSummaryInfo::from)
                .toList();
    }

    private Board findByCodeForUpdate(String code) {
        return boardRepository.findByCodeForUpdate(code)
                .orElseThrow(() -> new BusinessException(BoardErrorCode.BOARD_NOT_FOUND));
    }

    private Board findByCode(String code) {
        return boardRepository.findByCode(code)
                .orElseThrow(() -> new BusinessException(BoardErrorCode.BOARD_NOT_FOUND));
    }

    private BoardMembers members(Board board) {
        return BoardMembers.of(boardMemberRepository.findAllByBoardOrderByIdAsc(board));
    }

    private BoardInfo info(Board board) {
        return info(board, members(board));
    }

    private BoardInfo info(Board board, BoardMembers members) {
        return BoardInfo.of(board, members);
    }

    private InviteCode issueCode() {
        for (int attempt = 0; attempt < CODE_ATTEMPTS; attempt++) {
            InviteCode code = InviteCode.issue();
            if (!boardRepository.existsByCode(code.value())) {
                return code;
            }
        }
        // 다섯 번을 연달아 부딪히면 난수원이 고장난 것이므로 조용히 넘기지 않는다
        throw new IllegalStateException("초대 코드를 발급하지 못했습니다.");
    }
}

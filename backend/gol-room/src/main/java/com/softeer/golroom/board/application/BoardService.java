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
    @Transactional
    public BoardInfo join(String code, Long userId, String nickname) {
        Board board = findByCode(code);
        User user = userService.getById(userId);
        String resolved = nickname == null || nickname.isBlank() ? user.getNickname() : nickname;

        Optional<BoardMember> joined = boardMemberRepository.findByBoardAndUser(board, user);
        if (joined.isPresent()) {
            rename(board, joined.get(), resolved);
            return info(board);
        }

        if (boardMemberRepository.countByBoard(board) >= board.getHeadcount()) {
            throw new BusinessException(BoardErrorCode.HEADCOUNT_EXCEEDED);
        }
        ensureNicknameFree(board, resolved);
        boardMemberRepository.save(BoardMember.of(board, user, resolved));
        eventPublisher.publishEvent(new MemberJoined(
                UUID.randomUUID().toString(), board.getId(), user.getId(), resolved, LocalDateTime.now()));
        return info(board);
    }

    // 방마다 정하는 이름이므로 다시 들어와 고칠 수 있어야 한다
    private void rename(Board board, BoardMember member, String nickname) {
        if (nickname.equals(member.getNickname())) {
            return;
        }
        ensureNicknameFree(board, nickname);
        member.changeNickname(nickname);
    }

    // 후보 카드에 등록자 닉네임만 뜨므로 같은 닉네임이 둘이면 누가 올렸는지 구분되지 않는다
    private void ensureNicknameFree(Board board, String nickname) {
        if (boardMemberRepository.existsByBoardAndNickname(board, nickname)) {
            throw new BusinessException(BoardErrorCode.DUPLICATE_NICKNAME);
        }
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
        BoardInfo info = info(board);

        if (!info.hasMember(userId)) {
            throw new BusinessException(BoardErrorCode.NOT_A_MEMBER);
        }
        return info;
    }

    @Transactional
    public BoardInfo changeSettings(String code, Long userId, BoardSettingsCommand command) {
        BoardInfo info = findAsHost(code, userId);

        // 투표 중에는 후보도 못 지운다. 날짜와 인원은 그 후보들의 가격 전제라 같이 막는다
        if (voteQueryService.hasOpenVote(code)) {
            throw new BusinessException(BoardErrorCode.SETTINGS_LOCKED_BY_VOTE);
        }

        Board board = findByCode(code);
        board.changeSettings(
                TravelPeriod.of(command.startDate(), command.endDate()),
                command.headcount(), LocalDate.now(clock),
                (int) boardMemberRepository.countByBoard(board));
        return info(board);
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

    private Board findByCode(String code) {
        return boardRepository.findByCode(code)
                .orElseThrow(() -> new BusinessException(BoardErrorCode.BOARD_NOT_FOUND));
    }

    private BoardInfo info(Board board) {
        return BoardInfo.of(board, boardMemberRepository.findAllByBoardOrderByIdAsc(board));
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

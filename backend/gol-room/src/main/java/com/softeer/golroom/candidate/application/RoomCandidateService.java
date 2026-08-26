package com.softeer.golroom.candidate.application;

import com.softeer.golroom.board.application.BoardService;
import com.softeer.golroom.board.application.dto.BoardInfo;
import com.softeer.golroom.candidate.application.dto.CandidateInfo;
import com.softeer.golroom.candidate.application.dto.CandidateListQuery;
import com.softeer.golroom.candidate.application.dto.LinkRegisterCommand;
import com.softeer.golroom.candidate.application.dto.PreviewInfo;
import com.softeer.golroom.candidate.application.dto.RefreshResult;
import com.softeer.golroom.candidate.domain.*;
import com.softeer.golroom.candidate.domain.event.CandidateAdded;
import com.softeer.golroom.candidate.exception.CandidateErrorCode;
import com.softeer.golroom.candidate.infrastructure.AccommodationReader;
import com.softeer.golroom.candidate.infrastructure.AccommodationReaders;
import com.softeer.golroom.comment.application.CommentQueryService;
import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.vote.application.VoteQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RoomCandidateService {

    // 후보 한 장마다 숙소 사이트를 읽는다. 사이트가 느리면 요청당 10초까지 걸려서
    // 전체 상한을 두지 않으면 버튼 한 번이 몇 분을 잡아먹는다
    private static final Duration REFRESH_BUDGET = Duration.ofSeconds(15);

    private final RoomCandidateRepository candidateRepository;
    private final BoardService boardService;
    private final CommentQueryService commentQueryService;
    private final VoteQueryService voteQueryService;
    private final AccommodationReaders readers;
    private final ApplicationEventPublisher eventPublisher;

    public PreviewInfo preview(String code, Long userId, String rawUrl) {
        BoardInfo board = boardService.findOngoingAsMember(code, userId);
        AccommodationLink link = AccommodationLink.parse(rawUrl);

        return PreviewInfo.of(link, readers.of(link.platform()).read(link, stayQuery(board)));
    }

    @Transactional
    public List<CandidateInfo> registerFromLink(String code, Long userId,
                                                LinkRegisterCommand command) {
        BoardInfo board = boardService.findOngoingAsMember(code, userId);
        AccommodationLink link = AccommodationLink.parse(command.url());
        StayQuery query = stayQuery(board);

        // 미리보기 결과를 클라이언트가 되돌려 보내게 하면 가격을 위조한 카드를 만들 수 있어 다시 읽는다
        AccommodationReader reader = readers.of(link.platform());
        ParsedStay stay = reader.read(link, query);
        String linkUrl = reader.url(link, query).toString();

        // 체크박스를 두 번 눌러 같은 방이 겹쳐 오는 것은 이미 등록된 방을 다시 올리는 것과 다르다.
        // 앞의 것은 걸러 주고, 뒤의 것만 DUPLICATE_CANDIDATE 로 거절한다
        List<RoomCandidate> saved = command.roomIds().stream()
                .distinct()
                .map(stay::roomOf)
                .map(room -> save(board, link, stay, room, linkUrl, userId, query))
                .toList();

        // 되살리기도 방 사람들 입장에서는 카드가 새로 나타나는 일이라 같은 이벤트를 낸다
        saved.forEach(candidate -> eventPublisher.publishEvent(new CandidateAdded(
                UUID.randomUUID().toString(), board.id(), candidate.getId(), userId,
                board.nicknameOf(userId), LocalDateTime.now())));

        return saved.stream()
                .map(candidate -> CandidateInfo.of(candidate, board))
                .toList();
    }

    public Page<CandidateInfo> list(String code, Long userId, CandidateListQuery query) {
        BoardInfo board = boardService.findAsMember(code, userId);

        Page<RoomCandidate> found = candidateRepository.findPage(code,
                query.freeCancellation(), query.checkInBefore(), query.checkOutAfter(),
                query.pageable());

        // 카드마다 세면 목록 화면에서 후보 수만큼 쿼리가 늘어난다. 이 페이지 몫을 한 번에 가져온다
        Map<Long, Long> commentCounts = commentQueryService.countsByCandidateIds(
                found.getContent().stream().map(RoomCandidate::getId).toList());

        // open-in-view 가 꺼져 있어 DTO 조립을 이 트랜잭션 안에서 끝낸다
        return found.map(candidate -> CandidateInfo.of(
                candidate, board, commentCounts.getOrDefault(candidate.getId(), 0L)));
    }

    @Transactional
    public RefreshResult refreshStale(String code, Long userId) {
        BoardInfo board = boardService.findOngoingAsHost(code, userId);
        StayQuery query = stayQuery(board);

        List<StayCandidates> groups = StayCandidates.groupStale(
                candidateRepository.findAllByBoardCodeAndDeletedFalse(code), query);

        Instant deadline = Instant.now().plus(REFRESH_BUDGET);
        int refreshed = 0;
        int untouched = 0;
        for (StayCandidates group : groups) {
            if (Instant.now().isAfter(deadline)) {
                untouched += group.size();
                continue;
            }
            int handled = refreshGroup(group, query);
            refreshed += handled;
            untouched += group.size() - handled;
        }
        return new RefreshResult(refreshed, untouched);
    }

    // try 는 사이트를 읽는 데까지만 씌운다. 반영까지 감싸면 방 하나가 목록에서 빠진 것이
    // 숙소 전체의 실패가 되고, 앞서 바뀐 카드는 커밋된 채로 남는다
    private int refreshGroup(StayCandidates group, StayQuery query) {
        ParsedStay stay;
        String linkUrl;
        try {
            AccommodationReader reader = readers.of(group.link().platform());
            stay = reader.read(group.link(), query);
            linkUrl = reader.url(group.link(), query).toString();
        } catch (BusinessException exception) {
            // 매진이나 삭제로 바꾸면 일시적인 장애를 영구적인 사실로 굳힌다. 손대지 않으면 다음에 다시 대상이 된다.
            // 실패가 200 에 remaining 으로만 실려 나가므로 로그가 유일한 흔적이다
            log.warn("숙소를 다시 읽지 못해 후보 {}장을 건너뜁니다. link={}, query={}",
                    group.size(), group.link(), query, exception);
            return 0;
        }
        return group.refreshFrom(stay, linkUrl, query);
    }

    @Transactional
    public void remove(String code, Long userId, Long candidateId) {
        BoardInfo board = boardService.findOngoingAsMember(code, userId);

        // 투표 중에 후보가 사라지면 이미 던진 표가 갈 곳을 잃는다
        if (voteQueryService.hasOpenVote(code)) {
            throw new BusinessException(CandidateErrorCode.CANDIDATE_LOCKED_BY_VOTE);
        }

        RoomCandidate candidate = candidateRepository.findByIdAndBoardCode(candidateId, code)
                .orElseThrow(() -> new BusinessException(CandidateErrorCode.CANDIDATE_NOT_FOUND));

        candidate.remove(userId, board.ownerId());
    }

    // 중복이냐 되살리기냐는 RoomCandidate 가 판정한다.
    // URL 이 아니라 방 단위로 보므로 같은 숙소의 다른 방은 정상 등록된다
    private RoomCandidate save(BoardInfo board, AccommodationLink link, ParsedStay stay,
                               ParsedRoom room, String linkUrl, Long userId, StayQuery query) {
        return candidateRepository.findByBoardCodeAndPlatformAndExternalRoomId(
                        board.code(), link.platform(), room.externalRoomId())
                .map(existing -> restore(existing, board, stay, room, linkUrl, userId, query))
                .orElseGet(() -> candidateRepository.save(RoomCandidate.fromLink(
                        board.code(), link, stay, room, linkUrl, userId, query)));
    }

    private RoomCandidate restore(RoomCandidate existing, BoardInfo board, ParsedStay stay,
                                  ParsedRoom room, String linkUrl, Long userId, StayQuery query) {
        existing.restore(userId, board.ownerId(), stay, room, linkUrl, query);
        return existing;
    }

    private StayQuery stayQuery(BoardInfo board) {
        return StayQuery.of(board.startDate(), board.endDate(), board.headcount());
    }
}

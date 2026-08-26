package com.softeer.golroom.candidate.application;

import com.softeer.golroom.board.application.BoardService;
import com.softeer.golroom.board.application.dto.BoardInfo;
import com.softeer.golroom.candidate.application.dto.CandidateInfo;
import com.softeer.golroom.candidate.application.dto.CandidateListQuery;
import com.softeer.golroom.candidate.application.dto.LinkRegisterCommand;
import com.softeer.golroom.candidate.application.dto.PreviewInfo;
import com.softeer.golroom.candidate.domain.*;
import com.softeer.golroom.candidate.exception.CandidateErrorCode;
import com.softeer.golroom.candidate.infrastructure.AccommodationReader;
import com.softeer.golroom.candidate.infrastructure.AccommodationReaders;
import com.softeer.golroom.comment.application.CommentService;
import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.user.application.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RoomCandidateService {

    private final RoomCandidateRepository candidateRepository;
    private final BoardService boardService;
    private final UserService userService;
    private final CommentService commentService;
    private final AccommodationReaders readers;

    public PreviewInfo preview(String code, String userToken, String rawUrl) {
        BoardInfo board = boardService.findOngoingAsMember(code, userToken);
        AccommodationLink link = AccommodationLink.parse(rawUrl);

        return PreviewInfo.of(link, readers.of(link.platform()).read(link, stayQuery(board)));
    }

    @Transactional
    public List<CandidateInfo> registerFromLink(String code, String userToken,
                                                LinkRegisterCommand command) {
        BoardInfo board = boardService.findOngoingAsMember(code, userToken);
        Long userId = userService.identify(userToken).id();
        AccommodationLink link = AccommodationLink.parse(command.url());
        StayQuery query = stayQuery(board);

        // 미리보기 결과를 클라이언트가 되돌려 보내게 하면 가격을 위조한 카드를 만들 수 있어 다시 읽는다
        AccommodationReader reader = readers.of(link.platform());
        ParsedStay stay = reader.read(link, query);
        String linkUrl = reader.url(link, query).toString();

        // 체크박스를 두 번 눌러 같은 방이 겹쳐 오는 것은 이미 등록된 방을 다시 올리는 것과 다르다.
        // 앞의 것은 걸러 주고, 뒤의 것만 DUPLICATE_CANDIDATE 로 거절한다
        return command.roomIds().stream()
                .distinct()
                .map(stay::roomOf)
                .map(room -> save(code, link, stay, room, linkUrl, userId))
                .map(candidate -> CandidateInfo.of(candidate, board))
                .toList();
    }

    public Page<CandidateInfo> list(String code, String userToken, CandidateListQuery query) {
        BoardInfo board = boardService.findAsMember(code, userToken);

        Page<RoomCandidate> found = candidateRepository.findPage(code,
                query.freeCancellation(), query.checkInBefore(), query.checkOutAfter(),
                query.pageable());

        // 카드마다 세면 목록 화면에서 후보 수만큼 쿼리가 늘어난다. 이 페이지 몫을 한 번에 가져온다
        Map<Long, Long> commentCounts = commentService.countsByCandidateIds(
                found.getContent().stream().map(RoomCandidate::getId).toList());

        // open-in-view 가 꺼져 있어 DTO 조립을 이 트랜잭션 안에서 끝낸다
        return found.map(candidate -> CandidateInfo.of(
                candidate, board, commentCounts.getOrDefault(candidate.getId(), 0L)));
    }

    @Transactional
    public void remove(String code, String userToken, Long candidateId) {
        BoardInfo board = boardService.findOngoingAsMember(code, userToken);
        Long userId = userService.identify(userToken).id();

        // 다른 골룸방의 후보 id 를 넣어 남의 카드를 지우지 못하도록 boardCode 로 한 번 더 거른다
        RoomCandidate candidate = candidateRepository.findById(candidateId)
                .filter(found -> found.getBoardCode().equals(code))
                .orElseThrow(() -> new BusinessException(CandidateErrorCode.CANDIDATE_NOT_FOUND));

        candidate.ensureRemovableBy(userId, board.ownerId());
        candidateRepository.delete(candidate);
    }

    // 같은 플랫폼의 같은 방이면 거절한다. URL 이 아니라 방 단위로 보므로
    // 같은 숙소의 다른 방은 정상 등록된다
    private RoomCandidate save(String code, AccommodationLink link, ParsedStay stay,
                               ParsedRoom room, String linkUrl, Long userId) {
        if (candidateRepository.existsByBoardCodeAndPlatformAndExternalRoomId(
                code, link.platform(), room.externalRoomId())) {
            throw new BusinessException(CandidateErrorCode.DUPLICATE_CANDIDATE);
        }
        return candidateRepository.save(
                RoomCandidate.fromLink(code, link, stay, room, linkUrl, userId));
    }

    private StayQuery stayQuery(BoardInfo board) {
        return StayQuery.of(board.startDate(), board.endDate(), board.headcount());
    }
}

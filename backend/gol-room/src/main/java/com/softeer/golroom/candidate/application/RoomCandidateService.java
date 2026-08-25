package com.softeer.golroom.candidate.application;

import com.softeer.golroom.board.application.BoardService;
import com.softeer.golroom.board.application.dto.BoardInfo;
import com.softeer.golroom.candidate.application.dto.CandidateInfo;
import com.softeer.golroom.candidate.application.dto.LinkRegisterCommand;
import com.softeer.golroom.candidate.application.dto.PreviewInfo;
import com.softeer.golroom.candidate.domain.*;
import com.softeer.golroom.candidate.exception.CandidateErrorCode;
import com.softeer.golroom.candidate.infrastructure.AccommodationReader;
import com.softeer.golroom.candidate.infrastructure.AccommodationReaders;
import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.user.application.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RoomCandidateService {

    private final RoomCandidateRepository candidateRepository;
    private final BoardService boardService;
    private final UserService userService;
    private final AccommodationReaders readers;

    public PreviewInfo preview(String code, String userToken, String rawUrl) {
        BoardInfo board = boardService.findAsMember(code, userToken);
        AccommodationLink link = AccommodationLink.parse(rawUrl);

        return PreviewInfo.of(link, readers.of(link.platform()).read(link, stayQuery(board)));
    }

    @Transactional
    public List<CandidateInfo> registerFromLink(String code, String userToken,
                                                LinkRegisterCommand command) {
        BoardInfo board = boardService.findAsMember(code, userToken);
        Long userId = userService.identify(userToken).id();
        AccommodationLink link = AccommodationLink.parse(command.url());
        StayQuery query = stayQuery(board);

        // 미리보기 결과를 클라이언트가 되돌려 보내게 하면 가격을 위조한 카드를 만들 수 있어 다시 읽는다
        AccommodationReader reader = readers.of(link.platform());
        ParsedStay stay = reader.read(link, query);
        String linkUrl = reader.url(link, query).toString();

        return command.roomIds().stream()
                .map(roomId -> pick(stay, roomId))
                .map(room -> save(code, link, stay, room, linkUrl, userId))
                .map(candidate -> CandidateInfo.of(candidate, board))
                .toList();
    }

    public List<CandidateInfo> list(String code, String userToken) {
        BoardInfo board = boardService.findAsMember(code, userToken);

        return candidateRepository.findAllByBoardCodeOrderByIdDesc(code).stream()
                .map(candidate -> CandidateInfo.of(candidate, board))
                .toList();
    }

    @Transactional
    public void remove(String code, String userToken, Long candidateId) {
        BoardInfo board = boardService.findAsMember(code, userToken);
        Long userId = userService.identify(userToken).id();

        // 다른 골룸방의 후보 id 를 넣어 남의 카드를 지우지 못하도록 boardCode 로 한 번 더 거른다
        RoomCandidate candidate = candidateRepository.findById(candidateId)
                .filter(found -> found.getBoardCode().equals(code))
                .orElseThrow(() -> new BusinessException(CandidateErrorCode.CANDIDATE_NOT_FOUND));

        candidate.ensureRemovableBy(userId, board.ownerId());
        candidateRepository.delete(candidate);
    }

    private ParsedRoom pick(ParsedStay stay, String roomId) {
        return stay.rooms().stream()
                .filter(room -> room.externalRoomId().equals(roomId))
                .findFirst()
                .orElseThrow(() -> new BusinessException(CandidateErrorCode.ROOM_NOT_FOUND));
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

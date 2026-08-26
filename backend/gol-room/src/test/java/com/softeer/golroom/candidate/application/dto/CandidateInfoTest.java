package com.softeer.golroom.candidate.application.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.softeer.golroom.board.application.dto.BoardInfo;
import com.softeer.golroom.board.application.dto.BoardMemberInfo;
import com.softeer.golroom.candidate.domain.AccommodationLink;
import com.softeer.golroom.candidate.domain.CancellationPolicy;
import com.softeer.golroom.candidate.domain.ParsedRoom;
import com.softeer.golroom.candidate.domain.ParsedStay;
import com.softeer.golroom.candidate.domain.Platform;
import com.softeer.golroom.candidate.domain.RoomCandidate;
import com.softeer.golroom.candidate.domain.StayQuery;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CandidateInfoTest {

    @DisplayName("체크인 정보가 없는 기존 후보도 목록 응답으로 변환한다")
    @Test
    void convertsLegacyCandidateWithoutCheckInOut() {
        RoomCandidate candidate = candidateWithoutCheckInOut();

        CandidateInfo info = CandidateInfo.of(candidate, board());

        assertThat(info.checkInText()).isNull();
        assertThat(info.checkInFrom()).isNull();
        assertThat(info.checkOutText()).isNull();
        assertThat(info.checkOutUntil()).isNull();
    }

    private RoomCandidate candidateWithoutCheckInOut() {
        ParsedRoom room = new ParsedRoom(
                "room-1", "스탠다드 더블", null, null,
                new CancellationPolicy(false, null), null, false, null);
        ParsedStay stay = new ParsedStay(
                "테스트 숙소", null, null, null, null, null, List.of(), List.of(room));
        return RoomCandidate.fromLink(
                "ABCDEFGHJKLM", new AccommodationLink(Platform.YEOGI, "49688"), stay, room,
                "https://www.yeogi.com/domestic-accommodations/49688", 1L,
                StayQuery.of(LocalDate.now(), LocalDate.now().plusDays(1), 2));
    }

    private BoardInfo board() {
        return new BoardInfo(
                1L, "ABCDEFGHJKLM", "테스트 방", LocalDate.now(), LocalDate.now().plusDays(1),
                1, 2, 1L, Set.of(), List.of(new BoardMemberInfo(1L, "테스트 사용자")));
    }
}

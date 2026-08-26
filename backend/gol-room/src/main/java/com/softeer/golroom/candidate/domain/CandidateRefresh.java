package com.softeer.golroom.candidate.domain;

import com.softeer.golroom.candidate.exception.CandidateErrorCode;
import com.softeer.golroom.common.domain.BaseTimeEntity;
import com.softeer.golroom.common.exception.BusinessException;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 방 하나가 숙소 사이트를 얼마나 자주 읽는지를 지킨다. 카드 한 장의 값은 RoomCandidate 가 지킨다
@Getter
@Entity
@Table(name = "candidate_refreshes",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_candidate_refreshes_board_code", columnNames = "board_code"))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CandidateRefresh extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 도메인 경계를 넘는 연관관계를 만들지 않는다.
    // 이 컬럼의 유니크 제약이 동시에 누른 두 요청에서 기록이 둘 생기는 것도 막는다
    @Column(name = "board_code", nullable = false, length = 12)
    private String boardCode;

    // 한 번도 누르지 않은 방은 null 이다. 오래전 시각으로 꾸미면 그 값이 응답으로 새어 나간다
    private LocalDateTime refreshedAt;

    // 값으로 박아 두면 그 사람이 방을 나가도 문구가 안 깨진다
    @Column(length = 10)
    private String refreshedByNickname;

    // 카드의 stale 로 면제를 판정하면, 사이트가 죽어 예전 기준으로 남은 카드 하나가
    // 대기 시간을 영구히 무력화한다. 그래서 방이 마지막에 읽은 조건을 따로 남긴다
    @Embedded
    @AttributeOverride(name = "checkIn", column = @Column(name = "priced_check_in"))
    @AttributeOverride(name = "checkOut", column = @Column(name = "priced_check_out"))
    @AttributeOverride(name = "guests", column = @Column(name = "priced_guests"))
    private StayQuery pricedFor;

    private CandidateRefresh(String boardCode) {
        this.boardCode = boardCode;
    }

    public static CandidateRefresh neverRefreshedFor(String boardCode) {
        return new CandidateRefresh(boardCode);
    }

    // 창이 없다 = 한 번도 누르지 않았다. 조건이 바뀐 경우도 열어 준다 — 그 값은 확실히 틀렸다
    public void ensureRefreshableAt(LocalDateTime now, Duration cooldown, StayQuery current) {
        if (isNewQuery(current)) {
            return;
        }
        boolean open = window(cooldown)
                .map(refreshWindow -> refreshWindow.isOpenAt(now))
                .orElse(true);

        if (!open) {
            throw new BusinessException(CandidateErrorCode.REFRESH_COOLDOWN);
        }
    }

    // 조건을 남기지 않으면 다음 호출도 계속 면제되어 대기 시간이 없는 것과 같아진다
    public void refreshedBy(String nickname, LocalDateTime now, StayQuery pricedFor) {
        this.refreshedAt = now;
        this.refreshedByNickname = nickname;
        this.pricedFor = pricedFor;
    }

    private boolean isNewQuery(StayQuery current) {
        return pricedFor == null || !pricedFor.equals(current);
    }

    // 화면은 이 값 하나로 버튼을 잠근다. 면제 상태에서 시각을 내보내면
    // 서버는 허용하는데 눌리지 않는 버튼이 된다
    public Optional<LocalDateTime> nextRefreshableAt(Duration cooldown, StayQuery current) {
        if (isNewQuery(current)) {
            return Optional.empty();
        }
        return window(cooldown).map(RefreshWindow::nextOpenAt);
    }

    private Optional<RefreshWindow> window(Duration cooldown) {
        return Optional.ofNullable(refreshedAt).map(at -> new RefreshWindow(at, cooldown));
    }
}

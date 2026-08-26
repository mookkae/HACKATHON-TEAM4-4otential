package com.softeer.golroom.candidate.application;

import com.softeer.golroom.candidate.domain.AccommodationLink;
import com.softeer.golroom.candidate.domain.CandidateRefresh;
import com.softeer.golroom.candidate.domain.CandidateRefreshRepository;
import com.softeer.golroom.candidate.domain.ParsedStay;
import com.softeer.golroom.candidate.domain.RoomCandidate;
import com.softeer.golroom.candidate.domain.RoomCandidateRepository;
import com.softeer.golroom.candidate.domain.StayCandidates;
import com.softeer.golroom.candidate.domain.StayQuery;
import com.softeer.golroom.candidate.exception.CandidateErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * RoomCandidateService 안의 메서드로 두면 프록시를 타지 않아 @Transactional 이 무시된다
 * (NotificationEventListener 와 NotificationCreator 를 나눈 것과 같은 이유). 그리고 나누는
 * 진짜 이유는 숙소 사이트를 읽는 동안 DB 커넥션을 잡지 않기 위해서다 — 사이트 하나가 최대
 * 10초 걸리는데 커넥션 풀은 기본 10개다.
 */
@Component
@RequiredArgsConstructor
public class CandidateRefreshWriter {

    private final CandidateRefreshRepository refreshRepository;
    private final RoomCandidateRepository candidateRepository;

    /**
     * 사이트를 읽기 <em>전에</em> 커밋되어야 한다 — 다 읽고 나서 찍으면
     * 그 사이 다른 사람이 쿨다운을 통과해 같은 사이트를 한 번 더 읽는다.
     */
    @Transactional
    public LocalDateTime stamp(String code, String nickname, LocalDateTime now, Duration cooldown,
                               StayQuery query) {
        CandidateRefresh refresh = refreshRepository.findByBoardCode(code)
                .orElseGet(() -> CandidateRefresh.neverRefreshedFor(code));

        refresh.ensureRefreshableAt(now, cooldown, query);
        refresh.refreshedBy(nickname, now, query);

        try {
            refreshRepository.saveAndFlush(refresh);
        } catch (DataIntegrityViolationException exception) {
            // 첫 도장을 동시에 찍으면 유니크 제약에 걸린 쪽이 여기로 온다.
            // 결국 "방금 다른 사람이 눌렀다" 이므로 쿨다운과 같은 답을 준다
            throw new BusinessException(CandidateErrorCode.REFRESH_COOLDOWN);
        }
        return refresh.nextRefreshableAt(cooldown, query).orElseThrow();
    }

    /**
     * 반영할 카드는 반드시 이 트랜잭션 안에서 다시 조회한다. 밖에서 들고 온 엔티티는
     * open-in-view 가 꺼져 있어 준영속이고, 고쳐도 UPDATE 가 나가지 않는다 —
     * 조용히 아무 일도 일어나지 않는 버그가 된다.
     */
    @Transactional
    public int apply(String code, AccommodationLink link, ParsedStay stay, String linkUrl,
                     StayQuery query, LocalDateTime checkedAt) {
        List<RoomCandidate> candidates =
                candidateRepository.findAllByBoardCodeAndPlatformAndExternalStayIdAndDeletedFalse(
                        code, link.platform(), link.stayId());

        return StayCandidates.groupAll(candidates).stream()
                .mapToInt(group -> group.refreshFrom(stay, linkUrl, query, checkedAt))
                .sum();
    }
}

package com.softeer.golroom.infrastructure.candidate;

import static org.assertj.core.api.Assertions.assertThat;

import com.softeer.golroom.support.IntegrationTestSupport;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CandidateServiceTest extends IntegrationTestSupport {

    @Autowired
    private CandidateService candidateService;

    @Autowired
    private CandidateRepository candidateRepository;

    @DisplayName("활성 후보만 조회하면 비활성 후보는 빠진다")
    @Test
    void returnsOnlyActiveCandidatesForActiveQuery() {
        // given
        Long boardId = 1L;
        Candidate active = candidateRepository.save(Candidate.of(boardId, "라마다", 156000, "https://a"));
        Candidate inactive = candidateRepository.save(Candidate.of(boardId, "오션뷰", 184000, "https://b"));
        inactive.deactivate();
        candidateRepository.save(inactive);

        // when
        List<CandidateInfo> result = candidateService.getActiveCandidates(boardId);

        // then
        assertThat(result).extracting(CandidateInfo::candidateId).containsExactly(active.getId());
    }

    @DisplayName("전체 후보 조회는 비활성 후보도 포함한다")
    @Test
    void allCandidatesIncludesInactiveOnes() {
        // given
        Long boardId = 2L;
        Candidate active = candidateRepository.save(Candidate.of(boardId, "라마다", 156000, "https://a"));
        Candidate inactive = candidateRepository.save(Candidate.of(boardId, "오션뷰", 184000, "https://b"));
        inactive.deactivate();
        candidateRepository.save(inactive);

        // when
        List<CandidateInfo> result = candidateService.getAllCandidates(boardId);

        // then
        assertThat(result)
                .extracting(CandidateInfo::candidateId)
                .containsExactlyInAnyOrder(active.getId(), inactive.getId());
    }

    @DisplayName("다른 골룸방의 후보는 조회되지 않는다")
    @Test
    void getCandidateReturnsEmptyForOtherBoard() {
        // given
        Long boardId = 3L;
        Long otherBoardId = 4L;
        Candidate candidate = candidateRepository.save(Candidate.of(boardId, "라마다", 156000, "https://a"));

        // when
        Optional<CandidateInfo> result = candidateService.getCandidate(otherBoardId, candidate.getId());

        // then
        assertThat(result).isEmpty();
    }

    @DisplayName("같은 골룸방의 후보는 정보로 조회된다")
    @Test
    void getCandidateReturnsInfoForSameBoard() {
        // given
        Long boardId = 5L;
        Candidate candidate = candidateRepository.save(Candidate.of(boardId, "라마다", 156000, "https://a"));

        // when
        Optional<CandidateInfo> result = candidateService.getCandidate(boardId, candidate.getId());

        // then
        assertThat(result).isPresent();
        assertThat(result.get().candidateId()).isEqualTo(candidate.getId());
        assertThat(result.get().boardId()).isEqualTo(boardId);
        assertThat(result.get().title()).isEqualTo("라마다");
        assertThat(result.get().price()).isEqualTo(156000);
        assertThat(result.get().originalUrl()).isEqualTo("https://a");
        assertThat(result.get().active()).isTrue();
    }
}

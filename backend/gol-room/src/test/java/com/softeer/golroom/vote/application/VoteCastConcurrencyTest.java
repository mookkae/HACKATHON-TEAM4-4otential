package com.softeer.golroom.vote.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.softeer.golroom.board.domain.Board;
import com.softeer.golroom.board.domain.BoardMember;
import com.softeer.golroom.board.domain.BoardMemberRepository;
import com.softeer.golroom.board.domain.BoardRepository;
import com.softeer.golroom.board.domain.InviteCode;
import com.softeer.golroom.board.domain.TravelPeriod;
import com.softeer.golroom.candidate.domain.RoomCandidate;
import com.softeer.golroom.candidate.domain.RoomCandidateRepository;
import com.softeer.golroom.support.CandidateFixture;
import com.softeer.golroom.support.IntegrationTestSupport;
import com.softeer.golroom.user.domain.User;
import com.softeer.golroom.user.domain.UserRepository;
import com.softeer.golroom.vote.application.dto.VoteResult;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * 같은 후보를 겹쳐 누르는 상황
 * <p>
 * 존재 확인과 삽입/삭제 사이에 다른 요청이 끼어들면 토글이 깨지거나 겹친 요청이라는 오류로 새어 나갈 수 있다.
 * 투표 행을 잠가 직렬화하면 어느 순서로 끝나든 결과는 짝수 번째 클릭 규칙을 그대로 지킨다.
 */
@DisplayName("투표 캐스팅 동시성 테스트")
class VoteCastConcurrencyTest extends IntegrationTestSupport {

    private static final LocalDate START = LocalDate.now().plusDays(30);

    @Autowired
    private VoteService voteService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BoardRepository boardRepository;

    @Autowired
    private BoardMemberRepository boardMemberRepository;

    @Autowired
    private RoomCandidateRepository candidateRepository;

    @Test
    @DisplayName("같은 사람이 같은 후보를 동시에 두 번 누르면 오류 없이 투표와 취소로 하나씩 처리된다")
    void doubleTapTogglesWithoutError() throws Exception {
        // given
        User host = userRepository.save(User.of("방장"));
        Board board = board(host);
        boardMemberRepository.save(BoardMember.of(board, host, "방장"));
        RoomCandidate candidate = candidateRepository.save(
                CandidateFixture.candidate(board.getCode(), "1", "라마다", 156_000L, host.getId()));
        VoteResult opened = voteService.create(board.getCode(), host.getId());

        // when : 같은 후보를 같은 순간에 두 번 누른다
        List<Throwable> failures = runTogether(List.of(
                () -> voteService.cast(opened.voteId(), candidate.getId(), host.getId()),
                () -> voteService.cast(opened.voteId(), candidate.getId(), host.getId())));

        // then : 겹친 요청이라는 오류가 새어 나오지 않고, 최종 표는 하나 걸렸다 취소되어 0표로 맞아떨어진다
        assertThat(failures).isEmpty();
        VoteResult result = voteService.getResult(opened.voteId(), host.getId());
        assertThat(result.votedCount()).isZero();
        assertThat(result.candidates().get(0).voteCount()).isZero();
    }

    private Board board(User owner) {
        return boardRepository.save(Board.of(
                InviteCode.issue(), "제주여행",
                TravelPeriod.of(START, START.plusDays(2)),
                4, owner, LocalDate.now()));
    }

    // 모든 스레드를 출발선에 세워 두고 한 번에 놓아야 검사와 저장 사이가 실제로 겹친다
    private List<Throwable> runTogether(List<Runnable> tasks) throws InterruptedException {
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(tasks.size());
        List<Throwable> failures = new CopyOnWriteArrayList<>();
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());

        tasks.forEach(task -> pool.submit(() -> {
            try {
                start.await();
                task.run();
            } catch (Throwable thrown) {
                failures.add(thrown);
            } finally {
                done.countDown();
            }
        }));
        start.countDown();
        done.await(30, TimeUnit.SECONDS);
        pool.shutdownNow();
        return failures;
    }
}

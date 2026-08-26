package com.softeer.golroom.board.application;

import com.softeer.golroom.board.application.dto.BoardCreateCommand;
import com.softeer.golroom.board.application.dto.BoardSettingsCommand;
import com.softeer.golroom.board.exception.BoardErrorCode;
import com.softeer.golroom.common.exception.BusinessException;
import com.softeer.golroom.support.IntegrationTestSupport;
import com.softeer.golroom.user.application.UserService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 같은 방에 동시에 들어오는 요청들
 * <p>
 * 1. 정원 경쟁
 * 남은 자리보다 많은 사람이 동시에 눌러도 딱 남은 자리만큼만 들어온다
 * <p>
 * 2. 따닥
 * 같은 사람이 링크를 동시에 두 번 눌러도 참여자는 하나고, 제약 위반이 새어 나오지 않는다
 * <p>
 * 3. 닉네임 경쟁
 * 다른 두 사람이 같은 닉네임으로 동시에 들어오면 한쪽만 성공한다
 * <p>
 * 4. 정원 하향 경쟁
 * 방장이 정원을 줄이는 사이 새 참여가 끼어도 정원보다 많은 참여자가 남지 않는다
 */
@DisplayName("골룸방 동시 참여 통합 테스트")
class BoardJoinConcurrencyTest extends IntegrationTestSupport {

    private static final LocalDate START = LocalDate.now().plusDays(30);

    @Autowired
    private BoardService boardService;

    @Autowired
    private UserService userService;

    @Test
    @DisplayName("시나리오 1 : 남은 자리보다 많은 사람이 동시에 참여해도 정원을 넘지 않는다")
    void scenario1_HeadcountIsNeverExceeded() throws Exception {
        // given : 정원 4 인 방. 방장이 이미 한 자리를 쓰고 있어 남은 자리는 세 개다
        Long ownerId = userService.register("김골룸").id();
        String code = boardService.create(ownerId,
                new BoardCreateCommand("경주 먹방팟", START, START.plusDays(2), 4)).code();
        List<Long> challengers = registerAll(6, "참가자");

        // when : 여섯 명이 출발선에서 동시에 참여한다
        List<Throwable> failures = runTogether(challengers.stream()
                .map(userId -> (Runnable) () -> boardService.join(code, userId, null))
                .toList());

        // then : 세 명만 들어오고, 나머지는 정원이 찼다는 이유로만 실패한다
        assertThat(memberCount(code)).isEqualTo(4);
        assertThat(failures).hasSize(3)
                .allSatisfy(failure -> assertThat(failure)
                        .isInstanceOf(BusinessException.class)
                        .hasMessage(BoardErrorCode.HEADCOUNT_EXCEEDED.message()));
    }

    @Test
    @DisplayName("시나리오 2 : 같은 사람이 동시에 두 번 참여해도 참여자는 하나다")
    void scenario2_DoubleTapJoinsOnce() throws Exception {
        // given
        Long ownerId = userService.register("김골룸").id();
        String code = boardService.create(ownerId,
                new BoardCreateCommand("경주 먹방팟", START, START.plusDays(2), 4)).code();
        Long userId = userService.register("김동현").id();

        // when : 같은 사람이 같은 순간에 두 번 누른다
        List<Throwable> failures = runTogether(List.of(
                () -> boardService.join(code, userId, "동현"),
                () -> boardService.join(code, userId, "동현")));

        // then : 한쪽은 이미 참여한 것으로 보고 그대로 성공한다. 제약 위반이 새어 나오면 안 된다
        assertThat(memberCount(code)).isEqualTo(2);
        assertThat(failures).isEmpty();
    }

    @Test
    @DisplayName("시나리오 3 : 다른 두 사람이 같은 닉네임으로 동시에 참여하면 한쪽만 성공한다")
    void scenario3_DuplicateNicknameLosesOne() throws Exception {
        // given
        Long ownerId = userService.register("김골룸").id();
        String code = boardService.create(ownerId,
                new BoardCreateCommand("경주 먹방팟", START, START.plusDays(2), 4)).code();
        List<Long> challengers = registerAll(2, "참가자");

        // when : 둘이 같은 닉네임을 같은 순간에 요청한다
        List<Throwable> failures = runTogether(challengers.stream()
                .map(userId -> (Runnable) () -> boardService.join(code, userId, "동현"))
                .toList());

        // then : 실패는 500 이 아니라 계약된 409 사유로만 나온다
        assertThat(memberCount(code)).isEqualTo(2);
        assertThat(failures).hasSize(1)
                .allSatisfy(failure -> assertThat(failure)
                        .isInstanceOf(BusinessException.class)
                        .hasMessage(BoardErrorCode.DUPLICATE_NICKNAME.message()));
    }

    @Test
    @DisplayName("시나리오 4 : 정원 하향과 참여가 동시에 일어나도 정원이 참여자 수보다 작아지지 않는다")
    void scenario4_HeadcountNeverDropsBelowMembers() throws Exception {
        // given : 정원 4, 참여자 2 인 방
        Long ownerId = userService.register("김골룸").id();
        String code = boardService.create(ownerId,
                new BoardCreateCommand("경주 먹방팟", START, START.plusDays(2), 4)).code();
        Long joined = userService.register("김동현").id();
        boardService.join(code, joined, "동현");
        Long newcomer = userService.register("최화진").id();

        // when : 방장이 정원을 2 로 줄이는 동시에 세 번째 사람이 들어온다
        runTogether(List.of(
                () -> boardService.changeSettings(code, ownerId,
                        new BoardSettingsCommand(START, START.plusDays(2), 2)),
                () -> boardService.join(code, newcomer, "화진")));

        // then : 어느 쪽이 먼저 커밋되든 이 관계는 깨지지 않는다
        assertThat(headcount(code)).isGreaterThanOrEqualTo(memberCount(code));
    }

    private int headcount(String code) {
        return jdbcTemplate.queryForObject(
                "select headcount from boards where code = ?", Integer.class, code);
    }

    // 설정을 넣어도 커넥션에 실제로 걸리지 않으면 대기는 여전히 기본 50 초다
    @Test
    @DisplayName("모든 커넥션에 락 대기 시간 5 초가 걸려 있다")
    void lockWaitTimeoutIsCapped() {
        // when & then
        assertThat(jdbcTemplate.queryForObject(
                "select @@session.innodb_lock_wait_timeout", Integer.class)).isEqualTo(5);
    }

    private List<Long> registerAll(int count, String prefix) {
        List<Long> ids = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            ids.add(userService.register(prefix + index).id());
        }
        return ids;
    }

    private int memberCount(String code) {
        return jdbcTemplate.queryForObject("""
                select count(*) from board_members m
                join boards b on b.id = m.board_id
                where b.code = ?
                """, Integer.class, code);
    }

    // 모든 스레드를 출발선에 세워 두고 한 번에 놓아야 검사와 저장 사이가 실제로 겹친다
    private List<Throwable> runTogether(List<Runnable> tasks) throws InterruptedException {
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(tasks.size());
        // await 가 타임아웃으로 풀리면 아직 도는 스레드가 남은 채 단언이 순회한다.
        // synchronizedList 는 순회를 막지 못해 실패 원인이 결함인지 테스트 버그인지 흐려진다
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

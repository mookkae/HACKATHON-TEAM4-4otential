package com.softeer.golroom.notification.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.softeer.golroom.board.application.BoardService;
import com.softeer.golroom.board.domain.Board;
import com.softeer.golroom.board.domain.BoardMember;
import com.softeer.golroom.board.domain.BoardMemberRepository;
import com.softeer.golroom.board.domain.BoardRepository;
import com.softeer.golroom.board.domain.InviteCode;
import com.softeer.golroom.board.domain.TravelPeriod;
import com.softeer.golroom.board.domain.event.MemberJoined;
import com.softeer.golroom.notification.domain.Notification;
import com.softeer.golroom.notification.domain.NotificationRepository;
import com.softeer.golroom.notification.domain.NotificationType;
import com.softeer.golroom.support.IntegrationTestSupport;
import com.softeer.golroom.user.domain.User;
import com.softeer.golroom.user.domain.UserRepository;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

// BoardService.join()이 실제로 MemberJoined를 발행하고, 커밋 후 NotificationEventListener가
// 이를 받아 NotificationCreator까지 이어지는 사슬 전체가 연결됐는지 확인한다.
// NotificationCreatorTest는 NotificationCreator를 직접 호출하므로 이 사슬 자체는 검증하지 못한다.
@DisplayName("NotificationEventListener 통합 테스트")
class NotificationEventListenerIntegrationTest extends IntegrationTestSupport {

    @Autowired
    private BoardService boardService;

    @Autowired
    private BoardRepository boardRepository;

    @Autowired
    private BoardMemberRepository boardMemberRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @MockitoSpyBean
    private NotificationCreator notificationCreator;

    @DisplayName("join() 커밋 후 실제 이벤트 사슬을 통해 기존 참여자에게 알림이 생성된다")
    @Test
    void joinCommitCreatesNotificationThroughRealEventChain() {
        // given
        User owner = userRepository.save(User.of("방장"));
        Board board = board(owner);
        boardMemberRepository.save(BoardMember.of(board, owner, "방장닉네임"));
        User newMember = userRepository.save(User.of("새참여자"));

        // when
        boardService.join(board.getCode(), newMember.getToken(), "닉네임");

        // then
        // AFTER_COMMIT 리스너는 원본 트랜잭션 커밋과 동기적으로 실행되므로 join() 호출이
        // 반환된 시점에는 이미 알림이 저장돼 있다 (VoteRealtimeSender 테스트와 같은 전제).
        List<Notification> notifications = notificationRepository.findAll();
        assertThat(notifications).hasSize(1);
        Notification notification = notifications.get(0);
        assertThat(notification.getRecipientId()).isEqualTo(owner.getId());
        assertThat(notification.getType()).isEqualTo(NotificationType.MEMBER_JOINED);
        assertThat(notification.getActorId()).isEqualTo(newMember.getId());
    }

    @DisplayName("알림 저장이 실패해도 원본 참여 트랜잭션 결과에는 영향이 없다")
    @Test
    void notificationSavingFailureDoesNotAffectOriginalTransaction() {
        // given: NotificationCreator를 스파이해서 알림 생성 단계에서 예외가 나도록 만든다
        doThrow(new IllegalStateException("알림 저장 실패 시뮬레이션"))
                .when(notificationCreator).createForMemberJoined(any(MemberJoined.class));

        User owner = userRepository.save(User.of("방장"));
        Board board = board(owner);
        boardMemberRepository.save(BoardMember.of(board, owner, "방장닉네임"));
        User newMember = userRepository.save(User.of("새참여자"));

        // when & then: NotificationEventListener가 예외를 삼키므로 join() 호출까지 전파되지 않는다
        boardService.join(board.getCode(), newMember.getToken(), "닉네임");

        // then: 새 참여자는 정상적으로 참여자 목록에 반영돼 있다 (원본 트랜잭션은 이미 커밋됨)
        assertThat(boardMemberRepository.findByBoardAndUser(board, newMember)).isPresent();
        // 알림 저장은 실패했으므로 생성된 알림은 없다
        assertThat(notificationRepository.findAll()).isEmpty();
    }

    private Board board(User owner) {
        return boardRepository.save(Board.of(
                InviteCode.issue(), "제주여행",
                TravelPeriod.of(LocalDate.now().plusDays(1), LocalDate.now().plusDays(3)),
                4, owner, LocalDate.now()));
    }
}

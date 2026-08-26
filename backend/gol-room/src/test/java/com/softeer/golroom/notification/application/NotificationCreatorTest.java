package com.softeer.golroom.notification.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;

import com.softeer.golroom.board.domain.Board;
import com.softeer.golroom.board.domain.BoardMember;
import com.softeer.golroom.board.domain.BoardMemberRepository;
import com.softeer.golroom.board.domain.BoardRepository;
import com.softeer.golroom.board.domain.InviteCode;
import com.softeer.golroom.board.domain.TravelPeriod;
import com.softeer.golroom.board.domain.event.MemberJoined;
import com.softeer.golroom.infrastructure.candidate.CandidateAdded;
import com.softeer.golroom.notification.domain.Notification;
import com.softeer.golroom.notification.domain.NotificationRepository;
import com.softeer.golroom.notification.domain.NotificationType;
import com.softeer.golroom.notification.domain.event.NotificationCreated;
import com.softeer.golroom.support.IntegrationTestSupport;
import com.softeer.golroom.user.domain.User;
import com.softeer.golroom.user.domain.UserRepository;
import com.softeer.golroom.vote.domain.event.VoteEnded;
import com.softeer.golroom.vote.domain.event.VoteStarted;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

@DisplayName("NotificationCreator 테스트")
@RecordApplicationEvents
class NotificationCreatorTest extends IntegrationTestSupport {

    @Autowired
    private NotificationCreator notificationCreator;

    @Autowired
    private BoardRepository boardRepository;

    @Autowired
    private BoardMemberRepository boardMemberRepository;

    @MockitoSpyBean
    private NotificationRepository notificationRepository;

    @Autowired
    private UserRepository userRepository;

    @DisplayName("참여 알림은 발생자를 제외한 기존 참여자에게 생성된다")
    @Test
    void memberJoinedNotifiesExistingMembersExceptActor(ApplicationEvents events) {
        // given
        User a = userRepository.save(User.of("A"));
        User b = userRepository.save(User.of("B"));
        User c = userRepository.save(User.of("C"));
        Board board = board(a);
        boardMemberRepository.save(BoardMember.of(board, a, "A"));
        boardMemberRepository.save(BoardMember.of(board, b, "B"));

        MemberJoined event = new MemberJoined(
                UUID.randomUUID().toString(), board.getId(), c.getId(), "C", LocalDateTime.now());

        // when
        notificationCreator.createForMemberJoined(event);

        // then
        List<Notification> notifications = notificationRepository.findAll();
        assertThat(notifications).hasSize(2);
        assertThat(notifications).extracting(Notification::getRecipientId)
                .containsExactlyInAnyOrder(a.getId(), b.getId());
        assertThat(notifications).allSatisfy(n -> {
            assertThat(n.getType()).isEqualTo(NotificationType.MEMBER_JOINED);
            assertThat(n.getActorId()).isEqualTo(c.getId());
            assertThat(n.getActorName()).isEqualTo("C");
            // 알림은 내부 PK가 아니라 프론트가 라우팅에 쓰는 공개 초대 code를 들고 있어야 한다
            assertThat(n.getBoardCode()).isEqualTo(board.getCode());
        });
        assertThat(events.stream(NotificationCreated.class)).hasSize(2);
    }

    @DisplayName("같은 eventId로 두 번 호출해도 수신자당 알림은 하나만 생성된다")
    @Test
    void duplicateEventIdCreatesOnlyOneNotificationPerRecipient() {
        // given
        User a = userRepository.save(User.of("A"));
        User b = userRepository.save(User.of("B"));
        Board board = board(a);
        boardMemberRepository.save(BoardMember.of(board, a, "A"));

        MemberJoined event = new MemberJoined(
                UUID.randomUUID().toString(), board.getId(), b.getId(), "B", LocalDateTime.now());

        // when
        notificationCreator.createForMemberJoined(event);
        notificationCreator.createForMemberJoined(event);

        // then
        assertThat(notificationRepository.findAll()).hasSize(1);
    }

    @DisplayName("한 수신자 저장이 실패해도 다른 수신자에게는 알림이 생성된다")
    @Test
    void oneRecipientSaveFailureDoesNotAffectOthers() {
        // given
        User a = userRepository.save(User.of("A"));
        User b = userRepository.save(User.of("B"));
        User c = userRepository.save(User.of("C"));
        Board board = board(a);
        boardMemberRepository.save(BoardMember.of(board, a, "A"));
        boardMemberRepository.save(BoardMember.of(board, b, "B"));

        // A로 가는 저장만 실패시킨다. 스텁하지 않은 나머지 호출(B)은 스파이가 그대로 실제
        // 구현에 위임한다 — 인터페이스 스파이는 doCallRealMethod()로 명시적 위임이 안 된다
        doThrow(new RuntimeException("저장 실패 시뮬레이션"))
                .when(notificationRepository)
                .save(argThat(n -> n.getRecipientId().equals(a.getId())));

        MemberJoined event = new MemberJoined(
                UUID.randomUUID().toString(), board.getId(), c.getId(), "C", LocalDateTime.now());

        // when
        notificationCreator.createForMemberJoined(event);

        // then: A는 실패했지만 B는 정상 생성됨 (한 명의 실패가 트랜잭션 전체를 롤백시키지 않음)
        List<Notification> notifications = notificationRepository.findAll();
        assertThat(notifications).hasSize(1);
        assertThat(notifications.get(0).getRecipientId()).isEqualTo(b.getId());
    }

    @DisplayName("후보 등록 알림은 candidateId를 채운다")
    @Test
    void candidateAddedSetsCandidateId() {
        // given
        User a = userRepository.save(User.of("A"));
        User b = userRepository.save(User.of("B"));
        Board board = board(a);
        boardMemberRepository.save(BoardMember.of(board, a, "A"));

        CandidateAdded event = new CandidateAdded(
                UUID.randomUUID().toString(), board.getId(), 99L, b.getId(), "B", LocalDateTime.now());

        // when
        notificationCreator.createForCandidateAdded(event);

        // then
        List<Notification> notifications = notificationRepository.findAll();
        assertThat(notifications).hasSize(1);
        Notification notification = notifications.get(0);
        assertThat(notification.getType()).isEqualTo(NotificationType.CANDIDATE_ADDED);
        assertThat(notification.getCandidateId()).isEqualTo(99L);
        assertThat(notification.getVoteId()).isNull();
    }

    @DisplayName("투표 시작 알림은 voteId를 채운다")
    @Test
    void voteStartedSetsVoteId() {
        // given
        User a = userRepository.save(User.of("A"));
        User b = userRepository.save(User.of("B"));
        Board board = board(a);
        boardMemberRepository.save(BoardMember.of(board, a, "A"));

        VoteStarted event = new VoteStarted(
                UUID.randomUUID().toString(), board.getId(), 7L, b.getId(), "B", LocalDateTime.now());

        // when
        notificationCreator.createForVoteStarted(event);

        // then
        List<Notification> notifications = notificationRepository.findAll();
        assertThat(notifications).hasSize(1);
        Notification notification = notifications.get(0);
        assertThat(notification.getType()).isEqualTo(NotificationType.VOTE_STARTED);
        assertThat(notification.getVoteId()).isEqualTo(7L);
        assertThat(notification.getCandidateId()).isNull();
    }

    @DisplayName("투표 종료 알림은 voteId를 채운다")
    @Test
    void voteEndedSetsVoteId() {
        // given
        User a = userRepository.save(User.of("A"));
        User b = userRepository.save(User.of("B"));
        Board board = board(a);
        boardMemberRepository.save(BoardMember.of(board, a, "A"));

        VoteEnded event = new VoteEnded(
                UUID.randomUUID().toString(), board.getId(), 8L, b.getId(), "B", LocalDateTime.now());

        // when
        notificationCreator.createForVoteEnded(event);

        // then
        List<Notification> notifications = notificationRepository.findAll();
        assertThat(notifications).hasSize(1);
        Notification notification = notifications.get(0);
        assertThat(notification.getType()).isEqualTo(NotificationType.VOTE_ENDED);
        assertThat(notification.getVoteId()).isEqualTo(8L);
        assertThat(notification.getCandidateId()).isNull();
    }

    private Board board(User owner) {
        return boardRepository.save(Board.of(
                InviteCode.issue(), "제주여행",
                TravelPeriod.of(LocalDate.now().plusDays(1), LocalDate.now().plusDays(3)),
                4, owner, LocalDate.now()));
    }
}

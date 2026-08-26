# 참여·투표·숙소 등록 알림 실시간 제공 구현 계획

**Goal:** 이슈 #29를 구현한다. 참여·후보 등록·투표 시작·투표 종료를 원인 이벤트로 삼아 영구 알림을 만들고 SSE로 실시간 전달한다.

**Architecture:** `notification` 패키지가 알림 도메인을 소유한다. Board/User는 직접 의존한다. 원인 이벤트(`MemberJoined`, `CandidateAdded`, `VoteStarted`, `VoteEnded`)는 `AFTER_COMMIT`에 수신하고, 알림 저장은 `REQUIRES_NEW` 트랜잭션으로 분리한다. SSE는 `VoteRealtimeSender`와 같은 인메모리 사용자별 레지스트리 패턴을 쓴다.

**Tech Stack:** Java 21, Spring Boot 4.1.1, Spring Web MVC(SSE), Spring Data JPA, MySQL 8.4, JUnit 5, AssertJ, Testcontainers

**Spec:** `docs/superpowers/specs/notification-design.md`

## Global Constraints

- 채팅은 구현하지 않는다.
- 실제 외부 푸시(FCM 등)는 구현하지 않는다.
- Board/User Port나 mock adapter를 두지 않는다 — `BoardRepository`/`BoardMemberRepository`/`UserRepository`를 직접 의존한다.
- `AFTER_COMMIT` 리스너와 `REQUIRES_NEW` 알림 저장 메서드는 서로 다른 Spring Bean에 둔다 (자기 호출로 프록시 우회 방지).
- 알림 저장 실패가 원본 트랜잭션(참여·후보 등록·투표)을 롤백시키지 않는다.
- 모든 프로덕션 동작은 실패하는 테스트를 먼저 확인한 뒤 구현한다 (RED → GREEN).
- 각 커밋은 저장소 `commit` 관례에 따라 메시지 초안을 제시하고 사용자 승인을 받은 후 실행한다.
- 각 Task는 구현 서브에이전트가 작성하고, 별도 리뷰 서브에이전트가 통과해야 다음 Task로 진행한다.

---

### Task 1: 원인 이벤트 정의와 발행 지점 추가

**Files:**
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/board/domain/event/MemberJoined.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/infrastructure/candidate/CandidateAdded.java`
- Modify: `backend/gol-room/src/main/java/com/softeer/golroom/board/application/BoardService.java`
- Modify: `backend/gol-room/src/main/java/com/softeer/golroom/infrastructure/candidate/CandidateService.java`
- Test: `backend/gol-room/src/test/java/com/softeer/golroom/board/application/BoardEventPublishingTest.java` (신규)
- Test: `backend/gol-room/src/test/java/com/softeer/golroom/infrastructure/candidate/CandidateServiceTest.java` (기존 파일에 케이스 추가)

**Interfaces:**
- Produces: `record MemberJoined(String eventId, Long boardId, Long actorId, String actorName, LocalDateTime occurredAt)`
- Produces: `record CandidateAdded(String eventId, Long boardId, Long candidateId, Long actorId, String actorName, LocalDateTime occurredAt)`
- Produces: `CandidateService.create(Long boardId, String title, Integer price, String originalUrl, Long actorUserId): CandidateInfo`

- [ ] **Step 1: Write the failing tests**

```java
// BoardEventPublishingTest — @RecordApplicationEvents, IntegrationTestSupport 상속
@Test
void joinPublishesMemberJoinedForNewMember() {
    // 새 참여자 join() 성공 → events.stream(MemberJoined.class) 정확히 1건, actorId=새 참여자
}

@Test
void rejoinDoesNotPublishMemberJoined() {
    // 이미 참여한 사람이 닉네임만 바꾸며 다시 join() → 이벤트 발행 없음
}
```

```java
// CandidateServiceTest 추가
@Test
void createSavesCandidateAndPublishesCandidateAdded(ApplicationEvents events) {
    // create(...) 호출 → 저장된 CandidateInfo 검증 + CandidateAdded 이벤트 1건 검증
}
```

- [ ] **Step 2: Run and verify RED**

Run: `cd backend/gol-room && ./gradlew test --tests '*BoardEventPublishingTest' --tests '*CandidateServiceTest'`

- [ ] **Step 3: Implement**

`BoardService`에 `ApplicationEventPublisher` 주입, `join()`의 신규 저장 분기(`boardMemberRepository.save(...)` 호출 직후, `rename` 분기가 아닌 쪽)에서만 `MemberJoined` 발행. `actorName`은 저장한 `resolved` 닉네임. `CandidateService`에 `create(...)` 추가 — `Candidate.of(...)` 저장 후 `CandidateAdded` 발행. `actorName`은 `BoardMemberRepository.findByBoardAndUser`로 조회한 방별 닉네임(`Vote`의 `boardNickname` 패턴과 동일, `orElseThrow(IllegalStateException)`).

- [ ] **Step 4: Run and verify GREEN, then full suite**

Run: `./gradlew test` — 기존 70개(#24 머지분 포함, 정확한 숫자는 최신 main 기준으로 다시 확인)에 영향 없어야 한다.

- [ ] **Step 5: Draft the commit and request approval**

```text
[feat] 참여·숙소 등록 이벤트 발행 추가
```

---

### Task 2: `Notification` 도메인

**Files:**
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/notification/domain/NotificationType.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/notification/domain/Notification.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/notification/domain/NotificationRepository.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/notification/exception/NotificationErrorCode.java`
- Test: `backend/gol-room/src/test/java/com/softeer/golroom/notification/domain/NotificationTest.java`

**Interfaces:**
- Produces: `Notification.of(Long recipientId, Long boardId, Long actorId, String actorName, NotificationType type, Long voteId, Long candidateId, String eventId): Notification`
- Produces: `Notification.markRead(): void`
- Produces: `NotificationRepository.existsByRecipientIdAndEventId(Long, String): boolean`, `countByRecipientIdAndReadAtIsNull(Long): long`, 커서 페이지용 조회 메서드

- [ ] **Step 1~5**: 설계문서 §7.1 그대로 필드 구성. `markRead()`는 이미 읽었으면 아무 것도 하지 않는 멱등 메서드(설계문서 §3.2). 단위 테스트로 `markRead` 멱등성과 기본 생성 상태(`readAt == null`)를 확인한다. TDD로 진행하고 전체 스위트 회귀 확인 후 커밋 승인받는다.

```text
[feat] 알림 도메인 엔티티 추가
```

---

### Task 3: 알림 생성 파이프라인 (`NotificationCreator` + `NotificationEventListener`)

**Files:**
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/notification/application/NotificationCreator.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/notification/application/NotificationEventListener.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/notification/domain/event/NotificationCreated.java`
- Test: `backend/gol-room/src/test/java/com/softeer/golroom/notification/application/NotificationCreatorTest.java`

**Interfaces:**
- Produces: `NotificationCreator.createForMemberJoined(MemberJoined): void` 등 원인 이벤트 4종 각각의 처리 메서드, 또는 공통 시그니처로 묶어도 된다 (구현자 판단)
- Produces: `NotificationEventListener`가 `@TransactionalEventListener(phase = AFTER_COMMIT)`로 `MemberJoined`/`CandidateAdded`/`VoteStarted`/`VoteEnded` 각각 수신

- [ ] **Step 1: Write the failing tests**

```java
@Test
void memberJoinedNotifiesExistingMembersExceptActor() {
    // 방에 A(방장), B가 있는 상태에서 C가 join → A, B에게 알림 생성, C 본인 제외
}

@Test
void duplicateEventIdCreatesOnlyOneNotificationPerRecipient() {
    // 같은 eventId로 NotificationCreator를 두 번 호출해도 수신자당 알림 1건
}

@Test
void notificationSavingFailureDoesNotRollbackOriginalTransaction() {
    // (구현자가 실패를 어떻게 재현할지 판단 — 예: 잘못된 eventId 길이로 제약 위반 유도)
}
```

- [ ] **Step 2~4**: RED 확인 → `NotificationCreator`(`@Service`, `REQUIRES_NEW`)와 `NotificationEventListener`(`@Component`, `AFTER_COMMIT`, 서로 다른 빈) 구현 → GREEN → 전체 스위트.

- [ ] **Step 5**

```text
[feat] 원인 이벤트로 알림 생성하는 파이프라인 추가
```

---

### Task 4: `NotificationService` — 조회·읽음 처리

**Files:**
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/notification/application/NotificationService.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/notification/application/dto/NotificationInfo.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/notification/application/dto/NotificationPage.java`
- Test: `backend/gol-room/src/test/java/com/softeer/golroom/notification/application/NotificationServiceTest.java`

**Interfaces:**
- Produces: `NotificationService.list(Long userId, String cursor, int size): NotificationPage`
- Produces: `NotificationService.unreadCount(Long userId): long`
- Produces: `NotificationService.markRead(Long userId, Long notificationId): void`
- Produces: `NotificationService.markAllRead(Long userId): void`

- [ ] **Step 1~5**: 커서는 설계문서 §8.1대로 `(createdAt, id)` 내림차순을 불투명 문자열로 인코딩(Base64 등 구현자 판단). 다른 사용자의 알림 읽음 시도는 `NotificationErrorCode.NOTIFICATION_NOT_FOUND`(404, 존재를 노출하지 않기 위해). TDD, 전체 스위트, 커밋 승인.

```text
[feat] 알림 조회·읽음 처리 서비스 추가
```

---

### Task 5: REST API — `NotificationController`

**Files:**
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/notification/presentation/NotificationController.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/notification/presentation/response/NotificationResponse.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/notification/presentation/response/NotificationPageResponse.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/notification/presentation/response/UnreadCountResponse.java`
- Test: `backend/gol-room/src/test/java/com/softeer/golroom/notification/presentation/NotificationIntegrationTest.java`

**Interfaces:**
- Produces: `GET /api/notifications`, `GET /api/notifications/unread-count`, `PATCH /api/notifications/{id}/read`, `PATCH /api/notifications/read-all`
- 모든 응답은 `ResponseEntity`로 감싼다 (`#27` 관례).

- [ ] **Step 1~5**: 설계문서 §8.1~8.3 그대로. MockMvc + `me` 쿼리 파라미터 패턴. 읽음/전체읽음 성공은 `204`, 다른 사용자 알림은 `404`. TDD, 전체 스위트, 커밋 승인.

```text
[feat] 알림 REST API 추가
```

---

### Task 6: SSE 실시간 전달

**Files:**
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/notification/presentation/sse/NotificationRealtimeSender.java`
- Modify: `backend/gol-room/src/main/java/com/softeer/golroom/notification/presentation/NotificationController.java` (`GET /api/notifications/stream`)
- Modify: `backend/gol-room/src/main/java/com/softeer/golroom/notification/application/NotificationCreator.java` 또는 별도 리스너에서 브로드캐스트 트리거
- Test: `backend/gol-room/src/test/java/com/softeer/golroom/notification/presentation/NotificationSseIntegrationTest.java`

**Interfaces:**
- Produces: `NotificationRealtimeSender.subscribe(Long userId): SseEmitter`, `broadcast(Long userId, NotificationResponse): void`

- [ ] **Step 1~5**: `VoteRealtimeSender` 구현을 그대로 본뜬다 — `NotificationCreated`를 `@TransactionalEventListener(phase = AFTER_COMMIT)`로 수신, `try/catch(Exception)`로 전송 실패를 삼킨다, `subscribe()`는 `compute()` 하나로 원자화한다(레이스 방지, `VoteRealtimeSender`에서 겪은 문제 재발 방지), 하트비트. **사용자 단위**로 구독 키를 잡는 것이 `VoteRealtimeSender`(투표 단위)와의 유일한 차이다. TDD, 전체 스위트, 커밋 승인.

```text
[feat] 알림 실시간 SSE 전달 추가
```

---

### Task 7: 전체 계약 회귀 테스트

**Files:**
- Create: `backend/gol-room/src/test/java/com/softeer/golroom/notification/presentation/NotificationLifecycleIntegrationTest.java`

- [ ] **Step 1**: 설계문서 §12 완료 조건을 하나의 시나리오로 엮는다 — 골룸방 생성·참여(참여자 알림 생성 확인) → 후보 등록(`CandidateService.create` 직접 호출, 알림 생성 확인) → 투표 생성·마감(`VoteStarted`/`VoteEnded` 알림 생성 확인) → 목록 조회·미확인 개수·개별 읽음·전체 읽음까지.

- [ ] **Step 2~4**: `./gradlew test` 전체 스위트 그린 확인, 필요하면 발견된 버그만 최소 수정.

- [ ] **Step 5**

```text
[test] 알림 전체 흐름 회귀 테스트 추가
```

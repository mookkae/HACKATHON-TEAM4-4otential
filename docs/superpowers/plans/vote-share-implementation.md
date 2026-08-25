# 골룸방 투표 및 결과 공유·예약 연결 구현 계획

**Goal:** 이슈 #24를 구현한다. `Board`/`BoardMember`(이미 구현됨, PR #25)를 직접 의존하고, 아직 없는 Candidate(#23)만 `CandidatePort`로 분리해 투표 생성·캐스팅·마감·집계·SSE 실시간 전달·공유 링크·`VoteStarted`/`VoteEnded` 이벤트 발행을 만든다.

**Architecture:** `vote` 패키지가 도메인을 소유한다. Board 접근은 `BoardRepository`/`BoardMemberRepository`를 직접 의존한다. Candidate 접근은 `application.port.CandidatePort`를 통하며 기본 구현체는 `infrastructure.candidate.JpaCandidateAdapter`(모든 프로파일에서 항상 활성)다. DB가 기준 상태이고, SSE와 Spring 이벤트는 커밋 후에만 발행한다.

**Tech Stack:** Java 21, Spring Boot 4.1.1, Spring Web MVC(SSE `SseEmitter`), Spring Data JPA, MySQL 8.4, JUnit 5, AssertJ, Testcontainers

**Spec:** `docs/superpowers/specs/vote-share-design.md`

## Global Constraints

- 프론트엔드는 구현하지 않고 REST·SSE 계약만 제공한다.
- 마감 기한(deadline), 자동 종료 스케줄러, 실제 푸시 발송, 인앱 알림 저장은 구현하지 않는다.
- `BoardErrorCode.BOARD_NOT_FOUND`/`NOT_A_MEMBER`는 재사용하고 새로 만들지 않는다.
- `CandidatePort` adapter는 `prod` 포함 모든 프로파일에서 항상 활성화된 실제 Bean이다 (mock 아님).
- 득표율은 `BoardMemberRepository.countByBoard(board)` 기준이며 `Board.headcount`는 쓰지 않는다.
- 모든 프로덕션 동작은 실패하는 테스트를 먼저 확인한 뒤 구현한다 (RED → GREEN).
- 각 커밋은 저장소 `commit` 스킬에 따라 메시지 초안을 제시하고 사용자 승인을 받은 후 실행한다.
- 각 Task는 구현 서브에이전트가 작성하고, 별도 리뷰 서브에이전트가 코드 리뷰 후 통과해야 다음 Task로 진행한다.

---

### Task 1: `CandidatePort`와 최소 JPA adapter

**Files:**
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/application/port/CandidatePort.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/application/port/CandidateSnapshot.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/infrastructure/candidate/Candidate.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/infrastructure/candidate/CandidateRepository.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/infrastructure/candidate/JpaCandidateAdapter.java`
- Test: `backend/gol-room/src/test/java/com/softeer/golroom/infrastructure/candidate/JpaCandidateAdapterTest.java` (`IntegrationTestSupport` 상속, MySQL Testcontainers)

**Interfaces:**
- Produces: `CandidatePort.getActiveCandidates(Long boardId): List<CandidateSnapshot>`
- Produces: `CandidatePort.getAllCandidates(Long boardId): List<CandidateSnapshot>`
- Produces: `CandidatePort.getCandidate(Long boardId, Long candidateId): Optional<CandidateSnapshot>`

- [ ] **Step 1: Write the failing adapter tests**

```java
@Test
void returnsOnlyActiveCandidatesForActiveQuery() {
    Candidate active = candidateRepository.save(Candidate.of(boardId, "라마다", 156000, "https://a"));
    Candidate inactive = candidateRepository.save(Candidate.of(boardId, "오션뷰", 184000, "https://b"));
    inactive.deactivate();

    List<CandidateSnapshot> result = candidatePort.getActiveCandidates(boardId);

    assertThat(result).extracting(CandidateSnapshot::candidateId).containsExactly(active.getId());
}

@Test
void allCandidatesIncludesInactiveOnes() {
    // ...
}

@Test
void getCandidateReturnsEmptyForOtherBoard() {
    // ...
}
```

- [ ] **Step 2: Run and verify RED**

Run: `cd backend/gol-room && ./gradlew test --tests '*JpaCandidateAdapterTest'`

Expected: compilation failure — 타입이 아직 없다.

- [ ] **Step 3: Implement entity, repository, adapter**

`Candidate`는 `id`, `boardId`, `title`, `price`, `originalUrl`, `active`(기본 `true`) 필드와 정적 팩토리 `Candidate.of(boardId, title, price, originalUrl)`, `deactivate()`를 가진 최소 엔티티다. `#23`이 완성되면 이 파일과 adapter만 교체 대상이라는 주석을 남긴다.

- [ ] **Step 4: Run and verify GREEN**

Run: `cd backend/gol-room && ./gradlew test --tests '*JpaCandidateAdapterTest'`

- [ ] **Step 5: Draft the commit and request approval**

```text
[feat] 투표 도메인용 후보 Port 및 최소 adapter 추가
```

---

### Task 2: `Vote`/`VoteCast` 도메인과 `VoteErrorCode`

**Files:**
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/vote/domain/VoteStatus.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/vote/domain/Vote.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/vote/domain/VoteCast.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/vote/domain/VoteRepository.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/vote/domain/VoteCastRepository.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/vote/exception/VoteErrorCode.java`
- Test: `backend/gol-room/src/test/java/com/softeer/golroom/vote/domain/VoteTest.java`

**Interfaces:**
- Produces: `Vote.open(Board board): Vote`, `Vote.isCastable(): boolean`, `Vote.close(String shareCode): void`
- Produces: `VoteCast.of(Vote vote, Long candidateId, User voter): VoteCast`
- Produces: `VoteRepository.existsByBoardAndStatus(Board board, VoteStatus status): boolean`, `findByShareCode(String): Optional<Vote>`
- Produces: `VoteCastRepository.findByVote(Vote): List<VoteCast>`, `existsByVoteAndCandidateIdAndVoter(Vote, Long, User): boolean`

- [ ] **Step 1: Write the failing domain unit tests**

```java
@Test
void closedVoteIsNotCastable() {
    Vote vote = Vote.open(board);
    vote.close("share-code");
    assertThat(vote.isCastable()).isFalse();
}

@Test
void closeAssignsShareCode() {
    Vote vote = Vote.open(board);
    vote.close("share-code");
    assertThat(vote.getShareCode()).isEqualTo("share-code");
    assertThat(vote.getClosedAt()).isNotNull();
}

@Test
void openVoteIsCastable() {
    assertThat(Vote.open(board).isCastable()).isTrue();
}
```

`board`는 `Board.of(...)`로 만든 실제 엔티티(영속화하지 않은 순수 객체)면 충분하다.

- [ ] **Step 2: Run and verify RED**

Run: `cd backend/gol-room && ./gradlew test --tests '*VoteTest'`

- [ ] **Step 3: Implement `Vote`, `VoteCast`, repositories, `VoteErrorCode`**

`Vote`는 `Board`로의 `@ManyToOne`, `status`, `closedAt`, `shareCode`(유니크)를 갖는다. `VoteCast`는 `Vote`·`User`로의 `@ManyToOne`, `candidateId`(순수 값), 유니크 제약 `(vote_id, candidate_id, voter_id)`를 갖는다. `VoteErrorCode`는 `NOT_HOST`, `VOTE_NOT_FOUND`, `VOTE_ALREADY_OPEN`, `NO_CANDIDATES`, `VOTE_CLOSED`, `CANDIDATE_NOT_FOUND`, `DUPLICATE_CAST`를 정의한다 (`BOARD_NOT_FOUND`/`NOT_A_MEMBER`는 `BoardErrorCode` 재사용이라 여기 없음).

- [ ] **Step 4: Run and verify GREEN**

- [ ] **Step 5: Draft the commit and request approval**

```text
[feat] 투표·캐스팅 도메인 엔티티 추가
```

---

### Task 3: `VoteService` — 생성과 마감

**Files:**
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/vote/application/VoteService.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/vote/application/dto/VoteResult.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/vote/application/dto/CandidateTally.java`
- Test: `backend/gol-room/src/test/java/com/softeer/golroom/vote/application/VoteServiceTest.java` (`IntegrationTestSupport` 상속)

**Interfaces:**
- Produces: `VoteService.create(String boardCode, Long requesterUserId): VoteResult`
- Produces: `VoteService.close(Long voteId, Long requesterUserId): VoteResult`

- [ ] **Step 1: Write the failing service tests**

```java
@Test
void onlyOwnerCanCreateVote() {
    // given: board(owner=host), active candidate 등록
    // when & then: guest 로 생성 시도 → BusinessException(NOT_HOST)
}

@Test
void cannotCreateWithoutActiveCandidates() {
    // then: BusinessException(NO_CANDIDATES)
}

@Test
void cannotOpenSecondVoteWhileOneIsOpen() {
    // then: 두 번째 create → BusinessException(VOTE_ALREADY_OPEN)
}

@Test
void canReVoteAfterClose() {
    // given: create → close
    // when: create 다시 호출
    // then: 성공, 새 Vote id
}
```

- [ ] **Step 2: Run and verify RED**

- [ ] **Step 3: Implement `VoteService.create`/`close` and `VoteResult`/`CandidateTally`**

`create`는 `boardRepository.findByCode`(없으면 `BoardErrorCode.BOARD_NOT_FOUND`) → 방장 확인(`board.getOwner().getId()`, 다르면 `VoteErrorCode.NOT_HOST`) → `voteRepository.existsByBoardAndStatus(board, OPEN)`면 `VOTE_ALREADY_OPEN` → `candidatePort.getActiveCandidates`가 비어 있으면 `NO_CANDIDATES` → 저장. `close`는 방장 확인 후 이미 `CLOSED`면 `VOTE_CLOSED`, 아니면 `UUID` 공유 코드로 마감하고 집계 결과를 반환한다. 이 Task에서는 아직 캐스팅이 없으므로 집계는 0표로만 검증한다.

- [ ] **Step 4: Run and verify GREEN**

- [ ] **Step 5: Draft the commit and request approval**

```text
[feat] 투표 생성·마감 서비스 추가
```

---

### Task 4: `VoteService` — 캐스팅과 집계

**Files:**
- Modify: `backend/gol-room/src/main/java/com/softeer/golroom/vote/application/VoteService.java`
- Modify: `backend/gol-room/src/test/java/com/softeer/golroom/vote/application/VoteServiceTest.java`

**Interfaces:**
- Produces: `VoteService.cast(Long voteId, Long candidateId, Long voterUserId): VoteResult`
- Produces: `VoteService.getResult(Long voteId, Long requesterUserId): VoteResult`

- [ ] **Step 1: Write the failing tests**

```java
@Test
void memberCanCastForMultipleCandidates() {
    // 한 참여자가 두 후보에 각각 투표 → 둘 다 반영
}

@Test
void duplicateCastOnSameCandidateFails() {
    // 같은 후보 재투표 → BusinessException(DUPLICATE_CAST)
}

@Test
void nonMemberCannotCast() {
    // BoardMember 가 아닌 식별된 사용자 → BusinessException(NOT_A_MEMBER) [BoardErrorCode]
}

@Test
void percentageIsBasedOnBoardMemberCount() {
    // 참여자 5명 중 3명이 후보 A 에 투표 → percentage 60, participantCount 5, votedCount 3
}

@Test
void tiedCandidatesAreBothWinnersAfterClose() {
    // 두 후보가 같은 표수 → winners 에 둘 다 포함
}

@Test
void deactivatedCandidateKeepsExistingVotesButRejectsNewOnes() {
    // 캐스팅 후 후보 비활성화 → 결과엔 남지만 새 캐스팅은 CANDIDATE_NOT_FOUND
}
```

- [ ] **Step 2: Run and verify RED**

- [ ] **Step 3: Implement `cast`/`getResult` and tally logic**

`cast`는 투표 존재 확인 → `boardMemberRepository.existsByBoardAndUser`로 멤버십 확인(`BoardErrorCode.NOT_A_MEMBER`) → `vote.isCastable()` 아니면 `VOTE_CLOSED` → `candidatePort.getCandidate`로 활성 후보 확인(`CANDIDATE_NOT_FOUND`) → 중복 확인(`DUPLICATE_CAST`) → 저장. `DataIntegrityViolationException`을 잡아 `DUPLICATE_CAST`로 변환하는 경쟁 상태 보호도 추가한다. 집계는 `candidatePort.getAllCandidates`로 후보 목록을 얻고, `voteCastRepository.findByVote`로 캐스팅을 모아 후보별로 그룹화한 뒤 `boardMemberRepository.countByBoard(board)`를 분모로 퍼센트를 계산한다. 동률 처리는 최대 득표수와 같은 후보를 모두 `winners`에 담는다(득표 0이면 `winners` 비움).

- [ ] **Step 4: Run and verify GREEN**

- [ ] **Step 5: Draft the commit and request approval**

```text
[feat] 투표 캐스팅과 득표 집계 구현
```

---

### Task 5: REST API — `VoteController`

**Files:**
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/vote/presentation/VoteController.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/vote/presentation/request/VoteCastRequest.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/vote/presentation/response/CandidateResponse.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/vote/presentation/response/VoteResponse.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/vote/presentation/response/ShareResultResponse.java`
- Modify: `backend/gol-room/src/main/java/com/softeer/golroom/vote/application/VoteService.java` (`getResultByShareCode` 추가)
- Modify: `backend/gol-room/src/main/java/com/softeer/golroom/vote/application/dto/VoteResult.java`, 신규 `ShareResult.java`
- Test: `backend/gol-room/src/test/java/com/softeer/golroom/vote/presentation/VoteIntegrationTest.java` (`IntegrationTestSupport` 상속, MockMvc)

**Interfaces:**
- Produces: `POST /api/boards/{code}/votes`, `POST /api/votes/{voteId}/casts`, `POST /api/votes/{voteId}/close`, `GET /api/votes/{voteId}`, `GET /api/votes/share/{shareCode}`

- [ ] **Step 1: Write the failing MockMvc scenario tests**

설계 문서 §9의 성공·실패 케이스를 시나리오 테스트로 옮긴다 (방장 생성 → 참여자 캐스팅 → 방장 마감 → 공유 코드로 비로그인 조회, 방장 아닌 사용자 403, 비참여자 403, 중복 캐스팅 409, 재투표 흐름). `me` 쿼리 파라미터로 사용자를 식별하는 기존 `UserIdentityIntegrationTest` 패턴을 그대로 쓴다.

- [ ] **Step 2: Run and verify RED**

- [ ] **Step 3: Implement controller, request/response DTOs, `getResultByShareCode`**

- [ ] **Step 4: Run and verify GREEN**

- [ ] **Step 5: Draft the commit and request approval**

```text
[feat] 투표 REST API 추가
```

---

### Task 6: SSE 실시간 전달

**Files:**
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/vote/presentation/sse/VoteRealtimeSender.java`
- Modify: `backend/gol-room/src/main/java/com/softeer/golroom/vote/presentation/VoteController.java` (`GET /api/votes/{voteId}/stream`)
- Modify: `backend/gol-room/src/main/java/com/softeer/golroom/vote/application/VoteService.java` (커밋 후 브로드캐스트 트리거)
- Test: `backend/gol-room/src/test/java/com/softeer/golroom/vote/presentation/VoteSseIntegrationTest.java`

**Interfaces:**
- Produces: `VoteRealtimeSender.subscribe(Long voteId): SseEmitter`, `VoteRealtimeSender.broadcast(Long voteId, VoteResponse snapshot): void`

- [ ] **Step 1: Write the failing SSE tests**

```java
@Test
void subscriberReceivesSnapshotAfterCast() throws Exception {
    // SseEmitter 구독 → 다른 스레드에서 cast 호출 → CountDownLatch 로 수신 확인
}

@Test
void subscriberReceivesFinalSnapshotWithShareCodeAfterClose() throws Exception {
    // ...
}
```

- [ ] **Step 2: Run and verify RED**

- [ ] **Step 3: Implement `VoteRealtimeSender`와 커밋 후 브로드캐스트**

`ConcurrentHashMap<Long, List<SseEmitter>>`로 구독자를 관리한다. `VoteService`의 `cast`/`close`는 `@TransactionalEventListener(phase = AFTER_COMMIT)`로 분리된 리스너를 거쳐 `broadcast`를 호출한다(같은 트랜잭션 안에서 직접 호출하지 않는다). emitter는 `onCompletion`/`onTimeout`/`onError`에서 목록에서 제거하고, 유휴 커넥션을 막기 위한 주기적 하트비트를 보낸다.

- [ ] **Step 4: Run and verify GREEN**

- [ ] **Step 5: Draft the commit and request approval**

```text
[feat] 투표 실시간 집계 SSE 전달 추가
```

---

### Task 7: `VoteStarted`/`VoteEnded` 이벤트 발행

**Files:**
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/vote/domain/event/VoteStarted.java`
- Create: `backend/gol-room/src/main/java/com/softeer/golroom/vote/domain/event/VoteEnded.java`
- Modify: `backend/gol-room/src/main/java/com/softeer/golroom/vote/application/VoteService.java`
- Test: `backend/gol-room/src/test/java/com/softeer/golroom/vote/application/VoteEventPublishingTest.java` (`@RecordApplicationEvents` 또는 `ApplicationEvents` 사용)

**Interfaces:**
- Produces: `VoteStarted(String eventId, Long roomId, Long voteId, Long actorId, String actorName, LocalDateTime occurredAt)`
- Produces: `VoteEnded(String eventId, Long roomId, Long voteId, Long actorId, String actorName, LocalDateTime occurredAt)`

- [ ] **Step 1: Write the failing event publishing tests**

```java
@Test
void createPublishesVoteStartedAfterCommit(ApplicationEvents events) {
    // create 호출 → events.stream(VoteStarted.class) 에 정확히 1건, roomId/voteId/actorId 검증
}

@Test
void closePublishesVoteEndedWithActor(ApplicationEvents events) {
    // ...
}
```

- [ ] **Step 2: Run and verify RED**

- [ ] **Step 3: Implement event records와 발행 지점**

`VoteService.create`/`close`가 성공 직후 `ApplicationEventPublisher.publishEvent`로 발행한다. `roomId`에는 `Board.id`를 담는다. chat-notification-design.md §8.1과 필드명·순서를 맞춘다.

- [ ] **Step 4: Run and verify GREEN**

- [ ] **Step 5: Draft the commit and request approval**

```text
[feat] 투표 시작·종료 이벤트 발행 추가
```

---

### Task 8: 전체 계약 회귀 테스트

**Files:**
- Create: `backend/gol-room/src/test/java/com/softeer/golroom/vote/presentation/VoteLifecycleIntegrationTest.java`

**Interfaces:**
- Produces: none (테스트 전용 Task)

- [ ] **Step 1: Write the end-to-end scenario test**

설계 문서 §15 완료 조건을 하나의 시나리오로 엮는다: 골룸방 생성(`BoardController`) → 참여(2인 이상) → 후보 등록(테스트 픽스처로 `CandidateRepository` 직접 저장) → 방장이 투표 생성 → 참여자들이 서로 다른 후보에 캐스팅(동률 포함) → 방장이 마감 → `shareCode`로 비로그인 조회 → 같은 골룸방에서 재투표 생성.

- [ ] **Step 2: Run and verify RED (아직 없는 조합이면) 또는 즉시 GREEN 확인**

Run: `cd backend/gol-room && ./gradlew test`

전체 스위트가 통과해야 한다.

- [ ] **Step 3: 실패하는 케이스가 있으면 원인 도메인으로 돌아가 수정**

- [ ] **Step 4: Run and verify GREEN**

- [ ] **Step 5: Draft the commit and request approval**

```text
[test] 투표 전체 흐름 회귀 테스트 추가
```

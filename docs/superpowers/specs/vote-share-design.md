# 골룸방 투표 및 결과 공유·예약 연결 설계

## 1. 문서 목적

이슈 #24(골룸방 투표 및 결과 공유·예약 연결 기능 구현)의 백엔드 구조를 정의한다.

Room(#12)은 `board` 패키지로 이미 구현되어 `main`에 머지되었다 (PR #25). 실제 엔티티 이름은 `Room`이 아니라 `Board`다. 이 문서도 이후 전부 `Board`로 통일한다. Candidate(#23)는 아직 구현되지 않았다.

프론트엔드는 이번 이슈 범위에서 제외한다. 이 문서는 프론트엔드가 연동할 REST·SSE 규약까지만 정의한다.

## 2. 범위

### 2.1 포함 범위

- 골룸장(`Board.owner`)의 투표 생성과 수동 마감
- 골룸방 참여자(`BoardMember`)의 후보별 복수 투표 (한 사람이 여러 후보에 각각 투표 가능)
- 후보별 득표수·득표율의 실시간 전달 (SSE)
- 후보별 투표자 확인
- 최다 득표 동률 시 공동 1위 처리
- 마감된 투표 결과의 공유 링크 발급과 비로그인 조회
- 최종 후보의 원본 예약 링크 노출
- 투표 마감 후 같은 골룸방에서 재투표(새 투표 생성) 허용
- Candidate 미구현 도메인과 연결할 최소 JPA adapter(`CandidateService`)
- `VoteStarted`/`VoteEnded` Spring 이벤트 발행 (chat-notification-design.md §6.5, §8.1 계약과 정합)
- 백엔드 단위·통합 테스트

### 2.2 제외 범위

- 골룸방 생성·참여·결제 수단 선택 자체의 구현 (#12, 이미 완료)
- 숙소 링크 파싱과 후보 카드 생성 (#23)
- 후보별 코멘트 (#20)
- 투표 마감 기한(deadline) 자체와 자동 종료 스케줄러 — 방장 수동 종료만 지원
- 실제 푸시(FCM 등) 발송 — 이벤트 발행 지점까지만 구현
- 인앱 알림 생성·저장·조회 (chat-notification 이슈의 책임)
- 프론트엔드 화면과 상태 관리 구현
- WebSocket/STOMP — 실시간 전달은 SSE로 충분한 단방향 통신만 필요

## 3. 확정 정책

### 3.1 투표 생성과 마감

- `Board.owner`만 투표를 생성하고 마감할 수 있다.
- 한 골룸방에는 동시에 `OPEN` 상태인 투표가 하나만 존재할 수 있다.
- 활성 후보가 하나도 없으면 투표를 생성할 수 없다.
- 투표에는 마감 기한(deadline) 개념이 없다. 방장이 명시적으로 종료를 호출해야만 마감된다.
- 마감된 투표가 있는 골룸방은 새 투표를 다시 열 수 있다 (재투표).

### 3.2 투표 행위

- `BoardMember`(골룸방 참여자)만 캐스팅·조회·구독할 수 있다. 참여하지 않은 식별된 사용자는 거부된다.
- 참여자는 같은 투표에서 여러 후보에 각각 투표할 수 있다.
- 같은 후보에 같은 사람이 중복 투표할 수 없다.
- 마감된 투표에는 투표할 수 없다.
- 투표 대상 후보는 해당 투표가 속한 골룸방의 활성(active) 후보여야 한다.
- 후보가 투표 진행 중 비활성화되어도 이미 쌓인 표는 유지된다. 다만 비활성화 이후 새 투표는 받지 않는다.
- 투표 취소(재투표 아님, 캐스팅 철회)는 지원하지 않는다.

### 3.3 집계와 결과

- 후보별 득표율(%)은 골룸방 전체 참여자 수를 분모로 계산한다. `BoardMemberRepository.countByBoard(board)`로 얻는 실제 참여 인원이며, `Board.headcount`(정원 상한)는 쓰지 않는다.
- 스냅샷에는 참여자 수(`participantCount`)와 이 투표에 한 번이라도 캐스팅한 사람 수(`votedCount`)를 함께 노출한다 (예: "투표자 3/5명").
- 최다 득표 후보가 여럿이면 모두 공동 1위로 반환한다. 득표가 하나도 없으면 1위는 없다.
- 마감 시 공유 코드(`shareCode`)를 발급한다.
- 공유 코드로 조회하는 결과는 로그인 없이 접근 가능하며 공동 1위 후보 전부의 원본 링크와 상세 정보를 포함한다.

### 3.4 실시간 전달

- 투표 상태 변화(캐스팅, 마감)는 SSE로 해당 투표를 구독 중인 클라이언트에 전체 스냅샷을 다시 전송한다.
- 이벤트 로그나 시퀀스 동기화는 두지 않는다. 재연결 시 REST로 현재 스냅샷을 다시 조회하면 충분하다.
- DB 커밋 전에는 SSE를 보내지 않는다. 전송 실패가 DB 상태에 영향을 주지 않는다.

### 3.5 알림 연동

- 투표 생성 시 `VoteStarted`, 마감 시 `VoteEnded` Spring 애플리케이션 이벤트를 커밋 후 발행한다.
- 이벤트 필드는 chat-notification-design.md §8.1과 동일하게 `eventId`, `roomId`(=`boardId`), `voteId`, `actorId`, `actorName`, `occurredAt`을 사용한다.
- 이번 이슈에서는 이벤트를 발행만 하고 수신·알림 생성·실제 발송은 구현하지 않는다.
- 이번 범위에는 자동(시스템) 마감이 없으므로 `VoteEnded`의 `actorId`/`actorName`은 항상 값이 있다.

## 4. 설계 원칙

### 4.1 Board와 Candidate 모두 구체 클래스로 직접 의존

Board는 이미 같은 모듈에 실제로 구현되어 있으므로 별도 추상화 없이 `BoardRepository`/`BoardMemberRepository`를 직접 의존한다. `User`를 다른 도메인이 `UserRepository`로 직접 참조하는 것과 같은 방식이다.

Candidate 도메인은 아직 없어서(`#23`) `infrastructure.candidate` 패키지에 최소 JPA 테이블(`candidates`)과 `CandidateService`를 임시로 둔다. 처음엔 `CandidatePort` 인터페이스로 감쌌지만, 구현체가 `CandidateService` 하나뿐이고 어디서도 다른 구현체로 교체되지 않아 인터페이스가 아무 역할도 하지 않는다는 게 드러나 걷어냈다 — chat-notification-design.md §4.1의 "구현체가 하나뿐인 것에는 Port를 두지 않는다"는 원칙(`RealtimeMessageSender`를 구체 클래스로 둔 것과 같은 이유)을 그대로 따른 것이다.

- `CandidateService`: 골룸방에 속한 후보 조회(활성만/전체/단건)를 제공하는 구체 클래스. mock이 아니라 **모든 프로파일(local·prod)에서 항상 활성화**되는 실제 Bean이다.
- `#23`이 Candidate 도메인을 완성하면 이 클래스 내부 구현(지금은 `CandidateRepository` 조회)만 실제 테이블 조회로 교체한다. 메서드 시그니처(`getActiveCandidates`/`getAllCandidates`/`getCandidate`)와 반환 타입(`CandidateInfo`)이 유지되면 `VoteService`는 손대지 않아도 된다 — 인터페이스가 없어도 "교체 가능성"은 메서드 시그니처 자체가 계약 역할을 하므로 유지된다.
- Board도 같은 이유로 Port를 두지 않는다: chat-notification-design.md의 mock-adapter 원칙은 "아직 없는 도메인"을 격리하기 위한 것이었는데, Board는 이제 실존하는 도메인이라 이 원칙이 적용되지 않는다.

### 4.2 DB를 기준 상태로 사용

- SSE는 빠른 전달 수단일 뿐이며 영속화와 원자적으로 묶지 않는다.
- 캐스팅·마감은 먼저 DB에 반영하고, 커밋 후 SSE 전송과 `VoteStarted`/`VoteEnded` 발행을 수행한다.
- SSE 전송 실패는 무시한다. 클라이언트는 재연결 시 REST 스냅샷으로 복구한다.

### 4.3 단일 인스턴스 MVP

- SSE 연결 정보는 인메모리 `Map<voteId, List<SseEmitter>>`로 관리한다.
- 다중 백엔드 인스턴스 지원은 이번 범위에서 다루지 않는다.

## 5. 전체 구조

```text
클라이언트
 ├─ POST /api/boards/{code}/votes       ─→ VoteService.create  ─→ MySQL(votes)
 ├─ POST /api/votes/{voteId}/casts      ─→ VoteService.cast    ─→ MySQL(vote_casts)
 ├─ POST /api/votes/{voteId}/close      ─→ VoteService.close   ─→ MySQL(votes)
 ├─ GET  /api/votes/{voteId}            ─→ 현재 스냅샷 조회 (REST)
 ├─ GET  /api/votes/{voteId}/stream     ─→ SseEmitter 구독
 └─ GET  /api/votes/share/{shareCode}   ─→ 비로그인 결과 조회

VoteService
 ├─ BoardRepository / BoardMemberRepository (방장·참여자 확인, 실제 참여자 수)
 ├─ CandidateService (후보 조회)
 ├─ UserRepository (투표자 닉네임)
 └─ 커밋 후:
     ├─ VoteRealtimeSender → 구독 중인 SseEmitter에 스냅샷 재전송
     └─ ApplicationEventPublisher → VoteStarted / VoteEnded
```

### 5.1 주요 컴포넌트

#### `VoteService`

- 생성·캐스팅·마감의 권한(방장)·참여자(멤버십)·상태 검증
- 득표 집계와 동률 처리 (참여자 수는 `BoardMemberRepository.countByBoard`)
- 공유 코드 발급과 공유 조회

#### `CandidateService`

- `getActiveCandidates(boardId)`, `getAllCandidates(boardId)`, `getCandidate(boardId, candidateId)`
- 인터페이스 없는 구체 클래스. 최소 `candidates` 테이블(`id`, `board_id`, `title`, `price`, `original_url`, `active`)을 조회한다.

#### `VoteRealtimeSender`

- 투표별 `SseEmitter` 등록·해제
- 상태 변화 시 해당 투표의 모든 emitter에 현재 스냅샷 전송
- 연결 유지를 위한 주기적 하트비트 전송

#### `VoteEventPublisher` 경유 이벤트

- `VoteStarted`, `VoteEnded` — `vote.domain.event` 패키지에 정의, chat-notification 쪽 리스너가 나중에 그대로 구독

## 6. 외부 도메인 연동 계약

Board는 실제 도메인이므로 계약이 필요 없다 (`BoardRepository`, `BoardMemberRepository`를 직접 사용). Candidate도 인터페이스 없이 아래 구체 클래스 하나로 접근한다.

### 6.1 `CandidateService` (`infrastructure.candidate` 패키지)

```java
public class CandidateService {
    List<CandidateInfo> getActiveCandidates(Long boardId);
    List<CandidateInfo> getAllCandidates(Long boardId);
    Optional<CandidateInfo> getCandidate(Long boardId, Long candidateId);
}

public record CandidateInfo(
        Long candidateId, Long boardId, String title,
        Integer price, String originalUrl, boolean active) {}
```

- `getActiveCandidates`는 투표 생성 가능 여부와 캐스팅 검증에 쓴다.
- `getAllCandidates`는 결과 집계에 쓴다 (비활성화된 후보의 기존 표도 보여줘야 하므로).

## 7. 데이터 모델

### 7.1 `Vote`

| 필드 | 설명 |
|---|---|
| `id` | 내부 PK |
| `board` | `Board`로의 `@ManyToOne` 연관 (`board_id` FK) |
| `status` | `OPEN`, `CLOSED` |
| `closedAt` | 마감 시각, 마감 전 `null` |
| `shareCode` | 공유 코드, 마감 전 `null`, 유니크 |
| `createdAt` / `updatedAt` | `BaseTimeEntity` |

`board`는 진짜 FK 연관이다. `Board`가 실제 테이블로 존재하므로 `BoardMember`가 `Board`·`User`를 참조하는 것과 같은 방식으로 둔다.

### 7.2 `VoteCast`

| 필드 | 설명 |
|---|---|
| `id` | 내부 PK |
| `vote` | `Vote`로의 `@ManyToOne` 연관 (`vote_id` FK) |
| `candidateId` | 후보 ID (Candidate는 임시 adapter 대상이라 순수 값으로 둔다, FK 아님) |
| `voter` | `User`로의 `@ManyToOne` 연관 (`voter_id` FK) |
| `createdAt` / `updatedAt` | `BaseTimeEntity` |

제약: `UNIQUE(vote_id, candidate_id, voter_id)`. 동시 요청으로 유니크 제약이 깨지면 `DataIntegrityViolationException`을 잡아 `DUPLICATE_CAST`로 변환한다.

### 7.3 `candidates` (adapter 전용 최소 테이블)

`#23`이 완성되면 대체되거나 컬럼이 확장될 임시 테이블이다. 투표 서비스는 이 테이블을 직접 참조하지 않고 `CandidateService`를 통해서만 접근한다.

| 테이블 | 컬럼 |
|---|---|
| `candidates` | `id`, `board_id`, `title`, `price`, `original_url`, `active` |

## 8. 이벤트

```text
VoteStarted
- eventId
- roomId        (= Board.id)
- voteId
- actorId       (방장 ID, Board.owner.id)
- actorName     (방장 닉네임)
- occurredAt

VoteEnded
- eventId
- roomId        (= Board.id)
- voteId
- actorId       (마감한 방장 ID, 이번 범위에서는 항상 존재)
- actorName
- occurredAt
```

`ApplicationEventPublisher`로 발행하며 `@TransactionalEventListener(phase = AFTER_COMMIT)`로 구독하도록 chat-notification 쪽에 안내한다. 이번 이슈에서는 리스너를 구현하지 않는다. chat-notification-design.md가 `roomId` 필드명을 이미 그렇게 정의해 두었으므로, 실제로는 `Board.id` 값을 넣더라도 필드명은 `roomId`를 그대로 쓴다.

## 9. REST API 규약

기존 `UserController`/`BoardController`와 동일하게 버전 프리픽스 없이 `/api`를 사용한다. 투표 생성은 `BoardController`처럼 초대 코드(`code`)로 골룸방을 특정한다.

### 9.1 투표 생성

```http
POST /api/boards/{code}/votes
```

- 요청 본문이 없다 (마감 기한 개념이 없으므로 별도 필드 없음).
- 성공: `201 Created`, 본문은 9.5의 투표 스냅샷.
- 실패: `404 BOARD_NOT_FOUND`, `403 NOT_HOST`, `409 VOTE_ALREADY_OPEN`, `400 NO_CANDIDATES`.

### 9.2 투표하기

```http
POST /api/votes/{voteId}/casts
Content-Type: application/json

{ "candidateId": 12 }
```

- 성공: `200 OK`, 갱신된 투표 스냅샷.
- 실패: `404 VOTE_NOT_FOUND`, `403 NOT_A_MEMBER`, `404 CANDIDATE_NOT_FOUND`, `409 VOTE_CLOSED`, `409 DUPLICATE_CAST`.

### 9.3 투표 마감

```http
POST /api/votes/{voteId}/close
```

- 성공: `200 OK`, 마감된 투표 스냅샷 (`shareCode`, `winners` 포함).
- 실패: `403 NOT_HOST`, `409 VOTE_CLOSED`(이미 마감).

### 9.4 현재 스냅샷 조회

```http
GET /api/votes/{voteId}
```

- 실패: `404 VOTE_NOT_FOUND`, `403 NOT_A_MEMBER`.
- SSE 최초 진입이나 재연결 시 클라이언트가 호출한다.

### 9.5 투표 스냅샷 응답

```json
{
  "voteId": 3,
  "boardId": 1,
  "status": "CLOSED",
  "closedAt": "2026-08-25T18:00:00",
  "shareCode": "3f9c...",
  "participantCount": 5,
  "votedCount": 5,
  "candidates": [
    {
      "candidateId": 12,
      "title": "라마다 앙코르 경주",
      "price": 156000,
      "originalUrl": "https://...",
      "voteCount": 5,
      "percentage": 100,
      "voters": ["김서현", "최화진", "노승억", "이은기", "정동헌"]
    }
  ],
  "winners": [ /* candidates 중 최다 득표, 동률이면 여럿 */ ]
}
```

### 9.6 공유 결과 조회 (비로그인)

```http
GET /api/votes/share/{shareCode}
```

```json
{
  "voteId": 3,
  "boardId": 1,
  "closedAt": "2026-08-25T18:00:00",
  "winners": [ /* candidates와 동일한 형태 */ ]
}
```

## 10. SSE 규약

```http
GET /api/votes/{voteId}/stream
Accept: text/event-stream
```

- 구독 시점에는 별도 초기 이벤트를 보내지 않는다. 클라이언트는 구독 전이나 직후 9.4 스냅샷을 REST로 한 번 조회해 초기 상태를 얻는다.
- 캐스팅·마감이 커밋될 때마다 `event: vote-snapshot` 이름으로 9.5와 같은 형태의 전체 스냅샷을 보낸다.
- 유휴 커넥션 종료를 막기 위해 주기적으로 하트비트 주석(`:heartbeat`)을 보낸다.
- 골룸방 참여자만 구독할 수 있다 (`@CurrentUser` + `BoardMember` 확인).

## 11. 권한과 보안

- 생성·마감은 `Board.owner`만 가능하다.
- 캐스팅·스냅샷 조회·SSE 구독은 해당 골룸방의 `BoardMember`만 가능하다. `BoardMemberRepository.existsByBoardAndUser`로 검증한다.
- 공유 코드 조회(9.6)는 의도적으로 비로그인이다.
- 로그에 투표자 개인 식별 정보를 과도하게 남기지 않는다.

## 12. 오류 처리

기존 `ProblemDetail` 형식을 사용한다. 골룸방 존재·멤버십 오류는 이미 있는 `BoardErrorCode`를 그대로 재사용하고, 투표 자체의 오류만 `VoteErrorCode`로 새로 정의한다.

| 오류 코드 | HTTP | 정의 위치 | 의미 |
|---|---:|---|---|
| `BOARD_NOT_FOUND` | 404 | `BoardErrorCode` (재사용) | 골룸방이 존재하지 않음 |
| `NOT_A_MEMBER` | 403 | `BoardErrorCode` (재사용) | 골룸방 참여자가 아닌 사용자의 요청 |
| `NOT_HOST` | 403 | `VoteErrorCode` (신규) | 방장이 아닌 사용자의 생성·마감 요청 |
| `VOTE_NOT_FOUND` | 404 | `VoteErrorCode` (신규) | 투표가 존재하지 않음 |
| `VOTE_ALREADY_OPEN` | 409 | `VoteErrorCode` (신규) | 이미 진행 중인 투표가 있음 |
| `NO_CANDIDATES` | 400 | `VoteErrorCode` (신규) | 활성 후보가 없어 투표를 열 수 없음 |
| `VOTE_CLOSED` | 409 | `VoteErrorCode` (신규) | 이미 마감된 투표에 대한 요청 |
| `CANDIDATE_NOT_FOUND` | 404 | `VoteErrorCode` (신규) | 투표 대상이 아니거나 비활성인 후보 |
| `DUPLICATE_CAST` | 409 | `VoteErrorCode` (신규) | 같은 후보에 대한 중복 투표 |

`BoardErrorCode`는 `board` 패키지가 이미 소유한 enum이며, 투표 도메인은 이를 그대로 던진다. 같은 의미의 오류를 새로 만들지 않는다.

## 13. 알려진 한계

- 동시에 같은 골룸방에서 투표를 두 번 열려는 극단적 경쟁 상태는 애플리케이션 레벨 검사로만 막는다. DB 유니크 제약으로는 막지 않는다.
- SSE는 단일 인스턴스 메모리 상태에 의존한다. 인스턴스가 여러 대가 되면 재설계가 필요하다.
- `candidates` adapter 테이블은 `#23` 완성 시 교체 대상이며, 그 사이 실제 데이터는 없다(테스트 픽스처로만 채운다. 관리자용 시드나 별도 개발용 등록 경로가 필요하면 후속 논의).

## 14. 테스트 전략

### 14.1 단위 테스트

- `Vote.isCastable()`: `OPEN`/`CLOSED` 상태별 동작
- `Vote.close()`: 상태 전이와 공유 코드 부여
- 득표율 계산: 참여자 수 기준 0표, 동률, 단독 1위, 참여자 수 0일 때 0%

### 14.2 통합 테스트 (MySQL Testcontainers)

- `Board.owner`만 생성·마감 가능, 아니면 403
- `BoardMember`가 아니면 캐스팅·스냅샷 조회·SSE 구독 모두 403
- 활성 후보 없으면 생성 실패
- 이미 열린 투표가 있으면 생성 실패, 마감 후에는 재투표 생성 가능
- 같은 후보 중복 투표 시 409
- 비활성 후보에는 투표 불가하지만 기존 표는 결과에 남음
- 마감 시 공유 코드 발급, 공유 코드로 비로그인 조회 가능
- 동률 시 공동 1위 응답
- `participantCount`가 `BoardMemberRepository.countByBoard` 실제 값과 일치, 재참여로 중복 집계되지 않음

### 14.3 SSE 테스트

- 구독 중 캐스팅이 발생하면 갱신된 스냅샷을 수신
- 구독 중 마감이 발생하면 `shareCode`와 `winners`가 포함된 스냅샷을 수신

## 15. 완료 조건

- 방장이 투표를 열고 마감할 수 있고, 그 외 사용자는 할 수 없다.
- 골룸방 참여자만 투표할 수 있고, 참여하지 않은 사용자는 캐스팅·조회·구독할 수 없다.
- 참여자가 여러 후보에 각각 투표할 수 있고, 같은 후보에는 중복 투표할 수 없다.
- 득표 현황이 SSE로 실시간 전달되고, 재연결 시 REST 스냅샷으로 복구된다.
- 마감 시 동률을 포함한 결과와 공유 코드가 생성된다.
- 공유 코드로 비로그인 사용자도 1위 후보의 원본 링크를 확인할 수 있다.
- 마감 후 같은 골룸방에서 새 투표(재투표)를 열 수 있다.
- `VoteStarted`/`VoteEnded` 이벤트가 발행되어, 이후 chat-notification 쪽 리스너가 코드 변경 없이 구독할 수 있다.
- `#23`이 완성되면 `CandidateService` 내부 구현만 교체해도 투표 도메인 코드는 바뀌지 않는다.

## 16. 향후 확장 기준

- `#23`이 Candidate 도메인을 제공하면 `CandidateService`의 내부 구현을 실제 테이블 조회로 교체한다.
- 마감 기한이 다시 필요해지면 `deadline` 필드와 자동 종료 스케줄러, `VoteEnded`의 시스템 종료(`actorId=null`) 분기를 추가한다.
- 다중 인스턴스가 필요해지면 SSE 인메모리 상태를 Redis pub/sub 등으로 교체한다.
- 실제 푸시가 필요해지면 chat-notification의 `NotificationCreated` 커밋 후 리스너에 위임한다.

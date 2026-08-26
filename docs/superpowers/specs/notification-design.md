# 참여·투표·숙소 등록 알림 실시간 제공 설계

## 1. 문서 목적

이슈 #29의 백엔드 구조를 정의한다. 골룸방에 새 참여자가 들어오거나, 숙소 후보가 등록되거나, 투표가 시작·종료될 때 관련 참여자에게 영구 알림을 만들고 SSE로 실시간 전달한다.

`docs/superpowers/specs/chat-notification-design.md`(로컬 전용 브랜치 `feat/local-chat-notification`에서 쓰인 이전 설계)가 채팅+알림을 함께, STOMP와 Room/User mock Port로 다뤘다. 이번 설계는 그 문서의 알림 관련 결정(§3.2 알림 정책, §7.3 데이터 모델, §11.4~11.6 REST API)을 계승하되 세 가지를 바꾼다.

- **채팅은 다루지 않는다.** 이번 이슈 범위가 아니다.
- **Board/User는 Port 없이 직접 의존한다.** `feat/local-chat-notification`이 갈라진 시점엔 Board가 없어 mock Port가 필요했지만, 지금은 `#25`가 머지되어 Board가 실제 도메인이다 (`vote-share-design.md` §4.1과 같은 판단).
- **실시간 전달은 STOMP가 아니라 SSE다.** 채팅이 빠지면서 클라이언트→서버 실시간 송신(SEND)이 필요 없어졌고, 서버→클라이언트 단방향 전달만 남았다. `VoteRealtimeSender`가 이미 이 패턴을 검증했다.

## 2. 범위

### 2.1 포함 범위

- 골룸방에 새 참여자가 들어오면 기존 참여자들에게 알림 생성 (`MEMBER_JOINED`)
- 숙소 후보가 등록되면 참여자들에게 알림 생성 (`CANDIDATE_ADDED`)
- 골룸장이 투표를 시작하면 참여자들에게 알림 생성 (`VOTE_STARTED`, 이미 발행 중인 `VoteStarted` 이벤트 구독)
- 투표가 종료되면 참여자들에게 알림 생성 (`VOTE_ENDED`, 이미 발행 중인 `VoteEnded` 이벤트 구독)
- 알림 목록 조회(커서 페이지), 미확인 개수 조회
- 개별·전체 알림 읽음 처리
- 알림 생성 시 SSE로 실시간 전달
- `BoardService.join()`에 `MemberJoined` 이벤트 발행 지점 추가 (이미 머지된 코드에 최소 추가)
- `CandidateService`에 저장 + `CandidateAdded` 이벤트 발행을 하는 최소 생성 메서드 추가 (REST 엔드포인트는 `#23`의 몫, 여기서는 만들지 않음)
- 백엔드 단위·통합 테스트

### 2.2 제외 범위

- 채팅 (텍스트 메시지, STOMP SEND/SUBSCRIBE, 삭제, 시퀀스 복구)
- 숙소 링크 파싱과 후보 카드 생성 자체 (`#23`) — 이번엔 알림을 걸 최소 생성 메서드만 추가
- 실제 외부 푸시(FCM 등) 발송 — 인앱 영구 알림 + SSE까지만
- 이벤트 발생자 재초대·탈퇴·강퇴에 따른 알림 회수
- 프론트엔드 화면과 상태 관리 구현
- WebSocket/STOMP

## 3. 확정 정책

### 3.1 알림 생성

- 알림은 사용자별로 DB에 영구 저장한다.
- 알림 종류는 `MEMBER_JOINED`, `CANDIDATE_ADDED`, `VOTE_STARTED`, `VOTE_ENDED` 네 가지뿐이다.
- 이벤트를 발생시킨 사용자는 자신의 이벤트 알림을 받지 않는다.
- 수신자는 발생 시점 그 골룸방의 `BoardMember` 전원에서 발생자를 제외한 목록이다.
- 알림 저장은 원본 이벤트(참여·후보 등록·투표 시작·종료) 트랜잭션과 분리된 새 트랜잭션에서 수행한다. 알림 저장 실패가 원본 트랜잭션을 롤백시키지 않는다.
- 같은 `eventId`로 알림 생성이 중복 호출되어도(재시도 등) 사용자당 알림은 하나만 남는다.

### 3.2 조회와 읽음 처리

- 알림은 개별 읽음과 전체 읽음을 지원한다.
- 읽음 처리는 멱등이다. 이미 읽은 알림을 다시 읽음 처리해도 성공한다.
- 다른 사용자의 알림은 조회하거나 변경할 수 없다.
- 완성된 알림 문구는 저장하지 않는다. 응답을 만들 때 `type`과 `actorName`으로 클라이언트가 구성한다.

### 3.3 실시간 전달

- 알림이 저장되면 커밋 후 SSE로 그 사용자의 활성 구독에 전송한다.
- SSE는 골룸 단위가 아니라 **사용자 단위**로 구독한다. 한 사용자가 여러 골룸방에 속해도 구독은 하나면 충분하다.
- 전송 실패는 무시한다. 실시간 수신을 놓쳐도 목록 조회로 복구된다.
- DB 커밋 전에는 SSE를 보내지 않는다.

## 4. 설계 원칙

### 4.1 Board·User는 직접 의존

`vote-share-design.md` §4.1과 동일한 판단이다. Board·User는 실제 도메인이므로 `BoardRepository`/`BoardMemberRepository`/`UserRepository`를 직접 의존한다. Port나 mock adapter를 두지 않는다.

### 4.2 원인 이벤트와 알림 생성을 분리

`chat-notification-design.md` §8.2의 구조를 그대로 쓴다.

1. 참여·후보 등록·투표 시작·종료를 처리하는 서비스가 자신의 트랜잭션 안에서 원인 이벤트(`MemberJoined`, `CandidateAdded`, `VoteStarted`, `VoteEnded`)를 발행한다.
2. `NotificationEventListener`가 `@TransactionalEventListener(phase = AFTER_COMMIT)`로 커밋된 이벤트만 받는다.
3. `NotificationCreator`가 `REQUIRES_NEW` 트랜잭션에서 수신자별 `Notification`을 저장한다.
4. 저장된 알림마다 `NotificationCreated`를 발행하고, 별도 리스너가 SSE로 전송한다.

`AFTER_COMMIT` 리스너와 `REQUIRES_NEW` 메서드는 서로 다른 Spring Bean에 둔다. 같은 객체 자기 호출로 트랜잭션 프록시가 우회되는 문제를 피하기 위함이다 (`VoteRealtimeSender`를 만들 때도 같은 이유로 `VoteService`와 분리했다).

### 4.3 SSE는 사용자 단위 인메모리 레지스트리

`VoteRealtimeSender`와 같은 패턴이다. `NotificationRealtimeSender`가 `Map<Long userId, List<SseEmitter>>`로 구독자를 관리하고, `AFTER_COMMIT`에서 브로드캐스트한다. 하트비트로 유휴 커넥션을 방지한다. 다중 인스턴스 지원은 다루지 않는다.

## 5. 전체 구조

```text
BoardService.join()          → 커밋 후 MemberJoined 발행
CandidateService.create()    → 커밋 후 CandidateAdded 발행
VoteService.create()/close() → 커밋 후 VoteStarted/VoteEnded 발행 (이미 구현됨)

NotificationEventListener (AFTER_COMMIT)
 └─ NotificationCreator (REQUIRES_NEW)
     ├─ BoardMemberRepository로 수신자 계산 (발생자 제외)
     ├─ Notification 저장 (건당 eventId+recipientId 유니크)
     └─ 저장 성공 건마다 NotificationCreated 발행
         └─ NotificationRealtimeSender.broadcast(recipientId, response)

클라이언트
 ├─ GET  /api/notifications                 ─→ 커서 페이지 목록
 ├─ GET  /api/notifications/unread-count    ─→ 미확인 개수
 ├─ PATCH /api/notifications/{id}/read      ─→ 개별 읽음
 ├─ PATCH /api/notifications/read-all       ─→ 전체 읽음
 └─ GET  /api/notifications/stream          ─→ SseEmitter 구독 (사용자 단위)
```

### 5.1 주요 컴포넌트

#### `NotificationService`

- 현재 사용자의 알림 목록 조회 (커서 페이지)
- 미확인 개수 조회
- 개별·전체 읽음 처리 (소유자 검증 포함)

#### `NotificationCreator`

- `BoardMemberRepository`로 발생 시점 활성 참여자 조회
- 발생자를 제외하고 수신자별 `Notification` 저장
- 같은 `eventId`로 이미 만들어진 알림은 다시 만들지 않음 (유니크 제약 + 사전 조회)
- 수신자별 `NotificationCreated` 이벤트 발행

#### `NotificationEventListener`

- `MemberJoined`/`CandidateAdded`/`VoteStarted`/`VoteEnded`를 커밋 후 수신
- `NotificationCreator` 호출

#### `NotificationRealtimeSender`

- 사용자별 `SseEmitter` 등록·해제
- `NotificationCreated` 커밋 후 수신해 해당 사용자의 모든 emitter에 전송
- 주기적 하트비트

## 6. 이벤트

```text
MemberJoined
- eventId, boardId, actorId, actorName, occurredAt

CandidateAdded
- eventId, boardId, candidateId, actorId, actorName, occurredAt

VoteStarted / VoteEnded  (이미 구현됨, vote.domain.event)
- eventId, roomId(=boardId), voteId, actorId, actorName, occurredAt

NotificationCreated
- notificationId, recipientId, boardId, type, actorId, actorName, voteId, candidateId, occurredAt
```

`MemberJoined`는 `board.domain.event` 패키지에, `CandidateAdded`는 `infrastructure.candidate` 패키지에 새로 정의한다. `NotificationCreated`는 `notification.domain.event` 패키지에 정의한다.

## 7. 데이터 모델

### 7.1 `Notification`

| 필드 | 설명 |
|---|---|
| `id` | 내부 PK |
| `recipientId` | 수신 사용자 ID |
| `boardId` | 대상 골룸방 ID |
| `actorId` | 이벤트 발생자 ID |
| `actorName` | 발생 당시 표시 이름 스냅샷 (`BoardMember.nickname` 기준) |
| `type` | `MEMBER_JOINED`, `CANDIDATE_ADDED`, `VOTE_STARTED`, `VOTE_ENDED` |
| `voteId` | 투표 알림인 경우의 투표 ID, 아니면 `null` |
| `candidateId` | 후보 알림인 경우의 후보 ID, 아니면 `null` |
| `eventId` | 원본 이벤트 UUID |
| `readAt` | 확인 시각, 미확인 시 `null` |
| `createdAt` / `updatedAt` | `BaseTimeEntity` |

제약과 인덱스:

- `UNIQUE(recipient_id, event_id)`
- `INDEX(recipient_id, created_at, id)`
- `INDEX(recipient_id, read_at)`

## 8. REST API 규약

버전 프리픽스 없이 `/api`를 쓴다.

### 8.1 알림 목록

```http
GET /api/notifications?cursor={cursor}&size=20
```

정렬은 `(createdAt, id)` 내림차순, `cursor`는 두 값을 서버가 불투명 문자열로 인코딩한다.

```json
{
  "notifications": [
    {
      "id": 81,
      "type": "VOTE_STARTED",
      "boardId": 12,
      "actorId": 7,
      "actorName": "민수",
      "voteId": 4,
      "candidateId": null,
      "read": false,
      "createdAt": "2026-08-25T13:20:00"
    }
  ],
  "nextCursor": "opaque-cursor",
  "hasMore": false
}
```

### 8.2 미확인 개수

```http
GET /api/notifications/unread-count
```

```json
{ "count": 3 }
```

### 8.3 개별·전체 읽음

```http
PATCH /api/notifications/{notificationId}/read
PATCH /api/notifications/read-all
```

- 성공 또는 이미 읽음: `204 No Content`
- 다른 사용자의 알림: `404 NOT_FOUND` (존재를 노출하지 않기 위해 403이 아니라 404)

### 8.4 SSE 구독

```http
GET /api/notifications/stream
Accept: text/event-stream
```

- `@CurrentUser` 필요.
- 커밋마다 `event: notification`으로 8.1의 알림 항목과 같은 형태를 보낸다.
- 유휴 커넥션 방지 하트비트.

## 9. 오류 처리

| 오류 코드 | HTTP | 의미 |
|---|---:|---|
| `NOTIFICATION_NOT_FOUND` | 404 | 존재하지 않거나 다른 사용자의 알림 |

그 외 권한 관련 오류는 없다. 알림 목록·미확인 개수·구독은 로그인한 사용자라면 누구나 자기 것만 조회하므로 별도 검증 오류가 없다.

## 10. 알려진 한계

- `BoardMemberRepository`로 수신자를 계산하는 시점과 실제 알림 저장 시점 사이에 누군가 탈퇴해도 이번 범위에서는 신경 쓰지 않는다 (탈퇴 기능 자체가 없다).
- SSE는 `VoteRealtimeSender`와 마찬가지로 단일 인스턴스 메모리 상태에 의존한다.
- `CandidateService.create()`는 REST로 노출되지 않아 `#23`이 실제 생성 흐름을 붙이기 전까지 알림 트리거가 테스트에서만 호출된다.

## 11. 테스트 전략

### 11.1 단위 테스트

- 수신자 계산: 발생자 제외, 활성 참여자만
- 같은 `eventId` 중복 처리 시 알림 하나만 생성
- 읽음 처리 멱등성

### 11.2 통합 테스트 (MySQL Testcontainers)

- 참여 시 기존 참여자에게만 알림 생성, 새 참여자 본인은 제외
- 후보 등록 시 등록자를 제외한 참여자에게 알림 생성
- 투표 시작·종료 시 방장/마감한 사람을 제외한 참여자에게 알림 생성
- 다른 사용자의 알림 조회·읽음 처리 시 404
- 커서 페이지네이션 동작
- 원본 트랜잭션 롤백 시 알림이 생성되지 않음
- 알림 저장 실패가 원본 트랜잭션 결과에 영향 없음

### 11.3 SSE 테스트

- 구독 중 알림이 생성되면 실시간 수신
- 다른 사용자에게는 전달되지 않음

## 12. 완료 조건

- 참여·후보 등록·투표 시작·종료마다 관련 참여자(발생자 제외)에게 알림이 생성된다.
- 알림 목록·미확인 개수·읽음 처리가 REST로 제공된다.
- 알림 생성이 SSE로 실시간 전달되고, 놓쳐도 목록 조회로 복구된다.
- 알림 저장 실패가 원본 기능(참여·후보 등록·투표)을 롤백시키지 않는다.
- `VoteStarted`/`VoteEnded`는 코드 변경 없이 그대로 구독한다.

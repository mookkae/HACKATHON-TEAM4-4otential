-- =============================================================================
--  골룸(gol-room) ERD 용 스키마
--  MySQL 8.4 / utf8mb4_0900_ai_ci
--
--  기준: 운영 중인 golroom 스키마를 SHOW CREATE TABLE 로 그대로 뜬 것.
--  차이점 두 가지 (ERD 에서 모든 관계가 선으로 보이게 하려는 의도적 변경):
--    1. 코드가 FK 없이 값으로만 들고 있던 참조 8개를 실제 FK 제약으로 승격했다.
--       → 아래 [논리 → 물리 승격] 주석이 붙은 제약들.
--       → 이 파일을 운영 DB 에 그대로 적용하면 도메인 간 결합이 생긴다. ERD 전용이다.
--    2. notifications.board_code 를 varchar(255) → varchar(12) 로 좁혔다.
--       boards.code 와 타입이 같아야 FK 를 걸 수 있다. (실 데이터도 12자다)
--
--  컬럼 순서는 Hibernate 가 만든 순서(알파벳순) 대신 읽기 좋은 논리 순서로 재배열했다.
--  타입·NULL 여부·유니크·인덱스는 실제 DB 와 100% 동일하다.
-- =============================================================================

-- 다시 임포트할 때만 주석을 푼다. 데이터가 전부 사라진다.
-- SET FOREIGN_KEY_CHECKS = 0;
-- DROP TABLE IF EXISTS notifications, comments, vote_casts, votes,
--                      room_candidate_amenities, room_candidates,
--                      board_members, board_payment_method, boards, users;
-- SET FOREIGN_KEY_CHECKS = 1;


-- =============================================================================
--  1. users — 사용자
--  회원가입도 로그인도 없다. 서버가 발급한 UUID 토큰 하나로 사람을 구분한다.
-- =============================================================================
CREATE TABLE users (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT 'PK',
    token       VARCHAR(36) NOT NULL                COMMENT '서버 발급 UUID. 이게 곧 신원이다',
    nickname    VARCHAR(10) NOT NULL                COMMENT '기본 닉네임. 방 안에서는 board_members.nickname 이 우선한다',
    created_at  DATETIME(6) NOT NULL,
    updated_at  DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT uk_users_token UNIQUE (token)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '사용자';


-- =============================================================================
--  2. boards — 골룸방
--  code 가 클라이언트에 노출되는 유일한 방 식별자다. 내부 PK 는 API 에 나가지 않는다.
--  start_date/end_date 는 TravelPeriod 임베디드이며, 숙소 조회 URL 이 이 값으로 만들어진다.
-- =============================================================================
CREATE TABLE boards (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT 'PK (내부 전용)',
    code        VARCHAR(12) NOT NULL                COMMENT '초대 코드. 혼동 문자를 뺀 32자 알파벳 12자리',
    name        VARCHAR(10) NOT NULL                COMMENT '방 이름',
    start_date  DATE        NOT NULL                COMMENT '여행 시작일 (체크인)',
    end_date    DATE        NOT NULL                COMMENT '여행 종료일 (체크아웃). 박 수 = end - start',
    headcount   INT         NOT NULL                COMMENT '정원',
    owner_id    BIGINT      NOT NULL                COMMENT '방장',
    created_at  DATETIME(6) NOT NULL,
    updated_at  DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT uk_boards_code UNIQUE (code),
    CONSTRAINT fk_boards_owner
        FOREIGN KEY (owner_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '골룸방';


-- =============================================================================
--  3. board_payment_method — 방 결제수단 (@ElementCollection, Set)
--  사람이 아니라 방에 딸린 값이다. 참여자가 고치면 방 전체에 반영된다.
-- =============================================================================
CREATE TABLE board_payment_method (
    board_id        BIGINT      NOT NULL,
    payment_method  VARCHAR(20) NOT NULL COMMENT 'KAKAO_PAY, NAVER_PAY, TOSS_PAY, KB_CARD, ... (13종)',

    PRIMARY KEY (board_id, payment_method),
    CONSTRAINT fk_board_payment_method_board
        FOREIGN KEY (board_id) REFERENCES boards (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '방 결제수단';


-- =============================================================================
--  4. board_members — 방 참여자 (users ↔ boards 다대다 해소)
--  닉네임이 사용자가 아니라 "참여"에 붙는다. 사용자에 붙이면 같은 닉네임이
--  이미 있는 방에는 영영 들어갈 수 없게 된다.
-- =============================================================================
CREATE TABLE board_members (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    board_id    BIGINT      NOT NULL,
    user_id     BIGINT      NOT NULL,
    nickname    VARCHAR(10) NOT NULL COMMENT '이 방에서만 쓰는 이름. 방 안에서 유일해야 한다',
    created_at  DATETIME(6) NOT NULL,
    updated_at  DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT uk_board_members_board_user     UNIQUE (board_id, user_id),
    CONSTRAINT uk_board_members_board_nickname UNIQUE (board_id, nickname),
    CONSTRAINT fk_board_members_board
        FOREIGN KEY (board_id) REFERENCES boards (id),
    CONSTRAINT fk_board_members_user
        FOREIGN KEY (user_id)  REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '방 참여자';


-- =============================================================================
--  5. room_candidates — 숙소 후보 카드
--  야놀자/여기어때/에어비앤비 링크를 붙여넣으면 파싱해서 만들어지는 카드.
--  방을 board_id 가 아니라 board_code(자연키)로 가리킨다 — 코드상 의도된 선택이다.
--  지워도 행을 남긴다(deleted). 표와 코멘트가 candidate_id 로만 후보를 가리켜서,
--  행이 사라지면 마감된 투표 결과와 남은 코멘트가 갈 곳을 잃는다.
-- =============================================================================
CREATE TABLE room_candidates (
    id                    BIGINT        NOT NULL AUTO_INCREMENT,
    board_code            VARCHAR(12)   NOT NULL     COMMENT '→ boards.code',
    platform              VARCHAR(20)   NOT NULL     COMMENT 'YANOLJA / YEOGI / AIRBNB',
    external_stay_id      VARCHAR(64)   NOT NULL     COMMENT '플랫폼 숙소 ID',
    external_room_id      VARCHAR(64)   NOT NULL     COMMENT '플랫폼 객실 ID',
    registrant_id         BIGINT        NOT NULL     COMMENT '등록자. 방장과 등록자만 삭제/복구할 수 있다',

    -- 표시 정보
    stay_name             VARCHAR(200)  NOT NULL     COMMENT '숙소명',
    room_name             VARCHAR(200)  NOT NULL     COMMENT '객실명',
    address               VARCHAR(300)  NULL,
    location_description  VARCHAR(200)  NULL,
    latitude              DOUBLE        NULL,
    longitude             DOUBLE        NULL,
    image_url             VARCHAR(500)  NULL,
    link_url              VARCHAR(1000) NOT NULL     COMMENT '조회에 쓴 URL. 복구 시 이걸 다시 읽는다',
    benefit               VARCHAR(200)  NULL         COMMENT '혜택 문구',

    -- RoomPrice (임베디드) — 총액만 저장한다. 방마다 박 수가 달라 1박 단가는 의미가 없다
    total_won             BIGINT        NULL         COMMENT '총액(원). 매진이면 NULL',
    original_won          BIGINT        NULL         COMMENT '정가. 할인 없으면 NULL',

    -- CheckInOut (임베디드) — 표시 문구와 비교용 시각을 함께 든다
    check_in_text         VARCHAR(60)   NULL         COMMENT '예: "오후 3:00~오후 8:00"',
    check_in_from         TIME          NULL,
    check_out_text        VARCHAR(60)   NULL,
    check_out_until       TIME          NULL,

    -- CancellationPolicy (임베디드)
    free_cancellation     BIT(1)        NOT NULL,
    cancel_policy_text    VARCHAR(200)  NULL,

    -- StayQuery (임베디드) — 이 카드의 가격이 어느 조회 기준으로 매겨졌는지.
    -- 방 설정이 바뀌면 여기와 달라지고, 그때 카드를 다시 읽어 온다.
    priced_check_in       DATE          NULL,
    priced_check_out      DATE          NULL,
    priced_guests         INT           NULL,

    -- 상태 (화면의 AVAILABLE/SOLD_OUT/DELETED 는 이 둘에서 파생된다)
    sold_out              BIT(1)        NOT NULL     COMMENT '플랫폼 재고',
    deleted               BIT(1)        NOT NULL     COMMENT 'soft delete. 우리가 지운 사실이 재고보다 우선한다',

    created_at            DATETIME(6)   NOT NULL     COMMENT '등록 시각. 복구해도 안 바뀐다',
    updated_at            DATETIME(6)   NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT uk_room_candidates_board_platform_room
        UNIQUE (board_code, platform, external_room_id),
    CONSTRAINT chk_room_candidates_platform
        CHECK (platform IN ('YANOLJA', 'YEOGI', 'AIRBNB')),

    -- [논리 → 물리 승격] 실제 코드에는 이 FK 가 없다 (도메인 경계를 넘지 않으려는 설계)
    CONSTRAINT fk_room_candidates_board
        FOREIGN KEY (board_code)    REFERENCES boards (code),
    CONSTRAINT fk_room_candidates_registrant
        FOREIGN KEY (registrant_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '숙소 후보 카드';


-- =============================================================================
--  6. room_candidate_amenities — 후보 편의시설 (@ElementCollection, List)
--  링크를 다시 부르지 않으면 되살릴 수 없어 카드에 남긴다.
-- =============================================================================
CREATE TABLE room_candidate_amenities (
    candidate_id  BIGINT      NOT NULL,
    amenity       VARCHAR(60) NOT NULL,

    KEY idx_room_candidate_amenities_candidate (candidate_id),
    CONSTRAINT fk_room_candidate_amenities_candidate
        FOREIGN KEY (candidate_id) REFERENCES room_candidates (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '후보 편의시설 (PK 없음 — 순서 없는 목록)';


-- =============================================================================
--  7. votes — 투표
--  한 방에 여러 번 열 수 있고, 열려 있는(OPEN) 투표는 하나뿐이다.
--  version 은 낙관적 락이 아니라 SSE 스냅샷 카운터다. SSE 는 순서·재전송을 보장하지
--  않아서, 클라이언트가 낡거나 중복된 알림을 받았을 때 재조회 필요 여부를 값싸게 판단한다.
-- =============================================================================
CREATE TABLE votes (
    id          BIGINT               NOT NULL AUTO_INCREMENT,
    board_id    BIGINT               NOT NULL,
    status      ENUM('OPEN','CLOSED') NOT NULL,
    closed_at   DATETIME(6)          NULL      COMMENT '마감 시각',
    share_code  VARCHAR(255)         NULL      COMMENT '마감 후 결과 공유 링크 코드',
    version     BIGINT               NOT NULL  COMMENT 'SSE 스냅샷 버전',
    created_at  DATETIME(6)          NOT NULL,
    updated_at  DATETIME(6)          NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT uk_votes_share_code UNIQUE (share_code),
    CONSTRAINT fk_votes_board
        FOREIGN KEY (board_id) REFERENCES boards (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '투표';


-- =============================================================================
--  8. vote_casts — 투표 표
--  한 사람이 여러 후보에 표를 던질 수 있다(복수 선택). 같은 후보에 두 번은 못 던진다.
-- =============================================================================
CREATE TABLE vote_casts (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    vote_id       BIGINT      NOT NULL,
    candidate_id  BIGINT      NOT NULL,
    voter_id      BIGINT      NOT NULL,
    created_at    DATETIME(6) NOT NULL,
    updated_at    DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT uk_vote_casts_vote_candidate_voter
        UNIQUE (vote_id, candidate_id, voter_id),
    CONSTRAINT fk_vote_casts_vote
        FOREIGN KEY (vote_id)  REFERENCES votes (id),
    CONSTRAINT fk_vote_casts_voter
        FOREIGN KEY (voter_id) REFERENCES users (id),

    -- [논리 → 물리 승격] 실제 코드에는 이 FK 가 없다
    CONSTRAINT fk_vote_casts_candidate
        FOREIGN KEY (candidate_id) REFERENCES room_candidates (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '투표 표';


-- =============================================================================
--  9. comments — 후보 코멘트
--  닉네임이 방마다 다르므로 작성자를 users 가 아니라 board_members 에 붙인다.
-- =============================================================================
CREATE TABLE comments (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    board_member_id  BIGINT       NOT NULL COMMENT '작성자 (users 가 아니다)',
    candidate_id     BIGINT       NOT NULL,
    content          VARCHAR(500) NOT NULL,
    created_at       DATETIME(6)  NOT NULL,
    updated_at       DATETIME(6)  NOT NULL,

    PRIMARY KEY (id),
    KEY idx_comments_candidate (candidate_id),
    CONSTRAINT fk_comments_writer
        FOREIGN KEY (board_member_id) REFERENCES board_members (id),

    -- [논리 → 물리 승격] 실제 코드에는 이 FK 가 없다
    CONSTRAINT fk_comments_candidate
        FOREIGN KEY (candidate_id) REFERENCES room_candidates (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '후보 코멘트';


-- =============================================================================
--  10. notifications — 알림
--  수신자별로 이벤트 1건씩 저장한다. (recipient_id, event_id) 유니크가 중복 발송을 막는다.
--  actor_name 은 이벤트 당시 이름을 박아 둔 스냅샷이다 — 나중에 닉네임이 바뀌어도
--  "OO님이 참여했어요" 문구는 그대로 남아야 한다.
-- =============================================================================
CREATE TABLE notifications (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    recipient_id  BIGINT       NOT NULL COMMENT '받는 사람',
    board_code    VARCHAR(12)  NOT NULL COMMENT '→ boards.code (실제 DB 는 varchar(255))',
    actor_id      BIGINT       NOT NULL COMMENT '행동한 사람',
    actor_name    VARCHAR(255) NOT NULL COMMENT '행동 당시 이름 스냅샷',
    type          ENUM('MEMBER_JOINED','CANDIDATE_ADDED','VOTE_STARTED','VOTE_ENDED') NOT NULL,
    vote_id       BIGINT       NULL     COMMENT 'VOTE_* 타입일 때만',
    candidate_id  BIGINT       NULL     COMMENT 'CANDIDATE_ADDED 일 때만',
    event_id      VARCHAR(255) NOT NULL COMMENT '이벤트 식별자. 중복 발송 차단용',
    read_at       DATETIME(6)  NULL     COMMENT 'NULL 이면 안 읽음',
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT uk_notifications_recipient_event UNIQUE (recipient_id, event_id),
    KEY idx_notifications_recipient_created_id (recipient_id, created_at, id),
    KEY idx_notifications_recipient_read_at    (recipient_id, read_at),

    -- [논리 → 물리 승격] 실제 코드에는 이 FK 들이 전부 없다
    CONSTRAINT fk_notifications_recipient
        FOREIGN KEY (recipient_id) REFERENCES users (id),
    CONSTRAINT fk_notifications_actor
        FOREIGN KEY (actor_id)     REFERENCES users (id),
    CONSTRAINT fk_notifications_board
        FOREIGN KEY (board_code)   REFERENCES boards (code),
    CONSTRAINT fk_notifications_vote
        FOREIGN KEY (vote_id)      REFERENCES votes (id),
    CONSTRAINT fk_notifications_candidate
        FOREIGN KEY (candidate_id) REFERENCES room_candidates (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci
  COMMENT = '알림';

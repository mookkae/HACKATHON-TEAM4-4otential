/*
 * 백엔드 응답 형태를 그대로 옮긴 타입이다.
 * 이전에는 설계 문서 기준의 넓은 타입을 썼는데, 서버가 주지 않는 값(1박/총액 기준, 세금 포함 여부,
 * 정원, 침대 구성, 혜택 목록)을 화면이 기대하다 빈칸으로만 보였다. 서버가 주는 것만 남긴다.
 *
 */

/** 서버가 아는 플랫폼. 링크 파서가 있는 것만 있다 */
export type Platform = "YANOLJA" | "YEOGI" | "AIRBNB";

/*
 * 출처를 글자가 아니라 브랜드로 읽히게 하려고 이름·심볼·색을 한 곳에 묶는다.
 * 여기어때와 에어비앤비 color 는 각 사 앱 아이콘에서 직접 뽑은 값이다.
 * 야놀자만 NOL 리브랜딩 이후의 파랑(#4154FF)이 아니라 예전 분홍을 쓴다.
 * 그 파랑은 골룸 보라와 계열이 겹쳐, 카드에서 출처가 아니라 우리 UI 처럼 읽힌다.
 * 라벨도 같은 이유로 야놀자다. 링크를 붙여넣는 사람이 아는 이름이 아직 NOL 이 아니다.
 * mark 는 공식 심볼을 받기 전 임시 파일이라, svg 만 갈아끼우면 컴포넌트는 건드리지 않아도 된다.
 */
export const PLATFORM_BRAND: Record<
  Platform,
  { label: string; mark: string; color: string }
> = {
  YANOLJA: { label: "야놀자", mark: "/brands/yanolja.svg", color: "#FF3478" },
  YEOGI: { label: "여기어때", mark: "/brands/yeogi.svg", color: "#FF2938" },
  AIRBNB: { label: "에어비앤비", mark: "/brands/airbnb.svg", color: "#FF5A5F" },
};

export const PLATFORM_LABEL: Record<Platform, string> = {
  YANOLJA: PLATFORM_BRAND.YANOLJA.label,
  YEOGI: PLATFORM_BRAND.YEOGI.label,
  AIRBNB: PLATFORM_BRAND.AIRBNB.label,
};

/** 서버 enum 과 이름이 같아야 그대로 실어 보낼 수 있다 */
export type PaymentMethod =
  | "KAKAO_PAY"
  | "NAVER_PAY"
  | "TOSS_PAY"
  | "KB_CARD"
  | "SHINHAN_CARD"
  | "HANA_CARD"
  | "HYUNDAI_CARD"
  | "BC_CARD"
  | "NH_CARD"
  | "WOORI_CARD"
  | "KAKAO_BANK_CARD"
  | "TOSS_BANK_CARD"
  | "K_BANK_CARD";

export const PAYMENT_LABEL: Record<PaymentMethod, string> = {
  KAKAO_PAY: "카카오페이",
  NAVER_PAY: "네이버페이",
  TOSS_PAY: "토스페이",
  KB_CARD: "KB Pay(국민)",
  SHINHAN_CARD: "신한(SOL페이)",
  HANA_CARD: "하나Pay",
  HYUNDAI_CARD: "현대",
  BC_CARD: "비씨(페이북)",
  NH_CARD: "농협(NH페이)",
  WOORI_CARD: "우리",
  KAKAO_BANK_CARD: "카카오뱅크",
  TOSS_BANK_CARD: "토스뱅크",
  K_BANK_CARD: "케이뱅크",
};

/** 간편결제와 카드는 고르는 기준이 달라 화면에서도 나눠 보여준다 */
export const PAYMENT_GROUPS: { label: string; methods: PaymentMethod[] }[] = [
  {
    label: "간편결제",
    methods: ["KAKAO_PAY", "NAVER_PAY", "TOSS_PAY"],
  },
  {
    label: "신용/체크카드",
    /* 카카오뱅크·토스뱅크·케이뱅크는 은행이 아니라 그 은행이 발급한 체크카드다 */
    methods: [
      "KB_CARD",
      "SHINHAN_CARD",
      "HANA_CARD",
      "HYUNDAI_CARD",
      "BC_CARD",
      "NH_CARD",
      "WOORI_CARD",
      "KAKAO_BANK_CARD",
      "TOSS_BANK_CARD",
      "K_BANK_CARD",
    ],
  },
];

/** 서버의 InviteCode.LENGTH 와 같아야 한다. 화면이 짧게 받으면 없는 방으로 이동한다 */
export const INVITE_CODE_LENGTH = 12;

export type Me = { id: number; nickname: string };

export type Member = { userId: number; nickname: string };

/*
 * 결제수단이 참여자별이 아니라 골룸방 하나에 붙는다.
 * 골룸장이 정해두고 골룸원이 이어서 고치는 방식이라 교집합을 구할 자리가 없다.
 */
export type Board = {
  code: string;
  name: string;
  startDate: string;
  endDate: string;
  nights: number;
  headcount: number;
  ownerId: number;
  paymentMethods: PaymentMethod[];
  members: Member[];
};

/** 참여 중인 방 목록에만 쓰는 축약형. 참여자와 결제수단은 담기지 않는다 */
export type BoardSummary = {
  code: string;
  name: string;
  startDate: string;
  endDate: string;
  headcount: number;
};

export type Registrant = { userId: number; nickname: string };

export type Availability = "AVAILABLE" | "SOLD_OUT" | "DELETED";

/** 서버가 내려주는 후보 카드 그대로 */
export type ServerCandidate = {
  id: number;
  platform: Platform;
  stayName: string;
  roomName: string;
  address: string | null;
  locationDescription: string | null;
  latitude: number | null;
  longitude: number | null;
  imageUrl: string | null;
  linkUrl: string;
  /** 비어 있으면 그 날짜에 예약이 불가능하다는 뜻이다. 0 원으로 그리면 안 된다 */
  totalWon: number | null;
  originalWon: number | null;
  discountRate: number | null;
  checkInText: string | null;
  checkInFrom: string | null;
  checkOutText: string | null;
  checkOutUntil: string | null;
  freeCancellation: boolean;
  cancelPolicy: string | null;
  /** 플랫폼이 주는 문구 그대로다. 야놀자는 46개, 에어비앤비는 12개처럼 개수가 크게 다르다 */
  amenities: string[];
  /** "8% 쿠폰 적용가" 같은 문구. 여기어때만 주고 없을 때가 더 많아 그 줄을 안 그리면 된다 */
  benefit: string | null;
  soldOut: boolean;
  /** 지워진 후보도 목록에 남는다. 던진 표와 남긴 코멘트가 사라지지 않게 하기 위해서다 */
  deleted: boolean;
  /** soldOut 과 deleted 에서 서버가 뽑아 주는 값. 카드를 어떻게 그릴지는 이것 하나로 정한다 */
  availability: Availability;
  /** 카드의 값이 지금 골룸방 설정이 아닌 날짜·인원으로 조회된 것이라는 뜻이다 */
  stale: boolean;
  registrant: Registrant;
  registeredAt: string;
  /**
   * 이 카드를 숙소 사이트에서 마지막으로 읽은 시각.
   * 다시 확인에 실패한 카드는 값과 함께 이 시각도 그대로라, 화면의 "3일 전 확인" 이 곧 실패 표시가 된다.
   * 서버가 이 필드를 내리기 전에는 오지 않으므로 없을 때는 registeredAt 으로 대신한다.
   */
  checkedAt?: string | null;
  /** 카드의 말풍선 숫자. 후보에 달린 코멘트 수다 */
  commentCount: number;
};

/** 화면이 쓰는 후보. 상세 화면의 주소에 실려 다니므로 id 를 문자열로 들고 다닌다 */
export type Candidate = Omit<ServerCandidate, "id"> & {
  id: string;
  serverId: number;
};

export type PreviewRoom = {
  externalRoomId: string;
  name: string;
  totalWon: number | null;
  originalWon: number | null;
  discountRate: number | null;
  checkInText: string | null;
  checkOutText: string | null;
  cancelPolicy: string | null;
  soldOut: boolean;
  imageUrl: string | null;
};

export type Preview = {
  platform: Platform;
  stayName: string;
  address: string | null;
  locationDescription: string | null;
  imageUrl: string | null;
  rooms: PreviewRoom[];
  /** 등록할 때 서버가 다시 읽어야 하므로 사용자가 넣은 원본 링크를 들고 다닌다 */
  sourceUrl: string;
};

/*
 * 후보별 댓글.
 * 내 것인지는 서버가 mine 으로 알려준다. 화면이 작성자 id 를 요청자와 비교하지 않는다 —
 * 같은 사람이 방마다 다른 닉네임을 쓰므로 이름으로도 가릴 수 없다.
 */
export type ServerComment = {
  id: number;
  nickname: string;
  content: string;
  createdAt: string;
  mine: boolean;
};

/** 알림 센터에 쌓이는 사건. 서버에 경로가 없어 이 브라우저에만 남는다 */
export type BoardEvent = {
  id: string;
  kind: "CANDIDATE_ADDED" | "COMMENT_ADDED" | "MEMBER_JOINED";
  actorName: string;
  target: string;
  createdAt: number;
};

export type VoteStatus = "OPEN" | "CLOSED";

/** 투표·결과 화면의 카드는 목록 화면과 같은 스키마인 ServerCandidate 를 그대로 품는다 */
export type VoteCandidate = {
  candidate: ServerCandidate;
  voteCount: number;
  percentage: number;
  voters: string[];
};

export type Vote = {
  voteId: number;
  boardId: number;
  status: VoteStatus;
  closedAt: string | null;
  shareCode: string | null;
  participantCount: number;
  votedCount: number;
  candidates: VoteCandidate[];
  winners: VoteCandidate[];
  version: number;
};

export type NotificationType =
  | "MEMBER_JOINED"
  | "CANDIDATE_ADDED"
  | "VOTE_STARTED"
  | "VOTE_ENDED";

/** 서버가 내려주는 알림 그대로. 후보·투표 이름은 안 담겨 있어 화면은 종류만으로 문구를 짓는다 */
export type Notification = {
  id: number;
  boardCode: string;
  actorId: number;
  actorName: string;
  type: NotificationType;
  voteId: number | null;
  candidateId: number | null;
  read: boolean;
  createdAt: string;
};

export type NotificationPage = {
  notifications: Notification[];
  nextCursor: string | null;
  hasMore: boolean;
};

export type UnreadCount = { count: number };

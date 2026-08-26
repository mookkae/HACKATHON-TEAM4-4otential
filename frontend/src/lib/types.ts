/*
 * 백엔드 응답 형태를 그대로 옮긴 타입이다.
 * 이전에는 설계 문서 기준의 넓은 타입을 썼는데, 서버가 주지 않는 값(1박/총액 기준, 세금 포함 여부,
 * 정원, 침대 구성, 혜택 목록)을 화면이 기대하다 빈칸으로만 보였다. 서버가 주는 것만 남긴다.
 *
 * 예외는 둘이다. MANUAL 플랫폼과 좋아요는 서버에 경로가 없고 브라우저 저장소로만 도는 목이라
 * 타입에는 남기되 서버로 보내지 않는다. local.ts 가 그 값을 관리한다.
 */

/** 서버가 아는 플랫폼. 링크 파서가 있는 것만 있다 */
export type Platform = "YANOLJA" | "YEOGI" | "AIRBNB";

/** 직접 입력은 서버에 저장되지 않는다. 이 브라우저에만 남는 목이다 */
export type CandidatePlatform = Platform | "MANUAL";

export const PLATFORM_LABEL: Record<CandidatePlatform, string> = {
  YANOLJA: "야놀자",
  YEOGI: "여기어때",
  AIRBNB: "에어비앤비",
  MANUAL: "직접 입력",
};

/** 서버 enum 과 이름이 같아야 그대로 실어 보낼 수 있다 */
export type PaymentMethod =
  | "NAVER_PAY"
  | "KAKAO_PAY"
  | "TOSS_PAY"
  | "NOL_MONEY"
  | "HYUNDAI_CARD"
  | "SHINHAN_CARD";

export const PAYMENT_LABEL: Record<PaymentMethod, string> = {
  NAVER_PAY: "네이버페이",
  KAKAO_PAY: "카카오페이",
  TOSS_PAY: "토스",
  NOL_MONEY: "NOL 머니",
  HYUNDAI_CARD: "현대카드",
  SHINHAN_CARD: "신한카드",
};

/** 간편결제와 카드는 고르는 기준이 달라 화면에서도 나눠 보여준다 */
export const PAYMENT_GROUPS: { label: string; methods: PaymentMethod[] }[] = [
  {
    label: "간편결제",
    methods: ["NAVER_PAY", "KAKAO_PAY", "TOSS_PAY", "NOL_MONEY"],
  },
  { label: "신용 · 체크카드", methods: ["HYUNDAI_CARD", "SHINHAN_CARD"] },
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
  registrant: Registrant;
  registeredAt: string;
  /** 카드의 말풍선 숫자. 후보에 달린 코멘트 수다 */
  commentCount: number;
};

/*
 * 화면이 쓰는 후보. 서버 후보와 직접 입력 후보를 같은 목록에 담기 위해 id 를 문자열로 통일한다.
 * 서버에서 온 것은 "12", 직접 입력한 것은 "manual:<uuid>" 다.
 */
export type Candidate = Omit<ServerCandidate, "id" | "platform"> & {
  id: string;
  platform: CandidatePlatform;
  /** 직접 입력 후보는 서버에 없으므로 null 이고, 삭제도 브라우저 저장소에서만 일어난다 */
  serverId: number | null;
  /** 좋아요는 서버에 경로가 없어 이 브라우저에만 남는다 */
  likedBy: number[];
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
 * 후보별 댓글. 서버에 경로가 있지만 후보 도메인과 아직 이어지지 않아(#39) 이 브라우저에만 남긴다.
 * 연동은 #20 이 담당한다.
 */
export type Comment = {
  id: string;
  authorId: number;
  authorName: string;
  text: string;
  createdAt: number;
};

/** 알림 센터에 쌓이는 사건. 서버에 경로가 없어 이 브라우저에만 남는다 */
export type BoardEvent = {
  id: string;
  kind: "CANDIDATE_ADDED" | "COMMENT_ADDED" | "MEMBER_JOINED";
  actorName: string;
  target: string;
  createdAt: number;
};

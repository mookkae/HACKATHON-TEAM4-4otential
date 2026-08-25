/*
 * 설계 문서 7절의 정규화 규칙을 그대로 옮긴 타입이다.
 * 목 데이터도 이 형태로 만들어, 실제 파서를 붙일 때 화면을 고치지 않아도 되게 한다.
 */

export type Platform = "yanolja" | "yeogi" | "agoda" | "airbnb" | "manual";

export const PLATFORM_LABEL: Record<Platform, string> = {
  yanolja: "야놀자",
  yeogi: "여기어때",
  agoda: "아고다",
  airbnb: "에어비앤비",
  manual: "직접 입력",
};

/** 1박 가격과 총액을 섞어 비교하면 결과가 사실과 달라진다. 어느 기준인지 항상 들고 다닌다 */
export type PriceBasis = "PER_NIGHT" | "TOTAL";

export type Price = {
  list: number | null;
  final: number;
  discountRate: number | null;
  currency: "KRW" | "USD";
  basis: PriceBasis;
  taxIncluded: boolean;
  feesIncluded: boolean;
  /** 통화가 KRW 가 아닐 때 담아두는 환율 스냅샷. 시간이 지나도 값이 흔들리지 않게 한다 */
  fxRate?: number;
};

/** 혜택 문구는 자유 텍스트라 완전히 구조화할 수 없다. 해석한 값과 원문을 함께 보관한다 */
export type Benefit = {
  condition: string;
  type: "POINT" | "DISCOUNT";
  value: number;
  rawText: string;
};

/** 불리언으로 줄이면 "무료취소 3일 전까지"와 "환불 불가"가 같은 값이 된다 */
export type Refundable = "FREE" | "PARTIAL" | "NO" | "UNKNOWN";

export type Cancellation = {
  refundable: Refundable;
  rawText: string;
};

/** 품절과 인원 초과는 다르다. 방은 남아 있는데 우리 조건에 맞지 않는 경우가 실제로 있다 */
export type AvailabilityStatus =
  | "AVAILABLE"
  | "SOLD_OUT"
  | "CAPACITY_EXCEEDED"
  | "UNKNOWN";

export type Availability = {
  status: AvailabilityStatus;
  rawText: string;
};

export type RoomOption = {
  id: string;
  name: string;
  amenities: string[];
  capacityBase: number;
  capacityMax: number;
  bedConfig: string;
  checkInTime: string;
  checkOutTime: string;
  price: Price;
  benefits: Benefit[];
  cancellation: Cancellation;
  availability: Availability;
};

export type ParsedProperty = {
  platform: Platform;
  sourceUrl: string;
  propertyName: string;
  area: string;
  rooms: RoomOption[];
};

export type Comment = {
  id: string;
  authorId: string;
  authorName: string;
  text: string;
  createdAt: number;
};

export type Candidate = {
  id: string;
  platform: Platform;
  sourceUrl: string;
  propertyName: string;
  area: string;
  room: RoomOption;
  registeredByName: string;
  registeredById: string;
  fetchedAt: number;
  /** 좋아요를 누른 참여자. 투표와 별개로 가벼운 반응을 남기는 자리다 */
  likedBy: string[];
  comments: Comment[];
};

export type Member = {
  id: string;
  name: string;
  joinedAt: number;
  /** 방 공동 결제수단을 구하려면 참여자별 선택을 방 안에 들고 있어야 한다 */
  paymentMethods: PaymentMethod[];
};

export type PaymentMethod =
  | "naverpay"
  | "kakaopay"
  | "toss"
  | "nolmoney"
  | "payco"
  | "hyundai"
  | "shinhan"
  | "kb"
  | "lotte"
  | "samsung";

export const PAYMENT_LABEL: Record<PaymentMethod, string> = {
  naverpay: "네이버페이",
  kakaopay: "카카오페이",
  toss: "토스",
  nolmoney: "NOL 머니",
  payco: "페이코",
  hyundai: "현대카드",
  shinhan: "신한카드",
  kb: "국민카드",
  lotte: "롯데카드",
  samsung: "삼성카드",
};

/** 간편결제와 카드는 고르는 기준이 달라 화면에서도 나눠 보여준다 */
export const PAYMENT_GROUPS: { label: string; methods: PaymentMethod[] }[] = [
  {
    label: "간편결제",
    methods: ["naverpay", "kakaopay", "toss", "nolmoney", "payco"],
  },
  {
    label: "신용 · 체크카드",
    methods: ["hyundai", "shinhan", "kb", "lotte", "samsung"],
  },
];

/** 알림 센터에 쌓이는 방 안의 사건. 폴링으로 목록을 다시 읽어 최신 상태를 반영한다 */
export type BoardEvent = {
  id: string;
  kind: "CANDIDATE_ADDED" | "COMMENT_ADDED" | "MEMBER_JOINED";
  actorName: string;
  target: string;
  createdAt: number;
};

export type Board = {
  code: string;
  name: string;
  startDate: string;
  endDate: string;
  headcount: number;
  ownerId: string;
  members: Member[];
  candidates: Candidate[];
  events: BoardEvent[];
  createdAt: number;
};

export type Me = {
  id: string;
  name: string;
  paymentMethods: PaymentMethod[];
};

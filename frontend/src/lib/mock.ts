import type { ParsedProperty, Platform, RoomOption } from "./types";

/*
 * 실제 파싱이 붙기 전까지 화면을 완성하기 위한 목 응답이다.
 * 정상 응답만 두면 예외 화면을 나중에 만들게 되고, 그때는 이미 늦다.
 * 그래서 방이 여러 개인 경우, 인원 초과로 담을 수 없는 방, 예약이 끝난 방,
 * 아예 불러오지 못하는 링크를 모두 포함한다.
 */

export class ParseFailedError extends Error {
  constructor(message: string) {
    super(message);
    this.name = "ParseFailedError";
  }
}

type ParsablePlatform = Exclude<Platform, "manual">;

function detectPlatform(url: string): ParsablePlatform | null {
  const host = url.toLowerCase();
  if (host.includes("yanolja")) return "yanolja";
  if (host.includes("goodchoice") || host.includes("yeogi")) return "yeogi";
  if (host.includes("agoda")) return "agoda";
  if (host.includes("airbnb")) return "airbnb";
  return null;
}

/** 타입만 고정해 주는 항등 함수. 픽스처를 쓰는 쪽에서 필드 누락을 바로 잡아준다 */
const defineRoom = (option: RoomOption): RoomOption => option;

/*
 * 야놀자는 링크에 방이 이미 지정돼 있어 방 선택 단계 없이 바로 후보가 된다.
 * 값은 실제 상세 페이지 카드에서 그대로 옮겼다.
 */
const YANOLJA: ParsedProperty = {
  platform: "yanolja",
  sourceUrl: "",
  propertyName: "신라스테이 경주",
  area: "경주시 신평동",
  rooms: [
    defineRoom({
      id: "yanolja-premium",
      name: "프리미엄",
      amenities: ["스타일러", "리빙룸", "욕조", "공기청정기"],
      capacityBase: 2,
      capacityMax: 2,
      bedConfig: "퀸 침대 1개",
      checkInTime: "16:00",
      checkOutTime: "12:00",
      price: {
        list: 200000,
        final: 120000,
        discountRate: 0.4,
        currency: "KRW",
        basis: "PER_NIGHT",
        taxIncluded: true,
        feesIncluded: true,
      },
      benefits: [
        {
          condition: "NOL 머니 결제",
          type: "POINT",
          value: 2400,
          rawText: "NOL 머니 결제 시 최대 2,400P 적립",
        },
      ],
      cancellation: { refundable: "NO", rawText: "취소 및 환불 불가" },
      availability: { status: "AVAILABLE", rawText: "예약 가능" },
    }),
  ],
};

const YEOGI: ParsedProperty = {
  platform: "yeogi",
  sourceUrl: "",
  propertyName: "경주 황리단길 호텔",
  area: "경주시 황남동",
  rooms: [
    defineRoom({
      id: "yeogi-standard",
      name: "스탠다드 트윈",
      amenities: ["무료 주차", "조식 가능"],
      capacityBase: 2,
      capacityMax: 3,
      bedConfig: "싱글 침대 2개",
      checkInTime: "15:00",
      checkOutTime: "11:00",
      price: {
        list: 130000,
        final: 98000,
        discountRate: 0.24,
        currency: "KRW",
        basis: "PER_NIGHT",
        taxIncluded: true,
        feesIncluded: true,
      },
      benefits: [
        {
          condition: "카카오페이 결제",
          type: "DISCOUNT",
          value: 5000,
          rawText: "카카오페이 결제 시 5,000원 즉시 할인",
        },
      ],
      cancellation: {
        refundable: "FREE",
        rawText: "체크인 3일 전까지 무료 취소",
      },
      availability: { status: "AVAILABLE", rawText: "예약 가능" },
    }),
    defineRoom({
      id: "yeogi-deluxe",
      name: "디럭스 더블",
      amenities: ["시티뷰", "욕조"],
      capacityBase: 2,
      capacityMax: 2,
      bedConfig: "더블 침대 1개",
      checkInTime: "15:00",
      checkOutTime: "11:00",
      price: {
        list: null,
        final: 142000,
        discountRate: null,
        currency: "KRW",
        basis: "PER_NIGHT",
        taxIncluded: true,
        feesIncluded: true,
      },
      benefits: [],
      cancellation: {
        refundable: "PARTIAL",
        rawText: "체크인 1일 전까지 50% 환불",
      },
      availability: { status: "AVAILABLE", rawText: "예약 가능" },
    }),
    defineRoom({
      id: "yeogi-family",
      name: "패밀리 스위트",
      amenities: ["주방", "세탁기"],
      capacityBase: 4,
      capacityMax: 4,
      bedConfig: "퀸 침대 2개",
      checkInTime: "15:00",
      checkOutTime: "11:00",
      price: {
        list: null,
        final: 210000,
        discountRate: null,
        currency: "KRW",
        basis: "PER_NIGHT",
        taxIncluded: true,
        feesIncluded: true,
      },
      benefits: [],
      cancellation: { refundable: "NO", rawText: "취소 및 환불 불가" },
      availability: { status: "SOLD_OUT", rawText: "예약 마감" },
    }),
  ],
};

const AGODA: ParsedProperty = {
  platform: "agoda",
  sourceUrl: "",
  propertyName: "코모도 호텔 경주",
  area: "경주시 보문로",
  rooms: [
    defineRoom({
      id: "agoda-twin",
      name: "슈페리어 트윈",
      amenities: ["조식 불포함", "무료 와이파이"],
      capacityBase: 2,
      capacityMax: 2,
      bedConfig: "싱글 침대 2개",
      checkInTime: "15:00",
      checkOutTime: "11:00",
      // 아고다는 세금과 봉사료를 따로 표기하는 경우가 많아 표시가가 실제 결제액보다 낮다
      price: {
        list: null,
        final: 104000,
        discountRate: null,
        currency: "KRW",
        basis: "PER_NIGHT",
        taxIncluded: false,
        feesIncluded: true,
      },
      benefits: [],
      cancellation: {
        refundable: "FREE",
        rawText: "체크인 2일 전까지 무료 취소",
      },
      availability: { status: "AVAILABLE", rawText: "예약 가능" },
    }),
    defineRoom({
      id: "agoda-suite",
      name: "이그제큐티브 스위트",
      amenities: ["라운지 이용", "조식 2인"],
      capacityBase: 2,
      capacityMax: 3,
      bedConfig: "킹 침대 1개",
      checkInTime: "15:00",
      checkOutTime: "11:00",
      // 해외 결제 통화로 잡히는 경우를 남겨둔다. 환율 스냅샷을 함께 저장한다
      price: {
        list: null,
        final: 132,
        discountRate: null,
        currency: "USD",
        basis: "PER_NIGHT",
        taxIncluded: false,
        feesIncluded: true,
        fxRate: 1380,
      },
      benefits: [],
      cancellation: { refundable: "UNKNOWN", rawText: "취소 조건 문의 필요" },
      availability: { status: "AVAILABLE", rawText: "예약 가능" },
    }),
    defineRoom({
      id: "agoda-single",
      name: "스탠다드 싱글",
      amenities: ["조식 불포함"],
      capacityBase: 1,
      capacityMax: 1,
      bedConfig: "싱글 침대 1개",
      checkInTime: "15:00",
      checkOutTime: "11:00",
      price: {
        list: null,
        final: 78000,
        discountRate: null,
        currency: "KRW",
        basis: "PER_NIGHT",
        taxIncluded: false,
        feesIncluded: true,
      },
      benefits: [],
      cancellation: { refundable: "NO", rawText: "환불 불가 요금" },
      availability: { status: "CAPACITY_EXCEEDED", rawText: "최대 인원 초과" },
    }),
  ],
};

const AIRBNB: ParsedProperty = {
  platform: "airbnb",
  sourceUrl: "",
  propertyName: "황리단길 한옥 전체",
  area: "경주시 포석로",
  rooms: [
    defineRoom({
      id: "airbnb-hanok",
      name: "한옥 전체 · 방 2개",
      amenities: ["주방", "마당", "세탁기"],
      capacityBase: 4,
      capacityMax: 6,
      bedConfig: "퀸 침대 1개, 요 2채",
      checkInTime: "16:00",
      checkOutTime: "11:00",
      // 청소비와 서비스 수수료가 1박 표시가에 들어있지 않다. 총액 환산 없이 비교하면 항상 싸 보인다
      price: {
        list: null,
        final: 152000,
        discountRate: null,
        currency: "KRW",
        basis: "PER_NIGHT",
        taxIncluded: true,
        feesIncluded: false,
      },
      benefits: [],
      cancellation: {
        refundable: "PARTIAL",
        rawText: "체크인 7일 전까지 50% 환불",
      },
      availability: { status: "AVAILABLE", rawText: "예약 가능" },
    }),
    defineRoom({
      id: "airbnb-annex",
      name: "별채 · 방 1개",
      amenities: ["툇마루", "간이주방"],
      capacityBase: 2,
      capacityMax: 2,
      bedConfig: "더블 침대 1개",
      checkInTime: "16:00",
      checkOutTime: "11:00",
      price: {
        list: null,
        final: 96000,
        discountRate: null,
        currency: "KRW",
        basis: "PER_NIGHT",
        taxIncluded: true,
        feesIncluded: false,
      },
      benefits: [],
      cancellation: {
        refundable: "PARTIAL",
        rawText: "체크인 7일 전까지 50% 환불",
      },
      availability: { status: "AVAILABLE", rawText: "예약 가능" },
    }),
  ],
};

const FIXTURES: Record<ParsablePlatform, ParsedProperty> = {
  yanolja: YANOLJA,
  yeogi: YEOGI,
  agoda: AGODA,
  airbnb: AIRBNB,
};

/**
 * 링크를 파싱한 결과를 돌려준다. 아직 아무것도 저장하지 않는다.
 * 사용자가 방을 고르는 동안 저장되는 것이 없어야 취소가 자연스럽다.
 */
export async function parseLink(url: string): Promise<ParsedProperty> {
  await new Promise((resolve) => setTimeout(resolve, 900));

  const trimmed = url.trim();
  if (!/^https?:\/\//.test(trimmed)) {
    throw new ParseFailedError("링크 형식이 아니에요");
  }

  const platform = detectPlatform(trimmed);
  if (!platform) {
    throw new ParseFailedError("아직 지원하지 않는 사이트예요");
  }

  const fixture = FIXTURES[platform];
  return { ...fixture, sourceUrl: trimmed };
}

/** 링크 입력 화면에서 예시로 보여주는 값. 시연 중 타이핑을 줄인다 */
export const SAMPLE_LINKS: { platform: Platform; url: string }[] = [
  { platform: "yanolja", url: "https://www.yanolja.com/hotel/3001234" },
  { platform: "yeogi", url: "https://www.goodchoice.kr/product/detail/54321" },
  { platform: "agoda", url: "https://www.agoda.com/ko-kr/komodo-gyeongju" },
  { platform: "airbnb", url: "https://www.airbnb.co.kr/rooms/987654" },
];

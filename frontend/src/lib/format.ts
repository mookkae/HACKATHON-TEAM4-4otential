import type {
  Availability,
  Cancellation,
  Price,
  Refundable,
} from "./types";

/** 여행 일정에서 숙박 일수를 구한다. 총액 환산의 기준이 된다 */
export function nightsBetween(startDate: string, endDate: string): number {
  const start = new Date(`${startDate}T00:00:00`);
  const end = new Date(`${endDate}T00:00:00`);
  const diff = Math.round(
    (end.getTime() - start.getTime()) / (1000 * 60 * 60 * 24),
  );
  return diff > 0 ? diff : 1;
}

/**
 * 표시가를 그대로 나열하면 1박 표기와 총액 표기가 섞여 비교가 성립하지 않는다.
 * 비교에 쓰는 값은 항상 이 함수를 통과시킨다.
 */
export function totalKrw(price: Price, nights: number): number {
  const perStay =
    price.basis === "PER_NIGHT" ? price.final * nights : price.final;
  if (price.currency === "KRW") return Math.round(perStay);
  return Math.round(perStay * (price.fxRate ?? 1));
}

export function formatKrw(value: number): string {
  return `${value.toLocaleString("ko-KR")}원`;
}

/** 카드에 가격만 쓰면 사용자가 잘못된 비교를 한다. 무엇이 포함된 값인지 함께 적는다 */
export function priceBasisLabel(price: Price): string {
  const parts: string[] = [];
  parts.push(price.basis === "PER_NIGHT" ? "1박 기준" : "총액");
  parts.push(price.taxIncluded ? "세금 포함" : "세금 별도");
  parts.push(price.feesIncluded ? "수수료 포함" : "수수료 별도");
  if (price.currency !== "KRW") parts.push(`${price.currency} 환산`);
  return parts.join(" · ");
}

const REFUNDABLE_LABEL: Record<Refundable, string> = {
  FREE: "무료 취소",
  PARTIAL: "부분 환불",
  NO: "환불 불가",
  UNKNOWN: "취소 조건 확인 필요",
};

export function cancellationLabel(cancellation: Cancellation): string {
  return REFUNDABLE_LABEL[cancellation.refundable];
}

export function isBlocked(availability: Availability): boolean {
  return availability.status !== "AVAILABLE";
}

/**
 * 결제수단 반영 금액은 추정값이다. 혜택 문구가 자유 텍스트라 정확도를 보장할 수 없어
 * 단순 차감까지만 하고, 원문은 카드에 그대로 노출한다.
 */
export function estimateWithBenefits(
  total: number,
  benefits: { type: "POINT" | "DISCOUNT"; value: number }[],
  enabled: boolean,
): { amount: number; discounted: number } {
  if (!enabled) return { amount: total, discounted: 0 };
  const discounted = benefits.reduce((sum, benefit) => sum + benefit.value, 0);
  return { amount: Math.max(total - discounted, 0), discounted };
}

export function formatRange(startDate: string, endDate: string): string {
  const start = new Date(`${startDate}T00:00:00`);
  const end = new Date(`${endDate}T00:00:00`);
  const format = (date: Date) => `${date.getMonth() + 1}월 ${date.getDate()}일`;
  return `${format(start)} – ${format(end)}`;
}

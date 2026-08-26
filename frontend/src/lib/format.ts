import type { Availability } from "./types";

/** 여행 일정에서 숙박 일수를 구한다. 서버가 nights 를 주지 않는 화면에서만 쓴다 */
export function nightsBetween(startDate: string, endDate: string): number {
  const start = new Date(`${startDate}T00:00:00`);
  const end = new Date(`${endDate}T00:00:00`);
  const diff = Math.round(
    (end.getTime() - start.getTime()) / (1000 * 60 * 60 * 24),
  );
  return diff > 0 ? diff : 1;
}

export function formatKrw(value: number): string {
  return `${value.toLocaleString("ko-KR")}원`;
}

/*
 * 서버의 totalWon 은 이미 골룸방 날짜로 조회한 총액이다. 화면이 박 수를 다시 곱하면 안 된다.
 * 값이 비어 있으면 파싱 실패가 아니라 그 날짜에 예약이 불가능하다는 뜻이라, 0 원으로 그리지 않는다.
 */
export function priceLabel(price: number | null): string | null {
  return price === null ? null : formatKrw(price);
}

/*
 * 카드를 어떻게 그릴지 정하는 한 곳.
 *
 * 예약할 수 없다는 사실 하나로 뭉치면 사용자가 다음에 할 일을 알 수 없다.
 * 지워진 것은 되살릴 수 있고, 매진은 다시 열렸을 수 있으니 링크를 열어 볼 만하고,
 * 값을 못 읽은 것은 우리 쪽 문제라 직접 확인해야 한다. 셋이 다른 안내를 받아야 한다.
 */
export type CandidateState = "OPEN" | "DELETED" | "SOLD_OUT" | "PRICE_UNKNOWN";

export function candidateState(room: {
  totalWon: number | null;
  availability?: Availability;
  soldOut: boolean;
}): CandidateState {
  /* 직접 입력 후보에는 서버가 매긴 상태가 없다 */
  const availability =
    room.availability ?? (room.soldOut ? "SOLD_OUT" : "AVAILABLE");

  if (availability === "DELETED") return "DELETED";
  if (availability === "SOLD_OUT") return "SOLD_OUT";
  if (room.totalWon === null) return "PRICE_UNKNOWN";
  return "OPEN";
}

/** 목록에서 뒤로 물러나게 그릴지 */
export function isDimmed(state: CandidateState): boolean {
  return state !== "OPEN";
}

/*
 * 매진은 등록한 시점에 읽은 값이라 지금은 다시 열렸을 수 있다.
 * 그래서 "예약할 수 없다" 가 아니라 그때 마감이었다고만 적는다.
 */
export const STATE_NOTICE: Record<CandidateState, string | null> = {
  OPEN: null,
  DELETED: "지워진 숙소입니다",
  SOLD_OUT: "예약 마감된 숙소입니다",
  PRICE_UNKNOWN: "이 날짜의 가격을 불러오지 못했어요",
};

/*
 * 취소정책 문구는 야놀자만 원문이 없어 서버가 무료취소 여부에서 만들어 준다.
 * 그래도 비어 오는 경우가 있어 화면에서 한 번 더 받는다 — 빈 줄은 "취소 불가"처럼 읽힌다.
 */
export function cancelLabel(room: {
  cancelPolicy: string | null;
  /** 미리보기 응답에는 없는 값이다. 후보 카드에만 실려 온다 */
  freeCancellation?: boolean;
}): string {
  if (room.cancelPolicy && room.cancelPolicy.trim().length > 0) {
    return room.cancelPolicy;
  }
  return room.freeCancellation ? "무료취소 가능" : "무료취소 불가";
}

/** 체크인/아웃 줄. 둘 중 하나만 와도 그 값만 보여준다 */
export function stayTimeLabel(room: {
  checkInText: string | null;
  checkOutText: string | null;
}): string | null {
  const parts = [
    room.checkInText ? `체크인 ${room.checkInText}` : null,
    room.checkOutText ? `체크아웃 ${room.checkOutText}` : null,
  ].filter((part): part is string => part !== null);
  return parts.length > 0 ? parts.join(" · ") : null;
}

export function formatRange(startDate: string, endDate: string): string {
  const start = new Date(`${startDate}T00:00:00`);
  const end = new Date(`${endDate}T00:00:00`);
  const format = (date: Date) => `${date.getMonth() + 1}월 ${date.getDate()}일`;
  return `${format(start)} – ${format(end)}`;
}

/**
 * 새로고침이 다시 열릴 때까지 남은 시간.
 *
 * 올림하지 않는다. 도장 직후 남은 시간은 한 시간을 몇 밀리초 넘겨 61분으로 보인다.
 * 초를 세면 화면이 1초마다 다시 그려져야 한다.
 */
export function formatRemaining(
  isoDateTime: string,
  now: number = Date.now(),
): string {
  const target = new Date(isoDateTime).getTime();
  if (Number.isNaN(target)) return "";
  const minutes = Math.floor((target - now) / 60000);
  if (minutes <= 0) return "잠시 뒤";
  if (minutes < 60) return `${minutes}분 뒤`;
  return `${Math.floor(minutes / 60)}시간 뒤`;
}

/** Figma 카드의 "최화진 등록 · 방금 전" 자리 */
export function formatSince(isoDateTime: string): string {
  const then = new Date(isoDateTime).getTime();
  if (Number.isNaN(then)) return "";
  const minutes = Math.floor((Date.now() - then) / 60000);
  if (minutes < 1) return "방금 전";
  if (minutes < 60) return `${minutes}분 전`;
  const hours = Math.floor(minutes / 60);
  if (hours < 24) return `${hours}시간 전`;
  return `${Math.floor(hours / 24)}일 전`;
}

"use client";

import { useSyncExternalStore } from "react";

/*
 * 서버 렌더에는 없고 브라우저에만 있는 값(현재 주소, 오늘 날짜)을 읽는다.
 * effect 로 setState 하면 마운트 직후 한 번 더 렌더되고 lint 도 막는다.
 * 값이 바뀌지 않으므로 구독은 비워 두고 스냅샷만 돌려준다.
 */
const noSubscribe = () => () => {};

export function useClientValue<T>(get: () => T, serverFallback: T): T {
  return useSyncExternalStore(noSubscribe, get, () => serverFallback);
}

export function useOrigin(): string {
  return useClientValue(() => window.location.origin, "");
}

/** offsetDays 만큼 지난 날짜를 YYYY-MM-DD 로 돌려준다 */
export function useDateFromToday(offsetDays: number): string {
  return useClientValue(() => {
    const date = new Date();
    date.setDate(date.getDate() + offsetDays);
    const month = `${date.getMonth() + 1}`.padStart(2, "0");
    const day = `${date.getDate()}`.padStart(2, "0");
    return `${date.getFullYear()}-${month}-${day}`;
  }, "");
}

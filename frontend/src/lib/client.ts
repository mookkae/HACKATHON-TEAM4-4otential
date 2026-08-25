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

/*
 * 창 높이를 구독한다. 기기 프레임을 화면에 맞춰 줄일 때 쓴다.
 * 값이 바뀌므로 useClientValue 와 달리 실제로 구독해야 한다 — 창을 줄이면 따라 줄어야 한다.
 */
function subscribeResize(callback: () => void) {
  window.addEventListener("resize", callback);
  return () => window.removeEventListener("resize", callback);
}

export function useViewportHeight(serverFallback: number): number {
  return useSyncExternalStore(
    subscribeResize,
    () => window.innerHeight,
    () => serverFallback,
  );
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

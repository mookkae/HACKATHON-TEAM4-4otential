"use client";

import { useCallback, useEffect, useState } from "react";

/*
 * 숙소는 야놀자·에어비앤비 앱에서 고르고 링크를 복사해 온다.
 * 인증번호가 문자로 오면 키보드가 알아서 채워주듯, 돌아왔을 때 복사한 링크가 바로 잡히게 한다.
 *
 * 플랫폼이 갈린다.
 * - 안드로이드 크롬: clipboard-read 권한을 한 번 주면 조용히 읽을 수 있다. 배너에 링크까지 띄운다.
 * - iOS 사파리: 어떤 경우에도 조용히 못 읽는다. 사용자가 누른 순간에만 읽히고 확인 팝업이 뜬다.
 *
 * 그래서 양쪽 모두 "돌아오면 배너, 한 번 누르면 채워짐"으로 맞춘다.
 * 권한이 있으면 배너에 실제 주소가 보이고, 없으면 눌러야 보인다 — 동작은 같고 정보량만 다르다.
 */

/* AccommodationLink 가 받는 형태와 같게 둔다. 여기서 거르지 못하면 서버가 400 으로 거른다 */
const SUPPORTED = [
  /^https?:\/\/(www\.)?nol\.yanolja\.com\/stay\/domestic\/\d+/,
  /^https?:\/\/(www\.)?(yeogi\.com|goodchoice\.kr)\/domestic-accommodations\/\d+/,
  /^https?:\/\/(www\.)?airbnb\.(com|co\.kr)\/rooms\/\d+/,
];

export function isAccommodationLink(text: string): boolean {
  return SUPPORTED.some((pattern) => pattern.test(text.trim()));
}

/** 공유된 문장에 주소가 섞여 오는 경우가 많아 거기서 주소만 건져낸다 */
export function extractLink(text: string): string | null {
  const trimmed = text.trim();
  if (isAccommodationLink(trimmed)) return trimmed;

  const found = trimmed.match(/https?:\/\/\S+/g) ?? [];
  return found.find(isAccommodationLink) ?? null;
}

async function canReadSilently(): Promise<boolean> {
  if (!navigator.permissions) return false;
  try {
    /* 사파리에는 clipboard-read 자체가 없어 여기서 예외가 난다 */
    const status = await navigator.permissions.query({
      name: "clipboard-read" as PermissionName,
    });
    return status.state === "granted";
  } catch {
    return false;
  }
}

export type ClipboardLink = {
  /* 조용히 읽어 찾은 링크. 못 읽었으면 null 이고, 그래도 배너는 띄운다 */
  found: string | null;
  /* 화면에 권유를 띄울지. 이미 쓴 링크를 다시 권하지 않는다 */
  offer: boolean;
  /* 사용자가 눌렀을 때 읽는다. 읽은 값을 돌려주고, 실패하면 null 이다 */
  read: () => Promise<string | null>;
  dismiss: () => void;
};

/*
 * 감시는 화면 상태와 무관하게 계속한다.
 *
 * 전에는 시트가 열려 있는 동안 감시를 끊었는데, 그러면 시트를 여닫는 것과
 * 다른 앱에 갔다 돌아오는 것이 구분되지 않는다. 시트를 닫는 순간 감시가 다시 붙으면서
 * 배너가 되살아나 혼자 나왔다 사라지는 것처럼 보였다.
 * 배너를 감추는 일은 그리는 쪽이 정한다.
 */
export function useClipboardLink(): ClipboardLink {
  const [found, setFound] = useState<string | null>(null);
  const [offer, setOffer] = useState(false);
  const [dismissed, setDismissed] = useState(false);

  useEffect(() => {
    let alive = true;

    const look = async () => {
      if (!(await canReadSilently())) {
        /* 못 읽어도 권유는 띄운다. 복사해 온 사람에게는 이 배너가 유일한 지름길이다 */
        if (alive) setOffer(true);
        return;
      }
      try {
        const link = extractLink(await navigator.clipboard.readText());
        if (!alive) return;
        setFound(link);
        setOffer(link !== null);
      } catch {
        if (alive) setOffer(true);
      }
    };

    void look();
    /* 다른 앱에서 링크를 복사하고 돌아오는 순간이 이 기능이 필요한 유일한 순간이다 */
    const onVisible = () => {
      if (document.visibilityState !== "visible") return;
      /* 그 사이 새 링크를 복사했을 수 있어, 한 번 닫았어도 다시 권한다 */
      setDismissed(false);
      void look();
    };
    document.addEventListener("visibilitychange", onVisible);
    window.addEventListener("focus", onVisible);
    return () => {
      alive = false;
      document.removeEventListener("visibilitychange", onVisible);
      window.removeEventListener("focus", onVisible);
    };
  }, []);

  const read = useCallback(async () => {
    try {
      const link = extractLink(await navigator.clipboard.readText());
      setFound(link);
      return link;
    } catch {
      return null;
    }
  }, []);

  /*
   * found 를 보지 않는다. iOS 는 조용히 읽을 수 없어 found 가 늘 null 이라,
   * 읽은 링크로 "이미 썼다" 를 표시하는 방식은 그쪽에서 영구히 듣지 않았다.
   */
  const dismiss = useCallback(() => {
    setDismissed(true);
  }, []);

  return { found, offer: offer && !dismissed, read, dismiss };
}

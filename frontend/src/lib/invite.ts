"use client";

import { useCallback, useState } from "react";
import { useOrigin } from "@/lib/client";

/*
 * 초대는 링크 하나로 끝난다.
 *
 * 방 코드는 사람이 옮겨 적는 값이 아니라 주소에 박히는 열쇠다.
 * 로그인 없이 주소만으로 방에 들어오는 구조라 짧으면 무작위로 남의 방이 열리고,
 * 그래서 길다. 길면 옮겨 적을 수 없으니 화면에 코드를 보여주지 않고 링크만 다룬다.
 */

export function inviteUrl(origin: string, code: string): string {
  return `${origin}/room/${code}/join`;
}

export type InviteShare = {
  url: string;
  /** 링크를 클립보드에 담는다 */
  copy: () => Promise<void>;
  /** 담은 직후 잠깐 참이다. 눌렀다는 것을 버튼 문구로 알린다 */
  copied: boolean;
};

export function useInviteShare(code: string): InviteShare {
  const origin = useOrigin();
  const [copied, setCopied] = useState(false);

  /* 서버 렌더에는 주소가 없다. 그 사이에는 빈 값이고, 눌러도 아무 일도 하지 않는다 */
  const url = origin.length > 0 ? inviteUrl(origin, code) : "";

  /*
   * 바로 복사한다.
   *
   * 전에는 navigator.share 로 기기의 공유 시트를 먼저 열었다. 버튼에 주소와 링크 아이콘이
   * 그려져 있어 누르면 복사될 것으로 읽히는데 시트가 떠서, 앱을 고르는 손이 한 번 더 들었다.
   * 링크를 어디에 붙일지는 사용자가 이미 알고 있다.
   */
  const copy = useCallback(async () => {
    if (url.length === 0) return;
    try {
      await navigator.clipboard.writeText(url);
      setCopied(true);
      setTimeout(() => setCopied(false), 1500);
    } catch {
      setCopied(false);
    }
  }, [url]);

  return { url, copy, copied };
}

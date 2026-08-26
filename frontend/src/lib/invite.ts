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
  /** 기기의 공유 시트를 띄운다. 시트가 없는 환경에서는 링크를 복사한다 */
  share: () => Promise<void>;
  /** 복사로 대신했을 때만 참이다. 공유 시트가 떴으면 따로 알릴 것이 없다 */
  copied: boolean;
};

export function useInviteShare(code: string, boardName: string): InviteShare {
  const origin = useOrigin();
  const [copied, setCopied] = useState(false);

  /* 서버 렌더에는 주소가 없다. 그 사이에는 빈 값이고, 눌러도 아무 일도 하지 않는다 */
  const url = origin.length > 0 ? inviteUrl(origin, code) : "";

  const share = useCallback(async () => {
    if (url.length === 0) return;

    /*
     * navigator.share 는 사용자가 누른 그 순간에만 열리므로 다른 대기 없이 먼저 부른다.
     * 시트를 사용자가 닫으면 AbortError 가 오는데 그건 실패가 아니라 취소다.
     * 그 밖의 이유로 못 열렸거나 시트가 아예 없는 환경(데스크탑 다수)이면 복사로 내려간다.
     */
    if (navigator.share) {
      try {
        await navigator.share({
          title: `${boardName} 초대`,
          text: `${boardName}에 초대합니다. 날짜 맞추고 숙소 같이 골라요`,
          url,
        });
        return;
      } catch (error) {
        if (error instanceof DOMException && error.name === "AbortError") return;
      }
    }

    try {
      await navigator.clipboard.writeText(url);
      setCopied(true);
      setTimeout(() => setCopied(false), 1500);
    } catch {
      setCopied(false);
    }
  }, [url, boardName]);

  return { url, share, copied };
}

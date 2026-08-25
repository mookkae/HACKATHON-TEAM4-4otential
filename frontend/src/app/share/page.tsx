"use client";

import { useRouter } from "next/navigation";
import { use, useEffect } from "react";
import { AppBar, Body, Button, Dock, Notice, Screen } from "@/components/ui";
import { formatRange } from "@/lib/format";
import { useJoinedBoards, useMe } from "@/lib/store";

/*
 * 안드로이드 공유 시트가 링크를 넘겨주는 자리다.
 * 어느 골룸방에 담을지는 앱이 알 수 없으므로, 참여 중인 방을 보여주고 고르게 한다.
 * 방이 하나뿐이면 고를 것이 없어 바로 그 방으로 넘긴다.
 */
function pickUrl(params: Record<string, string | string[] | undefined>): string {
  const direct = typeof params.url === "string" ? params.url.trim() : "";
  if (direct.length > 0) return direct;

  /* 공유한 앱이 링크를 문장에 섞어 보내는 경우가 많다. 거기서 주소만 건져낸다 */
  const text = typeof params.text === "string" ? params.text : "";
  const found = text.match(/https?:\/\/\S+/);
  return found ? found[0] : "";
}

export default function SharePage({ searchParams }: PageProps<"/share">) {
  const params = use(searchParams);
  const router = useRouter();
  const { me, loading: meLoading } = useMe();
  const { boards, loading } = useJoinedBoards();

  const url = pickUrl(params);
  const open = (code: string) =>
    router.replace(`/room/${code}?add=${encodeURIComponent(url)}`);

  /*
   * 참여 중인 방이 하나뿐이면 고를 것이 없으므로 바로 넘긴다.
   * 렌더 도중에 옮기면 렌더가 스스로를 다시 부르며 무한히 돈다. 렌더가 끝난 뒤에 옮긴다.
   */
  const only = boards.length === 1 ? boards[0].code : null;
  useEffect(() => {
    if (only !== null && url.length > 0) {
      router.replace(`/room/${only}?add=${encodeURIComponent(url)}`);
    }
  }, [only, url, router]);

  if (meLoading || loading || (only !== null && url.length > 0)) {
    return (
      <Screen>
        <AppBar title="골룸에 담기" />
        <Body>
          <div className="space-y-2 pt-6">
            {[0, 1].map((row) => (
              <div
                key={row}
                className="h-20 animate-pulse rounded-2xl bg-surface"
              />
            ))}
          </div>
        </Body>
      </Screen>
    );
  }

  if (url.length === 0) {
    return (
      <Screen>
        <AppBar title="골룸에 담기" backHref="/" />
        <Body>
          <div className="pt-10">
            <Notice tone="danger">공유된 링크를 찾지 못했어요</Notice>
          </div>
        </Body>
        <Dock>
          <Button variant="outline" onClick={() => router.replace("/")}>
            처음으로
          </Button>
        </Dock>
      </Screen>
    );
  }

  if (!me || boards.length === 0) {
    return (
      <Screen>
        <AppBar title="골룸에 담기" backHref="/" />
        <Body>
          <div className="pt-10">
            <Notice>
              참여 중인 골룸방이 없어요. 먼저 골룸방을 만들거나 초대 링크로
              참여해 주세요.
            </Notice>
          </div>
        </Body>
        <Dock>
          <Button onClick={() => router.replace("/")}>골룸방 만들기</Button>
        </Dock>
      </Screen>
    );
  }

  return (
    <Screen>
      <AppBar title="골룸에 담기" backHref="/" />
      <Body>
        <p className="truncate pt-2 text-[13px] text-muted">{url}</p>
        <p className="pt-4 text-[15px] font-bold">어느 골룸방에 담을까요?</p>
        <ul className="mt-3 space-y-2">
          {boards.map((board) => (
            <li key={board.code}>
              <button
                type="button"
                onClick={() => open(board.code)}
                className="w-full rounded-2xl border border-line p-4 text-left active:bg-surface"
              >
                <p className="text-[15px] font-bold">{board.name}</p>
                <p className="mt-1 text-[13px] text-muted">
                  {formatRange(board.startDate, board.endDate)} ·{" "}
                  {board.headcount}명
                </p>
              </button>
            </li>
          ))}
        </ul>
      </Body>
    </Screen>
  );
}

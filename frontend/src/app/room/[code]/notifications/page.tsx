"use client";

import { use } from "react";
import { AppBar, Body, Notice, Screen } from "@/components/ui";
import { useClientValue } from "@/lib/client";
import { useBoard } from "@/lib/store";
import type { BoardEvent } from "@/lib/types";

/*
 * 다른 참여자가 무엇을 했는지 한곳에 모은다.
 * 서버에 알림 경로가 없어 이 기기에서 일어난 일만 쌓인다 — 다른 참여자의 등록은 여기 뜨지 않는다.
 * 실시간 알림은 #29 가 담당한다.
 */
function describe(item: BoardEvent): string {
  switch (item.kind) {
    case "CANDIDATE_ADDED":
      return `${item.actorName}님이 ${item.target} 숙소를 추가했어요`;
    case "COMMENT_ADDED":
      return `${item.actorName}님이 ${item.target}에 댓글을 남겼어요`;
    case "MEMBER_JOINED":
      return `${item.actorName}님이 골룸방에 참여했어요`;
  }
}

function elapsed(createdAt: number, now: number): string {
  const minutes = Math.floor((now - createdAt) / 60000);
  if (minutes < 1) return "방금";
  if (minutes < 60) return `${minutes}분 전`;
  const hours = Math.floor(minutes / 60);
  if (hours < 24) return `${hours}시간 전`;
  return `${Math.floor(hours / 24)}일 전`;
}

export default function NotificationsPage({
  params,
}: PageProps<"/room/[code]/notifications">) {
  const { code } = use(params);
  const { events } = useBoard(code);
  /* 현재 시각은 렌더 밖에서 읽는다. 서버에는 없고 매 렌더마다 값이 달라지는 값이다 */
  const now = useClientValue(() => Date.now(), 0);

  return (
    <Screen>
      <AppBar title="알림" back />
      <Body>
        <div className="pt-2">
          <Notice>이 기기에서 일어난 일만 보여요</Notice>
        </div>
        {events.length === 0 ? (
          <p className="pt-16 text-center text-[13px] text-muted">
            아직 새로운 알림이 없어요
          </p>
        ) : (
          <ul className="divide-y divide-line">
            {events.map((item) => (
              <li key={item.id} className="flex gap-3 py-4">
                <p className="min-w-0 flex-1 text-[14px] leading-relaxed">
                  {describe(item)}
                </p>
                <span className="shrink-0 text-[12px] text-muted">
                  {elapsed(item.createdAt, now)}
                </span>
              </li>
            ))}
          </ul>
        )}
      </Body>
    </Screen>
  );
}

"use client";

import { Body, Button, Notice, Screen, AppBar } from "@/components/ui";
import { useClientValue } from "@/lib/client";
import { useNotifications } from "@/lib/store";
import type { Notification, NotificationType } from "@/lib/types";

/*
 * #29 알림 API 를 그대로 쓴다. 응답에 후보·투표 이름이 없어(계약에 없음) 종류로만 문구를 짓는다.
 * 실시간 갱신(새 알림이 오면 배지·목록이 따라 바뀌는 것)은 useNotifications 안의 SSE 구독이
 * 알아서 처리한다 — 이 화면은 훅이 준 목록을 그리기만 하면 된다.
 */
function describe(type: NotificationType, actorName: string): string {
  switch (type) {
    case "MEMBER_JOINED":
      return `${actorName}님이 골룸방에 참여했어요`;
    case "CANDIDATE_ADDED":
      return `${actorName}님이 숙소를 추가했어요`;
    case "VOTE_STARTED":
      return `${actorName}님이 투표를 시작했어요`;
    case "VOTE_ENDED":
      return "투표가 끝났어요";
  }
}

function elapsed(createdAt: string, now: number): string {
  const minutes = Math.floor((now - new Date(createdAt).getTime()) / 60000);
  if (minutes < 1) return "방금";
  if (minutes < 60) return `${minutes}분 전`;
  const hours = Math.floor(minutes / 60);
  if (hours < 24) return `${hours}시간 전`;
  return `${Math.floor(hours / 24)}일 전`;
}

export default function NotificationsPage() {
  const { notifications, loading, hasMore, loadingMore, loadMore, markRead, markAllRead } =
    useNotifications();
  /* 현재 시각은 렌더 밖에서 읽는다. 서버에는 없고 매 렌더마다 값이 달라지는 값이다 */
  const now = useClientValue(() => Date.now(), 0);

  const unread = notifications.some((item) => !item.read);

  return (
    <Screen>
      <AppBar
        title="알림"
        back
        right={
          unread ? (
            <button
              type="button"
              onClick={() => void markAllRead()}
              className="text-[12px] text-muted active:opacity-60"
            >
              모두 읽음
            </button>
          ) : null
        }
      />
      <Body>
        {loading ? (
          <div className="mt-6 space-y-3">
            <div className="h-16 animate-pulse rounded-2xl bg-surface" />
            <div className="h-16 animate-pulse rounded-2xl bg-surface" />
          </div>
        ) : notifications.length === 0 ? (
          <p className="pt-16 text-center text-[13px] text-muted">
            아직 새로운 알림이 없어요
          </p>
        ) : (
          <>
            <ul className="divide-y divide-line">
              {notifications.map((item) => (
                <NotificationRow
                  key={item.id}
                  item={item}
                  now={now}
                  onRead={() => void markRead(item.id)}
                />
              ))}
            </ul>
            {hasMore ? (
              <div className="py-4">
                <Button
                  variant="ghost"
                  disabled={loadingMore}
                  onClick={() => void loadMore()}
                >
                  {loadingMore ? "불러오는 중…" : "더 보기"}
                </Button>
              </div>
            ) : null}
          </>
        )}
        {notifications.length === 0 && !loading ? null : (
          <div className="pt-6">
            <Notice>이 방에서 다른 참여자가 한 일이 여기 모여요</Notice>
          </div>
        )}
      </Body>
    </Screen>
  );
}

function NotificationRow({
  item,
  now,
  onRead,
}: {
  item: Notification;
  now: number;
  onRead: () => void;
}) {
  return (
    <li>
      <button
        type="button"
        onClick={onRead}
        disabled={item.read}
        className="flex w-full items-center gap-3 py-4 text-left active:bg-surface disabled:active:bg-transparent"
      >
        {/* 안 읽은 알림만 점을 찍는다. 읽으면 자리는 남기고 색만 지워 목록이 흔들리지 않는다 */}
        <span
          aria-hidden
          className={`size-2 shrink-0 rounded-full ${item.read ? "" : "bg-accent"}`}
        />
        <p className="min-w-0 flex-1 text-[14px] leading-relaxed">
          {describe(item.type, item.actorName)}
        </p>
        <span className="shrink-0 text-[12px] text-muted">
          {elapsed(item.createdAt, now)}
        </span>
      </button>
    </li>
  );
}

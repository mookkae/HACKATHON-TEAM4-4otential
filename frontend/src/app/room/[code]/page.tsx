"use client";

import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { use, useEffect, useRef, useState } from "react";
import { CandidateCard, RoomOptionRow } from "@/components/CandidateCard";
import { CoachMarks } from "@/components/CoachMarks";
import { QrCode } from "@/components/QrCode";
import {
  AppBar,
  Body,
  Button,
  Dock,
  Field,
  IconButton,
  Notice,
  Toast,
  OptionGrid,
  OptionTile,
  Screen,
  Sheet,
  FloatingAction,
  TextInput,
} from "@/components/ui";
import { ApiError } from "@/lib/api";
import { useClientValue } from "@/lib/client";
import { formatRange, formatRemaining } from "@/lib/format";
import { useInviteShare } from "@/lib/invite";
import { useClipboardLink } from "@/lib/paste";
import { SAMPLE_LINKS } from "@/lib/samples";
import {
  EMPTY_QUERY,
  changePaymentMethods,
  hasFilter,
  previewLink,
  refreshCandidatePrices,
  registerCandidates,
  useBoard,
  useCandidateList,
  useMe,
  type CandidateQuery,
  useNotifications,
  useUnreadCount,
} from "@/lib/store";
import {
  PAYMENT_GROUPS,
  PAYMENT_LABEL,
  PLATFORM_LABEL,
  type Board,
  type Notification,
  type PaymentMethod,
  type Preview,
} from "@/lib/types";

type Stage =
  | { kind: "closed" }
  | { kind: "input" }
  | { kind: "loading" }
  | { kind: "error"; message: string }
  | { kind: "select"; preview: Preview }
  | { kind: "saving" }
  | { kind: "sort" }
  | { kind: "filter" };

const SORT_LABEL: Record<CandidateQuery["sort"], string> = {
  LATEST: "최신 등록순",
  PRICE_LOW: "낮은 가격순",
};

/*
 * 피그마의 칩이 "체크인 3시 이전", "체크아웃 11시 이후" 로 시 단위라 분은 고르게 하지 않는다.
 * 이른 체크인과 늦은 체크아웃이 실제로 갈리는 구간만 남겼다.
 */
const CHECK_IN_CHOICES = ["14:00", "15:00", "16:00"] as const;
const CHECK_OUT_CHOICES = ["10:00", "11:00", "12:00"] as const;

/** "15:00" → "3시" */
function hourLabel(time: string): string {
  const hour = Number(time.slice(0, 2));
  return `${hour > 12 ? hour - 12 : hour}시`;
}

function describeNotification(notification: Notification): string {
  switch (notification.type) {
    case "MEMBER_JOINED": return `${notification.actorName}님이 골룸방에 참여했어요`;
    case "CANDIDATE_ADDED": return `${notification.actorName}님이 숙소를 추가했어요`;
    case "VOTE_STARTED": return `${notification.actorName}님이 투표를 시작했어요`;
    case "VOTE_ENDED": return "투표가 끝났어요";
  }
}

function notificationTimeLabel(createdAt: string, now: number): string {
  const minutes = Math.floor((now - new Date(createdAt).getTime()) / 60000);
  if (minutes < 1) return "방금";
  return new Intl.RelativeTimeFormat("ko", { numeric: "auto" }).format(-minutes, "minute");
}

function NotificationsPopup({
  open,
  onClose,
  notifications,
  loading,
  onReadAll,
}: {
  open: boolean;
  onClose: () => void;
  notifications: Notification[];
  loading: boolean;
  onReadAll: () => void;
}) {
  const now = useClientValue(() => Date.now(), 0);
  const hasUnread = notifications.some((notification) => !notification.read);

  /* 모달은 알림을 따로 누르는 화면이 아니라 목록을 확인하는 화면이다. */
  useEffect(() => {
    if (open && !loading && hasUnread) onReadAll();
  }, [open, loading, hasUnread, onReadAll]);

  if (!open) return null;
  return (
    <div className="fixed inset-0 z-40 flex items-center justify-center bg-black/30 px-5" onClick={onClose}>
      <div role="dialog" aria-modal="true" aria-label="알림" onClick={(event) => event.stopPropagation()} className="max-h-[70vh] w-full max-w-[345px] overflow-y-auto rounded-[20px] border border-brand-field bg-background px-[17px] py-6 shadow-lg">
        <h2 className="px-3 text-[20px] font-semibold leading-loose">알림</h2>
        {loading ? <p className="px-3 py-16 text-center text-[15px] text-muted">알림을 불러오는 중이에요</p> : notifications.length === 0 ? <p className="px-3 py-16 text-center text-[15px] text-muted">아직 새로운 알림이 없어요</p> : (
          <ul>{notifications.map((notification) => (
            <li key={notification.id} className="border-b border-line">
              <div className="w-full px-[14px] py-[10px] text-left">
                <p className="text-[15px] leading-loose">{describeNotification(notification)}</p>
                <p className="text-right text-[14px] leading-relaxed text-muted">{now === 0 ? "" : notificationTimeLabel(notification.createdAt, now)}</p>
              </div>
            </li>
          ))}</ul>
        )}
      </div>
    </div>
  );
}

function PaymentPopup({ open, onClose, code, paymentMethods, onSaved }: { open: boolean; onClose: () => void; code: string; paymentMethods: PaymentMethod[]; onSaved: () => Promise<void> }) {
  const [selected, setSelected] = useState<PaymentMethod[] | null>(null);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const current = selected ?? paymentMethods;

  const close = () => {
    setSelected(null);
    setError(null);
    onClose();
  };

  const save = async () => {
    if (pending) return;
    setPending(true); setError(null);
    try {
      await changePaymentMethods(code, current);
      await onSaved();
      close();
    } catch (saveError) {
      setError(saveError instanceof Error ? saveError.message : "결제 수단을 저장하지 못했어요");
    } finally { setPending(false); }
  };

  if (!open) return null;
  return (
    <div className="fixed inset-0 z-40 flex items-start justify-center bg-black/30 px-5 pt-[133px]" onClick={close}>
      <div role="dialog" aria-modal="true" aria-label="결제 수단 선택" onClick={(event) => event.stopPropagation()} className="max-h-[75vh] w-full max-w-[345px] overflow-y-auto rounded-[20px] border border-brand-field bg-background px-[17px] py-6 shadow-lg">
        <h2 className="text-[20px] font-semibold leading-loose">결제 수단 선택</h2>
        <p className="mt-3 whitespace-pre-line text-[15px] leading-[1.4] text-muted">{"내가 사용할 수 있는 결제 수단을\n모두 선택하고 골룸원들과 공유해요"}</p>
        <div className="space-y-7 pt-[30px]">
          {PAYMENT_GROUPS.map((group) => (
            <section key={group.label}>
              <h3 className="text-[15px] leading-relaxed">{group.label}</h3>
              <div className="mt-[14px]"><OptionGrid>{group.methods.map((method) => (
                <OptionTile key={method} selected={current.includes(method)} onClick={() => setSelected(current.includes(method) ? current.filter((item) => item !== method) : [...current, method])}>{PAYMENT_LABEL[method]}</OptionTile>
              ))}</OptionGrid></div>
            </section>
          ))}
        </div>
        {error ? <p className="pt-4 text-[13px] text-danger">{error}</p> : null}
        <div className="pt-8"><Button disabled={pending} onClick={() => void save()}>{pending ? "저장하는 중…" : "저장"}</Button></div>
      </div>
    </div>
  );
}

/*
 * 참여자 아이콘을 누르면 화면을 옮기지 않고 이 자리에서 명단과 초대 링크를 보여준다.
 * 피그마는 화면 이동이 아니라 홈 위에 뜨는 팝업 하나로 이 둘을 함께 담는다.
 */
function MembersPopup({
  open,
  onClose,
  code,
  board,
}: {
  open: boolean;
  onClose: () => void;
  code: string;
  board: Board;
}) {
  /* QR 보기는 화면을 옮기지 않고 같은 카드 안에서 뒤로가기 화살표와 함께 바뀐다 (피그마) */
  const [view, setView] = useState<"list" | "qr">("list");
  const { url, copy, copied } = useInviteShare(code);

  if (!open) return null;

  const close = () => {
    onClose();
    setView("list");
  };

  return (
    <div
      className="fixed inset-0 z-40 flex items-center justify-center bg-black/30 px-5"
      onClick={close}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-label="골룸원"
        onClick={(event) => event.stopPropagation()}
        className="max-h-[80vh] w-full max-w-[345px] overflow-y-auto rounded-[20px] border border-brand-field bg-background px-[17px] pb-8 pt-6 shadow-lg"
      >
        {view === "qr" ? (
          <>
            <button
              type="button"
              onClick={() => setView("list")}
              aria-label="뒤로"
              className="flex size-8 items-center justify-center text-xl active:opacity-60"
            >
              ‹
            </button>
            <h2 className="mt-1 text-[18px] font-bold">골룸원 초대</h2>
            <div className="mt-6 flex justify-center">
              {url.length > 0 ? <QrCode value={url} /> : null}
            </div>
            <p className="mt-3 truncate rounded-[4px] border border-line px-4 py-3 text-center text-[15px] text-accent">
              {url}
            </p>
          </>
        ) : (
          <>
            <div className="flex items-baseline gap-2">
              <h2 className="text-[18px] font-bold">골룸원</h2>
              <span className="text-[14px] text-muted">
                {board.members.length}명
              </span>
            </div>
            <ul className="mt-3 flex flex-wrap gap-2">
              {/* 방을 만든 사람이 곧 첫 골룸원이라 비는 일은 드물지만, 비면 제목만 남아 빈칸으로 보인다 */}
              {board.members.length === 0 ? (
                <li className="w-full py-4 text-center text-[13px] text-muted">
                  아직 참여한 골룸원이 없어요
                </li>
              ) : null}
              {board.members.map((member) => (
                <li
                  key={member.userId}
                  className="flex h-11 min-w-[140px] flex-1 items-center rounded-[4px] border border-line px-4 text-[15px]"
                >
                  {member.nickname}
                </li>
              ))}
            </ul>

            <div className="mt-6">
              <h3 className="text-[16px] font-semibold">골룸원 초대</h3>
              <p className="mt-1 text-[13px] leading-relaxed text-muted">
                아래 링크를 채팅방에 공유하세요
                <br />
                골룸원이 링크를 수락하면 준비가 완료돼요
              </p>
              <div className="mt-3 flex gap-2">
                <button
                  type="button"
                  onClick={() => void copy()}
                  className="flex h-[49px] min-w-0 flex-1 items-center justify-between gap-2 rounded-[4px] border border-line px-4 text-[15px] font-semibold text-accent active:bg-surface"
                >
                  <span className="truncate">
                    {copied ? "링크가 복사됐어요" : url || "초대 링크"}
                  </span>
                  <img
                    src="/icons/link.svg"
                    alt=""
                    className="size-5 shrink-0"
                  />
                </button>
                <button
                  type="button"
                  onClick={() => setView("qr")}
                  className="flex h-[49px] shrink-0 items-center justify-center rounded-[4px] border border-line px-4 text-[15px] active:bg-surface"
                >
                  QR 보기
                </button>
              </div>
            </div>
          </>
        )}
      </div>
    </div>
  );
}

/** 걸린 조건 하나. 누르면 그 조건만 풀린다 */
function FilterChip({
  label,
  onRemove,
}: {
  label: string;
  onRemove: () => void;
}) {
  return (
    <button
      type="button"
      onClick={onRemove}
      aria-label={`${label} 조건 해제`}
      className="flex min-h-8 items-center gap-1 rounded-full border border-accent bg-brand-soft px-3 text-[13px] font-semibold text-accent active:opacity-70"
    >
      {label}
      <span aria-hidden className="text-[15px] leading-none">
        ×
      </span>
    </button>
  );
}

/** 시각 조건 한 줄. 같은 값을 다시 누르면 조건이 풀린다 */
function TimeChoiceField({
  label,
  suffix,
  choices,
  selected,
  onSelect,
}: {
  label: string;
  suffix: string;
  choices: readonly string[];
  selected: string | null;
  onSelect: (value: string | null) => void;
}) {
  return (
    <Field label={`${label} 시각`}>
      <ul className="flex flex-wrap gap-2">
        {choices.map((value) => (
          <li key={value}>
            <button
              type="button"
              onClick={() => onSelect(selected === value ? null : value)}
              aria-pressed={selected === value}
              className={`min-h-11 rounded-full border px-3 text-[13px] font-semibold active:opacity-70 ${
                selected === value
                  ? "border-accent bg-brand-soft text-accent"
                  : "border-line text-muted"
              }`}
            >
              {hourLabel(value)} {suffix}
            </button>
          </li>
        ))}
      </ul>
    </Field>
  );
}

/*
 * 목록 끝. 이 자리가 화면에 들어오면 다음 페이지를 부른다.
 * 스크롤 위치를 재지 않고 관찰자에게 맡겨야 목록이 길어져도 비용이 늘지 않는다.
 */
function ListEnd({
  hasNext,
  loading,
  onReach,
}: {
  hasNext: boolean;
  loading: boolean;
  onReach: () => void;
}) {
  const ref = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    const target = ref.current;
    if (!hasNext || target === null) return;

    const observer = new IntersectionObserver(
      (entries) => {
        if (entries.some((entry) => entry.isIntersecting)) onReach();
      },
      /* 바닥에 완전히 닿기 전에 미리 부른다. 손을 떼지 않고 이어 보게 된다 */
      { rootMargin: "200px" },
    );
    observer.observe(target);
    return () => observer.disconnect();
  }, [hasNext, onReach]);

  if (!hasNext) return null;

  return (
    <div ref={ref} className="pb-6" aria-hidden={!loading}>
      <div className="h-24 animate-pulse rounded-2xl bg-surface" />
      <span className="sr-only">{loading ? "더 불러오는 중" : ""}</span>
    </div>
  );
}

/*
 * 고른 정렬·필터를 주소에 담는다.
 *
 * 화면 안의 상태로 두면 상세로 들어갔다 돌아올 때 화면이 다시 마운트되며 조건이 풀린다.
 * 후보를 비교하려면 상세를 오가는 것이 정상 흐름이라, 그때마다 다시 거는 것은 쓸 수 없다.
 * 주소에 담으면 새로 고쳐도, 링크를 건네도 같은 목록이 열린다.
 *
 * replace 인 이유는 조건을 하나 누를 때마다 뒤로가기 한 칸이 쌓이면 안 되기 때문이다.
 * scroll: false 가 없으면 조건을 바꿀 때마다 목록이 맨 위로 튄다.
 */
function useCandidateQuery(): [CandidateQuery, (next: CandidateQuery) => void] {
  const router = useRouter();
  const pathname = usePathname();
  const params = useSearchParams();

  const query: CandidateQuery = {
    sort: params.get("sort") === "PRICE_LOW" ? "PRICE_LOW" : "LATEST",
    freeCancellation: params.get("free") === "1",
    checkInBefore: params.get("in"),
    checkOutAfter: params.get("out"),
  };

  const setQuery = (next: CandidateQuery) => {
    const search = new URLSearchParams(params);
    const put = (key: string, value: string | null) => {
      if (value === null) search.delete(key);
      else search.set(key, value);
    };

    /* 기본값은 주소에 남기지 않는다. 조건을 다 풀면 주소도 깨끗해진다 */
    put("sort", next.sort === "LATEST" ? null : next.sort);
    put("free", next.freeCancellation ? "1" : null);
    put("in", next.checkInBefore);
    put("out", next.checkOutAfter);

    const suffix = search.size === 0 ? "" : `?${search}`;
    router.replace(`${pathname}${suffix}`, { scroll: false });
  };

  return [query, setQuery];
}

export default function BoardPage({ params }: PageProps<"/room/[code]">) {
  const { code } = use(params);
  const searchParams = useSearchParams();
  /* 공유 시트를 타고 들어오면 링크가 add 로 실려 온다 */
  const shared = searchParams.get("add") ?? "";
  const router = useRouter();
  const { me } = useMe();
  /* 목록은 useCandidateList 가 끊어 받으므로 여기서는 방 정보만 받는다 */
  const {
    board,
    loading,
    error,
    joined,
    reload: reloadBoard,
  } = useBoard(code, { withCandidates: false });
  const notificationList = useNotifications();

  const [query, setQuery] = useCandidateQuery();
  const list = useCandidateList(code, query, board !== null);
  const candidates = list.candidates;

  const reload = async () => {
    await Promise.all([reloadBoard(), list.reload()]);
  };
  const unreadCount = useUnreadCount();

  const [refreshing, setRefreshing] = useState(false);
  const [refreshNote, setRefreshNote] = useState<string | null>(null);
  const isHost = me !== null && board !== null && board.ownerId === me.id;

  /*
   * 다시 확인은 방 단위로 잠긴다. 내가 누르지 않았어도 다른 사람이 방금 눌렀으면 잠겨 있다.
   * 잠금 상태는 목록 응답에 실려 오므로, 이미 도는 폴링이 옆 사람의 클릭까지 몇 초 안에 날라 준다.
   */
  const { nextRefreshableAt, lastRefreshedBy } = list.refreshStatus;
  const [now, setNow] = useState(() => Date.now());
  const locked =
    nextRefreshableAt !== null && new Date(nextRefreshableAt).getTime() > now;

  /* 내가 누르지 않았는데 잠겨 있을 수 있다. 누가 눌렀는지 없으면 고장으로 보인다 */
  const refreshHint = !locked
    ? ""
    : [
        lastRefreshedBy === null ? null : `${lastRefreshedBy}님이 확인했어요`,
        `${formatRemaining(nextRefreshableAt ?? "", now)} 새로고침 가능`,
      ]
        .filter((part) => part !== null)
        .join(" · ");

  /*
   * 남은 시간이 분 단위라 1분마다면 충분하다.
   * 갱신하지 않으면 방을 열어 둔 채로 한 시간이 지나도 버튼이 회색으로 남는다.
   */
  useEffect(() => {
    if (!locked) return;
    const timer = window.setInterval(() => setNow(Date.now()), 60_000);
    return () => window.clearInterval(timer);
  }, [locked]);
  /* 받아 온 페이지에서 센다. 뒤쪽 페이지에만 있으면 스크롤해서 카드가 실린 뒤에 배너가 뜬다 */
  const staleCount = candidates.filter((candidate) => candidate.stale).length;

  const refreshPrices = async () => {
    if (refreshing) return;
    /*
     * 잠긴 동안에도 사람은 누른다. 반응이 없으면 고장으로 읽고 계속 누르므로 화면이 답한다.
     * "최신이에요" 라고는 하지 않는다 — 잠긴 이유는 최근에 읽었기 때문이고 값은 그 사이 바뀔 수 있다.
     */
    if (locked) {
      setRefreshNote(
        `방금 확인한 값이에요 · ${formatRemaining(nextRefreshableAt ?? "", now)} 다시 볼 수 있어요`,
      );
      return;
    }
    setRefreshing(true);
    setRefreshNote(null);
    try {
      const result = await refreshCandidatePrices(code);
      await reload();
      /*
       * 무엇이 얼마에서 얼마로 바뀌었는지는 적지 않는다. 목록은 지금 상태를 보여주는 자리라,
       * 카드가 이미 새 값을 그리고 있으면 변화 내역은 결정에 쓰이지 않는다.
       *
       * 일부만 못 읽은 것도 적지 않는다 — 그 카드만 확인 시각이 안 올라가 "3일 전 확인" 으로
       * 남으므로 화면이 이미 말하고 있다. 한 장도 못 읽었을 때만 다르게 말한다.
       * 그때는 아무것도 안 바뀌었는데 최신이라고 하면 거짓말이 된다.
       */
      setRefreshNote(
        result.refreshed === 0 && result.remaining > 0
          ? "지금은 못 읽었어요"
          : "최신 정보예요",
      );
    } catch (refreshError) {
      /* 쿨다운에 걸렸다면 그 사이 다른 사람이 눌렀다는 뜻이라, 목록을 다시 받아 잠금 상태를 맞춘다 */
      await reload();
      setRefreshNote(
        refreshError instanceof Error
          ? refreshError.message
          : "다시 확인하지 못했어요",
      );
    } finally {
      setRefreshing(false);
    }
  };

  /* 공유로 들어왔으면 입력 시트를 링크가 채워진 채로 연다 */
  const [stage, setStage] = useState<Stage>(
    shared.length > 0 ? { kind: "input" } : { kind: "closed" },
  );
  const [url, setUrl] = useState(shared);
  const [picked, setPicked] = useState<string[]>([]);
  const [pasteFailed, setPasteFailed] = useState(false);
  const [membersOpen, setMembersOpen] = useState(false);
  const [notificationsOpen, setNotificationsOpen] = useState(false);
  const [paymentOpen, setPaymentOpen] = useState(false);

  /*
   * 다른 앱에서 링크를 복사하고 돌아온 순간을 잡는다.
   * 시트가 열려 있는 동안에는 켜 두지 않는다 — 이미 입력칸이 눈앞에 있는데 배너까지 띄우면 겹친다.
   */
  const clipboard = useClipboardLink();

  if (loading) {
    return (
      <Screen>
        <AppBar title="골룸방" backHref="/" />
        <Body>
          <ul className="space-y-3 pt-4">
            {[0, 1, 2].map((row) => (
              <li
                key={row}
                className="h-28 animate-pulse rounded-2xl bg-surface"
              />
            ))}
          </ul>
        </Body>
      </Screen>
    );
  }

  if (!board) {
    return (
      <Screen>
        <AppBar title="골룸방" backHref="/" />
        <Body>
          <div className="pt-10">
            <Notice tone="danger">
              {error ?? "이 링크에 해당하는 골룸방을 찾을 수 없어요."}
            </Notice>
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

  const nights = board.nights;
  const filtered = hasFilter(query);

  /* 서버가 골룸방 날짜·인원으로 외부 사이트를 조회한다. 링크에 실린 날짜는 쓰이지 않는다 */
  const load = async (target: string) => {
    setStage({ kind: "loading" });
    try {
      const preview = await previewLink(code, target.trim());
      /* 링크에 방이 하나면 선택 단계 없이 바로 후보가 된다 */
      if (preview.rooms.length === 1) {
        await save(preview, [preview.rooms[0].externalRoomId]);
        return;
      }
      setPicked([]);
      setStage({ kind: "select", preview });
    } catch (loadError) {
      setStage({ kind: "error", message: messageOf(loadError) });
    }
  };

  /*
   * 등록할 때 서버가 외부 페이지를 다시 읽으므로 3~5초 걸린다.
   * 그동안 화면이 아무 반응도 없으면 사용자가 버튼을 다시 누른다.
   */
  /*
   * 배너는 "담기" 다. 링크를 알고 있으면 입력칸을 거치지 않고 그대로 등록으로 넘어간다.
   * 전에는 링크가 확실할 때도 시트를 열어, 왕복을 한 번으로 줄이려던 것이 한 단계만 줄었다.
   *
   * 읽지 못하는 경우가 남는다 — iOS 는 이 탭이 있어야 읽히고, 그래도 막히면 null 이 온다.
   * 그때만 시트를 열어 직접 붙여넣게 한다.
   */
  const openFromClipboard = async () => {
    const link = clipboard.found ?? (await clipboard.read());
    clipboard.dismiss();

    if (link === null) {
      setUrl("");
      setPasteFailed(true);
      setStage({ kind: "input" });
      return;
    }
    setUrl(link);
    setPasteFailed(false);
    await load(link);
  };

  const save = async (preview: Preview, roomIds: string[]) => {
    setStage({ kind: "saving" });
    try {
      await registerCandidates(code, preview, roomIds, me?.nickname ?? "");
      await reload();
      setUrl("");
      setStage({ kind: "closed" });
    } catch (saveError) {
      setStage({ kind: "error", message: messageOf(saveError) });
    }
  };

  return (
    <Screen>
      {/* 방 이름은 본문 제목으로 내린다. 피그마도 상단 바가 아니라 title-block 에 크게 둔다 */}
      <AppBar
        backHref="/"
        right={
          <span className="flex">
            <IconButton
              label="알림"
              badge={unreadCount}
              onClick={() => setNotificationsOpen(true)}
              coachmark="notification"
              selected={notificationsOpen}
            >
              <img src="/icons/bell.svg" alt="" className="size-6" />
            </IconButton>
            <IconButton
              label="결제 수단 관리"
              onClick={() => setPaymentOpen(true)}
              coachmark="payment"
              selected={paymentOpen}
            >
              <img src="/icons/credit-card.svg" alt="" className="size-6" />
            </IconButton>
            <IconButton
              label="참여자"
              onClick={() => setMembersOpen(true)}
              coachmark="members"
            >
              <img src="/icons/people.svg" alt="" className="size-6" />
            </IconButton>
          </span>
        }
      />

      <Body>
        <div className="flex items-start justify-between gap-2 pb-3">
          {/*
            참여자 이름은 적지 않는다. "골룸원 4명" 이 이미 인원을 말하고, 명단은 위 참여자 화면에 있다.
            같은 굵기의 회색 두 줄이 겹치면 일정도 이름도 눈에 안 들어오고, 인원이 늘면 이름은 잘린다.
          */}
          <div className="min-w-0">
            <h1 className="truncate text-[22px] font-bold">{board.name}</h1>
            {isHost ? (
              <button
                type="button"
                onClick={() => router.push(`/room/${code}/schedule`)}
                className="mt-1 flex min-h-8 items-center gap-1 text-[13px] text-muted-strong active:opacity-60"
              >
                {formatRange(board.startDate, board.endDate)} · 골룸원{" "}
                {board.headcount}명
                <span aria-hidden>›</span>
                <span className="sr-only">여행 일정 수정</span>
              </button>
            ) : (
              <p className="mt-1 text-[13px] text-muted-strong">
                {formatRange(board.startDate, board.endDate)} · 골룸원{" "}
                {board.headcount}명
              </p>
            )}
          </div>
          <div className="flex shrink-0 flex-col items-end gap-1">
            <button
              type="button"
              onClick={() => setStage({ kind: "input" })}
              className="min-h-11 rounded-full border border-line px-3 text-[13px] font-semibold active:bg-surface"
            >
              숙소 추가
            </button>

            {/*
              방값이 올랐는지와 방이 아직 남았는지는 같은 질문이다 — 사이트를 한 번 읽으면 둘 다 온다.
              그래서 버튼도 하나다.
            */}
            {/* disabled 면 클릭 이벤트가 오지 않아 잠긴 이유를 알려줄 수 없다 */}
            <button
              type="button"
              disabled={refreshing}
              aria-disabled={locked}
              onClick={() => void refreshPrices()}
              className={`flex min-h-9 items-center gap-1 rounded-full px-3 text-[13px] font-semibold active:bg-surface ${
                locked ? "text-muted" : "text-muted-strong"
              }`}
            >
              <span aria-hidden>⟳</span>
              {refreshing ? "확인 중…" : "새로고침"}
            </button>

          </div>
        </div>

        {/*
          문구를 버튼과 같은 칸에 두면 그 칸이 문구 길이만큼 넓어져 제목 줄이 눌린다.
          자리는 늘 비워 둔다 — 누른 순간 줄이 생기면 아래 카드가 통째로 밀린다.
        */}
        <p className="min-h-4 pb-2 text-right text-[11px] leading-4 text-muted">
          {refreshHint}
        </p>

        {/*
          골룸원에게도 그린다 — 새로고침이 방장 전용이 아니라 방 전체의 버튼이 됐다.

          위에도 같은 버튼이 있지만 여기에도 둔다. 일정을 막 바꾼 직후에는 이 배너가
          눈이 가는 자리라, 여기서 바로 누르지 못하면 위로 눈을 돌려 찾아야 한다.
          잠금 상태(locked)를 함께 쓰므로 두 버튼이 어긋날 일은 없다.
        */}
        {staleCount > 0 ? (
          <div className="mb-3 flex items-center gap-3 rounded-2xl border border-accent bg-brand-soft px-4 py-3">
            <p className="min-w-0 flex-1 text-[13px] font-bold text-accent">
              일정이 바뀌어 {staleCount}개 카드의 가격이 예전 기준이에요
            </p>
            <button
              type="button"
              disabled={refreshing}
              aria-disabled={locked}
              onClick={() => void refreshPrices()}
              className={`min-h-9 shrink-0 rounded-full border border-accent px-3 text-[13px] font-semibold text-accent active:opacity-70 ${
                locked ? "opacity-50" : ""
              }`}
            >
              {refreshing ? "확인 중…" : "새로고침"}
            </button>
          </div>
        ) : null}

        {/* 후보 목록과 등록은 참여자 전용이다. 초대 링크로 막 들어온 사람에게 길을 알려준다 */}
        {!joined ? (
          <div className="pb-3">
            <Notice>
              아직 이 골룸방에 참여하지 않았어요. 참여해야 후보를 보고 등록할 수
              있어요.
            </Notice>
            <div className="pt-2">
              <Button onClick={() => router.push(`/room/${code}/join`)}>
                참여하기
              </Button>
            </div>
          </div>
        ) : null}

        {/*
          복사해 온 링크가 있으면 목록 위에서 한 번에 담게 한다.
          시트가 열려 있는 동안에는 그리지 않는다 — 입력칸이 눈앞에 있는데 배너까지 겹친다.
        */}
        {clipboard.offer && stage.kind === "closed" ? (
          <button
            type="button"
            onClick={() => void openFromClipboard()}
            className="mb-3 flex w-full items-center gap-3 rounded-2xl border border-accent bg-brand-soft px-4 py-3 text-left active:opacity-80"
          >
            <span className="min-w-0 flex-1">
              <span className="block text-[13px] font-bold text-accent">
                복사한 숙소 링크로 담기
              </span>
              <span className="mt-0.5 block truncate text-[12px] text-muted">
                {clipboard.found ?? "눌러서 클립보드를 확인해요"}
              </span>
            </span>
            <span aria-hidden className="shrink-0 text-[13px] text-accent">
              담기 ›
            </span>
          </button>
        ) : null}

        {/*
          조건 칩. 피그마는 조건이 걸리면 "필터 조건 선택" 칩이 사라져 다시 들어갈 길이 없는데,
          그러면 한 번 건 조건을 풀 수 없다. 칩을 눌러 해제하고 마지막 칩으로 다시 열게 한다
        */}
        <ul className="flex flex-wrap items-center gap-2 pb-3">
          {query.freeCancellation ? (
            <li>
              <FilterChip
                label="무료취소만"
                onRemove={() =>
                  setQuery({ ...query, freeCancellation: false })
                }
              />
            </li>
          ) : null}
          {query.checkInBefore ? (
            <li>
              <FilterChip
                label={`체크인 ${hourLabel(query.checkInBefore)} 이전`}
                onRemove={() => setQuery({ ...query, checkInBefore: null })}
              />
            </li>
          ) : null}
          {query.checkOutAfter ? (
            <li>
              <FilterChip
                label={`체크아웃 ${hourLabel(query.checkOutAfter)} 이후`}
                onRemove={() => setQuery({ ...query, checkOutAfter: null })}
              />
            </li>
          ) : null}
          <li>
            <button
              type="button"
              onClick={() => setStage({ kind: "filter" })}
              className="min-h-8 rounded-full border border-line px-3 text-[13px] text-muted active:bg-surface"
            >
              {filtered ? "조건 바꾸기" : "필터 조건 선택"}
            </button>
          </li>
        </ul>

        <div className="flex items-center justify-between border-t border-line pt-3">
          <p className="text-[14px] font-bold">
            {filtered
              ? `조건에 맞는 숙소 ${list.total}개`
              : `등록된 숙소 후보 ${list.total}개`}
          </p>
          <button
            type="button"
            onClick={() => setStage({ kind: "sort" })}
            className="min-h-11 text-[13px] text-muted active:opacity-60"
          >
            {SORT_LABEL[query.sort]} ▾
          </button>
        </div>

        {candidates.length === 0 && !list.loading ? (
          <div className="flex flex-1 flex-col items-center justify-center gap-2 pb-24 text-center">
            {filtered ? (
              <>
                <p className="text-[15px] font-semibold">
                  조건에 맞는 숙소가 없어요
                </p>
                <p className="text-[13px] leading-relaxed text-muted">
                  조건을 줄이면 더 많은 후보를 볼 수 있어요
                </p>
                <button
                  type="button"
                  onClick={() => setQuery({ ...EMPTY_QUERY, sort: query.sort })}
                  className="mt-1 min-h-11 rounded-full border border-line px-4 text-[13px] font-semibold active:bg-surface"
                >
                  조건 모두 해제
                </button>
              </>
            ) : (
              <>
                <p className="text-[15px] font-semibold">아직 후보가 없어요</p>
                <p className="text-[13px] leading-relaxed text-muted">
                  마음에 든 숙소 링크를 붙여넣으면
                  <br />
                  같은 기준으로 정리해 드려요
                </p>
              </>
            )}
          </div>
        ) : (
          /* 투표 버튼이 목록 마지막 카드를 덮지 않도록 그만큼 바닥을 비운다 */
          <div className="pb-safe-dock">
            <ul className="space-y-3 pb-4">
              {candidates.map((candidate) => (
                <li key={candidate.id}>
                  <CandidateCard
                    candidate={candidate}
                    nights={nights}
                    onOpen={() =>
                      router.push(`/room/${code}/candidate/${candidate.id}`)
                    }
                    /* 댓글은 상세의 마지막 문단이라 해시를 달아 그 자리에서 열리게 한다 */
                    onOpenComments={() =>
                      router.push(
                        `/room/${code}/candidate/${candidate.id}#comments`,
                      )
                    }
                  />
                </li>
              ))}
            </ul>
            <ListEnd
              hasNext={list.hasNext}
              loading={list.loadingMore}
              onReach={list.loadMore}
            />
          </div>
        )}
      </Body>

      {/*
        후보가 없으면 투표를 열 수 없다 — 서버도 NO_CANDIDATES 로 거절한다.
        피그마도 빈 상태 화면에는 이 버튼을 두지 않는다.
      */}
      {candidates.length > 0 ? (
        <FloatingAction label="투표하기" href={`/room/${code}/vote`}>
          🗳
        </FloatingAction>
      ) : null}

      <MembersPopup
        open={membersOpen}
        onClose={() => setMembersOpen(false)}
        code={code}
        board={board}
      />
      <NotificationsPopup
        open={notificationsOpen}
        onClose={() => setNotificationsOpen(false)}
        notifications={notificationList.notifications}
        loading={notificationList.loading}
        onReadAll={() => void notificationList.markAllRead()}
      />
      <PaymentPopup
        open={paymentOpen}
        onClose={() => setPaymentOpen(false)}
        code={code}
        paymentMethods={board.paymentMethods}
        onSaved={reloadBoard}
      />

      {/* 피그마에는 트리거만 있고 펼친 모습이 없어, 숙소 추가와 같은 바텀 시트로 맞췄다 */}
      <Sheet
        open={stage.kind === "sort"}
        onClose={() => setStage({ kind: "closed" })}
        title="정렬 기준"
      >
        <ul className="space-y-1 pb-2">
          {(["LATEST", "PRICE_LOW"] as const).map((value) => (
            <li key={value}>
              <button
                type="button"
                onClick={() => {
                  setQuery({ ...query, sort: value });
                  setStage({ kind: "closed" });
                }}
                aria-pressed={query.sort === value}
                className={`flex min-h-12 w-full items-center justify-between rounded-xl px-3 text-left text-[15px] active:bg-surface ${
                  query.sort === value ? "font-bold text-accent" : ""
                }`}
              >
                {SORT_LABEL[value]}
                {query.sort === value ? <span aria-hidden>✓</span> : null}
              </button>
            </li>
          ))}
        </ul>
      </Sheet>

      <Sheet
        open={stage.kind === "filter"}
        onClose={() => setStage({ kind: "closed" })}
        title="필터 조건"
      >
        <Field label="취소 정책">
          <button
            type="button"
            onClick={() =>
              setQuery({
                ...query,
                freeCancellation: !query.freeCancellation,
              })
            }
            aria-pressed={query.freeCancellation}
            className={`min-h-11 rounded-full border px-4 text-[13px] font-semibold active:opacity-70 ${
              query.freeCancellation
                ? "border-accent bg-brand-soft text-accent"
                : "border-line text-muted"
            }`}
          >
            무료취소 가능한 숙소만
          </button>
        </Field>

        {/* 시각을 읽지 못한 후보는 조건을 걸면 빠진다. 모르는 것을 맞다고 볼 수 없기 때문이다 */}
        <TimeChoiceField
          label="체크인"
          suffix="이전"
          choices={CHECK_IN_CHOICES}
          selected={query.checkInBefore}
          onSelect={(value) => setQuery({ ...query, checkInBefore: value })}
        />
        <TimeChoiceField
          label="체크아웃"
          suffix="이후"
          choices={CHECK_OUT_CHOICES}
          selected={query.checkOutAfter}
          onSelect={(value) => setQuery({ ...query, checkOutAfter: value })}
        />

        <div className="flex gap-2 pt-4">
          <span className="flex-1">
            <Button
              variant="outline"
              onClick={() => setQuery({ ...EMPTY_QUERY, sort: query.sort })}
            >
              조건 해제
            </Button>
          </span>
          <span className="flex-1">
            <Button onClick={() => setStage({ kind: "closed" })}>
              {list.loading ? "적용 중…" : `${list.total}개 보기`}
            </Button>
          </span>
        </div>
      </Sheet>

      <Sheet
        open={stage.kind === "input"}
        onClose={() => setStage({ kind: "closed" })}
        title="숙소 추가하기"
      >
        <p className="pb-3 text-[13px] text-muted">
          야놀자 · 여기어때 · 에어비앤비
        </p>
        {/*
          입력칸이 폭을 다 쓴다. 옆에 붙여넣기 버튼을 두었었는데 쓰이지 않아 없앴다.
          링크는 목록 위의 배너나 공유 시트로 들어오거나, 입력칸을 길게 눌러 붙여넣는다.
        */}
        <TextInput
          value={url}
          onChange={setUrl}
          placeholder="https://"
          inputMode="url"
          autoComplete="url"
          autoFocus
        />
        {pasteFailed ? (
          <p className="pt-2 text-[12px] text-muted">
            클립보드를 읽지 못했어요. 입력칸을 길게 눌러 붙여넣어 주세요.
          </p>
        ) : null}
        <ul className="flex flex-wrap gap-2 pt-3">
          {SAMPLE_LINKS.map((sample) => (
            <li key={sample.platform}>
              <button
                type="button"
                onClick={() => setUrl(sample.url)}
                className="min-h-11 rounded-full border border-line px-3 text-[13px] text-muted active:bg-surface"
              >
                {PLATFORM_LABEL[sample.platform]} 예시
              </button>
            </li>
          ))}
        </ul>
        <div className="pt-4">
          <Button
            disabled={url.trim().length === 0}
            onClick={() => void load(url)}
          >
            추가하기
          </Button>
        </div>
      </Sheet>

      {/* 에어비앤비는 한 번 불러오는 데 외부 요청이 3번 나간다. 기다리는 이유를 적어 둔다 */}
      <Sheet
        open={stage.kind === "loading"}
        onClose={() => setStage({ kind: "closed" })}
        title="숙소 정보를 불러오고 있어요"
      >
        <p className="pb-4 text-[13px] text-muted">
          골룸방에 정해둔 날짜로 다시 조회해요 · 최대 10초
        </p>
        <div className="space-y-2">
          {[0, 1].map((row) => (
            <div
              key={row}
              className="h-20 animate-pulse rounded-2xl bg-surface"
            />
          ))}
        </div>
      </Sheet>

      <Sheet
        open={stage.kind === "saving"}
        onClose={() => setStage({ kind: "closed" })}
        title="후보로 담고 있어요"
      >
        <p className="pb-4 text-[13px] text-muted">
          가격을 다시 확인하느라 몇 초 걸려요
        </p>
        <div className="h-20 animate-pulse rounded-2xl bg-surface" />
      </Sheet>

      <Sheet
        open={stage.kind === "error"}
        onClose={() => setStage({ kind: "closed" })}
        title="불러오지 못했어요"
      >
        <Notice tone="danger">
          {stage.kind === "error" ? stage.message : ""}
        </Notice>
        <p className="py-3 text-[13px] leading-relaxed text-muted">
          주소가 맞는지 확인하고 다시 넣어 주세요. 야놀자 · 여기어때 · 에어비앤비만 읽을 수 있어요.
        </p>
        <Button onClick={() => setStage({ kind: "input" })}>
          링크 다시 넣기
        </Button>
      </Sheet>

      {/* 링크 하나에 방이 여러 개면 원하는 방을 복수로 고른다 */}
      <Sheet
        open={stage.kind === "select"}
        onClose={() => setStage({ kind: "closed" })}
        title={stage.kind === "select" ? stage.preview.stayName : ""}
      >
        {stage.kind === "select" ? (
          <>
            <p className="pb-3 text-[13px] text-muted">
              담을 방을 선택해 주세요 · 방 {stage.preview.rooms.length}개 · 복수
              선택 가능
            </p>
            <ul className="space-y-2">
              {stage.preview.rooms.map((room) => (
                <li key={room.externalRoomId}>
                  <RoomOptionRow
                    room={room}
                    stayName={stage.preview.stayName}
                    nights={nights}
                    selected={picked.includes(room.externalRoomId)}
                    onToggle={() =>
                      setPicked((current) =>
                        current.includes(room.externalRoomId)
                          ? current.filter((id) => id !== room.externalRoomId)
                          : [...current, room.externalRoomId],
                      )
                    }
                  />
                </li>
              ))}
            </ul>
            <div className="pt-4">
              <Button
                disabled={picked.length === 0}
                onClick={() => {
                  const { preview } = stage;
                  void save(preview, picked);
                }}
              >
                {picked.length}개 숙소 추가하기
              </Button>
            </div>
          </>
        ) : null}
      </Sheet>

      <CoachMarks />

      {/*
        새로고침 결과는 사용자가 할 일이 없는 문구라 잠깐 떴다 사라진다.
        목록 위에 자리를 잡으면 뜨고 사라질 때마다 카드가 밀렸다 당겨진다.
      */}
      <Toast
        message={refreshNote}
        onDone={() => setRefreshNote(null)}
        duration={1000}
      />
    </Screen>
  );
}

/** 서버가 주는 안내 문구를 그대로 쓴다. "이미 등록된 숙소입니다" 같은 문구가 여기서 나온다 */
function messageOf(error: unknown): string {
  if (error instanceof ApiError) return error.message;
  return "숙소 정보를 불러오지 못했어요";
}

"use client";

/*
 * 화면과 백엔드 사이의 유일한 통로다.
 * 목 저장소이던 시절에는 모든 값이 동기라 화면이 바로 읽었지만, 이제는 서버에서 오므로
 * 훅이 로딩과 실패를 함께 돌려준다. 화면은 그 셋을 모두 그려야 한다.
 *
 */

import {
  useCallback,
  useEffect,
  useRef,
  useState,
  useSyncExternalStore,
} from "react";
import * as api from "./api";
import { ApiError } from "./api";
import * as local from "./local";
import type {
  Board,
  BoardEvent,
  BoardSummary,
  Candidate,
  Me,
  Notification,
  PaymentMethod,
  Preview,
  ServerCandidate,
  ServerComment,
  Vote,
} from "./types";

/* ── 나 ─────────────────────────────────────────────── */

/*
 * 익명 토큰은 쿠키에 있고 화면은 그것을 볼 수 없다.
 * 그래서 "내가 누구인가"는 서버에 한 번 물어보고 모듈 안에 들고 다닌다 —
 * 페이지를 옮길 때마다 다시 물으면 첫 화면이 매번 깜빡인다.
 */
type MeState = { me: Me | null; loaded: boolean };

let meState: MeState = { me: null, loaded: false };
const meListeners = new Set<() => void>();
let mePending: Promise<void> | null = null;

/** 서버 렌더에는 쿠키를 읽을 방법이 없다. 항상 같은 객체를 돌려줘야 무한 렌더를 피한다 */
const SERVER_ME: MeState = { me: null, loaded: false };

function setMe(next: MeState) {
  meState = next;
  meListeners.forEach((listener) => listener());
}

function subscribeMe(listener: () => void) {
  meListeners.add(listener);
  return () => {
    meListeners.delete(listener);
  };
}

async function loadMe(): Promise<void> {
  try {
    const user = await api.fetchMe();
    setMe({ me: { id: user.id, nickname: user.nickname }, loaded: true });
  } catch (error) {
    // 쿠키가 없으면 401 이다. 처음 온 사람이라는 뜻이지 실패가 아니다
    if (!(error instanceof ApiError)) {
      console.error("사용자 확인 실패", error);
    }
    setMe({ me: null, loaded: true });
  }
}

export function useMe(): { me: Me | null; loading: boolean } {
  const state = useSyncExternalStore(
    subscribeMe,
    () => meState,
    () => SERVER_ME,
  );

  useEffect(() => {
    if (!meState.loaded && mePending === null) {
      mePending = loadMe().finally(() => {
        mePending = null;
      });
    }
  }, []);

  return { me: state.me, loading: !state.loaded };
}

/** 이름만 받고 시작한다. 응답의 쿠키가 이후 모든 요청의 신원이 된다 */
export async function registerMe(nickname: string): Promise<Me> {
  const user = await api.registerUser(nickname);
  const me = { id: user.id, nickname: user.nickname };
  setMe({ me, loaded: true });
  return me;
}

/* ── 참여 중인 골룸방 목록 ──────────────────────────── */

export function useJoinedBoards(): {
  boards: BoardSummary[];
  loading: boolean;
} {
  const { me, loading: meLoading } = useMe();
  /* null 은 "아직 안 받았다"는 뜻이다. 로딩을 따로 두면 effect 안에서 상태를 건드리게 된다 */
  const [loaded, setLoaded] = useState<BoardSummary[] | null>(null);

  useEffect(() => {
    if (meLoading || !me) return;
    let alive = true;
    api
      .fetchJoinedBoards()
      .then((list) => {
        if (alive) setLoaded(list);
      })
      .catch(() => {
        if (alive) setLoaded([]);
      });
    return () => {
      alive = false;
    };
  }, [me, meLoading]);

  // 처음 온 사람은 참여 중인 방이 있을 수 없으므로 기다릴 것도 없다
  if (!meLoading && !me) return { boards: [], loading: false };
  return { boards: loaded ?? [], loading: loaded === null };
}

/* ── 후보 ───────────────────────────────────────────── */

function toCandidate(server: ServerCandidate): Candidate {
  const id = String(server.id);
  return { ...server, id, serverId: server.id };
}

/* ── 골룸방 하나 ────────────────────────────────────── */

export type BoardView = {
  board: Board | null;
  candidates: Candidate[];
  events: BoardEvent[];
  loading: boolean;
  /** 방을 못 찾았을 때의 안내 문구 */
  error: string | null;
  /** 내가 이 방의 참여자인지. 후보 등록과 목록 조회가 참여자 전용이다 */
  joined: boolean;
  /** 등록·삭제 뒤에 목록을 다시 읽는다 */
  reload: () => Promise<void>;
};

type BoardData = {
  /* 어느 골룸방의 값인지 함께 담는다. 주소가 바뀌면 이 값이 낡았다는 것을 렌더가 바로 안다 */
  code: string;
  board: Board | null;
  server: ServerCandidate[];
  error: string | null;
};

/*
 * 상태를 건드리지 않는 순수 읽기다.
 * 호출한 쪽이 결과를 받아 넣으므로, effect 안에서 상태를 동기로 바꾸는 일이 생기지 않는다.
 */
async function fetchBoardData(
  code: string,
  withCandidates: boolean,
): Promise<BoardData> {
  let board: Board | null = null;
  let error: string | null = null;
  let server: ServerCandidate[] = [];

  try {
    board = await api.fetchBoard(code);
  } catch (fetchError) {
    error =
      fetchError instanceof ApiError
        ? fetchError.message
        : "골룸방을 불러오지 못했어요";
  }

  /*
   * 후보 목록은 참여자만 볼 수 있다. 아직 참여하지 않은 사람이 초대 링크로 들어오는 것이
   * 정상 흐름이므로, 여기서 403 이 나도 방 화면 자체는 막지 않는다.
   */
  if (board !== null && withCandidates) {
    try {
      server = await api.fetchCandidates(code);
    } catch {
      server = [];
    }
  }

  return { code, board, server, error };
}

/*
 * 정렬과 필터를 걸어 끊어 받는 화면은 useCandidateList 를 쓰므로 후보를 두 번 읽을 이유가 없다.
 * 그런 화면은 withCandidates 를 꺼서 방 정보만 받아 간다.
 */
export function useBoard(
  code: string,
  { withCandidates = true }: { withCandidates?: boolean } = {},
): BoardView {
  const [data, setData] = useState<BoardData | null>(null);
  const { me, loading: meLoading } = useMe();

  // 좋아요와 알림은 브라우저 저장소에 있어, 다른 탭에서 바뀌면 여기도 따라 갱신된다
  const localState = useSyncExternalStore(
    local.subscribeLocal,
    local.readLocal,
    local.localEmptyState,
  );

  useEffect(() => {
    if (meLoading) return;
    let alive = true;
    fetchBoardData(code, withCandidates).then((next) => {
      if (alive) setData(next);
    });
    return () => {
      alive = false;
    };
  }, [code, meLoading, me, withCandidates]);

  /* 등록·삭제 뒤에 목록을 다시 읽는다. 화면 이벤트에서만 불린다 */
  const reload = useCallback(async () => {
    setData(await fetchBoardData(code, withCandidates));
  }, [code, withCandidates]);

  /*
   * 후보 변경은 알림 수신 여부와 무관하게 방의 모든 참여자가 받아야 한다.
   * 새 참여자가 들어온 것도 이 재조회가 board.members 까지 함께 받아 와 반영한다.
   * SSE 는 best-effort 라(§ useVote 참고) 화면이 보이는 동안 짧게 REST 상태를 대조해
   * 그 구간의 유실도 결국 최신 서버 값으로 수렴시킨다.
   *
   * withCandidates 를 꺼도 이 구독은 유지한다. 후보 목록은 안 받아도 board.members·headcount·
   * joined 는 이 재조회로만 갱신되기 때문이다 — useCandidateList 는 후보 목록만 다시 받을 뿐
   * board 자체는 건드리지 않는다. 같은 화면에 소켓이 두 개 뜨는 낭비는 남아 있지만,
   * board 갱신을 잃는 것보다는 낫다.
   */
  useEffect(() => {
    if (meLoading || !me) return;

    const source = new EventSource(`/api/boards/${code}/candidates/stream`);
    const reconcile = () => void reload();
    source.onopen = reconcile;
    source.onerror = reconcile;
    source.addEventListener("candidate-updated", reconcile);

    const interval = window.setInterval(() => {
      if (document.visibilityState === "visible") {
        reconcile();
      }
    }, 3_000);
    const onVisibilityChange = () => {
      if (document.visibilityState === "visible") {
        reconcile();
      }
    };
    document.addEventListener("visibilitychange", onVisibilityChange);

    return () => {
      source.close();
      window.clearInterval(interval);
      document.removeEventListener("visibilitychange", onVisibilityChange);
    };
  }, [code, me, meLoading, reload]);

  /* 주소가 바뀐 직후에는 이전 골룸방의 값이 남아 있다. 그것을 그리면 잠깐 남의 방이 보인다 */
  const fresh = data !== null && data.code === code;
  const board = fresh ? data.board : null;
  const server = fresh ? data.server : [];

  const candidates: Candidate[] = server.map(toCandidate);

  return {
    board,
    candidates,
    events: localState.events[code] ?? [],
    loading: !fresh,
    error: fresh ? data.error : null,
    joined:
      me !== null &&
      (board?.members.some((member) => member.userId === me.id) ?? false),
    reload,
  };
}

/* ── 후보 목록 (정렬 · 필터 · 이어 받기) ─────────────── */

export type CandidateQuery = {
  sort: "LATEST" | "PRICE_LOW";
  freeCancellation: boolean;
  /** "15:00" 처럼 시:분. 비어 있으면 조건을 걸지 않는다 */
  checkInBefore: string | null;
  checkOutAfter: string | null;
};

export const EMPTY_QUERY: CandidateQuery = {
  sort: "LATEST",
  freeCancellation: false,
  checkInBefore: null,
  checkOutAfter: null,
};

export function hasFilter(query: CandidateQuery): boolean {
  return (
    query.freeCancellation ||
    query.checkInBefore !== null ||
    query.checkOutAfter !== null
  );
}

/** 다시 확인 버튼을 활성으로 그릴지, 회색으로 그릴지를 정하는 값 */
export type RefreshStatus = {
  /** 이 시각 전에는 누를 수 없다. 아직 아무도 누르지 않았으면 null */
  nextRefreshableAt: string | null;
  lastRefreshedBy: string | null;
};

export type CandidateListView = {
  candidates: Candidate[];
  /** 머리말에 쓰는 수. 조건을 걸면 걸러낸 뒤의 수다 */
  total: number;
  hasNext: boolean;
  loading: boolean;
  loadingMore: boolean;
  loadMore: () => void;
  reload: () => Promise<void>;
  /** 목록과 같은 응답에 실려 온다. 그래서 3초 폴링이 잠금 상태까지 같이 나른다 */
  refreshStatus: RefreshStatus;
};

const PAGE_SIZE = 20;

function toParams(query: CandidateQuery, page: number): api.CandidateListParams {
  return {
    sort: query.sort,
    /* 거짓으로 보내면 "무료취소가 아닌 것만" 이 되어 버린다. 켜졌을 때만 싣는다 */
    freeCancellation: query.freeCancellation ? true : undefined,
    checkInBefore: query.checkInBefore ?? undefined,
    checkOutAfter: query.checkOutAfter ?? undefined,
    page,
    size: PAGE_SIZE,
  };
}

/*
 * 화면이 고른 조건으로 서버에서 끊어 받아 아래로 이어 붙인다.
 * 조건이 바뀌면 쌓아 둔 것을 버리고 첫 페이지부터 다시 읽는다.
 */
export function useCandidateList(
  code: string,
  query: CandidateQuery,
  enabled: boolean,
): CandidateListView {
  /* 조건을 객체로 비교하면 렌더마다 새 객체라 매번 다시 읽는다 */
  const key = `${code}|${JSON.stringify(query)}`;

  /*
   * 어느 조건으로 받은 값인지 함께 담는다. 조건이 바뀐 직후에는 이전 조건의 목록이 남아 있는데,
   * 그것을 그리면 잠깐 조건에 맞지 않는 카드가 보인다. 키가 다르면 렌더가 바로 낡았다고 안다.
   */
  const [data, setData] = useState<{
    key: string;
    pages: api.CandidatePage[];
  } | null>(null);
  const [loadingMore, setLoadingMore] = useState(false);

  useEffect(() => {
    if (!enabled) return;
    let alive = true;
    api
      .fetchCandidatePage(code, toParams(query, 0))
      .then((first) => {
        if (alive) setData({ key, pages: [first] });
      })
      .catch(() => {
        if (alive) setData({ key, pages: [] });
      });
    return () => {
      alive = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key, enabled]);

  const fresh = data !== null && data.key === key;
  const pages = fresh ? data.pages : [];
  const last = pages.at(-1) ?? null;
  const hasNext = last?.hasNext ?? false;

  /* 목록 끝이 화면에 들어올 때마다 불린다. 이미 읽는 중이면 겹쳐 부르지 않는다 */
  const loadMore = useCallback(() => {
    if (last === null || !last.hasNext || loadingMore) return;
    setLoadingMore(true);
    api
      .fetchCandidatePage(code, toParams(query, last.page + 1))
      .then((next) =>
        /* 다 읽는 사이 조건이 바뀌었으면 그 결과는 버린다 */
        setData((current) =>
          current === null || current.key !== key
            ? current
            : { key, pages: [...current.pages, next] },
        ),
      )
      .catch(() => undefined)
      .finally(() => setLoadingMore(false));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [code, key, last, loadingMore]);

  /*
   * SSE·폴링이 3초마다 이 reload 를 부른다. 늘 0페이지 한 장만 다시 받으면
   * 아래로 스크롤해 여러 페이지를 이어 받은 사용자가 갑자기 20개로 잘려 보인다.
   * 지금까지 받은 페이지 수만큼만 다시 받아 스크롤 위치를 지킨다.
   */
  const dataRef = useRef(data);
  useEffect(() => {
    dataRef.current = data;
  }, [data]);

  const reload = useCallback(async () => {
    if (!enabled) return;
    const current = dataRef.current;
    const pageCount = current !== null && current.key === key ? Math.max(1, current.pages.length) : 1;
    try {
      // 벗어난 페이지 번호를 물어도 서버는 빈 페이지를 돌려줄 뿐 실패하지 않으니, 앞뒤 페이지의
      // hasNext 를 기다릴 필요 없이 지금까지 받은 페이지 수만큼 한 번에 병렬로 다시 받는다
      const pages = await Promise.all(
        Array.from({ length: pageCount }, (_, page) =>
          api.fetchCandidatePage(code, toParams(query, page)),
        ),
      );
      setData({ key, pages });
    } catch {
      setData({ key, pages: [] });
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [code, key, enabled]);

  const { me, loading: meLoading } = useMe();

  /*
   * 다른 참여자가 올리거나 지운 후보도 이 목록에 실시간으로 반영돼야 한다.
   * SSE 레지스트리는 의도적으로 best-effort라(§ useVote 참고) 화면이 보이는 동안
   * 짧게 REST 상태를 대조해, 그 구간의 유실도 결국 최신 서버 값으로 수렴시킨다.
   */
  useEffect(() => {
    if (!enabled || meLoading || !me) return;

    const source = new EventSource(`/api/boards/${code}/candidates/stream`);
    const reconcile = () => void reload();
    source.onopen = reconcile;
    source.onerror = reconcile;
    source.addEventListener("candidate-updated", reconcile);

    const interval = window.setInterval(() => {
      if (document.visibilityState === "visible") {
        reconcile();
      }
    }, 3_000);
    const onVisibilityChange = () => {
      if (document.visibilityState === "visible") {
        reconcile();
      }
    };
    document.addEventListener("visibilitychange", onVisibilityChange);

    return () => {
      source.close();
      window.clearInterval(interval);
      document.removeEventListener("visibilitychange", onVisibilityChange);
    };
  }, [code, enabled, me, meLoading, reload]);

  /*
   * 지워진 후보는 서버가 목록에 남긴다 — 던진 표와 남긴 코멘트를 지키기 위해서다(#51).
   * 화면에서는 고를 수 없는 카드라 감춘다.
   *
   * 가격을 다시 읽는 쪽도 지워진 것은 건드리지 않아 영구히 예전 기준으로 남는다.
   * 그것을 목록에 두면 "가격이 예전 기준" 배너가 새로 읽어도 사라지지 않는다.
   */
  const received = pages.flatMap((page) => page.candidates);
  const alive = received.filter(
    (candidate) => candidate.availability !== "DELETED",
  );

  /*
   * 서버가 센 개수에는 지워진 후보가 들어 있다. 감춘 만큼 빼야 머리말과 목록이 맞는다.
   *
   * 아직 받지 않은 페이지의 지워진 후보는 셀 수 없다. 다만 지워진 것은 어느 정렬에서도
   * 맨 뒤로 가므로(#51) 뒤쪽 페이지에만 남고, 끝까지 내려가면 저절로 맞는다.
   * 한 페이지에 다 들어오는 방에서는 처음부터 정확하다.
   */
  const hidden = received.length - alive.length;

  return {
    candidates: alive.map(toCandidate),
    total: Math.max(0, (last?.totalElements ?? 0) - hidden),
    hasNext,
    loading: enabled && !fresh,
    loadingMore,
    loadMore,
    reload,
    /* 첫 페이지든 마지막 페이지든 같은 값이 실려 온다. 마지막 것이 제일 최근에 받은 값이다 */
    refreshStatus: {
      nextRefreshableAt: last?.nextRefreshableAt ?? null,
      lastRefreshedBy: last?.lastRefreshedBy ?? null,
    },
  };
}

/* ── 골룸방 만들기와 참여 ───────────────────────────── */

export function createBoard(input: {
  name: string;
  startDate: string;
  endDate: string;
  headcount: number;
}): Promise<Board> {
  return api.createBoard(input);
}

export async function joinBoard(
  code: string,
  nickname: string,
): Promise<Board> {
  const board = await api.joinBoard(code, nickname);
  local.pushEvent(code, "MEMBER_JOINED", nickname, board.name);
  return board;
}

export function changeBoardSettings(
  code: string,
  input: { startDate: string; endDate: string; headcount: number },
): Promise<Board> {
  return api.changeBoardSettings(code, input);
}

/** 결제수단은 골룸방 하나에 붙는다. 참여자별 선택을 교집합 내던 목과 다른 모델이다 */
export function changePaymentMethods(
  code: string,
  methods: PaymentMethod[],
): Promise<Board> {
  return api.changePaymentMethods(code, methods);
}

/* ── 후보 ───────────────────────────────────────────── */

/** 방 목록만 돌려준다. 저장은 아직 일어나지 않는다 */
export async function previewLink(code: string, url: string): Promise<Preview> {
  const preview = await api.previewCandidates(code, url);
  return { ...preview, sourceUrl: url };
}

/** 고른 방마다 카드 한 장. 서버가 외부 페이지를 다시 읽으므로 몇 초 걸린다 */
export async function registerCandidates(
  code: string,
  preview: Preview,
  roomIds: string[],
  actorName: string,
): Promise<Candidate[]> {
  const created = await api.registerCandidates(code, preview.sourceUrl, roomIds);
  local.pushEvent(code, "CANDIDATE_ADDED", actorName, preview.stayName);
  return created.map(toCandidate);
}

export async function removeCandidate(code: string, candidate: Candidate) {
  await api.removeCandidate(code, candidate.serverId);
}

export function refreshCandidatePrices(
  code: string,
): Promise<api.RefreshResult> {
  return api.refreshCandidatePrices(code);
}

/* ── 댓글 ───────────────────────────────────────────── */

export type CommentsView = {
  comments: ServerComment[];
  loading: boolean;
  /** 남기지 못한 이유. 지워진 후보에는 댓글을 달 수 없다 */
  error: string | null;
  add: (content: string) => Promise<void>;
  edit: (commentId: number, content: string) => Promise<void>;
  remove: (commentId: number) => Promise<void>;
};

/*
 * 댓글은 목록을 통째로 다시 읽어 맞춘다.
 * 응답 하나를 배열에 끼워 넣는 편이 빠르지만, 그 사이 남이 남긴 댓글이 보이지 않는다.
 * 같이 이야기하는 자리라 내가 쓴 것보다 남이 쓴 것이 늦게 보이는 쪽이 더 나쁘다.
 */
export function useComments(code: string, candidateId: number): CommentsView {
  const [data, setData] = useState<{
    key: string;
    comments: ServerComment[];
  } | null>(null);
  const [error, setError] = useState<string | null>(null);

  const key = `${code}|${candidateId}`;

  const load = useCallback(async () => {
    try {
      setData({ key, comments: await api.fetchComments(code, candidateId) });
    } catch {
      setData({ key, comments: [] });
    }
  }, [code, candidateId, key]);

  useEffect(() => {
    let alive = true;
    api
      .fetchComments(code, candidateId)
      .then((comments) => {
        if (alive) setData({ key, comments });
      })
      .catch(() => {
        if (alive) setData({ key, comments: [] });
      });
    return () => {
      alive = false;
    };
  }, [code, candidateId, key]);

  /* 어느 후보의 것인지 함께 담아, 다른 후보로 옮긴 직후 남의 댓글이 잠깐 보이지 않게 한다 */
  const fresh = data !== null && data.key === key;

  const run = async (action: () => Promise<unknown>) => {
    setError(null);
    try {
      await action();
      await load();
    } catch (actionError) {
      setError(
        actionError instanceof ApiError
          ? actionError.message
          : "댓글을 남기지 못했어요",
      );
    }
  };

  return {
    comments: fresh ? data.comments : [],
    loading: !fresh,
    error,
    add: (content) => run(() => api.createComment(code, candidateId, content)),
    edit: (commentId, content) => run(() => api.editComment(commentId, content)),
    remove: (commentId) => run(() => api.deleteComment(commentId)),
  };
}

/* ── 투표 ───────────────────────────────────────────── */

export type VoteView = {
  vote: Vote | null;
  loading: boolean;
  /** 방을 못 찾았거나 서버가 응답하지 않았을 때의 안내 문구. 투표가 아직 없는 것과는 다르다 */
  error: string | null;
  reload: () => Promise<void>;
};

type VoteData = { code: string; vote: Vote | null; error: string | null };

/*
 * 이 방에 한 번이라도 열린 투표가 없으면 서버가 404 를 준다.
 * 그건 실패가 아니라 "아직 투표가 시작되지 않았다"는 뜻이라 error 로 다루지 않는다.
 */
async function fetchVoteData(code: string): Promise<VoteData> {
  try {
    const vote = await api.fetchLatestVote(code);
    return { code, vote, error: null };
  } catch (fetchError) {
    if (fetchError instanceof ApiError && fetchError.status === 404) {
      return { code, vote: null, error: null };
    }
    return {
      code,
      vote: null,
      error:
        fetchError instanceof ApiError
          ? fetchError.message
          : "투표 정보를 불러오지 못했어요",
    };
  }
}

export function useVote(code: string): VoteView {
  const [data, setData] = useState<VoteData | null>(null);
  const { me, loading: meLoading } = useMe();
  // 재연결·SSE·사용자 동작이 겹치면 먼저 시작한 오래된 REST 응답이 나중에 도착할 수 있다.
  // 가장 마지막 요청만 화면 상태를 바꾸게 해, 재투표 전의 CLOSED 응답이 새 OPEN 투표를 덮지 못하게 한다.
  const latestRequestRef = useRef(0);

  /* 투표 시작·참여·마감 뒤에 최신 상태를 다시 읽는다. 화면 이벤트와 SSE 트리거 모두 이걸 부른다 */
  const reload = useCallback(async () => {
    const requestId = ++latestRequestRef.current;
    const next = await fetchVoteData(code);
    if (requestId === latestRequestRef.current) {
      setData(next);
    }
  }, [code]);

  useEffect(() => {
    if (meLoading) return;
    void reload();
  }, [code, meLoading, reload]);

  /* 투표가 아직 없어도 방 단위 스트림은 열 수 있다. 시작·투표·마감 모두 같은 신호로 다시 읽는다. */
  useEffect(() => {
    if (meLoading || !me) return;

    const source = new EventSource(`/api/boards/${code}/votes/stream`);
    const reconcile = () => {
      void reload();
    };
    source.onopen = () => {
      reconcile();
    };
    source.onerror = reconcile;
    source.addEventListener("vote-updated", reconcile);

    // SSE 레지스트리는 의도적으로 best-effort라 재연결 사이의 이벤트를 재전송하지 않는다.
    // 보이는 투표 화면에서는 짧게 REST 상태를 대조해, 그 구간의 유실도 결국 최신 서버 값으로 수렴시킨다.
    const interval = window.setInterval(() => {
      if (document.visibilityState === "visible") {
        reconcile();
      }
    }, 3_000);
    const onVisibilityChange = () => {
      if (document.visibilityState === "visible") {
        reconcile();
      }
    };
    document.addEventListener("visibilitychange", onVisibilityChange);

    return () => {
      source.close();
      window.clearInterval(interval);
      document.removeEventListener("visibilitychange", onVisibilityChange);
    };
  }, [code, me, meLoading, reload]);

  const fresh = data !== null && data.code === code;
  const vote = fresh ? data.vote : null;

  return {
    vote,
    loading: !fresh,
    error: fresh ? data.error : null,
    reload,
  };
}

export function startVote(code: string): Promise<Vote> {
  return api.createVote(code);
}

export function castVote(voteId: number, candidateId: number): Promise<Vote> {
  return api.castVote(voteId, candidateId);
}

export function closeVote(voteId: number): Promise<Vote> {
  return api.closeVote(voteId);
}

/* ── 알림 ───────────────────────────────────────────── */

/*
 * 안 읽은 개수는 알림 화면을 안 봐도 헤더 배지로 계속 보여야 해서, me 처럼 모듈에 들고 다니는
 * 전역 상태로 둔다. 이 값을 쓰는 컴포넌트가 하나라도 떠 있는 동안 SSE 를 구독한다.
 */
type UnreadState = { count: number; loaded: boolean };

let unreadState: UnreadState = { count: 0, loaded: false };
const unreadListeners = new Set<() => void>();

const SERVER_UNREAD: UnreadState = { count: 0, loaded: false };

function setUnread(next: UnreadState) {
  unreadState = next;
  unreadListeners.forEach((listener) => listener());
}

function subscribeUnread(listener: () => void) {
  unreadListeners.add(listener);
  return () => {
    unreadListeners.delete(listener);
  };
}

async function reloadUnread(): Promise<void> {
  try {
    const { count } = await api.fetchUnreadCount();
    setUnread({ count, loaded: true });
  } catch {
    // 배지 하나 못 읽는다고 화면을 막을 정도는 아니라 조용히 0 으로 둔다
    setUnread({ count: 0, loaded: true });
  }
}

/*
 * SSE 에는 버전도 재전송 보장도 없다(best-effort, 단일 인스턴스 인메모리 구독). 그래서 이벤트가
 * 실어 온 내용을 믿고 배지 값을 계산하지 않는다 — 이벤트 도착은 "다시 물어봐라"는 신호로만 쓰고,
 * 실제 값은 항상 REST 로 새로 받아온다. 유실·중복·순서 뒤바뀜이 있어도 결국 서버의 최신 값으로
 * 수렴하니 안전하다.
 */
export function useUnreadCount(): number {
  const { me } = useMe();
  const state = useSyncExternalStore(
    subscribeUnread,
    () => unreadState,
    () => SERVER_UNREAD,
  );

  useEffect(() => {
    if (!me) return;
    void reloadUnread();

    const source = new EventSource("/api/notifications/stream");
    // 최초 연결과 재연결 모두 놓친 메시지가 있을 수 있으니 다시 읽는다
    source.onopen = () => {
      void reloadUnread();
    };
    source.addEventListener("notification", () => {
      void reloadUnread();
    });
    return () => {
      source.close();
    };
  }, [me]);

  return state.count;
}

export type NotificationListView = {
  notifications: Notification[];
  loading: boolean;
  hasMore: boolean;
  loadingMore: boolean;
  loadMore: () => Promise<void>;
  markRead: (id: number) => Promise<void>;
  markAllRead: () => Promise<void>;
};

export function useNotifications(): NotificationListView {
  const { me, loading: meLoading } = useMe();
  const [notifications, setNotifications] = useState<Notification[]>([]);
  const [cursor, setCursor] = useState<string | null>(null);
  const [hasMore, setHasMore] = useState(false);
  const [loaded, setLoaded] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);

  useEffect(() => {
    if (meLoading || !me) return;
    let alive = true;
    api.fetchNotifications(null).then((page) => {
      if (!alive) return;
      setNotifications(page.notifications);
      setCursor(page.nextCursor);
      setHasMore(page.hasMore);
      setLoaded(true);
    });
    return () => {
      alive = false;
    };
  }, [me, meLoading]);

  // 새 알림이 오면 이벤트를 이어붙이지 않고 첫 페이지를 통째로 다시 받아온다.
  // 이유는 useUnreadCount 와 같다 — SSE 는 best-effort 라 payload 를 신뢰할 수 없다
  useEffect(() => {
    if (!me) return;

    const refetchFirstPage = () => {
      api.fetchNotifications(null).then((page) => {
        setNotifications(page.notifications);
        setCursor(page.nextCursor);
        setHasMore(page.hasMore);
      });
    };

    const source = new EventSource("/api/notifications/stream");
    // 최초 연결과 재연결 모두, 그 사이 놓쳤을 알림을 확인하러 다시 읽는다
    source.onopen = refetchFirstPage;
    source.addEventListener("notification", refetchFirstPage);
    return () => {
      source.close();
    };
  }, [me]);

  const loadMore = useCallback(async () => {
    if (!hasMore || loadingMore) return;
    setLoadingMore(true);
    try {
      const page = await api.fetchNotifications(cursor);
      setNotifications((current) => [...current, ...page.notifications]);
      setCursor(page.nextCursor);
      setHasMore(page.hasMore);
    } finally {
      setLoadingMore(false);
    }
  }, [cursor, hasMore, loadingMore]);

  const markRead = useCallback(async (id: number) => {
    await api.markNotificationRead(id);
    setNotifications((current) =>
      current.map((item) => (item.id === id ? { ...item, read: true } : item)),
    );
    void reloadUnread();
  }, []);

  const markAllRead = useCallback(async () => {
    await api.markAllNotificationsRead();
    setNotifications((current) => current.map((item) => ({ ...item, read: true })));
    void reloadUnread();
  }, []);

  return {
    notifications,
    loading: !loaded,
    hasMore,
    loadingMore,
    loadMore,
    markRead,
    markAllRead,
  };
}

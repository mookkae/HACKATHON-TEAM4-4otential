"use client";

/*
 * 화면과 백엔드 사이의 유일한 통로다.
 * 목 저장소이던 시절에는 모든 값이 동기라 화면이 바로 읽었지만, 이제는 서버에서 오므로
 * 훅이 로딩과 실패를 함께 돌려준다. 화면은 그 셋을 모두 그려야 한다.
 *
 */

import { useCallback, useEffect, useState, useSyncExternalStore } from "react";
import * as api from "./api";
import { ApiError } from "./api";
import * as local from "./local";
import type {
  Board,
  BoardEvent,
  BoardSummary,
  Candidate,
  Me,
  PaymentMethod,
  Preview,
  ServerCandidate,
  ServerComment,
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

export type CandidateListView = {
  candidates: Candidate[];
  /** 머리말에 쓰는 수. 조건을 걸면 걸러낸 뒤의 수다 */
  total: number;
  hasNext: boolean;
  loading: boolean;
  loadingMore: boolean;
  loadMore: () => void;
  reload: () => Promise<void>;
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

  const reload = useCallback(async () => {
    if (!enabled) return;
    try {
      setData({
        key,
        pages: [await api.fetchCandidatePage(code, toParams(query, 0))],
      });
    } catch {
      setData({ key, pages: [] });
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [code, key, enabled]);

  const server = pages.flatMap((page) => page.candidates).map(toCandidate);

  return {
    candidates: server,
    total: last?.totalElements ?? 0,
    hasNext,
    loading: enabled && !fresh,
    loadingMore,
    loadMore,
    reload,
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

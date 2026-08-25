"use client";

import { useSyncExternalStore } from "react";
import type {
  Board,
  BoardEvent,
  Candidate,
  Me,
  ParsedProperty,
  PaymentMethod,
} from "./types";

/*
 * 백엔드가 붙기 전까지 쓰는 브라우저 저장소 기반 목 구현이다.
 * 익명 토큰 하나로 사용자를 식별하는 방식은 설계 문서 3.2 와 같고,
 * 실제 API 가 생기면 이 파일의 함수 본문만 fetch 로 바꾸면 된다.
 *
 * storage 이벤트를 구독하므로 같은 브라우저의 다른 탭에서 후보를 추가하면
 * 이 탭의 목록이 따라 갱신된다. 폴링으로 대체할 동작을 시연에서 미리 보여줄 수 있다.
 */

const KEY = "golroom:v2";

type State = {
  me: Me | null;
  boards: Record<string, Board>;
};

const EMPTY: State = { me: null, boards: {} };

let cache: State = EMPTY;
let cacheRaw: string | null = null;
const listeners = new Set<() => void>();

function read(): State {
  if (typeof window === "undefined") return EMPTY;
  const raw = window.localStorage.getItem(KEY);
  if (raw === cacheRaw) return cache;
  cacheRaw = raw;
  cache = raw ? (JSON.parse(raw) as State) : EMPTY;
  return cache;
}

function write(next: State) {
  cacheRaw = JSON.stringify(next);
  cache = next;
  window.localStorage.setItem(KEY, cacheRaw);
  listeners.forEach((listener) => listener());
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  const onStorage = (event: StorageEvent) => {
    if (event.key === KEY) {
      cacheRaw = null;
      listener();
    }
  };
  window.addEventListener("storage", onStorage);
  return () => {
    listeners.delete(listener);
    window.removeEventListener("storage", onStorage);
  };
}

/** 서버 렌더 시점에는 저장소를 읽을 수 없으므로 빈 상태를 돌려주고 마운트 후 실제 값으로 채운다 */
export function useStore(): State {
  return useSyncExternalStore(subscribe, read, () => EMPTY);
}

function uid(): string {
  return crypto.randomUUID();
}

/** 시연장에서 불러주기 좋게 헷갈리는 글자(0, O, 1, I)를 뺀 네 자리로 만든다 */
function newCode(existing: Record<string, Board>): string {
  const alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  let code = "";
  do {
    code = Array.from(
      { length: 4 },
      () => alphabet[Math.floor(Math.random() * alphabet.length)],
    ).join("");
  } while (existing[code]);
  return code;
}

function event(
  kind: BoardEvent["kind"],
  actorName: string,
  target: string,
): BoardEvent {
  return { id: uid(), kind, actorName, target, createdAt: Date.now() };
}

/** 방 공동 결제수단은 참여자 전원이 함께 쓸 수 있는 것, 곧 교집합이다 */
export function commonPaymentMethods(board: Board): PaymentMethod[] {
  const withChoice = board.members.filter(
    (member) => member.paymentMethods.length > 0,
  );
  if (withChoice.length === 0) return [];
  return withChoice
    .map((member) => member.paymentMethods)
    .reduce((shared, methods) =>
      shared.filter((method) => methods.includes(method)),
    );
}

export function ensureMe(name: string): Me {
  const state = read();
  const me: Me = {
    id: state.me?.id ?? uid(),
    name,
    paymentMethods: state.me?.paymentMethods ?? [],
  };
  write({ ...state, me });
  return me;
}

/** 내 선택은 방 안의 참여자 정보에도 함께 반영해야 공동 결제수단을 구할 수 있다 */
export function updatePaymentMethods(methods: PaymentMethod[]) {
  const state = read();
  if (!state.me) return;
  const meId = state.me.id;
  const boards = Object.fromEntries(
    Object.entries(state.boards).map(([code, board]) => [
      code,
      {
        ...board,
        members: board.members.map((member) =>
          member.id === meId ? { ...member, paymentMethods: methods } : member,
        ),
      },
    ]),
  );
  write({ ...state, me: { ...state.me, paymentMethods: methods }, boards });
}

export function renameMe(name: string) {
  const state = read();
  if (!state.me) return;
  const meId = state.me.id;
  const boards = Object.fromEntries(
    Object.entries(state.boards).map(([code, board]) => [
      code,
      {
        ...board,
        members: board.members.map((member) =>
          member.id === meId ? { ...member, name } : member,
        ),
        candidates: board.candidates.map((candidate) =>
          candidate.registeredById === meId
            ? { ...candidate, registeredByName: name }
            : candidate,
        ),
      },
    ]),
  );
  write({ ...state, me: { ...state.me, name }, boards });
}

export function createBoard(input: {
  name: string;
  startDate: string;
  endDate: string;
  headcount: number;
}): Board {
  const state = read();
  if (!state.me) throw new Error("이름을 먼저 입력해야 한다");
  const code = newCode(state.boards);
  const board: Board = {
    code,
    name: input.name,
    startDate: input.startDate,
    endDate: input.endDate,
    headcount: input.headcount,
    ownerId: state.me.id,
    members: [
      {
        id: state.me.id,
        name: state.me.name,
        joinedAt: Date.now(),
        paymentMethods: state.me.paymentMethods,
      },
    ],
    candidates: [],
    events: [],
    createdAt: Date.now(),
  };
  write({ ...state, boards: { ...state.boards, [code]: board } });
  return board;
}

export function joinBoard(code: string, name: string) {
  const state = read();
  const board = state.boards[code];
  if (!board) throw new Error("없는 골룸방이다");
  const me = ensureMe(name);
  const next = read();
  const already = board.members.some((member) => member.id === me.id);
  const members = already
    ? board.members.map((member) =>
        member.id === me.id ? { ...member, name } : member,
      )
    : [
        ...board.members,
        {
          id: me.id,
          name,
          joinedAt: Date.now(),
          paymentMethods: me.paymentMethods,
        },
      ];
  const events = already
    ? board.events
    : [event("MEMBER_JOINED", name, board.name), ...board.events];
  write({
    ...next,
    boards: { ...next.boards, [code]: { ...board, members, events } },
  });
}

export function addCandidates(
  code: string,
  parsed: ParsedProperty,
  roomIds: string[],
) {
  const state = read();
  const board = state.boards[code];
  const me = state.me;
  if (!board || !me) return;
  const now = Date.now();
  const added: Candidate[] = parsed.rooms
    .filter((room) => roomIds.includes(room.id))
    .map((room) => ({
      id: uid(),
      platform: parsed.platform,
      sourceUrl: parsed.sourceUrl,
      propertyName: parsed.propertyName,
      area: parsed.area,
      room,
      registeredById: me.id,
      registeredByName: me.name,
      fetchedAt: now,
      likedBy: [],
      comments: [],
    }));
  if (added.length === 0) return;
  write({
    ...state,
    boards: {
      ...state.boards,
      [code]: {
        ...board,
        candidates: [...added, ...board.candidates],
        events: [
          event("CANDIDATE_ADDED", me.name, parsed.propertyName),
          ...board.events,
        ],
      },
    },
  });
}

export function removeCandidate(code: string, candidateId: string) {
  const state = read();
  const board = state.boards[code];
  if (!board) return;
  write({
    ...state,
    boards: {
      ...state.boards,
      [code]: {
        ...board,
        candidates: board.candidates.filter(
          (candidate) => candidate.id !== candidateId,
        ),
      },
    },
  });
}

function mapCandidate(
  state: State,
  code: string,
  candidateId: string,
  change: (candidate: Candidate) => Candidate,
  events?: BoardEvent[],
) {
  const board = state.boards[code];
  if (!board) return;
  write({
    ...state,
    boards: {
      ...state.boards,
      [code]: {
        ...board,
        candidates: board.candidates.map((candidate) =>
          candidate.id === candidateId ? change(candidate) : candidate,
        ),
        events: events ?? board.events,
      },
    },
  });
}

export function toggleLike(code: string, candidateId: string) {
  const state = read();
  const meId = state.me?.id;
  if (!meId) return;
  mapCandidate(state, code, candidateId, (candidate) => ({
    ...candidate,
    likedBy: candidate.likedBy.includes(meId)
      ? candidate.likedBy.filter((id) => id !== meId)
      : [...candidate.likedBy, meId],
  }));
}

export function addComment(code: string, candidateId: string, text: string) {
  const state = read();
  const me = state.me;
  const board = state.boards[code];
  if (!me || !board) return;
  const target = board.candidates.find(
    (candidate) => candidate.id === candidateId,
  );
  mapCandidate(
    state,
    code,
    candidateId,
    (candidate) => ({
      ...candidate,
      comments: [
        ...candidate.comments,
        {
          id: uid(),
          authorId: me.id,
          authorName: me.name,
          text,
          createdAt: Date.now(),
        },
      ],
    }),
    [
      event("COMMENT_ADDED", me.name, target?.propertyName ?? ""),
      ...board.events,
    ],
  );
}

export function updateComment(
  code: string,
  candidateId: string,
  commentId: string,
  text: string,
) {
  const state = read();
  mapCandidate(state, code, candidateId, (candidate) => ({
    ...candidate,
    comments: candidate.comments.map((comment) =>
      comment.id === commentId ? { ...comment, text } : comment,
    ),
  }));
}

export function removeComment(
  code: string,
  candidateId: string,
  commentId: string,
) {
  const state = read();
  mapCandidate(state, code, candidateId, (candidate) => ({
    ...candidate,
    comments: candidate.comments.filter((comment) => comment.id !== commentId),
  }));
}

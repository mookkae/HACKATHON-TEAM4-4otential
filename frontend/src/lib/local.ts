"use client";

/*
 * 서버에 경로가 없는 세 가지만 이 브라우저에 남긴다 — 직접 입력 후보, 좋아요, 알림 목록.
 * 서버 후보와 한 목록에 섞이므로 형태는 같게 두고, serverId 가 null 인지로만 구분한다.
 *
 * 이 파일에 남는 값은 기기를 옮기면 사라진다. 데모에서는 보이지만 다른 참여자에게는 보이지 않는다.
 */

import type { BoardEvent, Candidate, Comment } from "./types";

const KEY = "golroom:local:v1";

type LocalState = {
  /** 골룸방 코드별 직접 입력 후보 */
  manual: Record<string, Candidate[]>;
  /** 후보 id 별 좋아요를 누른 사용자 id */
  likes: Record<string, number[]>;
  /** 후보 id 별 댓글 */
  comments: Record<string, Comment[]>;
  /** 골룸방 코드별 알림 */
  events: Record<string, BoardEvent[]>;
};

const EMPTY: LocalState = { manual: {}, likes: {}, comments: {}, events: {} };

let cache: LocalState = EMPTY;
let cacheRaw: string | null = null;
const listeners = new Set<() => void>();

export function readLocal(): LocalState {
  if (typeof window === "undefined") return EMPTY;
  const raw = window.localStorage.getItem(KEY);
  if (raw === cacheRaw) return cache;
  cacheRaw = raw;
  cache = raw ? (JSON.parse(raw) as LocalState) : EMPTY;
  return cache;
}

function write(next: LocalState) {
  cacheRaw = JSON.stringify(next);
  cache = next;
  window.localStorage.setItem(KEY, cacheRaw);
  listeners.forEach((listener) => listener());
}

export function subscribeLocal(listener: () => void) {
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

export function localEmptyState(): LocalState {
  return EMPTY;
}

/* ── 직접 입력 후보 ─────────────────────────────────── */

export function addManualCandidate(code: string, candidate: Candidate) {
  const state = readLocal();
  write({
    ...state,
    manual: {
      ...state.manual,
      [code]: [candidate, ...(state.manual[code] ?? [])],
    },
  });
}

export function removeManualCandidate(code: string, candidateId: string) {
  const state = readLocal();
  write({
    ...state,
    manual: {
      ...state.manual,
      [code]: (state.manual[code] ?? []).filter(
        (candidate) => candidate.id !== candidateId,
      ),
    },
  });
}

/* ── 좋아요 ─────────────────────────────────────────── */

export function likesOf(candidateId: string): number[] {
  return readLocal().likes[candidateId] ?? [];
}

export function toggleLike(candidateId: string, userId: number) {
  const state = readLocal();
  const current = state.likes[candidateId] ?? [];
  const next = current.includes(userId)
    ? current.filter((id) => id !== userId)
    : [...current, userId];
  write({ ...state, likes: { ...state.likes, [candidateId]: next } });
}

/* ── 댓글 ───────────────────────────────────────────── */

export function commentsOf(candidateId: string): Comment[] {
  return readLocal().comments[candidateId] ?? [];
}

function putComments(candidateId: string, next: Comment[]) {
  const state = readLocal();
  write({
    ...state,
    comments: { ...state.comments, [candidateId]: next },
  });
}

export function addComment(
  candidateId: string,
  author: { id: number; nickname: string },
  text: string,
) {
  putComments(candidateId, [
    ...commentsOf(candidateId),
    {
      id: crypto.randomUUID(),
      authorId: author.id,
      authorName: author.nickname,
      text,
      createdAt: Date.now(),
    },
  ]);
}

export function updateComment(
  candidateId: string,
  commentId: string,
  text: string,
) {
  putComments(
    candidateId,
    commentsOf(candidateId).map((comment) =>
      comment.id === commentId ? { ...comment, text } : comment,
    ),
  );
}

export function removeComment(candidateId: string, commentId: string) {
  putComments(
    candidateId,
    commentsOf(candidateId).filter((comment) => comment.id !== commentId),
  );
}

/* ── 알림 ───────────────────────────────────────────── */

export function pushEvent(
  code: string,
  kind: BoardEvent["kind"],
  actorName: string,
  target: string,
) {
  const state = readLocal();
  const event: BoardEvent = {
    id: crypto.randomUUID(),
    kind,
    actorName,
    target,
    createdAt: Date.now(),
  };
  write({
    ...state,
    events: { ...state.events, [code]: [event, ...(state.events[code] ?? [])] },
  });
}

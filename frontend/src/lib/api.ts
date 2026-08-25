/*
 * 백엔드 호출을 한곳에 모은다.
 * 주소는 항상 같은 오리진의 /api 로 두고, next.config.ts 의 rewrites 가 백엔드로 넘긴다.
 * 브라우저가 보기에 같은 오리진이므로 익명 토큰 쿠키가 그대로 실린다 — 토큰을 화면이 들고 다니지 않는다.
 */

import type {
  Board,
  BoardSummary,
  PaymentMethod,
  Platform,
  ServerCandidate,
} from "./types";

/** 서버가 RFC 9457 ProblemDetail 로 내려주는 실패를 그대로 담는다 */
export class ApiError extends Error {
  readonly status: number;
  /** UNSUPPORTED_LINK, DUPLICATE_CANDIDATE 처럼 화면이 분기에 쓰는 값 */
  readonly code: string | null;

  constructor(status: number, code: string | null, message: string) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
  }
}

type ProblemDetail = { detail?: string; title?: string; code?: string };

async function request<T>(
  path: string,
  init?: { method?: string; body?: unknown },
): Promise<T> {
  const response = await fetch(`/api${path}`, {
    method: init?.method ?? "GET",
    headers: init?.body ? { "Content-Type": "application/json" } : undefined,
    body: init?.body ? JSON.stringify(init.body) : undefined,
    // 익명 토큰이 쿠키라 자격 증명 없이 부르면 전부 401 이 된다
    credentials: "same-origin",
  });

  if (!response.ok) {
    throw await toError(response);
  }
  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}

async function toError(response: Response): Promise<ApiError> {
  try {
    const problem = (await response.json()) as ProblemDetail;
    return new ApiError(
      response.status,
      problem.code ?? null,
      problem.detail ?? problem.title ?? "요청을 처리하지 못했어요",
    );
  } catch {
    // 프록시가 죽었거나 본문이 JSON 이 아닐 때. 이 경우에도 화면은 메시지를 받아야 한다
    return new ApiError(response.status, null, "서버와 통신하지 못했어요");
  }
}

/* ── 사용자 ─────────────────────────────────────────── */

export type ServerUser = { id: number; token: string; nickname: string };

/** 최초 진입. 응답의 Set-Cookie 로 익명 토큰이 심긴다 */
export function registerUser(nickname: string): Promise<ServerUser> {
  return request<ServerUser>("/users", { method: "POST", body: { nickname } });
}

/** 쿠키가 없으면 401 이다. 호출하는 쪽이 "처음 온 사람"으로 다룬다 */
export function fetchMe(): Promise<ServerUser> {
  return request<ServerUser>("/users/me");
}

/* ── 골룸방 ─────────────────────────────────────────── */

export function createBoard(input: {
  name: string;
  startDate: string;
  endDate: string;
  headcount: number;
}): Promise<Board> {
  return request<Board>("/boards", { method: "POST", body: input });
}

export function fetchJoinedBoards(): Promise<BoardSummary[]> {
  return request<BoardSummary[]>("/boards");
}

export function fetchBoard(code: string): Promise<Board> {
  return request<Board>(`/boards/${code}`);
}

export function joinBoard(code: string, nickname: string): Promise<Board> {
  return request<Board>(`/boards/${code}/members`, {
    method: "POST",
    body: { nickname },
  });
}

/** 부분 수정이 아니라 화면이 보여준 체크 상태 전체로 갈아끼운다 */
export function changePaymentMethods(
  code: string,
  paymentMethods: PaymentMethod[],
): Promise<Board> {
  return request<Board>(`/boards/${code}/payment-methods`, {
    method: "PUT",
    body: { paymentMethods },
  });
}

/* ── 숙소 후보 ──────────────────────────────────────── */

export type ServerPreviewRoom = {
  externalRoomId: string;
  name: string;
  totalWon: number | null;
  originalWon: number | null;
  discountRate: number | null;
  checkInText: string | null;
  checkOutText: string | null;
  cancelPolicy: string | null;
  soldOut: boolean;
  imageUrl: string | null;
};

export type ServerPreview = {
  platform: Platform;
  stayName: string;
  address: string | null;
  locationDescription: string | null;
  imageUrl: string | null;
  rooms: ServerPreviewRoom[];
};

/*
 * 미리보기는 저장하지 않는다. 골룸방에 정해둔 날짜·인원으로 외부 사이트를 조회해 방 목록만 돌려준다.
 * 에어비앤비는 여기서만 외부 요청이 3번 나가므로 화면은 로딩을 반드시 보여줘야 한다.
 */
export function previewCandidates(
  code: string,
  url: string,
): Promise<ServerPreview> {
  return request<ServerPreview>(`/boards/${code}/candidates/preview`, {
    method: "POST",
    body: { url },
  });
}

/*
 * 등록은 미리보기 결과를 되돌려 받지 않고 외부 페이지를 다시 읽는다.
 * 클라이언트가 보낸 가격을 그대로 저장하면 위조할 수 있기 때문이다. 그만큼 느리다.
 */
export function registerCandidates(
  code: string,
  url: string,
  roomIds: string[],
): Promise<ServerCandidate[]> {
  return request<ServerCandidate[]>(`/boards/${code}/candidates`, {
    method: "POST",
    body: { url, roomIds },
  });
}

/** 참여자만 볼 수 있다. 등록자 닉네임과 가격이 함께 담기기 때문이다 */
export function fetchCandidates(code: string): Promise<ServerCandidate[]> {
  return request<ServerCandidate[]>(`/boards/${code}/candidates`);
}

export function removeCandidate(code: string, id: number): Promise<void> {
  return request<void>(`/boards/${code}/candidates/${id}`, {
    method: "DELETE",
  });
}

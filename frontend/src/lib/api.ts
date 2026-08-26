/*
 * 백엔드 호출을 한곳에 모은다.
 * 주소는 항상 같은 오리진의 /api 로 두고, next.config.ts 의 rewrites 가 백엔드로 넘긴다.
 * 브라우저가 보기에 같은 오리진이므로 익명 토큰 쿠키가 그대로 실린다 — 토큰을 화면이 들고 다니지 않는다.
 */

import type {
  Board,
  BoardSummary,
  NotificationPage,
  PaymentMethod,
  Platform,
  ServerCandidate,
  ServerComment,
  UnreadCount,
  Vote,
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

/** 방장만 부를 수 있다. 투표가 진행 중이면 서버가 거절한다 — 표의 전제인 가격이 바뀌기 때문이다 */
export function changeBoardSettings(
  code: string,
  input: { startDate: string; endDate: string; headcount: number },
): Promise<Board> {
  return request<Board>(`/boards/${code}/settings`, {
    method: "PUT",
    body: input,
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

/*
 * 목록은 배열이 아니라 개수와 함께 온다. 머리말의 "등록된 숙소 후보 N개" 와
 * 아래로 내렸을 때 더 부를 것이 있는지가 배열에는 실릴 자리가 없기 때문이다.
 *
 * totalElements 는 필터를 적용한 뒤의 개수다. 조건을 걸어 놓고 "등록된 숙소 후보 N개" 라고
 * 쓰면 실제 등록된 수와 어긋나므로, 칩이 걸린 화면은 "조건에 맞는 숙소 N개" 로 적어야 한다.
 */
export type CandidatePage = {
  candidates: ServerCandidate[];
  page: number;
  size: number;
  totalElements: number;
  hasNext: boolean;
  /**
   * 다시 확인 잠금 상태. 누르지 않은 사람도 회색 버튼과 남은 시간을 봐야 하므로 목록에 함께 실린다.
   * 따로 부르게 하면 3초마다 도는 폴링이 두 배가 된다.
   * 아직 아무도 누르지 않은 방은 둘 다 없다.
   */
  nextRefreshableAt?: string | null;
  lastRefreshedBy?: string | null;
};

export type CandidateListParams = {
  sort?: "LATEST" | "PRICE_LOW";
  freeCancellation?: boolean;
  /** "15:00" 처럼 시:분. 체크인이 이 시각 이전인 후보만 남긴다 */
  checkInBefore?: string;
  /** "11:00" 처럼 시:분. 체크아웃이 이 시각 이후인 후보만 남긴다 */
  checkOutAfter?: string;
  page?: number;
  size?: number;
};

/** 참여자만 볼 수 있다. 등록자 닉네임과 가격이 함께 담기기 때문이다 */
export function fetchCandidatePage(
  code: string,
  params: CandidateListParams = {},
): Promise<CandidatePage> {
  const query = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined) query.set(key, String(value));
  }
  const suffix = query.size === 0 ? "" : `?${query}`;

  return request<CandidatePage>(`/boards/${code}/candidates${suffix}`);
}

/*
 * 투표 화면처럼 후보가 전부 필요한 곳이 쓴다.
 * 한 페이지만 받으면 후보가 상한을 넘는 방에서 뒤쪽이 소리 없이 빠지므로 끝까지 이어 받는다.
 */
export async function fetchCandidates(code: string): Promise<ServerCandidate[]> {
  const size = 50;
  const all: ServerCandidate[] = [];

  for (let page = 0; ; page++) {
    const received = await fetchCandidatePage(code, { page, size });
    all.push(...received.candidates);
    if (!received.hasNext) return all;
  }
}

export type RefreshResult = {
  refreshed: number;
  /** 읽지 못했거나 값이 미심쩍어 손대지 않은 카드 수다 — 다음에 부르면 그 카드가 먼저 대상이 된다 */
  remaining: number;
  nextRefreshableAt?: string | null;
  lastRefreshedBy?: string | null;
};

/** 방 참여자 누구나 부를 수 있다. 방 단위 쿨다운 안이면 서버가 409 로 거절한다 */
export function refreshCandidatePrices(code: string): Promise<RefreshResult> {
  return request<RefreshResult>(`/boards/${code}/candidates/refresh`, {
    method: "POST",
  });
}

export function removeCandidate(code: string, id: number): Promise<void> {
  return request<void>(`/boards/${code}/candidates/${id}`, {
    method: "DELETE",
  });
}

/* ── 후보별 댓글 ────────────────────────────────────── */

/*
 * 수정과 삭제는 방 없이 댓글만으로 식별된다. 만들어진 뒤에는 어느 방의 것인지 서버가 안다.
 * mine 은 서버가 판정해 준다 — 화면이 작성자 id 를 요청자와 비교하지 않는다.
 */
export function fetchComments(
  code: string,
  candidateId: number,
): Promise<ServerComment[]> {
  return request<ServerComment[]>(
    `/boards/${code}/candidates/${candidateId}/comments`,
  );
}

export function createComment(
  code: string,
  candidateId: number,
  content: string,
): Promise<ServerComment> {
  return request<ServerComment>(
    `/boards/${code}/candidates/${candidateId}/comments`,
    { method: "POST", body: { content } },
  );
}

export function editComment(
  commentId: number,
  content: string,
): Promise<ServerComment> {
  return request<ServerComment>(`/comments/${commentId}`, {
    method: "PATCH",
    body: { content },
  });
}

export function deleteComment(commentId: number): Promise<void> {
  return request<void>(`/comments/${commentId}`, { method: "DELETE" });
}

/* ── 투표 ───────────────────────────────────────────── */

export function createVote(code: string): Promise<Vote> {
  return request<Vote>(`/boards/${code}/votes`, { method: "POST" });
}

/** 이 방에 한 번이라도 열린 투표가 없으면 404 다 — 화면은 "아직 시작 안 됨"으로 다룬다 */
export function fetchLatestVote(code: string): Promise<Vote> {
  return request<Vote>(`/boards/${code}/votes/latest`);
}

export function castVote(voteId: number, candidateId: number): Promise<Vote> {
  return request<Vote>(`/votes/${voteId}/casts`, {
    method: "POST",
    body: { candidateId },
  });
}

export function closeVote(voteId: number): Promise<Vote> {
  return request<Vote>(`/votes/${voteId}/close`, { method: "POST" });
}

/* ── 알림 ───────────────────────────────────────────── */

export function fetchNotifications(
  cursor: string | null,
  size = 20,
): Promise<NotificationPage> {
  const params = new URLSearchParams({ size: String(size) });
  if (cursor !== null) {
    params.set("cursor", cursor);
  }
  return request<NotificationPage>(`/notifications?${params.toString()}`);
}

export function fetchUnreadCount(): Promise<UnreadCount> {
  return request<UnreadCount>("/notifications/unread-count");
}

export function markNotificationRead(id: number): Promise<void> {
  return request<void>(`/notifications/${id}/read`, { method: "PATCH" });
}

export function markAllNotificationsRead(): Promise<void> {
  return request<void>("/notifications/read-all", { method: "PATCH" });
}

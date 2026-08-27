"use client";

import { useRouter } from "next/navigation";
import { use, useEffect, useRef, useState } from "react";
import { CandidateHero } from "@/components/CandidateCard";
import {
  AppBar,
  Body,
  Button,
  ConfirmSheet,
  Dock,
  Notice,
  Screen,
  TextInput,
} from "@/components/ui";
import {
  cancelLabel,
  candidateState,
  formatSince,
  isDimmed,
  STATE_NOTICE,
  stayTimeLabel,
} from "@/lib/format";
import { removeCandidate, useBoard, useComments, useMe } from "@/lib/store";
import { PLATFORM_LABEL, type Candidate } from "@/lib/types";

/*
 * 카드에 적힌 주소만으로는 "해변 도보 5분" 이 어느 쪽인지 알 수 없어 숙소를 고르기 어렵다.
 *
 * 지도 SDK 를 붙이면 키 발급과 배포 환경마다의 도메인 등록이 따라온다.
 * OpenStreetMap 은 좌표만 넣으면 되는 embed 주소를 열어 두어 그 준비 없이 지도를 띄울 수 있다.
 * 길찾기처럼 제대로 된 일은 기기의 지도 앱이 훨씬 잘하므로 그쪽으로 넘긴다.
 */
function LocationSection({ candidate }: { candidate: Candidate }) {
  const { latitude, longitude, address, locationDescription, stayName } =
    candidate;
  const hasPoint = latitude !== null && longitude !== null;

  if (!hasPoint && !address) return null;

  /* 좌표 하나만 주면 지도가 한 점에 붙어 버린다. 주변이 보이도록 사방을 조금씩 넓힌다 */
  const span = 0.004;
  const embed = hasPoint
    ? `https://www.openstreetmap.org/export/embed.html?bbox=${longitude - span},${latitude - span * 0.75},${longitude + span},${latitude + span * 0.75}&layer=mapnik&marker=${latitude},${longitude}`
    : null;

  /* 좌표를 못 읽은 숙소는 주소로 찾게 한다 */
  const openInMaps = hasPoint
    ? `https://map.kakao.com/link/map/${encodeURIComponent(stayName)},${latitude},${longitude}`
    : `https://map.kakao.com/link/search/${encodeURIComponent(address ?? stayName)}`;

  return (
    <section className="pt-5">
      <h2 className="text-[15px] font-bold">위치</h2>

      {embed ? (
        <iframe
          title={`${stayName} 위치`}
          src={embed}
          loading="lazy"
          className="mt-2 h-40 w-full rounded-2xl border border-line"
        />
      ) : null}

      {address ? <p className="mt-2 text-[13px]">{address}</p> : null}
      {locationDescription ? (
        <p className="mt-0.5 text-[12px] text-muted">{locationDescription}</p>
      ) : null}

      <a
        href={openInMaps}
        target="_blank"
        rel="noreferrer"
        className="mt-2 inline-flex min-h-11 items-center text-[13px] font-semibold text-accent active:opacity-60"
      >
        지도 앱에서 열기 ↗
      </a>
    </section>
  );
}

export default function CandidateDetailPage({
  params,
}: PageProps<"/room/[code]/candidate/[id]">) {
  const { code, id } = use(params);
  const router = useRouter();
  const { me } = useMe();
  const { board, candidates, loading, reload } = useBoard(code);
  const candidate = candidates.find((item) => item.id === id);
  const {
    comments,
    loading: commentsLoading,
    error: commentError,
    add: addComment,
    edit: editComment,
    remove: removeComment,
  } = useComments(code, Number(id));

  const [draft, setDraft] = useState("");
  const [sending, setSending] = useState(false);
  const [editing, setEditing] = useState<number | null>(null);
  const [editText, setEditText] = useState("");
  const [removing, setRemoving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  /* 되돌릴 수 없는 삭제 두 가지. 무엇을 지우려는지 담아 두고 확인을 받는다 */
  const [confirming, setConfirming] = useState<
    { kind: "candidate" } | { kind: "comment"; commentId: number } | null
  >(null);

  const commentSection = useRef<HTMLElement | null>(null);
  const scrolledToComments = useRef(false);

  /*
   * 목록에서 댓글 아이콘으로 들어오면 주소에 #comments 가 붙는다. 그 문단으로 데려간다.
   *
   * 브라우저의 해시 스크롤에 맡길 수 없다. 이 화면이 뜨는 시점에는 방과 댓글이 아직
   * 도착하지 않아 #comments 를 가진 요소가 없고, 그 뒤 목록이 채워지면서 문단이 아래로
   * 밀려 위치가 또 바뀐다. 그래서 둘 다 도착한 뒤 한 번만 옮긴다.
   *
   * 의존성 배열을 두지 않는 것은 "문단이 그려진 첫 렌더"를 미리 알 수 없기 때문이다.
   * 옮긴 뒤에는 ref 가 다시 실행되는 것을 막는다 — 읽는 중에 댓글이 하나 늘어도
   * 화면이 저 혼자 움직이지 않는다.
   */
  useEffect(() => {
    if (scrolledToComments.current) return;
    if (window.location.hash !== "#comments") return;
    if (loading || commentsLoading) return;

    const section = commentSection.current;
    if (!section) return;

    scrolledToComments.current = true;
    section.scrollIntoView({ behavior: "smooth", block: "start" });
  });

  if (loading) {
    return (
      <Screen>
        <AppBar title="숙소 상세" back />
        <Body>
          <div className="space-y-3 pt-4">
            <div className="aspect-[4/3] w-full animate-pulse rounded-2xl bg-surface" />
            <div className="h-6 w-2/3 animate-pulse rounded-lg bg-surface" />
          </div>
        </Body>
      </Screen>
    );
  }

  if (!board || !candidate) {
    return (
      <Screen>
        <AppBar title="숙소 상세" back />
        <Body>
          <div className="pt-10">
            <Notice tone="danger">후보를 찾을 수 없어요</Notice>
          </div>
        </Body>
        <Dock>
          <Button variant="outline" onClick={() => router.replace(`/room/${code}`)}>
            목록으로
          </Button>
        </Dock>
      </Screen>
    );
  }

  /* 올린 사람과 골룸장만 지울 수 있다. 서버가 다시 검사하지만 화면에서 미리 감춘다 */
  const removable =
    me !== null &&
    (candidate.registrant.userId === me.id || board.ownerId === me.id);

  const remove = async () => {
    if (removing) return;
    setRemoving(true);
    setError(null);
    try {
      await removeCandidate(code, candidate);
      await reload();
      router.replace(`/room/${code}`);
    } catch (removeError) {
      setError(
        removeError instanceof Error ? removeError.message : "삭제하지 못했어요",
      );
      setRemoving(false);
      setConfirming(null);
    }
  };

  const confirmRemoval = () => {
    if (confirming === null) return;
    if (confirming.kind === "comment") {
      const { commentId } = confirming;
      setConfirming(null);
      void removeComment(commentId);
      return;
    }
    /* 후보 삭제는 화면을 목록으로 넘기므로 시트를 닫지 않고 그대로 둔다 */
    void remove();
  };

  return (
    <Screen>
      <AppBar
        title="숙소 상세"
        back
        right={
          removable ? (
            <button
              type="button"
              disabled={removing}
              onClick={() => setConfirming({ kind: "candidate" })}
              className="min-h-11 px-2 text-[13px] text-muted active:opacity-60"
            >
              {removing ? "삭제 중…" : "삭제"}
            </button>
          ) : null
        }
      />
      <Body>
        <CandidateHero candidate={candidate} nights={board.nights} />

        {error ? (
          <div className="pt-3">
            <Notice tone="danger">{error}</Notice>
          </div>
        ) : null}

        <dl className="mt-5 space-y-2 border-t border-line pt-4 text-[13px]">
          {stayTimeLabel(candidate) ? (
            <div className="flex gap-3">
              <dt className="w-20 shrink-0 text-muted">체크인/아웃</dt>
              <dd>{stayTimeLabel(candidate)}</dd>
            </div>
          ) : null}
          <div className="flex gap-3">
            <dt className="w-20 shrink-0 text-muted">취소 조건</dt>
            <dd>{cancelLabel(candidate)}</dd>
          </div>
          <div className="flex gap-3">
            <dt className="w-20 shrink-0 text-muted">등록</dt>
            <dd>
              {PLATFORM_LABEL[candidate.platform]} ·{" "}
              {candidate.registrant.nickname} ·{" "}
              {formatSince(candidate.registeredAt)}
            </dd>
          </div>
        </dl>

        <LocationSection candidate={candidate} />

        {/*
          플랫폼이 준 문구를 그대로 담는다. 야놀자는 46개까지 오므로 태그로 흘려보내야
          다른 정보를 밀어내지 않는다
        */}
        {candidate.amenities.length > 0 ? (
          <section className="pt-5">
            <h2 className="text-[15px] font-bold">편의시설</h2>
            <ul className="mt-2 flex flex-wrap gap-2">
              {candidate.amenities.map((amenity) => (
                <li
                  key={amenity}
                  className="rounded-full border border-line px-3 py-1 text-[12px] text-muted"
                >
                  {amenity}
                </li>
              ))}
            </ul>
          </section>
        ) : null}

        {/* 숙소별 논의는 여기에 묶인다. 방 전체 대화와 섞이지 않는다 */}
        <section id="comments" ref={commentSection} className="pt-6">
          <h2 className="text-[15px] font-bold">댓글 {comments.length}</h2>

          {commentError ? (
            <div className="pt-2">
              <Notice tone="danger">{commentError}</Notice>
            </div>
          ) : null}

          <ul className="mt-3 space-y-4">
            {comments.map((comment) => (
              <li key={comment.id}>
                <div className="flex items-start justify-between gap-2">
                  <p className="flex min-w-0 items-baseline gap-2">
                    <span className="truncate text-[13px] font-semibold">
                      {comment.nickname}
                    </span>
                    <span className="shrink-0 text-[12px] text-muted">
                      {formatSince(comment.createdAt)}
                    </span>
                  </p>
                  {/* 내 것인지는 서버가 판정해 준다. 방마다 닉네임이 달라 이름으로는 가릴 수 없다 */}
                  {comment.mine ? (
                    <span className="flex shrink-0 gap-2 text-[12px] text-muted">
                      <button
                        type="button"
                        onClick={() => {
                          setEditing(comment.id);
                          setEditText(comment.content);
                        }}
                        className="active:opacity-60"
                      >
                        수정
                      </button>
                      <button
                        type="button"
                        onClick={() =>
                          setConfirming({
                            kind: "comment",
                            commentId: comment.id,
                          })
                        }
                        className="active:opacity-60"
                      >
                        삭제
                      </button>
                    </span>
                  ) : null}
                </div>
                {editing === comment.id ? (
                  <div className="mt-2 space-y-2">
                    <TextInput value={editText} onChange={setEditText} />
                    <Button
                      onClick={async () => {
                        const next = editText.trim();
                        setEditing(null);
                        if (next) await editComment(comment.id, next);
                      }}
                    >
                      저장
                    </Button>
                  </div>
                ) : (
                  <p className="mt-1 text-[14px] leading-relaxed">
                    {comment.content}
                  </p>
                )}
              </li>
            ))}
            {comments.length === 0 && !commentsLoading ? (
              <li className="text-[13px] text-muted">
                이 숙소에 대한 의견을 남겨보세요
              </li>
            ) : null}
          </ul>

          {/*
            하단 고정 자리는 "예약 페이지로 이동" 이 쓰고 있어 입력칸을 목록 끝에 둔다.
            상세는 스크롤 화면이고 댓글이 마지막 문단이라 읽는 흐름과도 맞는다.
          */}
          <div className="flex gap-2 pt-4">
            <span className="min-w-0 flex-1">
              <TextInput
                value={draft}
                onChange={setDraft}
                placeholder="댓글 입력"
              />
            </span>
            <button
              type="button"
              disabled={draft.trim().length === 0 || !me || sending}
              onClick={async () => {
                const text = draft.trim();
                if (!text) return;
                setSending(true);
                setDraft("");
                await addComment(text);
                setSending(false);
              }}
              className="min-h-12 shrink-0 rounded-xl bg-accent px-4 text-[14px] font-semibold text-white disabled:bg-line disabled:text-muted"
            >
              {sending ? "등록 중…" : "등록"}
            </button>
          </div>
        </section>
      </Body>

      {/*
        목록에서는 이 화면으로 들어올 수 없지만 주소를 직접 열면 닿는다.
        지워졌거나 마감된 방으로 보내면 사용자가 예약 페이지에서야 헛걸음을 알게 된다.
      */}
      <Dock>
        {isDimmed(candidateState(candidate)) ? (
          <p className="flex min-h-12 w-full items-center justify-center rounded-xl bg-surface px-4 text-center text-[14px] font-semibold text-muted">
            {STATE_NOTICE[candidateState(candidate)]}
          </p>
        ) : (
          <a
            href={candidate.linkUrl}
            target="_blank"
            rel="noreferrer"
            className="flex min-h-12 w-full items-center justify-center rounded-xl bg-accent px-4 text-[15px] font-semibold text-white active:opacity-80"
          >
            예약 페이지로 이동
          </a>
        )}
      </Dock>

      {/* 후보를 지우면 달린 댓글까지 함께 사라진다. 그 사실을 문구에 적어 준다 */}
      <ConfirmSheet
        open={confirming !== null}
        title={
          confirming?.kind === "comment" ? "댓글을 지울까요?" : "후보를 지울까요?"
        }
        description={
          confirming?.kind === "comment"
            ? "지운 댓글은 되돌릴 수 없어요."
            : `${candidate.stayName} 이 골룸원 모두의 목록에서 사라지고, 달린 댓글도 함께 지워져요.`
        }
        confirmLabel="지우기"
        pending={confirming?.kind === "candidate" && removing}
        onConfirm={confirmRemoval}
        onCancel={() => setConfirming(null)}
      />
    </Screen>
  );
}

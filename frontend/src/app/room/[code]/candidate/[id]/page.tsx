"use client";

import { useRouter } from "next/navigation";
import { use, useState } from "react";
import { CandidateHero } from "@/components/CandidateCard";
import {
  AppBar,
  Body,
  Button,
  Dock,
  Notice,
  Screen,
  TextInput,
} from "@/components/ui";
import { cancelLabel, formatSince, stayTimeLabel } from "@/lib/format";
import {
  addComment,
  removeCandidate,
  removeComment,
  updateComment,
  useBoard,
  useComments,
  useMe,
} from "@/lib/store";
import { PLATFORM_LABEL } from "@/lib/types";

export default function CandidateDetailPage({
  params,
}: PageProps<"/room/[code]/candidate/[id]">) {
  const { code, id } = use(params);
  const router = useRouter();
  const { me } = useMe();
  const { board, candidates, loading, reload } = useBoard(code);
  const candidate = candidates.find((item) => item.id === id);
  const comments = useComments(id);

  const [draft, setDraft] = useState("");
  const [editing, setEditing] = useState<string | null>(null);
  const [editText, setEditText] = useState("");
  const [removing, setRemoving] = useState(false);
  const [error, setError] = useState<string | null>(null);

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
    }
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
              onClick={() => void remove()}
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
          {candidate.address ? (
            <div className="flex gap-3">
              <dt className="w-20 shrink-0 text-muted">위치</dt>
              <dd>
                {candidate.address}
                {candidate.locationDescription ? (
                  <span className="block text-muted">
                    {candidate.locationDescription}
                  </span>
                ) : null}
              </dd>
            </div>
          ) : null}
          <div className="flex gap-3">
            <dt className="w-20 shrink-0 text-muted">등록</dt>
            <dd>
              {PLATFORM_LABEL[candidate.platform]} ·{" "}
              {candidate.registrant.nickname} ·{" "}
              {formatSince(candidate.registeredAt)}
            </dd>
          </div>
        </dl>

        {/* 숙소별 논의는 여기에 묶인다. 방 전체 대화와 섞이지 않는다 */}
        <section className="pt-6">
          <h2 className="text-[15px] font-bold">댓글 {comments.length}</h2>
          <p className="mt-1 text-[12px] text-muted">
            아직 이 기기에만 저장돼요
          </p>
          <ul className="mt-3 space-y-4">
            {comments.map((comment) => (
              <li key={comment.id}>
                <div className="flex items-start justify-between gap-2">
                  <p className="text-[13px] font-semibold">
                    {comment.authorName}
                  </p>
                  {comment.authorId === me?.id ? (
                    <span className="flex shrink-0 gap-2 text-[12px] text-muted">
                      <button
                        type="button"
                        onClick={() => {
                          setEditing(comment.id);
                          setEditText(comment.text);
                        }}
                        className="active:opacity-60"
                      >
                        수정
                      </button>
                      <button
                        type="button"
                        onClick={() => removeComment(id, comment.id)}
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
                      onClick={() => {
                        if (editText.trim()) {
                          updateComment(id, comment.id, editText.trim());
                        }
                        setEditing(null);
                      }}
                    >
                      저장
                    </Button>
                  </div>
                ) : (
                  <p className="mt-1 text-[14px] leading-relaxed">
                    {comment.text}
                  </p>
                )}
              </li>
            ))}
            {comments.length === 0 ? (
              <li className="text-[13px] text-muted">
                이 숙소에 대한 의견을 남겨보세요
              </li>
            ) : null}
          </ul>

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
              disabled={draft.trim().length === 0 || !me}
              onClick={() => {
                if (!me) return;
                addComment(id, me, draft.trim());
                setDraft("");
              }}
              className="min-h-12 shrink-0 rounded-xl bg-accent px-4 text-[14px] font-semibold text-white disabled:bg-line disabled:text-muted"
            >
              등록
            </button>
          </div>
        </section>
      </Body>

      <Dock>
        <a
          href={candidate.linkUrl}
          target="_blank"
          rel="noreferrer"
          className="flex min-h-12 w-full items-center justify-center rounded-xl bg-accent px-4 text-[15px] font-semibold text-white active:opacity-80"
        >
          예약 페이지로 이동
        </a>
      </Dock>
    </Screen>
  );
}

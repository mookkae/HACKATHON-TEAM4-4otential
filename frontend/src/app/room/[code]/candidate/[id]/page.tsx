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
import { cancellationLabel, nightsBetween } from "@/lib/format";
import {
  addComment,
  removeCandidate,
  removeComment,
  updateComment,
  useStore,
} from "@/lib/store";
import { PLATFORM_LABEL } from "@/lib/types";

export default function CandidateDetailPage({
  params,
}: PageProps<'/room/[code]/candidate/[id]'>) {
  const { code, id } = use(params);
  const router = useRouter();
  const { me, boards } = useStore();
  const board = boards[code];
  const candidate = board?.candidates.find((item) => item.id === id);

  const [draft, setDraft] = useState("");
  const [editing, setEditing] = useState<string | null>(null);
  const [editText, setEditText] = useState("");

  if (!board || !candidate) {
    return (
      <Screen>
        <AppBar title="숙소 상세" back />
        <Body>
          <div className="pt-10">
            <Notice tone="danger">후보를 찾을 수 없어요</Notice>
          </div>
        </Body>
      </Screen>
    );
  }

  const nights = nightsBetween(board.startDate, board.endDate);
  const { room } = candidate;

  return (
    <Screen>
      <AppBar
        title="숙소 상세"
        back
        right={
          <button
            type="button"
            onClick={() => {
              removeCandidate(code, candidate.id);
              router.replace(`/room/${code}`);
            }}
            className="min-h-11 px-2 text-[13px] text-muted active:opacity-60"
          >
            삭제
          </button>
        }
      />
      <Body>
        <CandidateHero candidate={candidate} nights={nights} />

        <dl className="mt-5 space-y-2 border-t border-line pt-4 text-[13px]">
          <div className="flex gap-3">
            <dt className="w-20 shrink-0 text-muted">체크인</dt>
            <dd>
              {room.checkInTime} · 체크아웃 {room.checkOutTime}
            </dd>
          </div>
          <div className="flex gap-3">
            <dt className="w-20 shrink-0 text-muted">인원</dt>
            <dd>
              기준 {room.capacityBase}인 · 최대 {room.capacityMax}인 ·{" "}
              {room.bedConfig}
            </dd>
          </div>
          <div className="flex gap-3">
            <dt className="w-20 shrink-0 text-muted">취소 조건</dt>
            <dd>
              {cancellationLabel(room.cancellation)}
              <span className="block text-muted">{room.cancellation.rawText}</span>
            </dd>
          </div>
          <div className="flex gap-3">
            <dt className="w-20 shrink-0 text-muted">등록</dt>
            <dd>
              {PLATFORM_LABEL[candidate.platform]} ·{" "}
              {candidate.registeredByName}
            </dd>
          </div>
        </dl>

        {room.amenities.length > 0 ? (
          <section className="pt-5">
            <h2 className="text-[13px] font-semibold text-muted">편의시설</h2>
            <ul className="mt-2 flex flex-wrap gap-2">
              {room.amenities.map((amenity) => (
                <li
                  key={amenity}
                  className="rounded-full border border-line px-3 py-2 text-[12px] text-muted"
                >
                  {amenity}
                </li>
              ))}
            </ul>
          </section>
        ) : null}

        {room.benefits.length > 0 ? (
          <section className="pt-5">
            <h2 className="text-[13px] font-semibold text-muted">혜택</h2>
            {/* 해석하지 않고 원문 그대로 보여준다. 추정으로 바꾸면 사용자가 확인할 방법이 없다 */}
            <ul className="mt-2 space-y-1 text-[13px]">
              {room.benefits.map((benefit) => (
                <li key={benefit.rawText}>{benefit.rawText}</li>
              ))}
            </ul>
          </section>
        ) : null}

        {/* 숙소별 논의는 여기에 묶인다. 방 전체 대화와 섞이지 않는다 */}
        <section className="pt-6">
          <h2 className="text-[15px] font-bold">
            댓글 {candidate.comments.length}
          </h2>
          <ul className="mt-3 space-y-4">
            {candidate.comments.map((comment) => (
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
                        onClick={() =>
                          removeComment(code, candidate.id, comment.id)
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
                      onClick={() => {
                        if (editText.trim()) {
                          updateComment(
                            code,
                            candidate.id,
                            comment.id,
                            editText.trim(),
                          );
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
            {candidate.comments.length === 0 ? (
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
              disabled={draft.trim().length === 0}
              onClick={() => {
                addComment(code, candidate.id, draft.trim());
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
          href={candidate.sourceUrl}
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

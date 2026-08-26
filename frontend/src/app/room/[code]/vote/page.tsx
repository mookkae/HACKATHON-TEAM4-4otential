"use client";

import { use, useState } from "react";
import { Thumbnail } from "@/components/CandidateCard";
import { AppBar, Body, Button, Notice, Screen, TabBar } from "@/components/ui";
import { ApiError } from "@/lib/api";
import { priceLabel } from "@/lib/format";
import { castVote, closeVote, startVote, useBoard, useMe, useVote } from "@/lib/store";
import type { VoteCandidate } from "@/lib/types";

/*
 * 아직 투표가 없을 때, 진행 중일 때, 마감됐을 때를 한 화면 안에서 갈라 그린다.
 * 갈아끼우는 화면이 아니라 같은 탭 안의 상태라서, 헤더와 탭바는 셋 다 그대로 유지한다.
 */
export default function VotePage({ params }: PageProps<"/room/[code]/vote">) {
  const { code } = use(params);
  const { board, candidates, loading: boardLoading } = useBoard(code);
  const { me } = useMe();
  const { vote, loading: voteLoading, error, reload } = useVote(code);
  /* 투표 시작·참여·마감은 서버가 거부할 수 있는(VOTE_ALREADY_OPEN, DUPLICATE_CAST 등) 동작이라 결과 fetch 에러와 따로 다룬다 */
  const [actionPending, setActionPending] = useState(false);
  const [actionError, setActionError] = useState<string | null>(null);

  const isOwner = me !== null && board !== null && board.ownerId === me.id;
  const myNickname = board?.members.find((member) => member.userId === me?.id)?.nickname;

  const start = async () => {
    if (actionPending) return;
    setActionPending(true);
    setActionError(null);
    try {
      await startVote(code);
      await reload();
    } catch (startError) {
      setActionError(
        startError instanceof ApiError ? startError.message : "투표를 시작하지 못했어요",
      );
    } finally {
      setActionPending(false);
    }
  };

  const cast = async (candidateId: number) => {
    if (actionPending) return;
    setActionPending(true);
    setActionError(null);
    try {
      await castVote(vote!.voteId, candidateId);
      await reload();
    } catch (castError) {
      setActionError(
        castError instanceof ApiError ? castError.message : "투표하지 못했어요",
      );
    } finally {
      setActionPending(false);
    }
  };

  const close = async () => {
    if (actionPending) return;
    setActionPending(true);
    setActionError(null);
    try {
      await closeVote(vote!.voteId);
      await reload();
    } catch (closeError) {
      setActionError(
        closeError instanceof ApiError ? closeError.message : "투표를 종료하지 못했어요",
      );
    } finally {
      setActionPending(false);
    }
  };

  return (
    <Screen>
      <AppBar title="투표" backHref={`/room/${code}`} />
      <Body>
        {board ? (
          <h1 className="pt-2 text-[22px] font-bold leading-snug">
            {board.name} 투표
          </h1>
        ) : null}

        {boardLoading || voteLoading ? (
          <div className="mt-6 h-40 animate-pulse rounded-2xl bg-surface" />
        ) : error ? (
          <div className="pt-4">
            <Notice tone="danger">{error}</Notice>
          </div>
        ) : !vote ? (
          <EmptyVote
            candidateCount={candidates.length}
            isOwner={isOwner}
            pending={actionPending}
            onStart={() => void start()}
          />
        ) : vote.status === "OPEN" ? (
          <OpenVote
            vote={vote}
            isOwner={isOwner}
            myNickname={myNickname}
            pending={actionPending}
            onCast={cast}
            onClose={() => void close()}
          />
        ) : (
          <ClosedVote
            vote={vote}
            isOwner={isOwner}
            pending={actionPending}
            onRestart={() => void start()}
          />
        )}

        {actionError ? (
          <div className="pt-4">
            <Notice tone="danger">{actionError}</Notice>
          </div>
        ) : null}
      </Body>
      <TabBar code={code} active="vote" />
    </Screen>
  );
}

function EmptyVote({
  candidateCount,
  isOwner,
  pending,
  onStart,
}: {
  candidateCount: number;
  isOwner: boolean;
  pending: boolean;
  onStart: () => void;
}) {
  return (
    <div className="flex flex-1 flex-col items-center justify-center gap-2 pb-24 text-center">
      <p className="text-[15px] font-semibold">아직 투표가 시작되지 않았어요</p>
      <p className="text-[13px] leading-relaxed text-muted">
        {isOwner
          ? "후보가 모였다면 투표를 시작해 보세요"
          : "골룸장이 투표를 시작하면 알려드릴게요"}
      </p>
      {isOwner ? (
        <div className="mt-4 w-full max-w-[240px]">
          <Button disabled={candidateCount === 0 || pending} onClick={onStart}>
            투표 시작
          </Button>
          {candidateCount === 0 ? (
            <p className="mt-2 text-[12px] text-muted">
              숙소 후보를 먼저 추가해 주세요
            </p>
          ) : null}
        </div>
      ) : null}
    </div>
  );
}

/** 후보 카드에 반복해서 쓰는 주소 요약. 둘 다 없으면 그 줄 자체를 그리지 않는다 */
function candidatePlace(candidate: { address: string | null; locationDescription: string | null }) {
  return [candidate.address, candidate.locationDescription]
    .filter((part) => part && part.trim().length > 0)
    .join(" · ");
}

/** 득표율 막대. 0%일 때는 채워진 부분이 없어 안에 글자를 넣을 자리가 없다 */
function VoteProgressBar({ percentage, voteCount }: { percentage: number; voteCount: number }) {
  return (
    <div className="flex items-center gap-2">
      <div className="h-[18px] flex-1 overflow-hidden rounded bg-surface">
        <div
          className="flex h-full items-center justify-end rounded bg-accent px-1.5 transition-all"
          style={{ width: `${percentage}%` }}
        >
          {percentage > 0 ? (
            <span className="text-[10px] font-bold text-white">{percentage}%</span>
          ) : null}
        </div>
      </div>
      <span className="shrink-0 text-[13px] font-bold">{voteCount}표</span>
    </div>
  );
}

/** 표를 받은 사람이 없으면 줄 자체를 지우지 않고 자리만 비워, 카드 높이가 후보마다 들쭉날쭉해지지 않게 한다 */
function VotersLine({ voters }: { voters: string[] }) {
  return (
    <p className={`text-[11px] text-muted ${voters.length === 0 ? "invisible" : ""}`}>
      투표자: {voters.length > 0 ? voters.join(", ") : "-"}
    </p>
  );
}

function OpenVote({
  vote,
  isOwner,
  myNickname,
  pending,
  onCast,
  onClose,
}: {
  vote: NonNullable<ReturnType<typeof useVote>["vote"]>;
  isOwner: boolean;
  myNickname: string | undefined;
  pending: boolean;
  onCast: (candidateId: number) => void;
  onClose: () => void;
}) {
  return (
    <div className="pt-5">
      <div className="flex items-center justify-between gap-3">
        <div className="flex items-center gap-3.5">
          <div className="flex items-center gap-2">
            <img src="/icons/vote-box.svg" alt="" className="size-5" />
            <span className="text-[16px] font-bold">투표 진행 중</span>
          </div>
          <span className="flex items-baseline gap-1 text-[12px] text-muted">
            투표자 <span className="text-[16px] font-bold text-accent">{vote.votedCount}/{vote.participantCount}</span>
          </span>
        </div>
        {isOwner ? (
          <button
            type="button"
            disabled={pending}
            onClick={onClose}
            className="flex h-[49px] shrink-0 items-center justify-center rounded border border-line bg-background px-5 text-[16px] font-medium active:bg-surface disabled:opacity-40"
          >
            투표 종료
          </button>
        ) : null}
      </div>

      <ul className="mt-4 -mx-5">
        {vote.candidates.map((candidate) => (
          <li key={candidate.candidate.id} className="border-b border-line px-5 py-5 last:border-b-0">
            <VoteCandidateRow
              candidate={candidate}
              alreadyVoted={myNickname !== undefined && candidate.voters.includes(myNickname)}
              pending={pending}
              onVote={() => onCast(candidate.candidate.id)}
            />
          </li>
        ))}
      </ul>
    </div>
  );
}

function VoteCandidateRow({
  candidate,
  alreadyVoted,
  pending,
  onVote,
}: {
  candidate: VoteCandidate;
  alreadyVoted: boolean;
  pending: boolean;
  onVote: () => void;
}) {
  const place = candidatePlace(candidate.candidate);

  return (
    <div className="relative">
      <div className="flex items-start gap-3 pr-[84px]">
        <Thumbnail seed={candidate.candidate.stayName} src={candidate.candidate.imageUrl} size="sm" />
        <div className="min-w-0 flex-1">
          <p className="truncate text-[15px] font-bold">{candidate.candidate.stayName}</p>
          {place ? <p className="mt-0.5 truncate text-[12px] text-muted">{place}</p> : null}
          <p className="mt-0.5 text-[15px] font-bold">
            {priceLabel(candidate.candidate.totalWon) ?? "가격 정보 없음"}
          </p>
        </div>
      </div>
      <button
        type="button"
        disabled={alreadyVoted || pending}
        onClick={onVote}
        className={`absolute right-0 top-0 flex h-[29px] w-[74px] items-center justify-center rounded text-[14px] font-medium transition-opacity disabled:opacity-70 ${
          alreadyVoted
            ? "bg-accent text-white"
            : "border border-foreground text-foreground active:bg-surface disabled:opacity-40"
        }`}
      >
        {alreadyVoted ? "투표 완료" : "투표하기"}
      </button>
      <div className="mt-3">
        <VoteProgressBar percentage={candidate.percentage} voteCount={candidate.voteCount} />
        <div className="mt-1.5">
          <VotersLine voters={candidate.voters} />
        </div>
      </div>
    </div>
  );
}

function ClosedVote({
  vote,
  isOwner,
  pending,
  onRestart,
}: {
  vote: NonNullable<ReturnType<typeof useVote>["vote"]>;
  isOwner: boolean;
  pending: boolean;
  onRestart: () => void;
}) {
  const ranked = [...vote.candidates].sort((a, b) => b.percentage - a.percentage || b.voteCount - a.voteCount);
  const winnerIds = new Set(vote.winners.map((winner) => winner.candidate.id));

  return (
    <div className="pt-5">
      <div className="text-center">
        <p className="text-[20px] font-medium text-accent">투표가 완료되었습니다</p>
        <img
          src="/illustrations/vote-celebration.png"
          alt=""
          className="mx-auto mt-1 h-[110px] w-auto object-contain"
        />
      </div>

      <ul className="mt-2 space-y-3">
        {vote.winners.map((winner) => {
          const place = candidatePlace(winner.candidate);
          return (
            <li key={winner.candidate.id} className="rounded-[20px] border-2 border-accent bg-accent/[0.03] p-4">
              <div className="flex items-center gap-3">
                <Thumbnail seed={winner.candidate.stayName} src={winner.candidate.imageUrl} size="sm" />
                <div className="min-w-0 flex-1">
                  <p className="truncate text-[15px] font-bold">{winner.candidate.stayName}</p>
                  {place ? <p className="mt-0.5 truncate text-[12px] text-muted">{place}</p> : null}
                  <p className="mt-0.5 text-[15px] font-bold">
                    {priceLabel(winner.candidate.totalWon) ?? "가격 정보 없음"}
                  </p>
                </div>
              </div>
              <a
                href={winner.candidate.linkUrl}
                target="_blank"
                rel="noreferrer"
                className="mt-3 flex h-[49px] items-center justify-center gap-1 rounded border border-line bg-background text-[14px] active:bg-surface"
              >
                <img src="/icons/external-link.svg" alt="" className="size-5" />
                예약 페이지로 이동
              </a>
            </li>
          );
        })}
      </ul>

      <p className="mt-6 text-[14px] text-muted">투표 결과</p>
      <ul className="mt-3 space-y-4 border-t border-line pt-4">
        {ranked.map((candidate) => (
          <li key={candidate.candidate.id}>
            <p className="flex items-center gap-1 text-[15px] font-medium">
              {candidate.candidate.stayName}
              {winnerIds.has(candidate.candidate.id) ? <span className="text-accent">✓</span> : null}
            </p>
            <div className="mt-2">
              <VoteProgressBar percentage={candidate.percentage} voteCount={candidate.voteCount} />
              <div className="mt-1.5">
                <VotersLine voters={candidate.voters} />
              </div>
            </div>
          </li>
        ))}
      </ul>

      {isOwner ? (
        <div className="mt-6 flex justify-center">
          <button
            type="button"
            disabled={pending}
            onClick={onRestart}
            className="flex h-[49px] items-center justify-center rounded border border-line bg-background px-5 text-[14px] active:bg-surface disabled:opacity-40"
          >
            재투표하기
          </button>
        </div>
      ) : null}
    </div>
  );
}

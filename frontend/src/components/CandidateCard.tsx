"use client";

import type { ReactNode } from "react";
import {
  cancelLabel,
  candidateState,
  formatKrw,
  formatSince,
  isDimmed,
  STATE_NOTICE,
  stayTimeLabel,
} from "@/lib/format";
import {
  PLATFORM_BRAND,
  type Candidate,
  type Platform,
  type PreviewRoom,
} from "@/lib/types";

/*
 * 서버가 숙소 사진 주소를 주지만 플랫폼이 막아 두면 깨진 이미지가 뜬다.
 * 그때 빈 회색 상자를 두면 카드가 망가져 보이므로, 이름에서 만든 고정 색으로 자리를 채운다.
 * 같은 숙소는 항상 같은 색이라 목록에서 구분이 된다.
 */
export function Thumbnail({
  seed,
  src,
  size,
}: {
  seed: string;
  src: string | null;
  size: "sm" | "lg";
}) {
  const hue =
    Array.from(seed).reduce((sum, char) => sum + char.charCodeAt(0), 0) % 360;
  const shape =
    size === "sm"
      ? "size-[72px] shrink-0 rounded-xl"
      : "aspect-[4/3] w-full rounded-2xl";
  const fallback = `linear-gradient(140deg, hsl(${hue} 34% 88%), hsl(${(hue + 40) % 360} 30% 78%))`;

  return (
    <div
      aria-hidden
      className={`${shape} bg-cover bg-center`}
      style={{
        backgroundImage: src ? `url(${src}), ${fallback}` : fallback,
      }}
    />
  );
}

/** 정가가 있을 때만 취소선과 할인율을 그린다. 에어비앤비는 정가를 주지 않아 항상 없다 */
function PriceLine({
  totalWon,
  originalWon,
  discountRate,
  big,
  dimmed,
}: {
  totalWon: number;
  originalWon: number | null;
  discountRate: number | null;
  big?: boolean;
  /* 담을 수 없는 카드에서는 최종가도 물러난다. 정가 취소선은 원래도 회색이라 그대로 둔다 */
  dimmed?: boolean;
}) {
  return (
    <p className="flex flex-wrap items-baseline gap-1.5">
      {originalWon !== null ? (
        <span className="text-[12px] text-muted line-through">
          {formatKrw(originalWon)}
        </span>
      ) : null}
      {discountRate !== null ? (
        <span className="text-[12px] font-bold text-danger">
          {discountRate}%
        </span>
      ) : null}
      <span
        className={`${big ? "text-[22px]" : "text-[17px]"} font-bold ${
          dimmed ? "text-muted" : ""
        }`}
      >
        {formatKrw(totalWon)}
      </span>
    </p>
  );
}

/*
 * 어느 사이트에서 온 값인지 이름에만 두른다.
 * 카드 전체를 감싸면 목록에서 카드끼리 구분되지 않고, 강조하려던 출처도 같이 묻힌다.
 */
function PlatformBadge({ platform }: { platform: Platform }) {
  const brand = PLATFORM_BRAND[platform];

  return (
    <span
      className="inline-flex shrink-0 items-center gap-1 rounded-md border py-0.5 pl-1 pr-1.5 text-[11px] font-semibold"
      style={{
        // 브랜드 색을 그대로 칠하면 카드에서 가격보다 먼저 눈에 띈다. 테두리와 배경은 옅게 깐다
        borderColor: `${brand.color}40`,
        backgroundColor: `${brand.color}14`,
        color: brand.color,
      }}
    >
      <img src={brand.mark} alt="" aria-hidden className="size-3.5 rounded-[3px]" />
      {brand.label}
    </span>
  );
}

/*
 * 취소정책과 체크인/아웃. 숙소를 고르는 기준이라 카드 아래에서 흘려보내지 않고 각각 담아 둔다.
 * 피그마의 status-chip 자리다.
 */
function StatusChip({ children }: { children: ReactNode }) {
  return (
    <span className="rounded-md border border-line bg-surface px-2 py-1 text-[12px] text-muted-strong">
      {children}
    </span>
  );
}

/*
 * Figma 홈 화면의 후보 카드다.
 * 가격이 비어 있으면 그 날짜에 예약이 불가능하다는 뜻이라 0 원 대신 사유를 적는다.
 */
export function CandidateCard({
  candidate,
  nights,
  onOpen,
  onOpenComments,
}: {
  candidate: Candidate;
  nights: number;
  onOpen?: () => void;
  onOpenComments?: () => void;
}) {
  const state = candidateState(candidate);
  const dimmed = isDimmed(state);
  const place = [candidate.address, candidate.locationDescription]
    .filter((part) => part && part.trim().length > 0)
    .join(" · ");

  return (
    <article
      className={`rounded-2xl border border-line p-3 ${
        dimmed ? "bg-surface" : ""
      }`}
    >
      {/* 플랫폼마다 가격과 혜택이 다른 것이 이 기능의 핵심이라 출처를 흐리지 않는다 */}
      <div className="flex items-center gap-2 pb-2 text-[12px] text-muted">
        <PlatformBadge platform={candidate.platform} />
        <span className="min-w-0 truncate">
          {candidate.registrant.nickname} 등록 ·{" "}
          {formatSince(candidate.registeredAt)}
          {/*
            다시 확인에 실패한 카드는 값과 함께 이 시각도 그대로다.
            그래서 실패를 따로 표시하지 않아도 "3일 전 확인" 이 그 역할을 한다.
            한 번도 다시 확인하지 않았으면 등록 시각과 같은 말이라 적지 않는다.
          */}
          {candidate.checkedAt
            ? ` · ${formatSince(candidate.checkedAt)} 확인`
            : ""}
        </span>
      </div>

      <div className="flex gap-3">
        <Thumbnail
          seed={candidate.stayName + candidate.roomName}
          src={candidate.imageUrl}
          size="sm"
        />

        {/*
          예약할 수 없는 후보는 상세로 못 들어간다. 들어가 봐야 지도와 편의시설뿐인데
          "예약 페이지로 이동" 이 눌리면 이미 없는 방으로 보내게 된다.
          카드에 사유가 이미 적혀 있어 눌러서 더 알아낼 것도 없다.
        */}
        <button
          type="button"
          onClick={onOpen}
          disabled={dimmed}
          aria-label={dimmed ? `${candidate.stayName} — ${STATE_NOTICE[state]}` : undefined}
          className="min-w-0 flex-1 text-left disabled:cursor-default"
        >
          <h3
            className={`truncate text-[16px] font-bold ${
              dimmed ? "text-muted" : ""
            }`}
          >
            {candidate.stayName}
          </h3>
          <p className="mt-0.5 truncate text-[12px] text-muted-strong">
            {candidate.roomName}
          </p>
          {place ? (
            <p className="mt-0.5 truncate text-[12px] text-muted">{place}</p>
          ) : null}

          {candidate.totalWon === null ? null : (
            <div className="mt-2">
              <p className="text-[11px] text-muted">{nights}박 총액</p>
              <PriceLine
                totalWon={candidate.totalWon}
                originalWon={candidate.originalWon}
                discountRate={candidate.discountRate}
                dimmed={dimmed}
              />
              {/*
                여기어때만 주고 없을 때가 더 많다. 없으면 줄 자체를 그리지 않는다.
                담을 수 없는 카드에서는 혜택도 지운다 — 쓸 수 없는 할인이다
              */}
              {candidate.benefit && !dimmed ? (
                <p className="mt-0.5 text-[11px] text-muted">
                  {candidate.benefit}
                </p>
              ) : null}
            </div>
          )}
        </button>

      </div>

      {/*
        담을 수 없는 카드에서는 취소정책과 체크인 시각을 지운다.
        남겨 두면 아직 고를 수 있는 것처럼 읽힌다. 그 자리에 왜 담을 수 없는지를 적는다.
      */}
      {STATE_NOTICE[state] ? (
        <p className="py-4 text-center text-[20px] font-bold leading-[1.4] text-muted">
          {STATE_NOTICE[state]}
        </p>
      ) : (
        <div className="mt-2 flex flex-wrap items-center gap-2 text-[12px]">
          <StatusChip>{cancelLabel(candidate)}</StatusChip>
          {stayTimeLabel(candidate) ? (
            <StatusChip>{stayTimeLabel(candidate)}</StatusChip>
          ) : null}
        </div>
      )}

      {/* 남이 이 숙소를 두고 무슨 말을 했는지가 카드에서 바로 보여야 눌러 볼 마음이 든다 */}
      <div className="mt-2 flex items-center border-t border-line pt-2 text-[12px] text-muted-strong">
        {/*
          마감된 후보도 댓글은 열어 준다. 제목으로 들어가는 길은 막아 두었지만 상세의
          하단 자리가 마감 문구로 바뀌어 예약으로 새어 나갈 곳이 없고, 왜 접었는지가
          적혀 있는 곳이 댓글이라 오히려 마감된 카드에서 더 읽을 것이 있다.

          py 와 -my 로 누를 자리만 넓힌다. 줄 높이를 키우면 카드가 피그마와 어긋난다.
        */}
        <button
          type="button"
          onClick={onOpenComments}
          aria-label={`댓글 ${candidate.commentCount}개 보기`}
          className="-my-2 ml-auto flex items-center gap-1 py-2 pl-4 active:opacity-60"
        >
          <img src="/icons/chat.svg" alt="" className="size-[18px]" />
          {candidate.commentCount}
        </button>
      </div>
    </article>
  );
}

export function CandidateHero({
  candidate,
  nights,
}: {
  candidate: Candidate;
  nights: number;
}) {
  const place = [candidate.address, candidate.locationDescription]
    .filter((part) => part && part.trim().length > 0)
    .join(" · ");
  const heroState = candidateState(candidate);
  const heroDimmed = isDimmed(heroState);

  return (
    <section>
      <Thumbnail
        seed={candidate.stayName + candidate.roomName}
        src={candidate.imageUrl}
        size="lg"
      />
      <div className="mt-3 flex items-center gap-2">
        <PlatformBadge platform={candidate.platform} />
      </div>
      <h2
        className={`mt-1.5 text-[19px] font-bold ${heroDimmed ? "text-muted" : ""}`}
      >
        {candidate.stayName}
      </h2>
      <p className="mt-0.5 text-[13px] text-muted-strong">{candidate.roomName}</p>
      {place ? <p className="text-[13px] text-muted">{place}</p> : null}
      <p className="mt-3 text-[11px] text-muted">{nights}박 총액</p>
      {candidate.totalWon === null ? null : (
        <PriceLine
          totalWon={candidate.totalWon}
          originalWon={candidate.originalWon}
          discountRate={candidate.discountRate}
          big
          dimmed={heroDimmed}
        />
      )}
      {STATE_NOTICE[heroState] ? (
        <p className="mt-1 text-[20px] font-bold leading-[1.4] text-muted">
          {STATE_NOTICE[heroState]}
        </p>
      ) : null}
    </section>
  );
}

/** 링크 하나에 방이 여러 개일 때 고르는 행. 담을 수 없는 방도 사유와 함께 보여준다 */
export function RoomOptionRow({
  room,
  stayName,
  nights,
  selected,
  onToggle,
}: {
  room: PreviewRoom;
  stayName: string;
  nights: number;
  selected: boolean;
  onToggle: () => void;
}) {
  /* 아직 담기 전이라 지워진 상태는 있을 수 없다. 매진과 가격 없음만 걸린다 */
  const state = candidateState(room);
  const blocked = isDimmed(state);

  return (
    <button
      type="button"
      disabled={blocked}
      onClick={onToggle}
      aria-pressed={selected}
      className={`flex w-full gap-3 rounded-2xl border p-3 text-left transition-colors ${
        blocked
          ? "border-line opacity-50"
          : selected
            ? "border-accent bg-surface"
            : "border-line active:bg-surface"
      }`}
    >
      <Thumbnail seed={stayName + room.name} src={room.imageUrl} size="sm" />
      <div className="min-w-0 flex-1">
        <p className="truncate text-[15px] font-bold">
          {room.name}
          {selected ? " ✓" : ""}
        </p>
        <p className="mt-0.5 truncate text-[12px] text-muted">
          {cancelLabel(room)}
        </p>
        {stayTimeLabel(room) ? (
          <p className="mt-0.5 truncate text-[12px] text-muted">
            {stayTimeLabel(room)}
          </p>
        ) : null}
        {STATE_NOTICE[state] ? (
          <p className="mt-1 text-[13px] font-semibold text-danger">
            {STATE_NOTICE[state]}
          </p>
        ) : (
          <div className="mt-1">
            <p className="text-[11px] text-muted">{nights}박 총액</p>
            <PriceLine
              totalWon={room.totalWon as number}
              originalWon={room.originalWon}
              discountRate={room.discountRate}
            />
          </div>
        )}
      </div>
    </button>
  );
}

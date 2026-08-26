"use client";

import {
  cancelLabel,
  formatKrw,
  formatSince,
  isBlocked,
  stayTimeLabel,
} from "@/lib/format";
import {
  PLATFORM_LABEL,
  type Candidate,
  type PreviewRoom,
} from "@/lib/types";

/*
 * 서버가 숙소 사진 주소를 주지만 플랫폼이 막아 두면 깨진 이미지가 뜬다.
 * 그때 빈 회색 상자를 두면 카드가 망가져 보이므로, 이름에서 만든 고정 색으로 자리를 채운다.
 * 같은 숙소는 항상 같은 색이라 목록에서 구분이 된다.
 */
function Thumbnail({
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
}: {
  totalWon: number;
  originalWon: number | null;
  discountRate: number | null;
  big?: boolean;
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
      <span className={big ? "text-[22px] font-bold" : "text-[17px] font-bold"}>
        {formatKrw(totalWon)}
      </span>
    </p>
  );
}

/*
 * "신규 등록 숙소는 배경색을 다르게" 를 판정한다.
 * 마지막으로 본 시점을 서버가 들고 있지 않아 시간으로 가른다. 골룸원이 링크를 올리고
 * 이야기를 나누는 동안만 눈에 띄면 되므로 길게 잡을 이유가 없다.
 */
const JUST_ADDED_MINUTES = 10;

function isJustAdded(registeredAt: string): boolean {
  const elapsed = Date.now() - new Date(registeredAt).getTime();
  return elapsed >= 0 && elapsed < JUST_ADDED_MINUTES * 60 * 1000;
}

/*
 * Figma 홈 화면의 후보 카드다.
 * 가격이 비어 있으면 그 날짜에 예약이 불가능하다는 뜻이라 0 원 대신 사유를 적는다.
 */
export function CandidateCard({
  candidate,
  nights,
  liked,
  onOpen,
  onToggleLike,
}: {
  candidate: Candidate;
  nights: number;
  liked: boolean;
  onOpen?: () => void;
  onToggleLike?: () => void;
}) {
  const blocked = isBlocked(candidate);
  const place = [candidate.address, candidate.locationDescription]
    .filter((part) => part && part.trim().length > 0)
    .join(" · ");
  const justAdded = isJustAdded(candidate.registeredAt);

  return (
    <article
      className={`rounded-2xl border p-3 ${blocked ? "opacity-50" : ""} ${
        justAdded ? "border-accent bg-brand-soft" : "border-line"
      }`}
    >
      <div className="flex items-center justify-between pb-2 text-[12px] text-muted">
        <span className="truncate">
          {PLATFORM_LABEL[candidate.platform]} ·{" "}
          {candidate.registrant.nickname} 등록 ·{" "}
          {formatSince(candidate.registeredAt)}
        </span>
      </div>

      <div className="flex gap-3">
        <Thumbnail
          seed={candidate.stayName + candidate.roomName}
          src={candidate.imageUrl}
          size="sm"
        />

        <button
          type="button"
          onClick={onOpen}
          className="min-w-0 flex-1 text-left"
        >
          <h3 className="truncate text-[15px] font-bold">
            {candidate.stayName}
          </h3>
          <p className="mt-0.5 truncate text-[12px] text-muted">
            {candidate.roomName}
          </p>
          {place ? (
            <p className="mt-0.5 truncate text-[12px] text-muted">{place}</p>
          ) : null}

          {blocked ? (
            <p className="mt-2 text-[13px] font-semibold text-danger">
              이 날짜에는 예약할 수 없어요
            </p>
          ) : (
            <div className="mt-2">
              <p className="text-[11px] text-muted">{nights}박 총액</p>
              <PriceLine
                totalWon={candidate.totalWon as number}
                originalWon={candidate.originalWon}
                discountRate={candidate.discountRate}
              />
              {/* 여기어때만 주고 없을 때가 더 많다. 없으면 줄 자체를 그리지 않는다 */}
              {candidate.benefit ? (
                <p className="mt-0.5 text-[11px] text-muted">
                  {candidate.benefit}
                </p>
              ) : null}
            </div>
          )}
        </button>

        <div className="flex shrink-0 flex-col items-center justify-start">
          <button
            type="button"
            onClick={onToggleLike}
            aria-pressed={liked}
            aria-label="좋아요"
            className="flex size-11 items-center justify-center text-[15px] active:opacity-60"
          >
            {liked ? "♥" : "♡"}
          </button>
          <span className="text-[11px] text-muted">
            {candidate.likedBy.length}
          </span>
        </div>
      </div>

      <div className="mt-2 flex flex-wrap items-center gap-x-3 gap-y-1 border-t border-line pt-2 text-[12px] text-muted">
        <span>{cancelLabel(candidate)}</span>
        {stayTimeLabel(candidate) ? (
          <span>{stayTimeLabel(candidate)}</span>
        ) : null}
        {/* 남이 이 숙소를 두고 무슨 말을 했는지가 카드에서 바로 보여야 눌러 볼 마음이 든다 */}
        <span className="ml-auto flex items-center gap-1">
          <span aria-hidden>💬</span>
          <span className="sr-only">댓글</span>
          {candidate.commentCount}
        </span>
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

  return (
    <section>
      <Thumbnail
        seed={candidate.stayName + candidate.roomName}
        src={candidate.imageUrl}
        size="lg"
      />
      <h2 className="mt-3 text-[19px] font-bold">{candidate.stayName}</h2>
      <p className="mt-0.5 text-[13px] text-muted">{candidate.roomName}</p>
      {place ? <p className="text-[13px] text-muted">{place}</p> : null}
      <p className="mt-3 text-[11px] text-muted">{nights}박 총액</p>
      {isBlocked(candidate) ? (
        <p className="text-[17px] font-bold text-danger">
          이 날짜에는 예약할 수 없어요
        </p>
      ) : (
        <PriceLine
          totalWon={candidate.totalWon as number}
          originalWon={candidate.originalWon}
          discountRate={candidate.discountRate}
          big
        />
      )}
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
  const blocked = isBlocked(room);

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
        {blocked ? (
          <p className="mt-1 text-[13px] font-semibold text-danger">
            이 날짜에는 예약할 수 없어요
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

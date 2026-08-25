"use client";

import {
  cancellationLabel,
  formatKrw,
  isBlocked,
  priceBasisLabel,
  totalKrw,
} from "@/lib/format";
import { PLATFORM_LABEL, type Candidate, type RoomOption } from "@/lib/types";

/*
 * 실제 숙소 사진은 파서가 붙어야 들어온다.
 * 그때까지 빈 회색 상자를 두면 카드가 망가져 보이므로, 이름에서 만든 고정 색으로 자리를 채운다.
 * 같은 숙소는 항상 같은 색이라 목록에서 구분이 된다.
 */
function Thumbnail({ seed, size }: { seed: string; size: "sm" | "lg" }) {
  const hue =
    Array.from(seed).reduce((sum, char) => sum + char.charCodeAt(0), 0) % 360;
  return (
    <div
      aria-hidden
      className={
        size === "sm"
          ? "size-[72px] shrink-0 rounded-xl"
          : "aspect-[4/3] w-full rounded-2xl"
      }
      style={{
        background: `linear-gradient(140deg, hsl(${hue} 34% 88%), hsl(${(hue + 40) % 360} 30% 78%))`,
      }}
    />
  );
}

/*
 * 가격만 적으면 사용자가 잘못된 비교를 한다.
 * 총액으로 환산한 값을 크게 두고, 무엇이 포함된 값인지와 누가 올렸는지를 함께 적는다.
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
  const { room } = candidate;
  const blocked = isBlocked(room.availability);
  const total = totalKrw(room.price, nights);

  return (
    <article
      className={`rounded-2xl border border-line p-3 ${blocked ? "opacity-50" : ""}`}
    >
      <div className="flex gap-3">
        <Thumbnail seed={candidate.propertyName + room.name} size="sm" />

        <button
          type="button"
          onClick={onOpen}
          className="min-w-0 flex-1 text-left"
        >
          <h3 className="truncate text-[15px] font-bold">
            {candidate.propertyName}
          </h3>
          <p className="mt-0.5 truncate text-[12px] text-muted">
            {room.name} · {candidate.area || room.bedConfig}
          </p>
          <p className="mt-0.5 truncate text-[12px] text-muted">
            {PLATFORM_LABEL[candidate.platform]} · {candidate.registeredByName}{" "}
            등록 · {cancellationLabel(room.cancellation)}
          </p>

          {blocked ? (
            <p className="mt-2 text-[13px] font-semibold text-danger">
              {room.availability.rawText}
            </p>
          ) : (
            <>
              <p className="mt-2 text-[11px] text-muted">
                {nights}박 총액 · {priceBasisLabel(room.price)}
              </p>
              <p className="text-[17px] font-bold">{formatKrw(total)}</p>
            </>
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

      <div className="mt-2 flex items-center gap-3 border-t border-line pt-2 text-[12px] text-muted">
        <button type="button" onClick={onOpen} className="active:opacity-60">
          댓글 {candidate.comments.length}
        </button>
        {room.benefits.length > 0 ? (
          <span className="min-w-0 flex-1 truncate">
            {room.benefits.map((benefit) => benefit.rawText).join(" · ")}
          </span>
        ) : null}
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
  const { room } = candidate;
  const total = totalKrw(room.price, nights);
  return (
    <section>
      <Thumbnail seed={candidate.propertyName + room.name} size="lg" />
      <h2 className="mt-3 text-[19px] font-bold">{candidate.propertyName}</h2>
      <p className="mt-0.5 text-[13px] text-muted">
        {room.name} · {candidate.area}
      </p>
      <p className="mt-3 text-[11px] text-muted">
        {nights}박 총액 · {priceBasisLabel(room.price)}
      </p>
      <p className="text-[22px] font-bold">{formatKrw(total)}</p>
    </section>
  );
}

/** 링크 하나에 방이 여러 개일 때 고르는 행. 담을 수 없는 방도 사유와 함께 보여준다 */
export function RoomOptionRow({
  room,
  propertyName,
  nights,
  selected,
  onToggle,
}: {
  room: RoomOption;
  propertyName: string;
  nights: number;
  selected: boolean;
  onToggle: () => void;
}) {
  const blocked = isBlocked(room.availability);
  const total = totalKrw(room.price, nights);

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
      <Thumbnail seed={propertyName + room.name} size="sm" />
      <div className="min-w-0 flex-1">
        <p className="truncate text-[15px] font-bold">
          {room.name}
          {selected ? " ✓" : ""}
        </p>
        <p className="mt-0.5 text-[12px] text-muted">
          기준 {room.capacityBase}인 · 최대 {room.capacityMax}인
        </p>
        <p className="mt-0.5 truncate text-[12px] text-muted">
          {cancellationLabel(room.cancellation)}
          {room.amenities.length > 0 ? ` · ${room.amenities.join(", ")}` : ""}
        </p>
        {blocked ? (
          <p className="mt-1 text-[13px] font-semibold text-danger">
            {room.availability.rawText}
          </p>
        ) : (
          <p className="mt-1 text-[16px] font-bold">{formatKrw(total)}</p>
        )}
      </div>
    </button>
  );
}

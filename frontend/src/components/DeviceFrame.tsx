"use client";

import type { ReactNode } from "react";
import { useViewportHeight } from "@/lib/client";

/* 아이폰 17 Pro 의 논리 해상도. 이 비율이 깨지면 화면이 뚱뚱해 보인다 */
const DEVICE_WIDTH = 402;
const DEVICE_HEIGHT = 874;
/* 위아래로 남겨 둘 여백. 프레임 테두리와 그림자가 잘리지 않을 만큼만 둔다 */
const MARGIN = 56;

/*
 * 데스크톱에서만 보이는 기기 테두리다.
 * 폰으로 열면 프레임이 사라지고 앱이 화면을 그대로 채운다 — 진짜 폰 안에 가짜 폰을 그리면 안 된다.
 *
 * children 은 한 번만 렌더한다.
 * 폰용과 데스크톱용을 따로 두면 앱이 두 번 마운트돼 서버 요청도 두 배로 나간다.
 *
 * 화면이 874px 보다 낮으면 너비를 줄이지 않고 통째로 축소한다.
 * 높이만 줄이면 비율이 깨져 뚱뚱해지고, 너비를 줄이면 앱이 402pt 가 아닌 폭으로 배치돼
 * 실제 폰에서 보이는 줄바꿈과 달라진다.
 */
export function DeviceFrame({ children }: { children: ReactNode }) {
  const viewportHeight = useViewportHeight(DEVICE_HEIGHT + MARGIN);
  const scale = Math.min(1, (viewportHeight - MARGIN) / DEVICE_HEIGHT);

  return (
    <div
      className="relative h-full w-full lg:h-auto lg:w-auto lg:shrink-0"
      style={
        {
          "--device-scale": scale,
          "--device-box-width": `${DEVICE_WIDTH * scale}px`,
          "--device-box-height": `${DEVICE_HEIGHT * scale}px`,
        } as React.CSSProperties
      }
    >
      {/*
        축소한 만큼만 자리를 차지하게 해, 옆의 브랜드 패널이 밀리지 않게 한다.
        폰에서는 h-full 이 반드시 있어야 한다 — 여기서 높이가 auto 로 끊기면 아래의 h-full 들이
        기댈 곳을 잃고, Body 의 overflow-y-auto 가 발동할 기준이 없어져 스크롤이 죽는다.
      */}
      <div className="h-full lg:h-[var(--device-box-height)] lg:w-[var(--device-box-width)]">
        <div
          className="
            relative h-full w-full
            lg:h-[874px] lg:w-[402px] lg:origin-top-left lg:scale-[var(--device-scale)]
            lg:rounded-[3.4rem] lg:bg-[#1c1c1e] lg:p-[11px]
            lg:shadow-[0_30px_80px_-20px_rgba(0,0,0,0.45)]
          "
        >
          {/* 측면 버튼. 없으면 검은 판때기로 보인다 */}
          <span
            aria-hidden
            className="absolute -left-[3px] top-[112px] hidden h-8 w-[3px] rounded-l bg-[#2c2c2e] lg:block"
          />
          <span
            aria-hidden
            className="absolute -left-[3px] top-[164px] hidden h-14 w-[3px] rounded-l bg-[#2c2c2e] lg:block"
          />
          <span
            aria-hidden
            className="absolute -left-[3px] top-[232px] hidden h-14 w-[3px] rounded-l bg-[#2c2c2e] lg:block"
          />
          <span
            aria-hidden
            className="absolute -right-[3px] top-[186px] hidden h-20 w-[3px] rounded-r bg-[#2c2c2e] lg:block"
          />

          <div
            className="
              relative flex h-full w-full flex-col overflow-hidden bg-background
              lg:h-[852px] lg:w-[380px] lg:rounded-[2.7rem] lg:pt-[46px] lg:pb-[18px]
            "
          >
            {/*
              다이내믹 아일랜드와 홈 인디케이터는 프레임의 일부라 폰에서는 그리지 않는다.
              폰에서는 이 자리를 safe-area-inset 이 대신 벌어준다.
            */}
            <span
              aria-hidden
              className="pointer-events-none absolute left-1/2 top-[11px] z-50 hidden h-[30px] w-[104px] -translate-x-1/2 rounded-full bg-black lg:block"
            />
            {children}
            <span
              aria-hidden
              className="pointer-events-none absolute bottom-[7px] left-1/2 z-50 hidden h-[5px] w-[132px] -translate-x-1/2 rounded-full bg-foreground/25 lg:block"
            />
          </div>
        </div>
      </div>
    </div>
  );
}

/*
 * 프레임 왼쪽에 서는 브랜드 패널.
 * Figma 스플래시를 그대로 세워 둔 것이다 — 연보라 바탕, 돋보기를 든 집 캐릭터, 골룸 워드마크,
 * 그리고 "우리의 여행, 좋은 방부터".
 *
 * 캐릭터는 Figma 원본을 내보낼 수 없어 같은 형태로 다시 그렸다.
 * public/character.png 를 두면 그 이미지가 위에 덮여 원본이 뜬다.
 */
/* 실제로 그려지는 획들은 65~219, 44~141 범위에 있어 0 0 220 170 기준으로는 오른쪽으로 치우쳐 보인다. 그 영역이 상자 중앙에 오도록 시작점을 옮겨 잡는다 */
function HouseMascot() {
  return (
    <svg viewBox="32 7.5 220 170" className="h-full w-full" aria-hidden>
      {/* 오른쪽 위로 튀는 반짝임 */}
      <g
        stroke="var(--brand)"
        strokeWidth="7"
        strokeLinecap="round"
        opacity="0.85"
      >
        <path d="M196 60 L200 44" />
        <path d="M205 70 L219 64" />
        <path d="M203 82 L217 86" />
      </g>

      {/* 굴뚝. 지붕보다 뒤에 있어야 자연스럽다 */}
      <rect x="168" y="58" width="11" height="22" rx="5" fill="var(--brand)" />

      {/* 지붕 */}
      <path
        d="M92 106 L140 60 L188 106"
        fill="none"
        stroke="var(--brand)"
        strokeWidth="26"
        strokeLinecap="round"
        strokeLinejoin="round"
      />

      {/* 몸통 */}
      <path
        d="M112 98 L140 76 L168 98 V132 Q168 141 159 141 H121 Q112 141 112 132 Z"
        fill="#fff"
      />

      {/* 얼굴 */}
      <ellipse cx="121" cy="120" rx="7" ry="4.6" fill="var(--brand-blush)" />
      <ellipse cx="161" cy="120" rx="7" ry="4.6" fill="var(--brand-blush)" />
      <circle cx="132" cy="112" r="4.6" fill="var(--brand-ink)" />
      <circle cx="151" cy="112" r="4.6" fill="var(--brand-ink)" />
      <path
        d="M136 122 q5.5 6.5 11 0"
        fill="none"
        stroke="var(--brand-ink)"
        strokeWidth="3.4"
        strokeLinecap="round"
      />

      {/* 왼손에 든 돋보기 */}
      <path
        d="M100 112 L114 128"
        stroke="var(--brand)"
        strokeWidth="10"
        strokeLinecap="round"
      />
      <circle cx="88" cy="94" r="23" fill="#dcebf7" />
      <circle
        cx="88"
        cy="94"
        r="23"
        fill="none"
        stroke="var(--brand)"
        strokeWidth="9"
      />
      <ellipse
        cx="80"
        cy="86"
        rx="8"
        ry="5.5"
        fill="#fff"
        opacity="0.9"
        transform="rotate(-35 80 86)"
      />

      {/* 오른손 */}
      <ellipse cx="177" cy="130" rx="13" ry="9.5" fill="#fff" />
    </svg>
  );
}

const POINTS = [
  "링크만 붙여넣으면 가격·정책이 자동으로 채워져요",
  "골룸방 날짜·인원으로 다시 조회해 같은 기준으로 비교해요",
  "같은 방을 또 올리면 중복이라고 알려줘요",
];

export function CharacterPanel() {
  return (
    <div className="hidden w-[380px] shrink-0 flex-col justify-center xl:flex">
      {/* 스플래시 화면 그대로다 */}
      <div className="rounded-[2.5rem] bg-brand-field px-10 py-12 text-center">
        <div className="relative mx-auto h-[170px] w-[220px]">
          <HouseMascot />
          {/* 파일이 있으면 다시 그린 캐릭터를 덮고, 없으면 아무것도 그리지 않는다 */}
          <div
            aria-hidden
            className="absolute inset-0 bg-contain bg-center bg-no-repeat"
            style={{ backgroundImage: "url(/character.png)" }}
          />
        </div>
        <p className="mt-5 text-[44px] font-bold leading-none tracking-tight text-brand-deep">
          골룸
        </p>
        <p className="mt-4 text-[15px] font-semibold text-brand-deep/65">
          우리의 여행, 좋은 방부터
        </p>
      </div>

      <ul className="mt-8 space-y-3 px-2">
        {POINTS.map((point) => (
          <li
            key={point}
            className="flex gap-2.5 text-[14px] leading-relaxed text-brand-deep/80"
          >
            <span
              aria-hidden
              className="mt-[7px] size-1.5 shrink-0 rounded-full bg-brand"
            />
            {point}
          </li>
        ))}
      </ul>
    </div>
  );
}

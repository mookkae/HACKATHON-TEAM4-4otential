"use client";

import { useState } from "react";
import { useClientValue } from "@/lib/client";

/*
 * 방에 처음 들어온 사람에게 상단 버튼 세 개가 뭘 하는지 한 번만 짚어준다.
 * 화면을 가리는 안내라 두 번 보이면 방해가 되므로, 본 사실을 브라우저에 남긴다.
 */
const SEEN_KEY = "golroom:coachmarks-seen";

const STEPS = [
  {
    title: "알림",
    body: "여기에 새로운 알림이 추가돼요",
    /* 상단 아이콘 세 개 중 첫 번째를 가리킨다 */
    arrowRight: 116,
  },
  {
    title: "결제 수단 관리",
    body: "참여자가 함께 쓸 수 있는 결제 수단을 관리해요",
    arrowRight: 72,
  },
  {
    title: "숙소 추가하기",
    body: "마음에 든 숙소 링크를 붙여 후보로 담아보세요",
    arrowRight: 28,
  },
];

export function CoachMarks() {
  const alreadySeen = useClientValue(
    () => window.localStorage.getItem(SEEN_KEY) === "1",
    true,
  );
  const [step, setStep] = useState(0);
  const [closed, setClosed] = useState(false);

  if (alreadySeen || closed) return null;

  const finish = () => {
    window.localStorage.setItem(SEEN_KEY, "1");
    setClosed(true);
  };

  const current = STEPS[step];
  const last = step === STEPS.length - 1;

  return (
    <div className="fixed inset-0 z-50 bg-black/45">
      <div className="mx-auto flex h-full max-w-[480px] flex-col">
        <div className="safe-top h-12" />
        <div className="relative px-5 pt-2">
          <span
            aria-hidden
            className="absolute -top-1 block size-3 rotate-45 bg-background"
            style={{ right: current.arrowRight }}
          />
          <div className="rounded-2xl bg-background p-4">
            <p className="text-[15px] font-bold">{current.title}</p>
            <p className="mt-1 text-[13px] leading-relaxed text-muted">
              {current.body}
            </p>
          </div>
        </div>

        <div className="safe-bottom mt-auto px-5">
          <button
            type="button"
            onClick={() => (last ? finish() : setStep(step + 1))}
            className="min-h-12 w-full rounded-xl bg-background text-[15px] font-semibold active:opacity-80"
          >
            {last ? "시작하기" : "다음"}
          </button>
          <div className="flex justify-center gap-1.5 pt-3">
            {STEPS.map((item, index) => (
              <span
                key={item.title}
                className={`size-1.5 rounded-full ${
                  index === step ? "bg-white" : "bg-white/40"
                }`}
              />
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}

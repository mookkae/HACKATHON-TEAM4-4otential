"use client";

import { useCallback, useLayoutEffect, useRef, useState } from "react";
import { useClientValue } from "@/lib/client";

/*
 * 방에 처음 들어온 사람에게 상단 버튼 세 개가 뭘 하는지 한 번만 짚어준다.
 * 화면을 가리는 안내라 두 번 보이면 방해가 되므로, 본 사실을 브라우저에 남긴다.
 */
const SEEN_KEY = "golroom:coachmarks-seen";
/* 아이콘 글리프가 버튼 기하학적 중심보다 살짝 오른쪽에 보여 포인터만 보정한다. */
const POINTER_OFFSET_X = 2;

const STEPS = [
  {
    title: "알림",
    body: "여기에 새로운 알림이 추가돼요",
    target: "notification",
  },
  {
    title: "결제 수단 관리",
    body: "여기서 팀의 결제 수단을 관리해요",
    target: "payment",
  },
  {
    title: "참여자",
    body: "여기서 함께하는 골룸원을 확인해요",
    target: "members",
  },
];

export function CoachMarks() {
  const alreadySeen = useClientValue(
    () => window.localStorage.getItem(SEEN_KEY) === "1",
    true,
  );
  const [step, setStep] = useState(0);
  const [closed, setClosed] = useState(false);
  const guideRef = useRef<HTMLDivElement>(null);
  const [targetPosition, setTargetPosition] = useState<{
    targetLeft: number;
    cardLeft: number;
    top: number;
  } | null>(null);

  const finish = () => {
    window.localStorage.setItem(SEEN_KEY, "1");
    setClosed(true);
  };

  const current = STEPS[step];
  const last = step === STEPS.length - 1;

  /*
   * Figma 시안은 393px 폭에서 아이콘 중심마다 포인터가 놓인다.
   * 실제 앱바는 기기 폭·안전영역에 따라 움직이므로, 고정 right 값 대신
   * 대상 버튼과 오버레이 컨테이너의 실제 좌표 차이로 포인터를 계산한다.
   */
  const updateTargetPosition = useCallback(() => {
    if (alreadySeen || closed) return;
    const guide = guideRef.current;
    const target = document.querySelector<HTMLElement>(
      `[data-coachmark="${current.target}"]`,
    );
    if (!guide || !target) return;

    const guideRect = guide.getBoundingClientRect();
    const targetRect = target.getBoundingClientRect();
    const cardHalfWidth = Math.min(172.5, (guideRect.width - 40) / 2);
    const targetLeft = targetRect.left + targetRect.width / 2 - guideRect.left;
    setTargetPosition({
      targetLeft,
      cardLeft: Math.min(
        Math.max(targetLeft, cardHalfWidth + 20),
        guideRect.width - cardHalfWidth - 20,
      ),
      top: targetRect.bottom - guideRect.top,
    });
  }, [alreadySeen, closed, current.target]);

  useLayoutEffect(() => {
    if (alreadySeen || closed) return;
    updateTargetPosition();
    window.addEventListener("resize", updateTargetPosition);
    return () => window.removeEventListener("resize", updateTargetPosition);
  }, [alreadySeen, closed, updateTargetPosition]);

  if (alreadySeen || closed) return null;

  return (
    <div className="fixed inset-0 z-50 bg-black/45">
      <div ref={guideRef} className="relative mx-auto h-full max-w-[480px]">
        {targetPosition ? (
          <span
            aria-hidden
            className="absolute z-10 h-0 w-0 -translate-x-1/2 border-x-[13.5px] border-b-[24px] border-x-transparent border-b-background"
            style={{
              left: targetPosition.targetLeft + POINTER_OFFSET_X,
              top: targetPosition.top,
            }}
          />
        ) : null}

        <div
          className="absolute w-[calc(100%-2.5rem)] max-w-[345px] -translate-x-1/2 rounded-2xl bg-background p-6 shadow-[2px_8px_14px_rgba(126,126,126,0.15)]"
          style={
            targetPosition
              ? { left: targetPosition.cardLeft, top: targetPosition.top + 24 }
              : undefined
          }
        >
          <div className="min-h-[220px] text-center">
            <p className="text-[22px] font-bold">{current.title}</p>
            <p className="mt-3 text-[18px] leading-relaxed text-muted">
              {current.body}
            </p>
          </div>
        </div>

        <div className="safe-bottom absolute inset-x-5 bottom-6">
          <button
            type="button"
            onClick={() => (last ? finish() : setStep(step + 1))}
            className="min-h-15 w-full rounded-none bg-brand text-[18px] font-semibold text-white active:opacity-80"
          >
            {last ? "시작하기" : "다음"}
          </button>
          <div className="flex justify-center gap-1.5 pt-9">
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

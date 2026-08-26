"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import {
  AppBar,
  Body,
  Button,
  Dock,
  Field,
  Notice,
  Screen,
  Stepper,
  TextInput,
} from "@/components/ui";
import { useDateFromToday } from "@/lib/client";
import { createBoard, useMe } from "@/lib/store";

export default function NewBoardPage() {
  const router = useRouter();
  const { me, loading: meLoading } = useMe();
  const [name, setName] = useState("");
  const [headcount, setHeadcount] = useState(3);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<string | null>(null);

  /* 서버에는 오늘이 없으므로 기본 날짜는 클라이언트 스냅샷으로 읽고, 사용자가 고르면 그 값이 이긴다 */
  const [pickedStart, setPickedStart] = useState<string | null>(null);
  const [pickedEnd, setPickedEnd] = useState<string | null>(null);
  /* 서버가 지난 날짜 체크인을 400 으로 거절하므로 달력에서도 오늘 앞은 고르지 못하게 한다 */
  const today = useDateFromToday(0);
  const defaultStart = useDateFromToday(1);
  const defaultEnd = useDateFromToday(3);
  const startDate = pickedStart ?? defaultStart;
  const endDate = pickedEnd ?? defaultEnd;

  const valid =
    name.trim().length > 0 && startDate !== "" && endDate > startDate;

  const submit = async () => {
    if (!valid || !me || pending) return;
    setPending(true);
    setError(null);
    try {
      const board = await createBoard({
        name: name.trim(),
        startDate,
        endDate,
        headcount,
      });
      /* Figma 흐름: 방을 만든 뒤 결제 수단을 고르고 그다음 초대 화면으로 간다 */
      router.replace(`/room/${board.code}/payment?next=invite`);
    } catch (createError) {
      setError(
        createError instanceof Error
          ? createError.message
          : "골룸방을 만들지 못했어요",
      );
      setPending(false);
    }
  };

  return (
    <Screen>
      {/* 디자인에는 헤더가 없다. 다만 되돌아갈 길은 남긴다 — 기기 프레임 안에는 브라우저 뒤로가기가 없다 */}
      <AppBar back />
      <Body>
        {/*
         * 세 가지를 묻는 화면이라 간격이 곧 구조다.
         * 촘촘히 붙이면 세 덩이가 위에 뭉치고 아래가 비어, 무엇을 몇 개 묻는지 한눈에 안 보인다.
         */}
        <div className="space-y-[50px] pt-4">
          <Field
            label="골룸방 이름 지정"
            hint="골룸원과 함께 사용할 방 이름을 입력해 주세요"
            size="lg"
          >
            <TextInput
              value={name}
              onChange={setName}
              placeholder="예: 부산 먹방팟"
              maxLength={20}
            />
          </Field>

          {/* 일정과 인원이 있어야 후보를 같은 조건으로 비교할 수 있다 */}
          <Field
            label="여행 일정"
            hint={"선택하신 여행 일정에 맞춰서\n숙소를 관리해 드려요"}
            size="lg"
          >
            <div className="flex items-center gap-2">
              <input
                type="date"
                value={startDate}
                min={today}
                onChange={(event) => setPickedStart(event.target.value)}
                className="min-h-12 flex-1 rounded-xl border border-line px-3 outline-none focus:border-foreground"
              />
              <span className="text-muted">–</span>
              <input
                type="date"
                value={endDate}
                min={startDate}
                onChange={(event) => setPickedEnd(event.target.value)}
                className="min-h-12 flex-1 rounded-xl border border-line px-3 outline-none focus:border-foreground"
              />
            </div>
          </Field>

          {/* 서버가 최대 8명까지만 받는다 */}
          <Field
            label="방 인원수"
            hint={"선택하신 인원에 맞춰서\n인당 숙소 금액을 알려드려요"}
            size="lg"
          >
            <Stepper value={headcount} onChange={setHeadcount} />
          </Field>
        </div>

        {error ? (
          <div className="pt-3">
            <Notice tone="danger">{error}</Notice>
          </div>
        ) : null}
      </Body>

      <Dock>
        <Button
          size="lg"
          disabled={!valid || pending || meLoading || !me}
          onClick={() => void submit()}
        >
          {pending ? "만드는 중…" : "다음"}
        </Button>
      </Dock>
    </Screen>
  );
}

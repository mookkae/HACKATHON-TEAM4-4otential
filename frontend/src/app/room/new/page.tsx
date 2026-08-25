"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import {
  AppBar,
  Body,
  Button,
  Dock,
  Field,
  Screen,
  Stepper,
  TextInput,
} from "@/components/ui";
import { useDateFromToday } from "@/lib/client";
import { createBoard, useStore } from "@/lib/store";

export default function NewBoardPage() {
  const router = useRouter();
  const { me } = useStore();
  const [name, setName] = useState("");
  const [headcount, setHeadcount] = useState(3);

  /* 서버에는 오늘이 없으므로 기본 날짜는 클라이언트 스냅샷으로 읽고, 사용자가 고르면 그 값이 이긴다 */
  const [pickedStart, setPickedStart] = useState<string | null>(null);
  const [pickedEnd, setPickedEnd] = useState<string | null>(null);
  const defaultStart = useDateFromToday(1);
  const defaultEnd = useDateFromToday(3);
  const startDate = pickedStart ?? defaultStart;
  const endDate = pickedEnd ?? defaultEnd;

  const valid =
    name.trim().length > 0 && startDate !== "" && endDate > startDate;

  const submit = () => {
    if (!valid || !me) return;
    const board = createBoard({
      name: name.trim(),
      startDate,
      endDate,
      headcount,
    });
    /* Figma 흐름: 방을 만든 뒤 결제 수단을 고르고 그다음 초대 화면으로 간다 */
    router.replace(`/room/${board.code}/payment?next=invite`);
  };

  return (
    <Screen>
      <AppBar title="골룸방 만들기" back />
      <Body>
        <Field
          label="골룸방 이름 지정"
          hint="골룸방과 함께 사용할 방 이름을 입력해 주세요"
        >
          <TextInput
            value={name}
            onChange={setName}
            placeholder="예: 경주 여행팟"
            maxLength={10}
          />
        </Field>

        {/* 일정과 인원이 있어야 후보를 같은 조건으로 비교할 수 있다 */}
        <Field
          label="여행 일정"
          hint="선택하신 여행 일정에 맞춰 숙소를 불러와 비교해요"
        >
          <div className="flex items-center gap-2">
            <input
              type="date"
              value={startDate}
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

        <Field
          label="방 인원수"
          hint="선택하신 인원을 받을 수 있는 숙소만 비교에 올려요"
        >
          <Stepper value={headcount} onChange={setHeadcount} />
        </Field>
      </Body>

      <Dock>
        <Button disabled={!valid} onClick={submit}>
          다음
        </Button>
      </Dock>
    </Screen>
  );
}

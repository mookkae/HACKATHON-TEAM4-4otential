"use client";

import { useRouter } from "next/navigation";
import { use, useState } from "react";
import {
  AppBar,
  Body,
  Button,
  Dock,
  Field,
  Notice,
  Screen,
  Stepper,
} from "@/components/ui";
import { ApiError } from "@/lib/api";
import { useDateFromToday } from "@/lib/client";
import { changeBoardSettings, useBoard, useMe } from "@/lib/store";

/*
 * 내 설정(/settings)과 한 화면에 두지 않은 이유: 그쪽은 닉네임과 결제수단처럼 참여자 개인의 값이고,
 * 이것은 방장만 바꿀 수 있는 골룸방 전체의 값이다.
 */

const MESSAGE: Record<string, string> = {
  PAST_START_DATE: "지난 날짜로는 바꿀 수 없어요",
  INVALID_PERIOD: "체크아웃은 체크인보다 뒤여야 해요",
  HEADCOUNT_BELOW_MEMBERS: "이미 들어온 골룸원보다 적게 줄일 수 없어요",
  SETTINGS_LOCKED_BY_VOTE: "투표가 진행 중이라 지금은 바꿀 수 없어요",
  NOT_HOST: "골룸장만 바꿀 수 있어요",
};

export default function SchedulePage({
  params,
}: PageProps<"/room/[code]/schedule">) {
  const { code } = use(params);
  const router = useRouter();
  const { me } = useMe();
  const { board, loading } = useBoard(code, { withCandidates: false });

  const today = useDateFromToday(0);

  const [pickedStart, setPickedStart] = useState<string | null>(null);
  const [pickedEnd, setPickedEnd] = useState<string | null>(null);
  const [pickedHeadcount, setPickedHeadcount] = useState<number | null>(null);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const startDate = pickedStart ?? board?.startDate ?? "";
  const endDate = pickedEnd ?? board?.endDate ?? "";
  const headcount = pickedHeadcount ?? board?.headcount ?? 1;

  const isHost = me !== null && board !== null && board.ownerId === me.id;
  const valid = startDate !== "" && endDate > startDate;

  const submit = async () => {
    if (!valid || !isHost || pending) return;
    setPending(true);
    setError(null);
    try {
      await changeBoardSettings(code, { startDate, endDate, headcount });
      router.replace(`/room/${code}`);
    } catch (saveError) {
      const byCode =
        saveError instanceof ApiError && saveError.code !== null
          ? MESSAGE[saveError.code]
          : undefined;
      setError(
        byCode ??
          (saveError instanceof Error
            ? saveError.message
            : "여행 일정을 바꾸지 못했어요"),
      );
      setPending(false);
    }
  };

  return (
    <Screen>
      <AppBar title="여행 일정 수정" backHref={`/room/${code}`} />
      <Body>
        <div className="pt-3">
          <Notice>
            일정이나 인원을 바꾸면 이미 쌓인 후보 카드의 가격은 예전 기준이
            돼요. 방 메인에서 가격을 다시 확인해 주세요.
          </Notice>
        </div>

        <Field
          label="여행 일정"
          hint="바꾼 일정으로 숙소를 다시 조회해 비교해요"
        >
          <div className="flex items-center gap-2">
            <input
              type="date"
              value={startDate}
              min={today}
              disabled={!isHost}
              onChange={(event) => setPickedStart(event.target.value)}
              className="min-h-12 flex-1 rounded-xl border border-line px-3 outline-none focus:border-foreground disabled:text-muted"
            />
            <span className="text-muted">–</span>
            <input
              type="date"
              value={endDate}
              min={startDate}
              disabled={!isHost}
              onChange={(event) => setPickedEnd(event.target.value)}
              className="min-h-12 flex-1 rounded-xl border border-line px-3 outline-none focus:border-foreground disabled:text-muted"
            />
          </div>
        </Field>

        <Field
          label="방 인원수"
          hint="이미 들어온 골룸원보다 적게 줄일 수는 없어요"
        >
          <Stepper
            value={headcount}
            onChange={setPickedHeadcount}
            disabled={!isHost}
          />
        </Field>

        {!loading && !isHost ? (
          <div className="pt-3">
            <Notice>골룸장만 여행 일정을 바꿀 수 있어요</Notice>
          </div>
        ) : null}

        {error ? (
          <div className="pt-3">
            <Notice tone="danger">{error}</Notice>
          </div>
        ) : null}
      </Body>

      {isHost ? (
        <Dock>
          <Button disabled={!valid || pending} onClick={() => void submit()}>
            {pending ? "저장 중…" : "저장"}
          </Button>
        </Dock>
      ) : null}
    </Screen>
  );
}

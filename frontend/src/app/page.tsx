"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import {
  Body,
  Button,
  Dock,
  Field,
  Notice,
  Screen,
  Sheet,
  TextInput,
} from "@/components/ui";
import { formatRange } from "@/lib/format";
import { registerMe, useJoinedBoards, useMe } from "@/lib/store";
import { INVITE_CODE_LENGTH } from "@/lib/types";

export default function EntryPage() {
  const router = useRouter();
  const { me, loading: meLoading } = useMe();
  const { boards, loading: boardsLoading } = useJoinedBoards();
  const [name, setName] = useState("");
  const [codeInput, setCodeInput] = useState("");
  const [codeSheet, setCodeSheet] = useState(false);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const openCodeSheet = () => {
    setCodeInput("");
    setCodeSheet(true);
  };

  const goJoin = () => {
    const code = codeInput.trim().toUpperCase();
    // 서버가 발급하는 초대 코드는 12자다. 짧게 받으면 없는 방으로 이동한다
    if (code.length !== INVITE_CODE_LENGTH) return;
    setCodeSheet(false);
    router.push(`/room/${code}/join`);
  };

  /* 이름을 서버에 등록하면 응답 쿠키가 이후 모든 요청의 신원이 된다 */
  const start = async (next: "new" | "code") => {
    setPending(true);
    setError(null);
    try {
      await registerMe(name.trim());
      if (next === "new") router.push("/room/new");
      else openCodeSheet();
    } catch {
      setError("시작하지 못했어요. 잠시 뒤 다시 시도해 주세요");
    } finally {
      setPending(false);
    }
  };

  /* 쿠키를 확인하는 동안 진입 화면을 먼저 보여주면 이름을 다시 묻는 것처럼 보인다 */
  if (meLoading) {
    return (
      <Screen>
        <Body>
          <div className="space-y-3 pt-12">
            <div className="h-8 w-2/3 animate-pulse rounded-lg bg-surface" />
            <div className="h-5 w-1/3 animate-pulse rounded-lg bg-surface" />
          </div>
        </Body>
      </Screen>
    );
  }

  /* 재방문이면 익명 토큰으로 참여 중인 방을 찾아 바로 목록을 보여준다 */
  if (me) {
    return (
      <Screen>
        <Body>
          <h1 className="pt-8 text-[22px] font-bold leading-snug">
            {me.nickname}님, 다시 오셨네요
          </h1>
          <p className="mt-1 text-[14px] text-muted">참여 중인 골룸방</p>

          <ul className="mt-5 space-y-2">
            {boardsLoading
              ? [0, 1].map((row) => (
                  <li
                    key={row}
                    className="h-20 animate-pulse rounded-2xl bg-surface"
                  />
                ))
              : boards.map((board) => (
                  <li key={board.code}>
                    <button
                      type="button"
                      onClick={() => router.push(`/room/${board.code}`)}
                      className="w-full rounded-2xl border border-line p-4 text-left active:bg-surface"
                    >
                      <p className="text-[15px] font-bold">{board.name}</p>
                      <p className="mt-1 text-[13px] text-muted">
                        {formatRange(board.startDate, board.endDate)} ·{" "}
                        {board.headcount}명
                      </p>
                    </button>
                  </li>
                ))}
            {!boardsLoading && boards.length === 0 ? (
              <li className="rounded-2xl border border-dashed border-line p-6 text-center text-[13px] text-muted">
                아직 참여 중인 골룸방이 없어요
              </li>
            ) : null}
          </ul>
        </Body>

        <Dock>
          <Button onClick={() => router.push("/room/new")}>
            새 골룸방 만들기
          </Button>
          <Button variant="ghost" onClick={openCodeSheet}>
            초대코드로 참여하기
          </Button>
        </Dock>

        <CodeSheet
          open={codeSheet}
          value={codeInput}
          onChange={setCodeInput}
          onClose={() => setCodeSheet(false)}
          onSubmit={goJoin}
        />
      </Screen>
    );
  }

  /* 회원가입과 로그인을 두지 않는다. 이름만 받고 바로 시작한다 */
  return (
    <Screen>
      <Body>
        <h1 className="pt-12 text-[24px] font-bold leading-snug">
          설레는 여행 계획을
          <br />
          함께 시작해요!
        </h1>

        <Field label="닉네임 입력">
          <TextInput
            value={name}
            onChange={setName}
            placeholder="닉네임 입력"
            maxLength={10}
          />
        </Field>

        {error ? (
          <div className="pt-3">
            <Notice tone="danger">{error}</Notice>
          </div>
        ) : null}
      </Body>

      <Dock>
        <Button
          disabled={name.trim().length === 0 || pending}
          onClick={() => void start("new")}
        >
          {pending ? "시작하는 중…" : "골룸방 만들기"}
        </Button>
        <Button
          variant="ghost"
          disabled={name.trim().length === 0 || pending}
          onClick={() => void start("code")}
        >
          초대코드로 참여하기
        </Button>
      </Dock>

      <CodeSheet
        open={codeSheet}
        value={codeInput}
        onChange={setCodeInput}
        onClose={() => setCodeSheet(false)}
        onSubmit={goJoin}
      />
    </Screen>
  );
}

function CodeSheet({
  open,
  value,
  onChange,
  onClose,
  onSubmit,
}: {
  open: boolean;
  value: string;
  onChange: (value: string) => void;
  onClose: () => void;
  onSubmit: () => void;
}) {
  return (
    <Sheet open={open} onClose={onClose} title="초대코드 입력">
      <TextInput
        value={value}
        onChange={(next) => onChange(next.toUpperCase())}
        placeholder="예: K7QDPMR3XZTA"
        maxLength={INVITE_CODE_LENGTH}
        autoFocus
      />
      <div className="pt-3">
        <Button
          disabled={value.trim().length !== INVITE_CODE_LENGTH}
          onClick={onSubmit}
        >
          참여하기
        </Button>
      </div>
    </Sheet>
  );
}

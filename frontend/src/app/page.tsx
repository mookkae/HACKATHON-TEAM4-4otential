"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import {
  Body,
  Button,
  Dock,
  Field,
  Screen,
  Sheet,
  TextInput,
} from "@/components/ui";
import { formatRange } from "@/lib/format";
import { ensureMe, useStore } from "@/lib/store";

export default function EntryPage() {
  const router = useRouter();
  const { me, boards } = useStore();
  const [name, setName] = useState("");
  const [codeInput, setCodeInput] = useState("");
  const [codeSheet, setCodeSheet] = useState(false);

  const myBoards = Object.values(boards).sort(
    (a, b) => b.createdAt - a.createdAt,
  );

  const openCodeSheet = () => {
    setCodeInput("");
    setCodeSheet(true);
  };

  const goJoin = () => {
    const code = codeInput.trim().toUpperCase();
    if (code.length < 4) return;
    setCodeSheet(false);
    router.push(`/room/${code}/join`);
  };

  /* 재방문이면 익명 토큰으로 참여 중인 방을 찾아 바로 목록을 보여준다 */
  if (me) {
    return (
      <Screen>
        <Body>
          <h1 className="pt-8 text-[22px] font-bold leading-snug">
            {me.name}님, 다시 오셨네요
          </h1>
          <p className="mt-1 text-[14px] text-muted">참여 중인 골룸방</p>

          <ul className="mt-5 space-y-2">
            {myBoards.map((board) => (
              <li key={board.code}>
                <button
                  type="button"
                  onClick={() => router.push(`/room/${board.code}`)}
                  className="w-full rounded-2xl border border-line p-4 text-left active:bg-surface"
                >
                  <p className="text-[15px] font-bold">{board.name}</p>
                  <p className="mt-1 text-[13px] text-muted">
                    후보 {board.candidates.length} ·{" "}
                    {formatRange(board.startDate, board.endDate)} ·{" "}
                    {board.headcount}명
                  </p>
                </button>
              </li>
            ))}
            {myBoards.length === 0 ? (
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
      </Body>

      <Dock>
        <Button
          disabled={name.trim().length === 0}
          onClick={() => {
            ensureMe(name.trim());
            router.push("/room/new");
          }}
        >
          골룸방 만들기
        </Button>
        <Button
          variant="ghost"
          disabled={name.trim().length === 0}
          onClick={() => {
            ensureMe(name.trim());
            openCodeSheet();
          }}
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
        placeholder="예: K7QD"
        maxLength={4}
        autoFocus
      />
      <div className="pt-3">
        <Button disabled={value.trim().length < 4} onClick={onSubmit}>
          참여하기
        </Button>
      </div>
    </Sheet>
  );
}

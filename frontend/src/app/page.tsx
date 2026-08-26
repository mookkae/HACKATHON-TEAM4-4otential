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
import { parseInviteCode } from "@/lib/invite";
import { registerMe, useJoinedBoards, useMe } from "@/lib/store";

export default function EntryPage() {
  const router = useRouter();
  const { me, loading: meLoading } = useMe();
  const { boards, loading: boardsLoading } = useJoinedBoards();
  const [name, setName] = useState("");
  const [linkInput, setLinkInput] = useState("");
  const [linkSheet, setLinkSheet] = useState(false);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const openLinkSheet = () => {
    setLinkInput("");
    setLinkSheet(true);
  };

  /*
   * 초대는 링크로 온다. 보통은 링크를 눌러 바로 들어오지만,
   * 링크를 브라우저가 열지 못한 채 글로만 건네받는 경우가 있어 붙여넣을 자리를 남긴다.
   */
  const goJoin = () => {
    const code = parseInviteCode(linkInput);
    if (code === null) return;
    setLinkSheet(false);
    router.push(`/room/${code}/join`);
  };

  /* 이름을 서버에 등록하면 응답 쿠키가 이후 모든 요청의 신원이 된다 */
  const start = async (next: "new" | "link") => {
    setPending(true);
    setError(null);
    try {
      await registerMe(name.trim());
      if (next === "new") router.push("/room/new");
      else openLinkSheet();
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
          <Button variant="ghost" onClick={openLinkSheet}>
            초대 링크로 참여하기
          </Button>
        </Dock>

        <LinkSheet
          open={linkSheet}
          value={linkInput}
          onChange={setLinkInput}
          onClose={() => setLinkSheet(false)}
          onSubmit={goJoin}
        />
      </Screen>
    );
  }

  /* 회원가입과 로그인을 두지 않는다. 이름만 받고 바로 시작한다 */
  return (
    <Screen>
      <Body>
        {/*
         * 물어보는 것은 이름 하나뿐이라 화면이 비어 있다.
         * 인사와 입력칸을 위로 붙여 두면 아래가 텅 빈 채 눌러야 할 버튼만 멀리 떨어진다.
         * 디자인이 잡아둔 자리(852 중 111, 257)를 그대로 옮겼다.
         */}
        <h1 className="pt-[63px] text-[25px] font-medium leading-[1.5] text-brand">
          여행의 시작, 숙소 고르기
          <br />
          골룸에서 함께 시작해요!
        </h1>

        <div className="pt-[71px]">
          <Field label="닉네임 입력" size="lg">
            <TextInput
              value={name}
              onChange={setName}
              placeholder="닉네임 입력"
              maxLength={10}
            />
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
          disabled={name.trim().length === 0 || pending}
          onClick={() => void start("new")}
        >
          {pending ? "시작하는 중…" : "골룸방 만들기"}
        </Button>
        <Button
          variant="ghost"
          disabled={name.trim().length === 0 || pending}
          onClick={() => void start("link")}
        >
          초대 링크로 참여하기
        </Button>
      </Dock>

      <LinkSheet
        open={linkSheet}
        value={linkInput}
        onChange={setLinkInput}
        onClose={() => setLinkSheet(false)}
        onSubmit={goJoin}
      />
    </Screen>
  );
}

function LinkSheet({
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
  const ready = parseInviteCode(value) !== null;

  return (
    <Sheet open={open} onClose={onClose} title="초대 링크 붙여넣기">
      {/* url 로 표시하면 iOS 가 복사해 둔 주소를 키보드 위에 바로 제안한다 */}
      <TextInput
        value={value}
        onChange={onChange}
        placeholder="받은 초대 링크를 붙여넣어 주세요"
        inputMode="url"
        autoFocus
      />
      {value.trim().length > 0 && !ready ? (
        <p className="pt-2 text-[13px] text-muted">
          초대 링크가 아닌 것 같아요. 받은 링크를 그대로 붙여넣어 주세요
        </p>
      ) : null}
      <div className="pt-3">
        <Button disabled={!ready} onClick={onSubmit}>
          참여하기
        </Button>
      </div>
    </Sheet>
  );
}

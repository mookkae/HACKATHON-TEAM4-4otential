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
  TextInput,
} from "@/components/ui";
import { formatRange } from "@/lib/format";
import { joinBoard, registerMe, useBoard, useMe } from "@/lib/store";

export default function JoinPage({ params }: PageProps<"/room/[code]/join">) {
  const { code } = use(params);
  const router = useRouter();
  const { me, loading: meLoading } = useMe();
  const { board, loading, error } = useBoard(code);
  const [name, setName] = useState("");
  const [pending, setPending] = useState(false);
  const [failure, setFailure] = useState<string | null>(null);

  /* 초대 링크는 이름을 정하기 전에 열릴 수 있다. 그때는 이 화면에서 이름부터 받는다 */
  const nickname = name.trim().length > 0 ? name.trim() : (me?.nickname ?? "");

  if (loading || meLoading) {
    return (
      <Screen>
        <AppBar title="골룸방 참여" back />
        <Body>
          <div className="space-y-3 pt-8">
            <div className="h-7 w-1/2 animate-pulse rounded-lg bg-surface" />
            <div className="h-5 w-1/3 animate-pulse rounded-lg bg-surface" />
          </div>
        </Body>
      </Screen>
    );
  }

  if (!board) {
    return (
      <Screen>
        <AppBar title="골룸방 참여" back />
        <Body>
          <div className="pt-10">
            <Notice tone="danger">
              {error ?? "이 초대 링크에 해당하는 골룸방을 찾을 수 없어요. 링크가 만료되었거나 잘못 옮겨졌을 수 있어요."}
            </Notice>
          </div>
        </Body>
        <Dock>
          <Button variant="outline" onClick={() => router.replace("/")}>
            처음으로
          </Button>
        </Dock>
      </Screen>
    );
  }

  const submit = async () => {
    if (pending || nickname.length === 0) return;
    setPending(true);
    setFailure(null);
    try {
      // 초대 링크로 바로 들어온 사람은 아직 신원이 없다. 먼저 만들고 참여시킨다
      if (!me) await registerMe(nickname);
      await joinBoard(code, nickname);
      /*
       * 결제 수단은 방 하나에 붙는 값이라 갓 들어온 사람이 먼저 만질 자리가 아니다.
       * 링크를 누른 사람이 보고 싶은 것은 방이므로 방으로 보낸다.
       */
      router.replace(`/room/${code}`);
    } catch (joinError) {
      setFailure(
        joinError instanceof Error ? joinError.message : "참여하지 못했어요",
      );
      setPending(false);
    }
  };

  return (
    <Screen>
      <AppBar title="골룸방 참여" back />
      <Body>
        <h1 className="pt-6 text-[22px] font-bold">{board.name}</h1>
        <p className="mt-1 text-[14px] text-muted">
          {formatRange(board.startDate, board.endDate)} · {board.headcount}명
        </p>

        <Field label="닉네임 입력" hint="같은 골룸방 안에서 겹칠 수 없어요">
          <TextInput
            value={name.length > 0 ? name : (me?.nickname ?? "")}
            onChange={setName}
            placeholder="닉네임 입력"
            maxLength={10}
            autoFocus
          />
        </Field>

        {failure ? <Notice tone="danger">{failure}</Notice> : null}

        <section className="pt-2">
          <p className="text-[13px] font-semibold text-muted">
            이미 참여한 사람
          </p>
          <ul className="mt-2 flex flex-wrap gap-2">
            {board.members.map((member) => (
              <li
                key={member.userId}
                className="rounded-full border border-line px-3 py-2 text-[13px] text-muted"
              >
                {member.nickname}
              </li>
            ))}
          </ul>
        </section>
      </Body>

      <Dock>
        <Button disabled={nickname.length === 0 || pending} onClick={() => void submit()}>
          {pending ? "참여하는 중…" : "참여하기"}
        </Button>
      </Dock>
    </Screen>
  );
}

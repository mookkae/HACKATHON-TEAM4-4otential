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
        <AppBar back />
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
        <AppBar back />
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

  /* 방장은 참여자 목록 안에 있다. 서버가 이름을 따로 내려주지 않아 ownerId 로 찾는다 */
  const ownerName =
    board.members.find((member) => member.userId === board.ownerId)?.nickname ??
    "";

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
      <AppBar back />
      <Body>
        {/* 링크를 눌러 처음 오는 사람이라 여기가 이 서비스의 첫 화면이다. 같은 인사로 맞는다 */}
        <h1 className="pt-[15px] text-[25px] font-medium leading-[1.5] text-brand">
          여행의 시작, 숙소 고르기
          <br />
          골룸에서 함께 시작해요!
        </h1>

        {/*
         * 들어갈 방이 맞는지 확인시키는 자리다.
         * 방장 이름까지 적는 이유는 이름과 날짜만으로는 옆 사람이 만든 다른 방과 구별되지 않기 때문이다.
         */}
        <div className="pt-[82px]">
          <p className="text-[22px] font-medium leading-[2]">{board.name}</p>
          <p className="mt-2 text-[16px] leading-[1.3]">
            {formatRange(board.startDate, board.endDate)} · 인원{" "}
            {board.headcount}명
            {ownerName.length > 0 ? ` (방장 ${ownerName})` : ""}
          </p>
        </div>

        <div className="pt-[49px]">
          <Field label="닉네임 입력" size="lg">
            <TextInput
              value={name.length > 0 ? name : (me?.nickname ?? "")}
              onChange={setName}
              placeholder="닉네임 입력"
              maxLength={10}
              autoFocus
            />
          </Field>
        </div>

        {failure ? (
          <div className="pt-4">
            <Notice tone="danger">{failure}</Notice>
          </div>
        ) : null}
      </Body>

      <Dock>
        <Button
          size="lg"
          disabled={nickname.length === 0 || pending}
          onClick={() => void submit()}
        >
          {pending ? "입장하는 중…" : "입장하기"}
        </Button>
      </Dock>
    </Screen>
  );
}

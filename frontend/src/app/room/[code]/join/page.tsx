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
import { joinBoard, useStore } from "@/lib/store";

export default function JoinPage({ params }: PageProps<'/room/[code]/join'>) {
  const { code } = use(params);
  const router = useRouter();
  const { me, boards } = useStore();
  const board = boards[code];
  const [name, setName] = useState(me?.name ?? "");

  /*
   * 목 저장소는 브라우저마다 따로 존재한다.
   * 백엔드가 붙기 전에는 다른 기기에서 초대 링크를 열어도 방을 찾을 수 없다.
   * 시연에서 헷갈리지 않도록 이유를 그대로 적는다.
   */
  if (!board) {
    return (
      <Screen>
        <AppBar title="골룸방 참여" back />
        <Body>
          <div className="pt-10">
            <Notice tone="danger">
              초대코드 {code} 에 해당하는 골룸방을 이 기기에서 찾을 수 없어요.
              지금은 목 데이터 단계라 방을 만든 브라우저에서만 참여할 수 있어요.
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

  const submit = () => {
    joinBoard(code, name.trim());
    router.replace(`/room/${code}/payment`);
  };

  return (
    <Screen>
      <AppBar title="골룸방 참여" back />
      <Body>
        <h1 className="pt-6 text-[22px] font-bold">{board.name}</h1>
        <p className="mt-1 text-[14px] text-muted">
          {formatRange(board.startDate, board.endDate)} · {board.headcount}명
        </p>

        <Field label="닉네임 입력">
          <TextInput
            value={name}
            onChange={setName}
            placeholder="닉네임 입력"
            maxLength={10}
          />
        </Field>

        <section className="pt-2">
          <p className="text-[13px] font-semibold text-muted">
            이미 참여한 사람
          </p>
          <ul className="mt-2 flex flex-wrap gap-2">
            {board.members.map((member) => (
              <li
                key={member.id}
                className="rounded-full border border-line px-3 py-2 text-[13px] text-muted"
              >
                {member.name}
              </li>
            ))}
          </ul>
        </section>
      </Body>

      <Dock>
        <Button disabled={name.trim().length === 0} onClick={submit}>
          참여하기
        </Button>
      </Dock>
    </Screen>
  );
}

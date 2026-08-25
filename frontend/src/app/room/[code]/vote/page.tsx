"use client";

import { use } from "react";
import { AppBar, Body, Screen, TabBar } from "@/components/ui";
import { useStore } from "@/lib/store";

/*
 * 투표는 유저 플로우 9단계라 이번 범위 밖이다.
 * 다만 Figma 하단 탭이 메인과 투표 두 개라 탭 자체는 지금 자리를 잡아둔다.
 * 여기서 화면을 비워두면 탭을 눌렀을 때 아무 일도 없어 고장으로 보인다.
 */
export default function VotePage({ params }: PageProps<'/room/[code]/vote'>) {
  const { code } = use(params);
  const { boards } = useStore();
  const board = boards[code];

  return (
    <Screen>
      <AppBar title="투표" />
      <Body>
        <div className="flex flex-1 flex-col items-center justify-center gap-2 pb-24 text-center">
          <p className="text-[15px] font-semibold">투표는 아직 준비 중이에요</p>
          <p className="text-[13px] leading-relaxed text-muted">
            후보 {board?.candidates.length ?? 0}개가 모였어요
            <br />
            후보를 더 쌓은 뒤 투표를 시작할 수 있어요
          </p>
        </div>
      </Body>
      <TabBar code={code} active="vote" />
    </Screen>
  );
}

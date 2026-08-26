"use client";

import { useRouter } from "next/navigation";
import { use } from "react";
import { QrCode } from "@/components/QrCode";
import { AppBar, Body, Button, Dock, Screen } from "@/components/ui";
import { useInviteShare } from "@/lib/invite";
import { useBoard } from "@/lib/store";

export default function InvitePage({
  params,
}: PageProps<"/room/[code]/invite">) {
  const { code } = use(params);
  const router = useRouter();
  const { board } = useBoard(code);
  const name = board?.name ?? "골룸방";
  const { url, share, copied } = useInviteShare(code, name);

  return (
    <Screen>
      <AppBar title="골룸원 초대" back />
      <Body>
        <h1 className="pt-4 text-[22px] font-bold leading-snug">
          {name}에
          <br />
          친구를 초대해요
        </h1>
        <p className="mt-2 text-[14px] leading-relaxed text-muted">
          링크를 보내거나 QR을 찍으면 친구들이 설치 없이 바로 들어와요
        </p>

        <div className="mt-8 flex flex-col items-center gap-4">
          {url.length > 0 ? <QrCode value={url} /> : null}

          {/*
            링크는 보여주기만 한다. 복사 버튼을 따로 두지 않는 이유는
            아래 공유 버튼이 공유 시트가 없는 환경에서 복사까지 맡기 때문이다.
          */}
          <p className="w-full truncate rounded-xl border border-line px-4 py-3 text-center text-[13px] text-muted">
            {url}
          </p>
        </div>
      </Body>

      <Dock>
        <Button onClick={() => void share()}>
          {copied ? "링크 복사됨" : "친구에게 공유하기"}
        </Button>
        <Button variant="ghost" onClick={() => router.replace(`/room/${code}`)}>
          나중에 초대할게요
        </Button>
      </Dock>
    </Screen>
  );
}

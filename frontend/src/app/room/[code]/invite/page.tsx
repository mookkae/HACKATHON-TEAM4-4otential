"use client";

import { useRouter } from "next/navigation";
import { use, useState } from "react";
import { QrCode } from "@/components/QrCode";
import { AppBar, Body, Button, Dock, Screen } from "@/components/ui";
import { useOrigin } from "@/lib/client";
import { useBoard } from "@/lib/store";

export default function InvitePage({
  params,
}: PageProps<"/room/[code]/invite">) {
  const { code } = use(params);
  const router = useRouter();
  const { board } = useBoard(code);
  const origin = useOrigin();
  const [copied, setCopied] = useState(false);

  const inviteUrl = `${origin}/room/${code}/join`;

  const copy = async () => {
    try {
      await navigator.clipboard.writeText(inviteUrl);
      setCopied(true);
      setTimeout(() => setCopied(false), 1500);
    } catch {
      setCopied(false);
    }
  };

  return (
    <Screen>
      <AppBar title="골룸원 초대" back />
      <Body>
        <h1 className="pt-4 text-[22px] font-bold leading-snug">
          {board?.name ?? "골룸방"}에
          <br />
          친구를 초대해요
        </h1>
        <p className="mt-2 text-[14px] leading-relaxed text-muted">
          아래 QR을 찍거나 링크를 공유하면 친구들이 설치 없이 바로 들어와요
        </p>

        <div className="mt-8 flex flex-col items-center gap-4">
          {origin ? <QrCode value={inviteUrl} /> : null}

          <div className="flex w-full items-center gap-2 rounded-xl border border-line px-4 py-3">
            <span className="min-w-0 flex-1 truncate text-[13px] text-muted">
              {inviteUrl}
            </span>
            <button
              type="button"
              onClick={copy}
              className="min-h-11 shrink-0 text-[13px] font-semibold active:opacity-60"
            >
              {copied ? "복사됨" : "복사"}
            </button>
          </div>

          <p className="text-center text-[13px] text-muted">
            초대코드{" "}
            <span className="font-bold tracking-wider text-foreground">
              {code}
            </span>
          </p>
        </div>
      </Body>

      <Dock>
        <Button onClick={() => router.replace(`/room/${code}`)}>시작하기</Button>
      </Dock>
    </Screen>
  );
}

"use client";

import { useRouter } from "next/navigation";
import { use, useState } from "react";
import { QrCode } from "@/components/QrCode";
import { AppBar, Body, Button, Dock, Screen, Sheet } from "@/components/ui";
import { useInviteShare } from "@/lib/invite";
import { useBoard } from "@/lib/store";
import { PAYMENT_LABEL } from "@/lib/types";

export default function MembersPage({
  params,
}: PageProps<"/room/[code]/members">) {
  const { code } = use(params);
  const router = useRouter();
  const { board, loading } = useBoard(code);
  const [qrOpen, setQrOpen] = useState(false);
  const { url, share, copied } = useInviteShare(code, board?.name ?? "골룸방");

  const methods = board?.paymentMethods ?? [];

  return (
    <Screen>
      <AppBar title="참여자" back />
      <Body>
        {loading ? (
          <div className="space-y-2 pt-4">
            {[0, 1].map((row) => (
              <div
                key={row}
                className="h-14 animate-pulse rounded-xl bg-surface"
              />
            ))}
          </div>
        ) : (
          <ul className="divide-y divide-line">
            {(board?.members ?? []).map((member) => (
              <li key={member.userId} className="py-4">
                <p className="text-[15px] font-semibold">
                  {member.nickname}
                  {member.userId === board?.ownerId ? (
                    <span className="ml-2 text-[12px] font-normal text-muted">
                      골룸장
                    </span>
                  ) : null}
                </p>
              </li>
            ))}
          </ul>
        )}

        <p className="pt-4 text-[13px] leading-relaxed text-muted">
          {methods.length > 0
            ? `골룸방 결제 수단: ${methods.map((method) => PAYMENT_LABEL[method]).join(", ")}`
            : "이 골룸방에 정해둔 결제 수단이 아직 없어요"}
        </p>

        {/* 골룸원은 계속 늘어난다. 방을 만든 직후뿐 아니라 이 화면에서도 언제든 초대한다 */}
        <section className="pt-8">
          <h2 className="text-[15px] font-bold">골룸원 초대</h2>
          <p className="mt-1 text-[13px] leading-relaxed text-muted">
            링크를 보내거나 QR을 보여주면 설치 없이 바로 들어와요
          </p>
          <p className="mt-3 w-full truncate rounded-xl border border-line px-4 py-3 text-[13px] text-muted">
            {url}
          </p>
        </section>
      </Body>

      <Dock>
        <Button onClick={() => void share()}>
          {copied ? "링크 복사됨" : "초대 링크 공유하기"}
        </Button>
        <Button variant="outline" onClick={() => setQrOpen(true)}>
          QR 보기
        </Button>
        <Button
          variant="ghost"
          onClick={() => router.push(`/room/${code}/settings`)}
        >
          내 설정
        </Button>
      </Dock>

      <Sheet open={qrOpen} onClose={() => setQrOpen(false)} title="초대 QR 코드">
        <div className="flex justify-center py-2">
          {url.length > 0 ? <QrCode value={url} /> : null}
        </div>
        <p className="pt-2 text-center text-[13px] text-muted">
          카메라로 찍으면 바로 참여 화면이 열려요
        </p>
      </Sheet>
    </Screen>
  );
}

"use client";

import { useRouter } from "next/navigation";
import { use, useState } from "react";
import { QrCode } from "@/components/QrCode";
import { AppBar, Body, Button, Dock, Screen, Sheet } from "@/components/ui";
import { useOrigin } from "@/lib/client";
import { commonPaymentMethods, useStore } from "@/lib/store";
import { PAYMENT_LABEL } from "@/lib/types";

export default function MembersPage({
  params,
}: PageProps<'/room/[code]/members'>) {
  const { code } = use(params);
  const router = useRouter();
  const { boards } = useStore();
  const board = boards[code];
  const origin = useOrigin();
  const [qrOpen, setQrOpen] = useState(false);
  const [copied, setCopied] = useState(false);

  const inviteUrl = `${origin}/room/${code}/join`;
  const shared = board ? commonPaymentMethods(board) : [];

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
      <AppBar title="참여자" back />
      <Body>
        <ul className="divide-y divide-line">
          {(board?.members ?? []).map((member) => (
            <li key={member.id} className="py-4">
              <p className="text-[15px] font-semibold">
                {member.name}
                {member.id === board?.ownerId ? (
                  <span className="ml-2 text-[12px] font-normal text-muted">
                    골룸장
                  </span>
                ) : null}
              </p>
              <p className="mt-0.5 text-[12px] text-muted">
                {member.paymentMethods.length === 0
                  ? "결제 수단 미선택"
                  : member.paymentMethods
                      .map((method) => PAYMENT_LABEL[method])
                      .join(", ")}
              </p>
            </li>
          ))}
        </ul>

        {/* 공동 결제 수단이 비면 최저가 계산에 쓸 기준이 없다는 뜻이라 이유를 적어준다 */}
        <p className="pt-4 text-[13px] leading-relaxed text-muted">
          {shared.length > 0
            ? `방 공동 결제 수단: ${shared.map((method) => PAYMENT_LABEL[method]).join(", ")}`
            : "참여자 모두가 함께 쓸 수 있는 결제 수단이 아직 없어요"}
        </p>

        <section className="pt-8">
          <h2 className="text-[15px] font-bold">골룸원 초대</h2>
          <p className="mt-1 text-[13px] leading-relaxed text-muted">
            아래 링크를 공유하거나 QR을 보여주면 설치 없이 바로 들어와요
          </p>
          <div className="mt-3 flex items-center gap-2 rounded-xl border border-line px-4 py-3">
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
        </section>
      </Body>

      <Dock>
        <Button variant="outline" onClick={() => setQrOpen(true)}>
          QR 보기
        </Button>
        <Button variant="ghost" onClick={() => router.push(`/room/${code}/settings`)}>
          내 설정
        </Button>
      </Dock>

      <Sheet
        open={qrOpen}
        onClose={() => setQrOpen(false)}
        title="초대 QR 코드"
      >
        <div className="flex justify-center py-2">
          {origin ? <QrCode value={inviteUrl} /> : null}
        </div>
        <p className="pt-2 text-center text-[13px] text-muted">
          초대코드 <span className="font-bold text-foreground">{code}</span>
        </p>
      </Sheet>
    </Screen>
  );
}

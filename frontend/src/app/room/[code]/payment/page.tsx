"use client";

import { useRouter } from "next/navigation";
import { use, useState } from "react";
import { AppBar, Body, Button, Chip, Dock, Screen } from "@/components/ui";
import { commonPaymentMethods, updatePaymentMethods, useStore } from "@/lib/store";
import { PAYMENT_GROUPS, PAYMENT_LABEL, type PaymentMethod } from "@/lib/types";

export default function PaymentPage({
  params,
  searchParams,
}: PageProps<'/room/[code]/payment'>) {
  const { code } = use(params);
  /* 방을 막 만든 골룸장은 결제수단을 고른 뒤 초대 화면으로 이어진다 */
  const { next } = use(searchParams);
  const router = useRouter();
  const { me, boards } = useStore();
  const board = boards[code];
  const [selected, setSelected] = useState<PaymentMethod[]>(
    me?.paymentMethods ?? [],
  );

  const shared = board ? commonPaymentMethods(board) : [];

  const toggle = (method: PaymentMethod) => {
    setSelected((current) =>
      current.includes(method)
        ? current.filter((item) => item !== method)
        : [...current, method],
    );
  };

  const done = (methods: PaymentMethod[]) => {
    updatePaymentMethods(methods);
    router.replace(
      next === "invite" ? `/room/${code}/invite` : `/room/${code}`,
    );
  };

  return (
    <Screen>
      <AppBar title="나의 결제 수단 선택" back={next !== "invite"} />
      <Body>
        <p className="pt-2 text-[14px] leading-relaxed text-muted">
          내가 사용할 수 있는 결제 수단을 골라주세요. 참여자 모두가 쓸 수 있는
          수단이 방 공동 결제 수단이 되고, 그 기준으로 최저가를 계산해요.
        </p>

        {shared.length > 0 ? (
          <p className="mt-3 text-[13px] text-muted">
            지금 방 공동 결제 수단:{" "}
            <span className="font-semibold text-foreground">
              {shared.map((method) => PAYMENT_LABEL[method]).join(", ")}
            </span>
          </p>
        ) : null}

        {PAYMENT_GROUPS.map((group) => (
          <section key={group.label} className="pt-6">
            <h2 className="text-[13px] font-semibold text-muted">
              {group.label}
            </h2>
            <div className="mt-2 flex flex-wrap gap-2">
              {group.methods.map((method) => (
                <Chip
                  key={method}
                  selected={selected.includes(method)}
                  onClick={() => toggle(method)}
                >
                  {PAYMENT_LABEL[method]}
                </Chip>
              ))}
            </div>
          </section>
        ))}

        {/* 혜택 문구는 자유 텍스트라 정확도를 보장할 수 없다. 화면에서 미리 밝힌다 */}
        <p className="mt-8 text-[12px] leading-relaxed text-muted">
          결제 수단을 반영한 금액은 각 숙소가 표기한 혜택 문구를 바탕으로 한
          추정값이에요. 실제 결제 금액은 예약 페이지에서 확인해 주세요.
        </p>
      </Body>

      <Dock>
        <Button onClick={() => done(selected)}>다음</Button>
        <Button variant="ghost" onClick={() => done([])}>
          건너뛰기
        </Button>
      </Dock>
    </Screen>
  );
}

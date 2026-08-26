"use client";

import { useRouter } from "next/navigation";
import { use, useState } from "react";
import {
  AppBar,
  Body,
  Button,
  Dock,
  Notice,
  OptionGrid,
  OptionTile,
  Screen,
} from "@/components/ui";
import { changePaymentMethods, useBoard } from "@/lib/store";
import { PAYMENT_GROUPS, PAYMENT_LABEL, type PaymentMethod } from "@/lib/types";

/*
 * 결제수단은 참여자별이 아니라 골룸방 하나에 붙는다.
 * 골룸장이 먼저 정해두고 골룸원이 이어서 고치는 방식이라, 화면도 "내 것"이 아니라 "이 방의 것"이다.
 */
export default function PaymentPage({
  params,
  searchParams,
}: PageProps<"/room/[code]/payment">) {
  const { code } = use(params);
  /* 방을 막 만든 골룸장은 결제수단을 고른 뒤 초대 화면으로 이어진다 */
  const { next } = use(searchParams);
  const router = useRouter();
  const { board, loading } = useBoard(code);
  const [selected, setSelected] = useState<PaymentMethod[] | null>(null);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<string | null>(null);

  /* 사용자가 아직 손대지 않았으면 서버 값이 그대로 보인다. 손대는 순간부터 고른 값이 이긴다 */
  const current = selected ?? board?.paymentMethods ?? [];

  const toggle = (method: PaymentMethod) => {
    setSelected(
      current.includes(method)
        ? current.filter((item) => item !== method)
        : [...current, method],
    );
  };

  const done = async (methods: PaymentMethod[]) => {
    if (pending) return;
    setPending(true);
    setError(null);
    try {
      await changePaymentMethods(code, methods);
      router.replace(next === "invite" ? `/room/${code}/invite` : `/room/${code}`);
    } catch (saveError) {
      setError(
        saveError instanceof Error
          ? saveError.message
          : "결제 수단을 저장하지 못했어요",
      );
      setPending(false);
    }
  };

  return (
    <Screen>
      <AppBar title="골룸방 결제 수단" back={next !== "invite"} />
      <Body>
        <p className="pt-2 text-[14px] leading-relaxed text-muted">
          이 골룸방에서 함께 쓸 결제 수단을 골라주세요. 골룸원 누구나 이어서
          고칠 수 있어요.
        </p>

        {loading ? (
          <div className="mt-6 h-24 animate-pulse rounded-2xl bg-surface" />
        ) : (
          PAYMENT_GROUPS.map((group) => (
            <section key={group.label} className="pt-6">
              <h2 className="text-[13px] font-semibold text-muted">
                {group.label}
              </h2>
              <div className="mt-2">
                <OptionGrid>
                  {group.methods.map((method) => (
                    <OptionTile
                      key={method}
                      selected={current.includes(method)}
                      onClick={() => toggle(method)}
                    >
                      {PAYMENT_LABEL[method]}
                    </OptionTile>
                  ))}
                </OptionGrid>
              </div>
            </section>
          ))
        )}

        {error ? (
          <div className="pt-4">
            <Notice tone="danger">{error}</Notice>
          </div>
        ) : null}

        {/* 결제수단별 할인 반영은 아직 없다. 기대를 만들지 않도록 미리 밝힌다 */}
        <p className="mt-8 text-[12px] leading-relaxed text-muted">
          지금은 고른 결제 수단이 후보 카드 가격에 반영되지 않아요. 실제 결제
          금액은 예약 페이지에서 확인해 주세요.
        </p>
      </Body>

      <Dock>
        <Button disabled={pending || loading} onClick={() => void done(current)}>
          {pending ? "저장하는 중…" : "다음"}
        </Button>
        <Button
          variant="ghost"
          disabled={pending || loading}
          onClick={() => void done([])}
        >
          건너뛰기
        </Button>
      </Dock>
    </Screen>
  );
}

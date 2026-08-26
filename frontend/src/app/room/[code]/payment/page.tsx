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
  /*
   * 같은 화면이 두 곳에서 열린다. 개설 흐름에서는 다음 단계로 넘어가는 자리이고,
   * 방에서 들어오면 이미 정해진 값을 고치는 자리다. 문구와 보조 동작이 그에 따라 갈린다.
   */
  const editing = next !== "invite";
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
      {/* 방을 막 만든 흐름에서는 헤더가 없다. 뒤로 갈 곳이 아직 없는 자리이기도 하다 */}
      <AppBar back={editing} />
      <Body>
        <div className="pt-4">
          <h1 className="text-[22px] font-medium leading-[2]">결제 수단 선택</h1>
          <p className="mt-3 whitespace-pre-line text-[15px] leading-[1.4] text-muted">
            {"내가 사용할 수 있는 결제 수단을\n모두 선택하고 골룸원들과 공유해요"}
          </p>
        </div>

        {loading ? (
          <div className="mt-[38px] h-24 animate-pulse rounded-2xl bg-surface" />
        ) : (
          <div className="space-y-[38px] pt-[38px]">
            {PAYMENT_GROUPS.map((group) => (
              <section key={group.label}>
                <h2 className="text-[15px]">{group.label}</h2>
                <div className="mt-[14px]">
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
            ))}
          </div>
        )}

        {error ? (
          <div className="pt-4">
            <Notice tone="danger">{error}</Notice>
          </div>
        ) : null}
      </Body>

      <Dock>
        <Button
          size="lg"
          disabled={pending || loading}
          onClick={() => void done(current)}
        >
          {pending ? "저장하는 중…" : editing ? "반영하기" : "다음"}
        </Button>
        {/*
          버튼이 아니라 밑줄 글자다. 고르는 것과 나란히 놓을 선택이 아니라 무게를 낮춰 둔다.

          개설 흐름의 "건너뛰기" 는 빈 값으로 저장하는 것이다 — 지금은 안 고르겠다는 뜻이다.
          고치러 들어온 사람에게 같은 버튼을 두면 이미 정해 둔 결제수단이 지워진다.
          그 자리에서 필요한 것은 고른 것을 버리고 돌아가는 길이다.
        */}
        <div className="flex justify-center pb-1">
          <button
            type="button"
            disabled={pending || loading}
            onClick={() => (editing ? router.back() : void done([]))}
            className="min-h-11 border-b border-line px-1 text-[16px] text-muted active:opacity-60 disabled:opacity-40"
          >
            {editing ? "취소" : "건너뛰기"}
          </button>
        </div>
      </Dock>
    </Screen>
  );
}

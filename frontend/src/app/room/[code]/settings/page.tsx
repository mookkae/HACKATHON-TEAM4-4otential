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
  OptionGrid,
  OptionTile,
  Screen,
  TextInput,
} from "@/components/ui";
import { changePaymentMethods, joinBoard, useBoard, useMe } from "@/lib/store";
import { PAYMENT_GROUPS, PAYMENT_LABEL, type PaymentMethod } from "@/lib/types";

/*
 * 닉네임은 골룸방마다 정하는 값이라 서버에서도 참여 API 가 겸해서 바꿔준다.
 * 결제수단은 개인이 아니라 골룸방에 붙으므로 여기서 고치면 모두에게 반영된다.
 */
export default function SettingsPage({
  params,
}: PageProps<"/room/[code]/settings">) {
  const { code } = use(params);
  const router = useRouter();
  const { me } = useMe();
  const { board, loading } = useBoard(code);
  const [typed, setTyped] = useState<string | null>(null);
  const [selected, setSelected] = useState<PaymentMethod[] | null>(null);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<string | null>(null);

  /* 서버 값에서 시작하고, 사용자가 손대는 순간부터 고친 값이 이긴다 */
  const joinedNickname =
    (me && board?.members.find((member) => member.userId === me.id)?.nickname) ??
    me?.nickname ??
    "";
  const name = typed ?? joinedNickname;
  const current = selected ?? board?.paymentMethods ?? [];

  const toggle = (method: PaymentMethod) => {
    setSelected(
      current.includes(method)
        ? current.filter((item) => item !== method)
        : [...current, method],
    );
  };

  const save = async () => {
    if (pending || name.trim().length === 0) return;
    setPending(true);
    setError(null);
    try {
      await joinBoard(code, name.trim());
      await changePaymentMethods(code, current);
      router.replace(`/room/${code}`);
    } catch (saveError) {
      setError(
        saveError instanceof Error ? saveError.message : "저장하지 못했어요",
      );
      setPending(false);
    }
  };

  return (
    <Screen>
      <AppBar title="내 설정" back />
      <Body>
        <Field label="닉네임" hint="이 골룸방 안에서만 쓰는 이름이에요">
          <TextInput value={name} onChange={setTyped} maxLength={10} />
        </Field>

        <Field
          label="골룸방 결제 수단"
          hint="골룸원 모두에게 적용돼요"
        >
          <div className="space-y-4">
            {PAYMENT_GROUPS.map((group) => (
              <div key={group.label}>
                <p className="pb-2 text-[13px] text-muted">{group.label}</p>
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
            ))}
          </div>
        </Field>

        {error ? <Notice tone="danger">{error}</Notice> : null}
      </Body>

      <Dock>
        <Button
          disabled={name.trim().length === 0 || pending || loading}
          onClick={() => void save()}
        >
          {pending ? "저장하는 중…" : "저장"}
        </Button>
      </Dock>
    </Screen>
  );
}

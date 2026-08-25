"use client";

import { useRouter } from "next/navigation";
import { use, useState } from "react";
import {
  AppBar,
  Body,
  Button,
  Chip,
  Dock,
  Field,
  Screen,
  TextInput,
} from "@/components/ui";
import { renameMe, updatePaymentMethods, useStore } from "@/lib/store";
import { PAYMENT_GROUPS, PAYMENT_LABEL, type PaymentMethod } from "@/lib/types";

export default function SettingsPage({ params }: PageProps<'/room/[code]/settings'>) {
  const { code } = use(params);
  const router = useRouter();
  const { me } = useStore();
  const [name, setName] = useState(me?.name ?? "");
  const [selected, setSelected] = useState<PaymentMethod[]>(
    me?.paymentMethods ?? [],
  );

  const toggle = (method: PaymentMethod) => {
    setSelected((current) =>
      current.includes(method)
        ? current.filter((item) => item !== method)
        : [...current, method],
    );
  };

  const save = () => {
    if (name.trim()) renameMe(name.trim());
    updatePaymentMethods(selected);
    router.replace(`/room/${code}`);
  };

  return (
    <Screen>
      <AppBar title="내 설정" back />
      <Body>
        <Field label="닉네임">
          <TextInput value={name} onChange={setName} maxLength={10} />
        </Field>

        <Field
          label="내 결제 수단"
          hint="참여자 모두가 쓸 수 있는 수단이 방 공동 결제 수단이 돼요"
        >
          <div className="space-y-4">
            {PAYMENT_GROUPS.map((group) => (
              <div key={group.label}>
                <p className="pb-2 text-[13px] text-muted">{group.label}</p>
                <div className="flex flex-wrap gap-2">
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
              </div>
            ))}
          </div>
        </Field>
      </Body>

      <Dock>
        <Button disabled={name.trim().length === 0} onClick={save}>
          저장
        </Button>
      </Dock>
    </Screen>
  );
}

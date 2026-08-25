"use client";

import { useRouter } from "next/navigation";
import { use, useState } from "react";
import { CandidateCard, RoomOptionRow } from "@/components/CandidateCard";
import { CoachMarks } from "@/components/CoachMarks";
import {
  AppBar,
  Body,
  Button,
  Dock,
  Field,
  IconButton,
  Notice,
  Screen,
  Sheet,
  TabBar,
  TextInput,
} from "@/components/ui";
import { formatRange, nightsBetween } from "@/lib/format";
import { ParseFailedError, SAMPLE_LINKS, parseLink } from "@/lib/mock";
import { addCandidates, toggleLike, useStore } from "@/lib/store";
import { PLATFORM_LABEL, type ParsedProperty } from "@/lib/types";

type Stage =
  | { kind: "closed" }
  | { kind: "input" }
  | { kind: "loading" }
  | { kind: "error"; message: string }
  | { kind: "manual" }
  | { kind: "select"; parsed: ParsedProperty };

type Sort = "latest" | "cheapest";

export default function BoardPage({ params }: PageProps<'/room/[code]'>) {
  const { code } = use(params);
  const router = useRouter();
  const { me, boards } = useStore();
  const board = boards[code];

  const [stage, setStage] = useState<Stage>({ kind: "closed" });
  const [url, setUrl] = useState("");
  const [picked, setPicked] = useState<string[]>([]);
  const [sort, setSort] = useState<Sort>("latest");
  const [manual, setManual] = useState({ name: "", room: "", price: "" });

  if (!board) {
    return (
      <Screen>
        <AppBar title="골룸방" back />
        <Body>
          <div className="pt-10">
            <Notice tone="danger">
              초대코드 {code} 에 해당하는 골룸방을 이 기기에서 찾을 수 없어요.
            </Notice>
          </div>
        </Body>
        <Dock>
          <Button variant="outline" onClick={() => router.replace("/")}>
            처음으로
          </Button>
        </Dock>
      </Screen>
    );
  }

  const nights = nightsBetween(board.startDate, board.endDate);

  const candidates = [...board.candidates].sort((a, b) =>
    sort === "latest"
      ? b.fetchedAt - a.fetchedAt
      : a.room.price.final - b.room.price.final,
  );

  const load = async (target: string) => {
    setStage({ kind: "loading" });
    try {
      const parsed = await parseLink(target);
      /* 링크에 방이 하나면 선택 단계 없이 바로 후보가 된다 */
      if (parsed.rooms.length === 1) {
        addCandidates(code, parsed, [parsed.rooms[0].id]);
        setStage({ kind: "closed" });
        setUrl("");
        return;
      }
      setPicked([]);
      setStage({ kind: "select", parsed });
    } catch (error) {
      const message =
        error instanceof ParseFailedError
          ? error.message
          : "숙소 정보를 불러오지 못했어요";
      setStage({ kind: "error", message });
    }
  };

  const saveManual = () => {
    const price = Number(manual.price.replace(/[^0-9]/g, ""));
    if (!manual.name.trim() || !price) return;
    const parsed: ParsedProperty = {
      platform: "manual",
      sourceUrl: url.trim(),
      propertyName: manual.name.trim(),
      area: "",
      rooms: [
        {
          id: "manual",
          name: manual.room.trim() || "직접 입력한 방",
          amenities: [],
          capacityBase: board.headcount,
          capacityMax: board.headcount,
          bedConfig: "정보 없음",
          checkInTime: "-",
          checkOutTime: "-",
          price: {
            list: null,
            final: price,
            discountRate: null,
            currency: "KRW",
            basis: "TOTAL",
            taxIncluded: true,
            feesIncluded: true,
          },
          benefits: [],
          cancellation: { refundable: "UNKNOWN", rawText: "직접 확인 필요" },
          availability: { status: "UNKNOWN", rawText: "확인 필요" },
        },
      ],
    };
    addCandidates(code, parsed, ["manual"]);
    setManual({ name: "", room: "", price: "" });
    setUrl("");
    setStage({ kind: "closed" });
  };

  return (
    <Screen>
      <AppBar
        title={board.name}
        right={
          <span className="flex">
            <IconButton
              label="알림"
              badge={board.events.length}
              onClick={() => router.push(`/room/${code}/notifications`)}
            >
              🔔
            </IconButton>
            <IconButton
              label="결제 수단 관리"
              onClick={() => router.push(`/room/${code}/payment`)}
            >
              ⇄
            </IconButton>
            <IconButton
              label="참여자"
              onClick={() => router.push(`/room/${code}/members`)}
            >
              ⌸
            </IconButton>
          </span>
        }
      />

      <Body>
        <div className="flex items-start justify-between gap-2 pb-3">
          <div className="min-w-0">
            <p className="text-[13px] text-muted">
              {formatRange(board.startDate, board.endDate)} · {board.headcount}명
              · {nights}박
            </p>
            <p className="mt-0.5 truncate text-[13px] text-muted">
              {board.members.map((member) => member.name).join(", ")}
            </p>
          </div>
          <button
            type="button"
            onClick={() => setStage({ kind: "input" })}
            className="min-h-11 shrink-0 rounded-full border border-line px-3 text-[13px] font-semibold active:bg-surface"
          >
            숙소 추가
          </button>
        </div>

        <div className="flex items-center justify-between border-t border-line pt-3">
          <p className="text-[14px] font-bold">
            등록된 숙소 후보 {board.candidates.length}개
          </p>
          <button
            type="button"
            onClick={() => setSort(sort === "latest" ? "cheapest" : "latest")}
            className="min-h-11 text-[13px] text-muted active:opacity-60"
          >
            {sort === "latest" ? "최신순" : "낮은 가격순"} ▾
          </button>
        </div>

        {candidates.length === 0 ? (
          <div className="flex flex-1 flex-col items-center justify-center gap-2 pb-24 text-center">
            <p className="text-[15px] font-semibold">아직 후보가 없어요</p>
            <p className="text-[13px] leading-relaxed text-muted">
              마음에 든 숙소 링크를 붙여넣으면
              <br />
              같은 기준으로 정리해 드려요
            </p>
          </div>
        ) : (
          <ul className="space-y-3 pb-4">
            {candidates.map((candidate) => (
              <li key={candidate.id}>
                <CandidateCard
                  candidate={candidate}
                  nights={nights}
                  liked={me ? candidate.likedBy.includes(me.id) : false}
                  onOpen={() =>
                    router.push(`/room/${code}/candidate/${candidate.id}`)
                  }
                  onToggleLike={() => toggleLike(code, candidate.id)}
                />
              </li>
            ))}
          </ul>
        )}
      </Body>

      <TabBar code={code} active="board" />

      <Sheet
        open={stage.kind === "input"}
        onClose={() => setStage({ kind: "closed" })}
        title="숙소 추가하기"
      >
        <p className="pb-3 text-[13px] text-muted">
          야놀자 · 여기어때 · 아고다 · 에어비앤비
        </p>
        <TextInput
          value={url}
          onChange={setUrl}
          placeholder="https://"
          inputMode="url"
          autoFocus
        />
        <ul className="flex flex-wrap gap-2 pt-3">
          {SAMPLE_LINKS.map((sample) => (
            <li key={sample.platform}>
              <button
                type="button"
                onClick={() => setUrl(sample.url)}
                className="min-h-11 rounded-full border border-line px-3 text-[13px] text-muted active:bg-surface"
              >
                {PLATFORM_LABEL[sample.platform]} 예시
              </button>
            </li>
          ))}
        </ul>
        <div className="pt-4">
          <Button disabled={url.trim().length === 0} onClick={() => load(url)}>
            추가하기
          </Button>
        </div>
      </Sheet>

      <Sheet
        open={stage.kind === "loading"}
        onClose={() => setStage({ kind: "closed" })}
        title="숙소 정보를 불러오고 있어요"
      >
        <p className="pb-4 text-[13px] text-muted">
          최대 10초 정도 걸릴 수 있어요
        </p>
        <div className="space-y-2">
          {[0, 1].map((row) => (
            <div
              key={row}
              className="h-20 animate-pulse rounded-2xl bg-surface"
            />
          ))}
        </div>
      </Sheet>

      {/* 네 플랫폼 중 하나는 시연 당일 깨진다고 가정한다. 폴백이 있으면 데모가 멈추지 않는다 */}
      <Sheet
        open={stage.kind === "error"}
        onClose={() => setStage({ kind: "closed" })}
        title="불러오지 못했어요"
      >
        <Notice tone="danger">
          {stage.kind === "error" ? stage.message : ""}
        </Notice>
        <p className="py-3 text-[13px] leading-relaxed text-muted">
          숙소 이름과 가격을 직접 입력하면 후보로 담을 수 있어요
        </p>
        <div className="space-y-2">
          <Button onClick={() => setStage({ kind: "manual" })}>
            직접 입력하기
          </Button>
          <Button variant="ghost" onClick={() => setStage({ kind: "input" })}>
            링크 다시 넣기
          </Button>
        </div>
      </Sheet>

      <Sheet
        open={stage.kind === "manual"}
        onClose={() => setStage({ kind: "closed" })}
        title="직접 입력하기"
      >
        <Field label="숙소 이름">
          <TextInput
            value={manual.name}
            onChange={(value) => setManual({ ...manual, name: value })}
            placeholder="예: 경주 게스트하우스"
          />
        </Field>
        <Field label="방 이름">
          <TextInput
            value={manual.room}
            onChange={(value) => setManual({ ...manual, room: value })}
            placeholder="예: 2인실"
          />
        </Field>
        <Field label={`총액 (${nights}박 기준)`}>
          <TextInput
            value={manual.price}
            onChange={(value) => setManual({ ...manual, price: value })}
            placeholder="예: 180000"
          />
        </Field>
        <div className="pt-2">
          <Button onClick={saveManual}>후보로 담기</Button>
        </div>
      </Sheet>

      {/* 링크 하나에 방이 여러 개면 원하는 방을 복수로 고른다 */}
      <Sheet
        open={stage.kind === "select"}
        onClose={() => setStage({ kind: "closed" })}
        title={stage.kind === "select" ? stage.parsed.propertyName : ""}
      >
        {stage.kind === "select" ? (
          <>
            <p className="pb-3 text-[13px] text-muted">
              담을 방을 선택해 주세요 · 방 {stage.parsed.rooms.length}개 · 복수
              선택 가능
            </p>
            <ul className="space-y-2">
              {stage.parsed.rooms.map((room) => (
                <li key={room.id}>
                  <RoomOptionRow
                    room={room}
                    propertyName={stage.parsed.propertyName}
                    nights={nights}
                    selected={picked.includes(room.id)}
                    onToggle={() =>
                      setPicked((current) =>
                        current.includes(room.id)
                          ? current.filter((id) => id !== room.id)
                          : [...current, room.id],
                      )
                    }
                  />
                </li>
              ))}
            </ul>
            <div className="pt-4">
              <Button
                disabled={picked.length === 0}
                onClick={() => {
                  addCandidates(code, stage.parsed, picked);
                  setUrl("");
                  setStage({ kind: "closed" });
                }}
              >
                {picked.length}개 숙소 추가하기
              </Button>
            </div>
          </>
        ) : null}
      </Sheet>

      <CoachMarks />
    </Screen>
  );
}

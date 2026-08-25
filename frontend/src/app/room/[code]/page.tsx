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
import { ApiError } from "@/lib/api";
import { formatRange, priceForSort } from "@/lib/format";
import { useClipboardLink } from "@/lib/paste";
import { SAMPLE_LINKS } from "@/lib/samples";
import {
  addManualCandidate,
  previewLink,
  registerCandidates,
  toggleLike,
  useBoard,
  useMe,
} from "@/lib/store";
import { PLATFORM_LABEL, type Preview } from "@/lib/types";

type Stage =
  | { kind: "closed" }
  | { kind: "input" }
  | { kind: "loading" }
  | { kind: "error"; message: string }
  | { kind: "manual" }
  | { kind: "select"; preview: Preview }
  | { kind: "saving" };

type Sort = "latest" | "cheapest";

export default function BoardPage({
  params,
  searchParams,
}: PageProps<"/room/[code]">) {
  const { code } = use(params);
  /* 공유 시트를 타고 들어오면 링크가 add 로 실려 온다 */
  const { add } = use(searchParams);
  const shared = typeof add === "string" ? add : "";
  const router = useRouter();
  const { me } = useMe();
  const { board, candidates, events, loading, error, joined, reload } =
    useBoard(code);

  /* 공유로 들어왔으면 입력 시트를 링크가 채워진 채로 연다 */
  const [stage, setStage] = useState<Stage>(
    shared.length > 0 ? { kind: "input" } : { kind: "closed" },
  );
  const [url, setUrl] = useState(shared);
  const [picked, setPicked] = useState<string[]>([]);
  const [sort, setSort] = useState<Sort>("latest");
  const [manual, setManual] = useState({ name: "", room: "", price: "" });
  const [pasteFailed, setPasteFailed] = useState(false);

  /*
   * 다른 앱에서 링크를 복사하고 돌아온 순간을 잡는다.
   * 시트가 열려 있는 동안에는 켜 두지 않는다 — 이미 입력칸이 눈앞에 있는데 배너까지 띄우면 겹친다.
   */
  const clipboard = useClipboardLink(stage.kind === "closed");

  /* 권한을 막아 두었거나 지원하지 않는 브라우저면 실패한다. 그때는 직접 붙여넣게 안내한다 */
  const paste = async () => {
    const link = await clipboard.read();
    if (link === null) {
      setPasteFailed(true);
      return;
    }
    setUrl(link);
    setPasteFailed(false);
  };

  /*
   * 배너를 누르면 그 자리에서 클립보드를 읽어 시트를 채운 채로 연다.
   * iOS 는 이 탭이 있어야만 읽을 수 있어서, 권한이 있든 없든 같은 동작으로 맞춘다.
   */
  const openFromClipboard = async () => {
    const link = clipboard.found ?? (await clipboard.read());
    clipboard.dismiss();
    setUrl(link ?? "");
    setPasteFailed(link === null);
    setStage({ kind: "input" });
  };

  if (loading) {
    return (
      <Screen>
        <AppBar title="골룸방" backHref="/" />
        <Body>
          <ul className="space-y-3 pt-4">
            {[0, 1, 2].map((row) => (
              <li
                key={row}
                className="h-28 animate-pulse rounded-2xl bg-surface"
              />
            ))}
          </ul>
        </Body>
      </Screen>
    );
  }

  if (!board) {
    return (
      <Screen>
        <AppBar title="골룸방" backHref="/" />
        <Body>
          <div className="pt-10">
            <Notice tone="danger">
              {error ?? `초대코드 ${code} 에 해당하는 골룸방을 찾을 수 없어요.`}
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

  const nights = board.nights;

  const sorted = [...candidates].sort((a, b) =>
    sort === "latest"
      ? b.registeredAt.localeCompare(a.registeredAt)
      : priceForSort(a) - priceForSort(b),
  );

  /* 서버가 골룸방 날짜·인원으로 외부 사이트를 조회한다. 링크에 실린 날짜는 쓰이지 않는다 */
  const load = async (target: string) => {
    setStage({ kind: "loading" });
    try {
      const preview = await previewLink(code, target.trim());
      /* 링크에 방이 하나면 선택 단계 없이 바로 후보가 된다 */
      if (preview.rooms.length === 1) {
        await save(preview, [preview.rooms[0].externalRoomId]);
        return;
      }
      setPicked([]);
      setStage({ kind: "select", preview });
    } catch (loadError) {
      setStage({ kind: "error", message: messageOf(loadError) });
    }
  };

  /*
   * 등록할 때 서버가 외부 페이지를 다시 읽으므로 3~5초 걸린다.
   * 그동안 화면이 아무 반응도 없으면 사용자가 버튼을 다시 누른다.
   */
  const save = async (preview: Preview, roomIds: string[]) => {
    setStage({ kind: "saving" });
    try {
      await registerCandidates(code, preview, roomIds, me?.nickname ?? "");
      await reload();
      setUrl("");
      setStage({ kind: "closed" });
    } catch (saveError) {
      setStage({ kind: "error", message: messageOf(saveError) });
    }
  };

  const saveManual = () => {
    const price = Number(manual.price.replace(/[^0-9]/g, ""));
    if (!manual.name.trim() || !price || !me) return;
    addManualCandidate(
      code,
      {
        stayName: manual.name.trim(),
        roomName: manual.room.trim() || "직접 입력한 방",
        totalWon: price,
        url: url.trim(),
      },
      me,
    );
    setManual({ name: "", room: "", price: "" });
    setUrl("");
    setStage({ kind: "closed" });
  };

  return (
    <Screen>
      <AppBar
        title={board.name}
        backHref="/"
        right={
          <span className="flex">
            <IconButton
              label="알림"
              badge={events.length}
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
              {board.members.map((member) => member.nickname).join(", ")}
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

        {/* 후보 목록과 등록은 참여자 전용이다. 초대 링크로 막 들어온 사람에게 길을 알려준다 */}
        {!joined ? (
          <div className="pb-3">
            <Notice>
              아직 이 골룸방에 참여하지 않았어요. 참여해야 후보를 보고 등록할 수
              있어요.
            </Notice>
            <div className="pt-2">
              <Button onClick={() => router.push(`/room/${code}/join`)}>
                참여하기
              </Button>
            </div>
          </div>
        ) : null}

        {/* 복사해 온 링크가 있으면 목록 위에서 한 번에 담게 한다 */}
        {clipboard.offer ? (
          <button
            type="button"
            onClick={() => void openFromClipboard()}
            className="mb-3 flex w-full items-center gap-3 rounded-2xl border border-accent bg-brand-soft px-4 py-3 text-left active:opacity-80"
          >
            <span className="min-w-0 flex-1">
              <span className="block text-[13px] font-bold text-accent">
                복사한 숙소 링크로 담기
              </span>
              <span className="mt-0.5 block truncate text-[12px] text-muted">
                {clipboard.found ?? "눌러서 클립보드를 확인해요"}
              </span>
            </span>
            <span aria-hidden className="shrink-0 text-[13px] text-accent">
              담기 ›
            </span>
          </button>
        ) : null}

        <div className="flex items-center justify-between border-t border-line pt-3">
          <p className="text-[14px] font-bold">
            등록된 숙소 후보 {candidates.length}개
          </p>
          <button
            type="button"
            onClick={() => setSort(sort === "latest" ? "cheapest" : "latest")}
            className="min-h-11 text-[13px] text-muted active:opacity-60"
          >
            {sort === "latest" ? "최신순" : "낮은 가격순"} ▾
          </button>
        </div>

        {sorted.length === 0 ? (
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
            {sorted.map((candidate) => (
              <li key={candidate.id}>
                <CandidateCard
                  candidate={candidate}
                  nights={nights}
                  liked={me ? candidate.likedBy.includes(me.id) : false}
                  onOpen={() =>
                    router.push(`/room/${code}/candidate/${candidate.id}`)
                  }
                  onToggleLike={() =>
                    me ? toggleLike(candidate.id, me.id) : undefined
                  }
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
          야놀자 · 여기어때 · 에어비앤비
        </p>
        <div className="flex gap-2">
          <span className="min-w-0 flex-1">
            <TextInput
              value={url}
              onChange={setUrl}
              placeholder="https://"
              inputMode="url"
              autoComplete="url"
              autoFocus
            />
          </span>
          {/*
            숙소는 보통 야놀자·에어비앤비 앱에서 고르고 링크를 복사해 온다.
            그 뒤 우리 앱으로 돌아와 다시 붙여넣는 왕복이 남는데, 이 버튼이 그 왕복을 한 번으로 줄인다.
            클립보드 읽기는 사용자가 누른 순간에만 허용되므로 자동으로 채울 수는 없다.
          */}
          <button
            type="button"
            onClick={() => void paste()}
            className="min-h-12 shrink-0 rounded-xl border border-line px-4 text-[14px] font-semibold active:bg-surface"
          >
            붙여넣기
          </button>
        </div>
        {pasteFailed ? (
          <p className="pt-2 text-[12px] text-muted">
            클립보드를 읽지 못했어요. 입력칸을 길게 눌러 붙여넣어 주세요.
          </p>
        ) : null}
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
          <Button
            disabled={url.trim().length === 0}
            onClick={() => void load(url)}
          >
            추가하기
          </Button>
        </div>
      </Sheet>

      {/* 에어비앤비는 한 번 불러오는 데 외부 요청이 3번 나간다. 기다리는 이유를 적어 둔다 */}
      <Sheet
        open={stage.kind === "loading"}
        onClose={() => setStage({ kind: "closed" })}
        title="숙소 정보를 불러오고 있어요"
      >
        <p className="pb-4 text-[13px] text-muted">
          골룸방에 정해둔 날짜로 다시 조회해요 · 최대 10초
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

      <Sheet
        open={stage.kind === "saving"}
        onClose={() => setStage({ kind: "closed" })}
        title="후보로 담고 있어요"
      >
        <p className="pb-4 text-[13px] text-muted">
          가격을 다시 확인하느라 몇 초 걸려요
        </p>
        <div className="h-20 animate-pulse rounded-2xl bg-surface" />
      </Sheet>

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

      {/* 직접 입력 후보는 서버에 저장되지 않는다. 이 기기에서만 보인다 */}
      <Sheet
        open={stage.kind === "manual"}
        onClose={() => setStage({ kind: "closed" })}
        title="직접 입력하기"
      >
        <Notice>이 기기에만 저장돼요. 다른 참여자에게는 보이지 않아요.</Notice>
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
        title={stage.kind === "select" ? stage.preview.stayName : ""}
      >
        {stage.kind === "select" ? (
          <>
            <p className="pb-3 text-[13px] text-muted">
              담을 방을 선택해 주세요 · 방 {stage.preview.rooms.length}개 · 복수
              선택 가능
            </p>
            <ul className="space-y-2">
              {stage.preview.rooms.map((room) => (
                <li key={room.externalRoomId}>
                  <RoomOptionRow
                    room={room}
                    stayName={stage.preview.stayName}
                    nights={nights}
                    selected={picked.includes(room.externalRoomId)}
                    onToggle={() =>
                      setPicked((current) =>
                        current.includes(room.externalRoomId)
                          ? current.filter((id) => id !== room.externalRoomId)
                          : [...current, room.externalRoomId],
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
                  const { preview } = stage;
                  void save(preview, picked);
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

/** 서버가 주는 안내 문구를 그대로 쓴다. "이미 등록된 숙소입니다" 같은 문구가 여기서 나온다 */
function messageOf(error: unknown): string {
  if (error instanceof ApiError) return error.message;
  return "숙소 정보를 불러오지 못했어요";
}

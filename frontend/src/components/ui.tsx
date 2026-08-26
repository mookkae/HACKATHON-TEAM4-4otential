"use client";

import { useRouter } from "next/navigation";
import type { ReactNode } from "react";

/*
 * 앱처럼 보이게 만드는 것은 장식이 아니라 구조다.
 * 상단바와 하단 액션 영역을 고정하고 가운데만 스크롤한다.
 * 웹은 페이지 전체가 스크롤되고 앱은 그렇지 않은데, 그 차이가 체감의 절반이다.
 */

/*
 * backHref 가 있으면 그 주소로 가고, 없으면 브라우저 기록을 되돌린다.
 * 골룸방 첫 화면처럼 기록이 없을 수 있는 자리에서는 되돌릴 곳이 없어 버튼이 죽는다.
 * 기기 프레임 안에는 브라우저 뒤로가기도 없어서, 그 자리에서는 빠져나갈 길이 아예 사라진다.
 */
export function AppBar({
  title,
  back,
  backHref,
  right,
}: {
  title?: string;
  back?: boolean;
  backHref?: string;
  right?: ReactNode;
}) {
  const router = useRouter();
  const showBack = back || backHref !== undefined;
  return (
    <header className="safe-top sticky top-0 z-20 bg-background/95 backdrop-blur">
      <div className="flex h-12 items-center gap-1 px-2">
        {showBack ? (
          <button
            type="button"
            aria-label="뒤로"
            onClick={() =>
              backHref === undefined ? router.back() : router.push(backHref)
            }
            className="flex size-11 items-center justify-center rounded-full text-xl active:bg-surface"
          >
            ‹
          </button>
        ) : (
          <span className="size-11" />
        )}
        <h1 className="flex-1 truncate text-center text-[15px] font-semibold">
          {title}
        </h1>
        <span className="flex min-w-11 justify-end pr-1">{right}</span>
      </div>
    </header>
  );
}

/* min-h-0 이 없으면 flex 자식이 내용만큼 늘어나 Body 의 overflow 가 작동하지 않는다 */
export function Screen({ children }: { children: ReactNode }) {
  return <div className="flex h-full min-h-0 flex-1 flex-col">{children}</div>;
}

/** 상단바 우측에 놓는 아이콘 버튼. 알림, 결제수단, 참여자가 여기에 나란히 선다 */
export function IconButton({
  label,
  badge,
  onClick,
  children,
}: {
  label: string;
  badge?: number;
  onClick?: () => void;
  children: ReactNode;
}) {
  return (
    <button
      type="button"
      aria-label={label}
      onClick={onClick}
      className="relative flex size-11 items-center justify-center rounded-full text-[17px] active:bg-surface"
    >
      {children}
      {badge && badge > 0 ? (
        <span className="absolute right-1.5 top-1.5 size-2 rounded-full bg-danger" />
      ) : null}
    </button>
  );
}

/** 메인과 투표 두 탭. 하단 고정이라 홈 인디케이터 영역을 함께 확보한다 */
export function TabBar({
  code,
  active,
}: {
  code: string;
  active: "board" | "vote";
}) {
  const router = useRouter();
  const tabs = [
    { key: "board" as const, label: "메인", href: `/room/${code}`, icon: "▦" },
    { key: "vote" as const, label: "투표", href: `/room/${code}/vote`, icon: "✓" },
  ];
  return (
    <nav className="safe-bottom sticky bottom-0 z-20 mt-auto flex border-t border-line bg-background pt-1">
      {tabs.map((tab) => (
        <button
          key={tab.key}
          type="button"
          aria-current={active === tab.key ? "page" : undefined}
          onClick={() => router.replace(tab.href)}
          className={`flex flex-1 flex-col items-center gap-0.5 py-2 text-[11px] ${
            active === tab.key ? "font-bold text-foreground" : "text-muted"
          }`}
        >
          <span className="text-[15px]">{tab.icon}</span>
          {tab.label}
        </button>
      ))}
    </nav>
  );
}

/*
 * 스크롤은 여기서만 일어난다. 문서 전체가 스크롤되면 상단바와 하단 탭이 같이 밀려 웹처럼 보인다.
 * overscroll-contain 이 없으면 목록 끝에서 더 당길 때 뒤 배경까지 함께 움직인다.
 */
export function Body({ children }: { children: ReactNode }) {
  return (
    <main className="flex min-h-0 flex-1 flex-col overflow-y-auto overscroll-contain px-5 pt-2">
      {children}
    </main>
  );
}

/** 하단에 고정되는 주요 동작 영역. 홈 인디케이터에 씹히지 않도록 여백을 확보한다 */
export function Dock({ children }: { children: ReactNode }) {
  return (
    <div className="safe-bottom sticky bottom-0 z-20 mt-auto space-y-2 bg-background px-5 pt-3">
      {children}
    </div>
  );
}

/*
 * lg 는 온보딩에서 쓴다. 그 화면들은 한 번에 하나만 물어보고 화면이 거의 비어 있어,
 * 나머지 화면과 같은 크기로 두면 버튼이 화면에 떠 있는 것처럼 작아 보인다.
 */
export function Button({
  children,
  onClick,
  disabled,
  variant = "solid",
  size = "md",
  type = "button",
}: {
  children: ReactNode;
  onClick?: () => void;
  disabled?: boolean;
  variant?: "solid" | "outline" | "ghost";
  size?: "md" | "lg";
  type?: "button" | "submit";
}) {
  const styles = {
    solid:
      "bg-accent text-white active:opacity-80 disabled:bg-line disabled:text-muted",
    outline: "border border-foreground active:bg-surface disabled:opacity-40",
    ghost: "text-muted active:bg-surface",
  }[variant];
  const sizes = {
    md: "min-h-12 text-[15px] font-semibold",
    lg: "min-h-[60px] text-[18px] font-bold",
  }[size];
  return (
    <button
      type={type}
      onClick={onClick}
      disabled={disabled}
      className={`w-full rounded-xl px-4 transition-opacity ${sizes} ${styles}`}
    >
      {children}
    </button>
  );
}

/*
 * hint 에 줄바꿈을 넣으면 그대로 두 줄로 나간다.
 * 디자인이 끊어 놓은 자리가 있고, 폭에 맡기면 그 자리가 기기마다 달라진다.
 */
export function Field({
  label,
  hint,
  size = "md",
  children,
}: {
  label: string;
  hint?: string;
  size?: "md" | "lg";
  children: ReactNode;
}) {
  const large = size === "lg";
  return (
    <label className={large ? "block" : "block py-3"}>
      <span
        className={
          large
            ? "text-[22px] font-medium leading-[2]"
            : "text-[15px] font-semibold"
        }
      >
        {label}
      </span>
      {hint ? (
        <span
          className={
            large
              ? "mt-3 block whitespace-pre-line text-[15px] leading-[1.4] text-muted"
              : "mt-1 block whitespace-pre-line text-[13px] leading-relaxed text-muted"
          }
        >
          {hint}
        </span>
      ) : null}
      <div className={large ? "mt-[21px]" : "mt-2"}>{children}</div>
    </label>
  );
}

export function TextInput({
  value,
  onChange,
  placeholder,
  maxLength,
  autoFocus,
  inputMode,
  autoComplete,
}: {
  value: string;
  onChange: (value: string) => void;
  placeholder?: string;
  maxLength?: number;
  autoFocus?: boolean;
  inputMode?: "text" | "url";
  /* iOS 는 url 로 표시된 칸에 포커스가 가면 클립보드의 주소를 키보드 위에 제안한다 */
  autoComplete?: string;
}) {
  return (
    <input
      value={value}
      onChange={(event) => onChange(event.target.value)}
      placeholder={placeholder}
      maxLength={maxLength}
      autoFocus={autoFocus}
      inputMode={inputMode}
      autoComplete={autoComplete}
      className="min-h-12 w-full rounded-xl border border-line bg-background px-4 outline-none placeholder:text-muted focus:border-foreground"
    />
  );
}

export function Chip({
  children,
  selected,
  onClick,
}: {
  children: ReactNode;
  selected?: boolean;
  onClick?: () => void;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      aria-pressed={selected}
      className={`min-h-11 rounded-full border px-4 text-[14px] transition-colors ${
        selected
          ? "border-accent bg-accent text-white"
          : "border-line text-muted active:bg-surface"
      }`}
    >
      {children}
    </button>
  );
}

/*
 * 고를 것이 열 개를 넘으면 흘려 배치한 Chip 은 이름 길이에 따라 줄마다 개수가 달라진다.
 * 폭이 같은 칸으로 격자를 만들어 두면 목록이 길어져도 눈으로 훑는 자리가 고정된다.
 */
export function OptionGrid({ children }: { children: ReactNode }) {
  return <div className="grid grid-cols-3 gap-2">{children}</div>;
}

/* 디자인의 칸 높이는 38px 인데 44px 로 둔다. 손가락으로 누르는 것은 그보다 작으면 빗나간다 */
export function OptionTile({
  children,
  selected,
  onClick,
}: {
  children: ReactNode;
  selected?: boolean;
  onClick?: () => void;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      aria-pressed={selected}
      className={`min-h-11 rounded-xl border px-2 text-[14px] leading-tight transition-colors ${
        selected
          ? "border-brand-strong bg-brand-soft font-medium text-brand-strong"
          : "border-line text-muted active:bg-surface"
      }`}
    >
      {children}
    </button>
  );
}

export function Stepper({
  value,
  onChange,
  min = 1,
  max = 20,
  disabled = false,
}: {
  value: number;
  onChange: (value: number) => void;
  min?: number;
  max?: number;
  disabled?: boolean;
}) {
  /*
   * 테두리는 숫자 칸에만 있다. 폭을 다 쓰는 상자로 두면 옆의 입력칸과 같은 무게로 보여
   * 인원수도 타이핑하는 칸처럼 읽힌다. 여기서 할 수 있는 일은 하나씩 올리고 내리는 것뿐이다.
   */
  return (
    <div className="flex items-center gap-3">
      <button
        type="button"
        aria-label="인원 줄이기"
        disabled={disabled}
        onClick={() => onChange(Math.max(min, value - 1))}
        className="size-11 rounded-full text-xl text-muted-strong active:bg-surface disabled:text-line"
      >
        −
      </button>
      <span className="flex h-12 w-12 items-center justify-center rounded-xl border border-line text-[16px]">
        {value}
      </span>
      <button
        type="button"
        aria-label="인원 늘리기"
        disabled={disabled}
        onClick={() => onChange(Math.min(max, value + 1))}
        className="size-11 rounded-full text-xl text-muted-strong active:bg-surface disabled:text-line"
      >
        +
      </button>
    </div>
  );
}

/** 화면을 덮는 하단 시트. 링크 입력과 방 선택처럼 흐름을 끊지 않아야 하는 곳에 쓴다 */
export function Sheet({
  open,
  onClose,
  title,
  children,
}: {
  open: boolean;
  onClose: () => void;
  title: string;
  children: ReactNode;
}) {
  if (!open) return null;
  return (
    <div className="fixed inset-0 z-40 flex flex-col justify-end">
      <button
        type="button"
        aria-label="닫기"
        onClick={onClose}
        className="flex-1 bg-black/30"
      />
      <div className="safe-bottom mx-auto w-full max-w-[480px] rounded-t-2xl bg-background px-5 pt-3">
        <div className="mx-auto mb-3 h-1 w-10 rounded-full bg-line" />
        <h2 className="pb-2 text-[17px] font-bold">{title}</h2>
        <div className="max-h-[70dvh] overflow-y-auto pb-3">{children}</div>
      </div>
    </div>
  );
}

/*
 * 되돌릴 수 없는 일을 하기 전에 한 번 막는다.
 * 수정처럼 다시 고칠 수 있는 일에는 붙이지 않는다 — 매번 두 번 누르게 되어 성가시기만 하다.
 *
 * 브라우저 기본 confirm 을 쓰지 않는 이유는 두 가지다.
 * 모바일에서 주소가 함께 떠 앱이 아니라 웹 페이지처럼 보이고, 무엇을 지우는지 적을 자리가 없다.
 */
export function ConfirmSheet({
  open,
  title,
  description,
  confirmLabel,
  onConfirm,
  onCancel,
  pending = false,
}: {
  open: boolean;
  title: string;
  description?: string;
  confirmLabel: string;
  onConfirm: () => void;
  onCancel: () => void;
  pending?: boolean;
}) {
  if (!open) return null;
  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label={title}
      className="fixed inset-0 z-50 flex flex-col justify-end"
    >
      <button
        type="button"
        aria-label="취소"
        onClick={onCancel}
        className="flex-1 bg-black/30"
      />
      <div className="safe-bottom mx-auto w-full max-w-[480px] rounded-t-2xl bg-background px-5 pt-5">
        <h2 className="text-[17px] font-bold">{title}</h2>
        {description ? (
          <p className="pt-2 text-[13px] leading-relaxed text-muted">
            {description}
          </p>
        ) : null}
        {/*
          위험을 색이 아니라 문구로 알린다.
          이 앱에서 danger 는 글자와 테두리에만 쓰고 면을 칠한 곳이 없어,
          여기만 빨간 버튼을 두면 그 하나가 화면에서 튄다.
        */}
        <div className="flex gap-2 pt-5 pb-3">
          <span className="flex-1">
            <Button variant="outline" onClick={onCancel} disabled={pending}>
              취소
            </Button>
          </span>
          <span className="flex-1">
            <Button onClick={onConfirm} disabled={pending}>
              {pending ? "처리 중…" : confirmLabel}
            </Button>
          </span>
        </div>
      </div>
    </div>
  );
}

export function Notice({
  tone = "muted",
  children,
}: {
  tone?: "muted" | "danger";
  children: ReactNode;
}) {
  const styles =
    tone === "danger"
      ? "border-danger/30 bg-danger/5 text-danger"
      : "border-line bg-surface text-muted";
  return (
    <p className={`rounded-xl border px-4 py-3 text-[13px] leading-relaxed ${styles}`}>
      {children}
    </p>
  );
}

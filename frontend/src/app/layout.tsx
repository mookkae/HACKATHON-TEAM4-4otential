import type { Metadata, Viewport } from "next";
import { Geist } from "next/font/google";
import { CharacterPanel, DeviceFrame } from "@/components/DeviceFrame";
import "./globals.css";

const geistSans = Geist({
  variable: "--font-geist-sans",
  subsets: ["latin"],
});

export const metadata: Metadata = {
  title: "골룸",
  description: "흩어진 숙소 후보를 한곳에 모아 같은 기준으로 비교한다",
  appleWebApp: {
    capable: true,
    statusBarStyle: "default",
    title: "골룸",
  },
};

/*
 * viewportFit 이 cover 여야 노치 아래까지 화면이 차고, 그래야 safe-area-inset 값이 의미를 갖는다.
 * userScalable 을 끄지 않는다. 확대를 막으면 접근성이 깨지고, 입력 확대는 globals.css 의 16px 로 이미 막았다.
 */
export const viewport: Viewport = {
  themeColor: "#ffffff",
  viewportFit: "cover",
  width: "device-width",
  initialScale: 1,
};

/*
 * 화면 크기에 따라 껍데기가 둘로 갈린다.
 * 폰(<1024px)에서는 앱이 화면을 그대로 채운다 — 진짜 폰 안에 가짜 폰 테두리를 그리면 안 된다.
 * 데스크톱에서는 캐릭터를 왼쪽에, 기기 프레임에 담은 앱을 오른쪽에 세운다.
 *
 * 어느 쪽이든 문서 자체는 스크롤되지 않는다. 스크롤은 Body 안에서만 일어난다.
 * 이것이 웹과 앱을 가르는 차이라, 여기서 흐트러지면 아래 화면을 아무리 다듬어도 웹처럼 보인다.
 */
export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="ko" className={`${geistSans.variable} h-full antialiased`}>
      <body className="h-dvh overflow-hidden bg-background lg:bg-[linear-gradient(155deg,#f4f1ff_0%,#e3ddf8_55%,#d8d1f4_100%)]">
        <div className="flex h-full w-full items-center justify-center gap-16 lg:px-10">
          <CharacterPanel />
          <DeviceFrame>{children}</DeviceFrame>
        </div>
      </body>
    </html>
  );
}

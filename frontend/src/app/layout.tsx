import type { Metadata, Viewport } from "next";
import { Geist } from "next/font/google";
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

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="ko" className={`${geistSans.variable} h-full antialiased`}>
      {/*
        폰에서는 아래 컬럼이 화면을 꽉 채우고 이 배경색은 보이지 않는다.
        노트북으로 미러링해 시연할 때만 드러나며, 가운데 컬럼이 기기처럼 서 보이게 한다.
      */}
      <body className="min-h-full bg-[#e9e9ec]">
        <div className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-background shadow-[0_0_0_1px_rgba(0,0,0,0.04)]">
          {children}
        </div>
      </body>
    </html>
  );
}

import type { MetadataRoute } from "next";

/*
 * display 가 standalone 이어야 홈 화면에서 열었을 때 주소창 없이 뜬다.
 * 시연 참여자에게 홈 화면 추가를 시키지는 않지만, 발표자 기기는 이 상태로 띄운다.
 */
export default function manifest(): MetadataRoute.Manifest {
  return {
    name: "골룸",
    short_name: "골룸",
    description: "흩어진 숙소 후보를 한곳에 모아 같은 기준으로 비교한다",
    start_url: "/",
    display: "standalone",
    background_color: "#ffffff",
    theme_color: "#ffffff",
    orientation: "portrait",
    icons: [
      {
        src: "/icon.svg",
        sizes: "any",
        type: "image/svg+xml",
        purpose: "any",
      },
    ],
  };
}

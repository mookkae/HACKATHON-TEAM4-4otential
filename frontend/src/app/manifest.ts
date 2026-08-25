import type { MetadataRoute } from "next";

/*
 * display 가 standalone 이어야 홈 화면에서 열었을 때 주소창 없이 뜬다.
 * 시연 참여자에게 홈 화면 추가를 시키지는 않지만, 발표자 기기는 이 상태로 띄운다.
 */
/*
 * share_target 은 안드로이드 크롬이 PWA 로 설치됐을 때만 동작한다.
 * 그 조건에서 야놀자·에어비앤비 앱의 공유 시트에 "골룸"이 뜨고, 링크가 /share 로 넘어온다.
 * iOS 사파리는 이 규격을 지원한 적이 없어 아이폰에서는 붙여넣기가 유일한 경로다.
 *
 * MetadataRoute.Manifest 타입에 share_target 이 아직 없어 확장해서 붙인다.
 */
type ManifestWithShareTarget = MetadataRoute.Manifest & {
  share_target: {
    action: string;
    method: "GET";
    params: { title: string; text: string; url: string };
  };
};

export default function manifest(): ManifestWithShareTarget {
  return {
    // 공유한 앱마다 링크를 url 에 담기도 하고 text 에 섞어 보내기도 해서 셋 다 받는다
    share_target: {
      action: "/share",
      method: "GET",
      params: { title: "title", text: "text", url: "url" },
    },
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

import type { Platform } from "./types";

/*
 * 링크를 손으로 치기 어려운 시연장에서 쓰는 예시다.
 * 파서를 만들 때 실제로 응답을 받아 확인한 숙소들이라, 이 셋이 안 되면 파서가 깨진 것이다.
 */
export const SAMPLE_LINKS: { platform: Platform; url: string }[] = [
  { platform: "YANOLJA", url: "https://nol.yanolja.com/stay/domestic/3000775" },
  {
    platform: "YEOGI",
    url: "https://www.yeogi.com/domestic-accommodations/49688",
  },
  {
    platform: "AIRBNB",
    url: "https://www.airbnb.co.kr/rooms/1733000444010971314",
  },
];

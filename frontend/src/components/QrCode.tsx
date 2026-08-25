"use client";

import { useEffect, useState } from "react";
import QRCode from "qrcode";

/*
 * 시연 참여자는 이 QR 하나로 들어온다. 설치 단계가 없어야 해서 초대 경로가 곧 방 주소다.
 * 값이 실제로 찍혀야 하므로 그림 흉내가 아니라 실제 QR 을 그린다.
 */
export function QrCode({ value, size = 200 }: { value: string; size?: number }) {
  const [dataUrl, setDataUrl] = useState<string | null>(null);

  useEffect(() => {
    let alive = true;
    QRCode.toDataURL(value, {
      width: size * 2,
      margin: 1,
      color: { dark: "#17171aff", light: "#ffffffff" },
    })
      .then((url) => {
        if (alive) setDataUrl(url);
      })
      .catch(() => {
        if (alive) setDataUrl(null);
      });
    return () => {
      alive = false;
    };
  }, [value, size]);

  return (
    <div
      className="flex items-center justify-center rounded-2xl border border-line bg-white"
      style={{ width: size, height: size }}
    >
      {dataUrl ? (
        // QR 은 데이터 URL 이라 next/image 의 최적화 대상이 아니다
        // eslint-disable-next-line @next/next/no-img-element
        <img src={dataUrl} alt="초대 링크 QR 코드" width={size} height={size} />
      ) : (
        <span className="text-[12px] text-muted">QR 생성 중</span>
      )}
    </div>
  );
}

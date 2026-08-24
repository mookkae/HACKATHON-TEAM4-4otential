import type { NextConfig } from "next";

// 배포된 페이지는 HTTPS 라 브라우저가 http 백엔드를 직접 호출하면 mixed content 로 차단한다
// /api 요청을 서버 사이드로 백엔드에 넘겨, 브라우저에는 같은 오리진만 보이게 한다
// 값은 배포 환경마다 다르므로 코드에 고정하지 않고 BACKEND_ORIGIN 으로 주입한다
const backendOrigin = process.env.BACKEND_ORIGIN ?? "http://localhost:8080";

const nextConfig: NextConfig = {
  async rewrites() {
    return [
      {
        source: "/api/:path*",
        destination: `${backendOrigin}/api/:path*`,
      },
    ];
  },
};

export default nextConfig;

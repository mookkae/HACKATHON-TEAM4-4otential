# 골룸

<!-- 한 줄 소개 -->

## 서비스 설명

<!-- 어떤 문제를 풀었는지, 핵심 흐름 -->

## Tech Stack

**프론트엔드**

![Next.js 16](https://img.shields.io/badge/Next.js%2016-000000?style=for-the-badge&logo=nextdotjs&logoColor=white)
![React 19](https://img.shields.io/badge/React%2019-61DAFB?style=for-the-badge&logo=react&logoColor=black)
![TypeScript](https://img.shields.io/badge/TypeScript-3178C6?style=for-the-badge&logo=typescript&logoColor=white)
![Tailwind CSS 4](https://img.shields.io/badge/Tailwind%20CSS%204-06B6D4?style=for-the-badge&logo=tailwindcss&logoColor=white)
![Vercel](https://img.shields.io/badge/Vercel-000000?style=for-the-badge&logo=vercel&logoColor=white)

**백엔드**

![Java 21](https://img.shields.io/badge/Java%2021-437291?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot 4](https://img.shields.io/badge/Spring%20Boot%204-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![Spring Data JPA](https://img.shields.io/badge/Spring%20Data%20JPA-6DB33F?style=for-the-badge&logo=spring&logoColor=white)

**데이터베이스**

![MySQL 8.4](https://img.shields.io/badge/MySQL%208.4-4479A1?style=for-the-badge&logo=mysql&logoColor=white)

**인프라 · CI/CD**

![Amazon EC2](https://img.shields.io/badge/Amazon%20EC2-FF9900?style=for-the-badge&logo=amazonec2&logoColor=white)
![GitHub Actions](https://img.shields.io/badge/GitHub%20Actions-2088FF?style=for-the-badge&logo=githubactions&logoColor=white)

## 서비스 아키텍처

<!-- 구성도 + 배포 경로 -->

## ERD

![골룸 ERD](docs/golroom-erd.png)

## Known Issues

해커톤 기간 안에 끝내지 못하고 남긴 것들입니다. 알고 남긴 것과 모르고 남긴 것을 구분하기 위해 적어 둡니다.

- **가격이 항상 비회원가입니다.** 서버가 숙소 링크를 로그인하지 않은 상태로 읽습니다. 그래서 플랫폼
  회원가 · 등급 할인 · 쿠폰가가 아니라 누구나 보는 가격이 카드에 뜹니다. 회원가를 가져오려면 사용자의
  플랫폼 계정으로 인증해야 하는데, 골룸에 로그인 자체가 없어 맡길 자리가 없었습니다. 실제 예약 화면에서
  본 값과 카드의 값이 다를 수 있습니다.

- **가격이 자동으로 갱신되지 않습니다.** 후보 카드의 가격은 등록한 순간에 읽은 값입니다. 방의 날짜나
  인원을 바꾸면 "가격 다시 확인"을 눌러야 새 기준으로 다시 읽습니다. 주기적으로 훑는 배치가 없어, 며칠
  지난 카드는 지금 값과 다를 수 있습니다.

- **지원하는 예약처가 세 곳뿐입니다.** 야놀자 · 여기어때 · 에어비앤비만 읽습니다. 공개 API 가 아니라
  각 사이트의 HTML 과 내부 응답 구조를 읽어 만들었기 때문에, 사이트가 개편되면 그 예약처가 조용히
  깨집니다. 아고다 등 다른 링크는 지원하지 않는다고 알립니다.

## 개발자 조 구성원 정보

<!-- 사진은 docs/members/ 에 아래 파일명으로 넣으면 그대로 뜬다 -->

| <img src="docs/members/kim-seohyun.png" width="120" alt="김서현"/> | <img src="docs/members/choi-hwajin.png" width="120" alt="최화진"/> | <img src="docs/members/noh-seungeok.png" width="120" alt="노승억"/> | <img src="docs/members/lee-eunki.png" width="120" alt="이은기"/> | <img src="docs/members/jeong-donghyeon.png" width="120" alt="정동현"/> |
| :---: | :---: | :---: | :---: | :---: |
| **김서현** | **최화진** | **노승억** | **이은기** | **정동현** |
| 기획 | 기획 | 백엔드 | 백엔드 | 백엔드 |
| | | [@Rhoo-se](https://github.com/Rhoo-se) | [@eunki01](https://github.com/eunki01) | [@mookkae](https://github.com/mookkae) |

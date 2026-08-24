---
name: issue
description: >
  GitHub issue writer for this project. Formats issues in the
  problem/introduction style from a business perspective and creates them
  with gh. Invoke with /issue.
disable-model-invocation: true
allowed-tools: Bash(gh issue list *) Bash(gh issue view *) Bash(gh label list *)
---

# Issue

## Core principles

- Write from a **business perspective**. Never include implementation details such as file names, class names, phase
  numbers, or internal jargon.
- Describe features from the user's point of view.
- Write introduction items as checkboxes — they are verified at PR time.
- Issue titles and body are written in Korean.

## Issue format

```
제목: [간결한 작업 목적] (50자 이내)

## 문제

[현재 상황의 문제점 또는 필요성 1~2문장]

## 도입

- [ ] [비즈니스 관점의 작업 항목 1]
- [ ] [비즈니스 관점의 작업 항목 2]
```

## Draft approval

Print the drafted title and body in the conversation and get the user's approval before running any `gh`
command that creates or edits anything. Iterate on the wording as long as the user asks; run the command
only after an explicit go-ahead.

## Creating the issue

Always attach a **type label**, one or more **area labels**, and an assignee:

```bash
gh issue create --title "..." --body "..." \
  --label "🔧 chore" --label "⚙️ BE" --assignee @me
```

- **Type label** matches the work type — exact names: `✨ feat`, `🐛 fix`, `♻️ refactor`,
  `🧪 test`, `🔧 chore`, `📝 docs`, `🚑 hotfix`.
- **Area label(s)** mark which part of the monorepo the work touches, applied *additively*
  (one issue may carry more than one) — mirrors the `/pr` convention:
  - backend work (`backend/**`) → `⚙️ BE`
  - frontend work (`frontend/**`) → `🖥️ FE`
  - root/CI/shared (`.github/**`, root config, README) → `🌐 common`

  An issue has no diff yet, so pick the area(s) from the work's intended scope.

## After creation

Offer to create the work branch from the new issue number, following the branch convention: `type/이슈번호-desc`, branched
from `main`.

## Repo setup

Already applied to this repo. Kept here so a fresh clone or a new repo can be brought
to the same state.

```bash
gh label create "✨ feat"     --color a2eeef --description "새 기능"
gh label create "🐛 fix"      --color d73a4a --description "버그 수정"
gh label create "♻️ refactor" --color 6f42c1 --description "리팩토링 (기능 변경 없음)"
gh label create "🧪 test"     --color 0e8a16 --description "테스트 추가/수정"
gh label create "🔧 chore"    --color 6a737d --description "빌드/설정/도구"
gh label create "📝 docs"     --color 0075ca --description "문서"
gh label create "🚑 hotfix"   --color b60205 --description "긴급 수정"
gh label create "🖥️ FE"       --color 1d76db --description "프론트엔드 (frontend/)"
gh label create "⚙️ BE"       --color 0b5394 --description "백엔드 (backend/)"
gh label create "🌐 common"   --color c5def5 --description "공통·루트 (CI, 루트 설정 등)"
```

Squash merge only, so `main` history stays one commit per PR:

```bash
gh repo edit --enable-squash-merge=true --enable-merge-commit=false --enable-rebase-merge=false
```

## Example

```
제목: 숙소 후보 투표 기능 구현

## 문제

후보를 모아도 선호를 표시할 방법이 없어 합의가 대화로만 진행되고 결론이 남지 않음

## 도입

- [ ] 참여자의 후보별 투표
- [ ] 실시간 득표 집계 표시
- [ ] 한 사람이 같은 후보에 중복 투표하지 않도록 제한
```

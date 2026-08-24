---
name: pr
description: >
  Pull request writer for this project. Verifies linked-issue checkboxes,
  formats the PR body, and creates the PR with gh targeting main.
  Invoke with /pr.
disable-model-invocation: true
allowed-tools: Bash(gh pr list *) Bash(gh pr view *) Bash(gh pr create *)
  Bash(gh pr edit *) Bash(gh issue view *) Bash(gh api user *)
  Bash(git log *) Bash(git diff *) Bash(git branch *)
---

# Pull Request

## Pre-checks

1. Derive the issue number from the current branch name (`feat/12-board-vote` → `#12`).
2. Base branch is always `main`. This repo runs GitHub Flow, so there is no `dev` and
   `hotfix/` is no exception.
3. Push the branch first if it isn't on the remote yet (`git push -u origin <branch>`).
4. PR title and body are written in Korean.

## Issue checkbox verification

Read the linked issue (`gh issue view N`) and verify each 도입 checkbox against the actual diff (`git diff main...HEAD`):

- All items completed by this PR → update them to `- [x]` via `gh issue edit`
  and link with `Closes #N` (merging auto-closes the issue).
- Only some items completed → report the unchecked items to the user and ask whether to proceed. If proceeding, check
  off the completed items only and link with `Related #N` (the issue stays open for the remaining work).

## PR format

```
제목: [type] 간결한 작업 요약 (50자 이내, 커밋 type과 동일한 표기)

## 요약

[이 PR이 해결하는 것 1~2문장]

## 변경 사항

- [주요 변경 1]
- [주요 변경 2]

## 리뷰 포인트

- [리뷰어가 봐줬으면 하는 지점 — 없으면 섹션 생략]

Closes #N
```

## Principles

- **Keep it short.** A reviewer who has to scroll stops reading. Aim for one screen plus the response examples.
- No filler, no restating the diff in prose. If the code already shows it, don't write it.
- One line per item. Add a reason only when the reviewer needs it to judge.
- **문장 안에 하이픈을 쓰지 않는다.** 대시(`—`)로 절을 잇거나 불릿 안에서 `-`로 부연을 붙이지
  않는다. 쉼표로 잇거나 문장을 끊는다. 줄머리의 불릿 기호는 하이픈이 아니라 마크다운 문법이므로
  이 규칙과 무관하다.
- 내부 은어를 쓰지 않는다. 작업 중에만 통하던 표현은 리뷰어가 모른다. 무엇을 확인했는지 그대로 쓴다.
- Long rationale goes to a linked reference, not into the body.
- Cut a section entirely rather than writing a thin version of it.
- Base the 변경 사항 list on `git log main..HEAD` and `git diff main...HEAD`, not on conversation memory.

## Assignee, label, reviewers

- **Assignee**: `--assignee @me` (the PR author).
- **Type label**: match the branch type, using the same names as the issue skill —
  `✨ feat`, `🐛 fix`, `♻️ refactor`, `🧪 test`, `🔧 chore`, `📝 docs`, `🚑 hotfix`.
- **Area label(s)**: derived from the changed paths (monorepo), applied *additively* —
  one PR may carry more than one:
  - `backend/**` → `⚙️ BE`
  - `frontend/**` → `🖥️ FE`
  - anything outside those (root files, `.github/**`, README, root config) → `🌐 common`
- **Reviewers**: request review from every teammate except the current author (GitHub
  rejects author-as-reviewer). Derive the author dynamically so the skill works for
  whoever runs it. The org has ~50 collaborators, so the roster cannot be read from the
  repo and is listed here explicitly.

```bash
# 팀 4명의 GitHub 아이디. 팀원이 바뀌면 이 줄만 고친다
TEAM=(mookkae Rhoo-se eunki01)
ME=$(gh api user --jq .login)
REVIEWERS=$(printf '%s\n' "${TEAM[@]}" | grep -vx "$ME" | paste -sd, -)
```

Build the label list — type label plus area label(s) from the diff:

```bash
TYPE_LABEL="🔧 chore"   # set to the branch type's label
FILES=$(git diff main...HEAD --name-only)

LABELS=("$TYPE_LABEL")
grep -q '^backend/'  <<<"$FILES" && LABELS+=("⚙️ BE")
grep -q '^frontend/' <<<"$FILES" && LABELS+=("🖥️ FE")
# -q 와 -v 를 함께 쓰지 않는다. ugrep 등 일부 grep 은 -v 로 출력이 나와도 -q 에서 1 을 돌려주고,
# 그러면 .github/ 나 루트 파일만 건드린 PR 에서 common 이 조용히 빠진다. 걸러낸 뒤 비었는지 본다
grep -vE '^(backend|frontend)/' <<<"$FILES" | grep -q . && LABELS+=("🌐 common")

LABEL_ARGS=(); for l in "${LABELS[@]}"; do LABEL_ARGS+=(--label "$l"); done
```

라벨이 의도대로 나왔는지 `printf '%s\n' "${LABELS[@]}"` 로 확인한 뒤 PR 을 만든다.

## Draft approval

Print the drafted title and body in the conversation and get the user's approval before running any `gh`
command that creates or edits anything. Iterate on the wording as long as the user asks; run the command
only after an explicit go-ahead.

## Creating the PR

`--reviewer` 는 `REVIEWERS` 가 비어 있으면 붙이지 않는다. 빈 값을 넘기면 gh 가 오류로 멈춘다.

```bash
ARGS=(--base main --title "..." --body "..." --assignee @me "${LABEL_ARGS[@]}")
[ -n "$REVIEWERS" ] && ARGS+=(--reviewer "$REVIEWERS")
gh pr create "${ARGS[@]}"
```

## Merging

Squash merge only. The server deletes the branch on merge.

```bash
gh pr merge --squash
```

`main` 의 커밋 제목과 본문은 PR 제목과 본문이 그대로 들어간다
(`squash_merge_commit_title=PR_TITLE`, `squash_merge_commit_message=PR_BODY`).
그래서 PR 제목은 커밋 규칙과 같은 `[type] 제목` 표기를 쓴다.

## Notification

Slack 알림은 쓰지 않는다. PR 과 배포 결과는 GitHub 알림과 Actions 탭에서 확인한다.

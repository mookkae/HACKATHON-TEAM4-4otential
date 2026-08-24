---
name: commit
description: >
  Commit message formatter for this project. Formats [type] Korean title,
  per-file body, and issue linking, then commits. Invoke with /commit.
disable-model-invocation: true
allowed-tools: Bash(git status *) Bash(git diff *) Bash(git log *) Bash(git branch *)
---

# Commit

## Pre-checks

1. Derive the issue number from the current branch name (`feat/12-board-vote` → `#12`). Ask the user only if the
   branch name contains no issue number.
2. Verify the current branch is a work branch (`feat/`, `fix/`, `refactor/`,
   `test/`, `chore/`, `docs/`, `hotfix/`). Never commit directly to `main` —
   it is protected and rejects direct pushes.
3. Exclude Claude working files from the commit (scratch notes, generated reports).
   `.claude/settings.local.json` is gitignored; the shared skills under
   `.claude/skills/` are committed on purpose so every teammate gets the same
   conventions.

## Message format

```
[type] 제목 (50자 이내, 명사형 종결)

파일명1
- 변경 상세 내용

파일명2
- 변경 상세 내용

Related #이슈번호
```

## Type guide

| Type         | Purpose                               |
|--------------|---------------------------------------|
| `[feat]`     | New feature                           |
| `[fix]`      | Bug fix (also for `hotfix/` branches) |
| `[refactor]` | Refactoring, no behavior change       |
| `[test]`     | Add or update tests                   |
| `[chore]`    | Build, config, tooling                |
| `[docs]`     | Documentation                         |

## Principles

- Detail only the files that carry the main change; omit trivial ones.
- For small changes, the title line alone is enough.
- Split commits by concern — one commit should not mix unrelated changes.

## Draft approval

Print the drafted message in the conversation and get the user's approval before running `git commit`.
Iterate on the wording as long as the user asks; commit only after an explicit go-ahead.

## Example

```
[feat] 숙소 후보 투표 및 집계 구현

Vote
- 참여자 단위 중복 투표 차단
- 후보별 득표 수 집계 메서드

VoteService
- 투표 등록 시 동시성 처리 및 집계 갱신

Related #3
```

---
name: branch
description: >
  Branch naming and branching strategy guide. Always use this skill when the
  user asks to create a branch, name a branch, checkout a new branch, or start
  working on a new feature/fix/refactor. Trigger on: 브랜치 만들어줘, 새 브랜치,
  branch naming, create branch, git checkout -b, new branch.
  Generates type/issue-description branch names and enforces the GitHub Flow
  branching strategy.
---

# Branch

## Branching Strategy

This repo runs GitHub Flow. There is no `dev` and no `release/` branch.

- `main` — always deployable. Protected: direct pushes are rejected, every change
  arrives through a PR.
- Every branch starts from the latest `main` and merges back into `main` via PR as
  soon as the work is done.
- Branches are short-lived: one issue, one branch, merged promptly. Squash merge is
  the only enabled method, so a branch becomes exactly one commit on `main`.
- Never stack a branch on another unmerged branch. Squash rewrites the parent's SHA,
  which leaves the child with a base that no longer exists and duplicates its diff.

## Format

```
type/issue-number-concise-description
```

Every branch maps to a GitHub issue. If no issue exists yet, create the issue
first (see /issue), then branch.

## Type Guide

| Type       | Purpose      | Example                                   |
|------------|--------------|-------------------------------------------|
| `feat`     | New feature  | `feat/12-board-vote`                      |
| `fix`      | Bug fix      | `fix/23-vote-double-count`                |
| `refactor` | Refactoring  | `refactor/31-api-response-simplification` |
| `test`     | Add tests    | `test/35-board-integration-test`          |
| `chore`    | Build/config | `chore/7-ci-pipeline`                     |
| `docs`     | Documentation| `docs/9-api-usage-guide`                  |
| `hotfix`   | Urgent fix   | `hotfix/40-null-pointer-fix`              |

`hotfix` carries no special mechanics here. It branches from `main` and merges back
into `main` through a PR like every other type. The prefix only signals urgency to
reviewers, so use it when production is broken and the fix must not wait.

## Rules

- Lowercase English + hyphens (`-`)
- Under 50 characters
- After the issue number, 1-3 words describing the core change

## Draft approval

Print the proposed branch name in the conversation and wait for the user's approval before running
`git checkout -b`.

## Creating a branch

Every type starts from the latest `main`.

```bash
git checkout main
git pull origin main
git checkout -b feat/12-board-vote
```

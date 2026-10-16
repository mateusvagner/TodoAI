---
name: conventional-commits
description: |
  Conventional Commits v1.0.0 for the TodoAI Android app: commit message format, allowed types, TodoAI scopes, breaking changes (tool contracts, Room schema), footers and the Claude co-author line. Use this skill whenever writing a commit message, drafting a commit, amending one, or reviewing commit messages. Trigger on phrases like "commit", "create a commit", "commit message", "git commit", "conventional commits", "breaking change footer", "feat:", "fix:", or "what type should this commit be".

  Reference: https://www.conventionalcommits.org/en/v1.0.0/
---

# TodoAI — Conventional Commits

All commits in this repository follow [Conventional Commits v1.0.0](https://www.conventionalcommits.org/en/v1.0.0/). The history is the project's progress log, so each commit should say what changed and why, and its type should make the impact (feature, fix, breaking) clear at a glance.

Commit only when the user asks. Never push unless asked.

---

## Format

```
<type>(<scope>)<!>: <description>

[optional body]

[optional footer(s)]
```

- `<type>`: required. One of the types listed below.
- `<scope>`: optional. A noun in parentheses naming the area of code (e.g. `assistant`, `todo`, `deps`).
- `<!>`: optional. A literal `!` before the colon flags a **breaking change**.
- `<description>`: required. Short, imperative-mood summary ("add search tool", not "added" or "adds"). No trailing period. Lowercase first letter.
- Body and footer are optional, separated from each other and from the header by a blank line.

---

## Types

| Type       | When to use                                                                              |
|------------|-------------------------------------------------------------------------------------------|
| `feat`     | A new user-visible feature (correlates with MINOR in SemVer).                             |
| `fix`      | A bug fix (correlates with PATCH in SemVer).                                              |
| `docs`     | Documentation only: CLAUDE.md, `docs/DEVELOPMENT_LOG.md`, `.claude/skills/`, code comments. |
| `style`    | Formatting, whitespace. No change in behavior.                                            |
| `refactor` | Code restructuring with no behavior change and no new feature.                            |
| `perf`     | A change that improves performance.                                                       |
| `test`     | Adding or fixing tests. No production-code change.                                        |
| `build`    | Build system or dependency changes: Gradle, version catalog, AGP, Kotlin, R8 rules, `BuildConfig` fields. |
| `ci`       | CI configuration only.                                                                    |
| `chore`    | Routine maintenance that doesn't fit above (e.g. updating `.gitignore`).                  |
| `revert`   | Reverts a previous commit. Body should reference the reverted commit hash.                |

Changes to the agent's system prompt or tool descriptions change app behavior, so they're `feat` or `fix`, not `docs`.

If a change spans multiple types, pick the **dominant** one and mention the rest in the body. Don't split a logically single change across commits just to satisfy types.

---

## Scopes

Scope is optional but encouraged when it adds clarity. Use the area or layer name from the project structure (see the **android-module-structure** skill):

- Feature scopes: `todo` (the List and Add screens, Room storage), `assistant` (the chat screen, Koog agent, system prompt), `tools` (the assistant's todo tools), `navigation` (routes, bottom bar, NavDisplay)
- Layer scopes: `domain`, `data`, `presentation`, `di`
- Cross-cutting scopes: `core`, `theme`, `deps`, `gradle`, `manifest`, `claude` (CLAUDE.md and `.claude/skills/`), `log` (`docs/DEVELOPMENT_LOG.md`)

Examples:
- `feat(tools): add todo_stats for overdue counts`
- `fix(assistant): reset the transcript when the chat is cleared`
- `build(deps): add koog-agents 1.3.0 to the version catalog`
- `docs(claude): rewrite the Koog skill for the Phase 2 tools`

Omit the scope if the change is genuinely repo-wide or doesn't belong to one area.

---

## Breaking Changes

TodoAI has no public API yet, so breaking changes are rare. A commit is breaking when it changes a **contract other code depends on**:

- a tool's name or argument schema (the system prompt and the tool tests rely on it),
- the `TodoLocalDataSource` interface (callers in the assistant and the screens),
- a stored format once Room is in: the database schema or a migration, since a user's data is at stake.

Flag it **both** ways:

1. Put `!` after the type/scope: `refactor(data)!: store due dates as epoch day`
2. Add a `BREAKING CHANGE:` footer describing what has to change.

```
refactor(data)!: store due dates as epoch day

Room stored the date as text, which sorted wrongly across years.
Epoch day sorts and compares in SQL.

BREAKING CHANGE: the todos table changes version 1 -> 2 and the
migration converts dueDate text to dueEpochDay. Installs with data
from version 1 must run the migration; there is no destructive fallback.
```

The `!` makes breaking changes scannable in `git log --oneline`. The footer makes them parseable by tooling.

---

## Body

Use the body to explain **why**, not what. The diff already shows what. Wrap at ~72 chars. Bullet lists are fine.

Good:
```
fix(assistant): keep the transcript when the reply is cancelled

Cancelling the job removed the user's message as well. The message is
added before the agent call, so only the reply is dropped on cancel.
```

Bad (just restates the diff):
```
fix(assistant): call toAgentInput in KoogTodoAssistant
```

---

## Footers

Footers use `Token: value` format, one per line, after a blank line below the body. Common tokens:

- `BREAKING CHANGE: <description>`: required for breaking changes (see above).
- `Refs: <issue or PR link>`: link to a tracking ticket or PR.
- `Co-Authored-By: Name <email>`: additional authors. When Claude wrote the commit, end the message with the line the session gives (see below).

Multi-word tokens use `-` (e.g. `Reviewed-By`). The single exception is `BREAKING CHANGE` (with a space), kept for spec compatibility.

### Claude's co-author line

Commits made with Claude end with the co-author line the session gives, after any other footers:

```
Co-Authored-By: Claude Haiku 5.5 <noreply@anthropic.com>
```

Use the model name and address from the session's attribution instructions if they differ.

---

## Examples

**Simple feature:**
```
feat(assistant): add the chat screen with a Koog agent and no tools
```

**Bug fix with body:**
```
fix(assistant): ignore a send while the assistant is thinking

A second tap sent the same message twice, and the transcript showed
two replies. The send is ignored until the first reply arrives.
```

**Build / dependency bump:**
```
build(deps): bump kotlin to 2.3.20 for the Koin compiler plugin

The Koin plugin 1.2.1 needs Kotlin 2.3.20 or later. AGP 9.4.1 and the
Compose and serialization plugins build with it.
```

**Repository setup with a placeholder body:**
```
chore: start the repository with the phase 1 chat screen

Everything the template had is gone except the app icon and the
manifest. The skills, CLAUDE.md and the development log come with it.
```

**Revert:**
```
revert: feat(assistant): stream the reply as it arrives

This reverts commit 7f3a8e1. The gateway closes the stream with a
line the Anthropic parser rejects, so every streamed reply failed.
```

---

## Quick Checklist

Before committing, verify:

- [ ] Type is from the table above (no `update:`, `add:`, `improve:`, since those aren't Conventional Commit types).
- [ ] Description is imperative, lowercase, no trailing period, under ~72 chars.
- [ ] Scope (if present) matches an area or layer name from this repo.
- [ ] If a tool's name or schema, the `TodoLocalDataSource` interface or the Room schema changes: `!` is present **and** a `BREAKING CHANGE:` footer explains it.
- [ ] Body explains *why*, not what, when the reason isn't obvious from the diff.
- [ ] The Claude co-author line is the last footer when Claude wrote the commit.
- [ ] No API keys, no `local.properties`, no `.idea` user files, no large binaries staged.

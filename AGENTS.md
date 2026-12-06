# Project instructions — OOP_Game

This is the Java Swing dungeon game. Do not confuse it with the separate OOP223-game Unity repository.

## Required coding workflow

Latest user instruction (5 December 2026) authorizes **Codex to write and fix code directly while continuing to use Antigravity CLI for useful coding/review work**. This supersedes the earlier Antigravity-only authoring rule. The user explicitly selected **Claude** for Antigravity. Use `agy.exe`, discoverable through `Get-Command agy.exe`; the current machine has it at `C:\Users\jemss\AppData\Local\agy\bin\agy.exe`.

- Codex may author production code, tests and build/launcher changes directly. Continue assigning scoped useful tasks to Antigravity through its headless CLI, using a discovered Claude model ID and documented `--mode accept-edits`/print mode as appropriate.
- Codex owns integration, review, checks, documentation, Git and packaging. If Antigravity is unavailable or quota-limited, report the actual problem and continue authorized local work; do not treat its availability as a gate that stops Codex coding.
- **Do not control the screen, IDE UI, browser or keyboard/mouse to operate Antigravity.** The user explicitly rejected GUI automation. `antigravity-ide chat` that merely opens a GUI is not the required headless workflow.
- Give Antigravity exact files/scope and the current user decisions. Keep CLI transcripts/task prompts under ignored `supervision/`, never commit credentials or logs. Do not select a different model without user instruction.
- Have Antigravity author scoped file changes; Codex runs commands and inspects results. Do not let it commit/push or modify other projects.


## Current game

- Java Swing Endless, inventory and skill hotkeys, reviewed audio, and the Floor 5 Warden are the active mainline. See `docs/GAME_DESIGN.md`, `docs/EXECUTION_STATUS.md` and `docs/PLAYTEST_GUIDE.md`.
- Use descriptive branch names under `feat/`, `fix/`, `integration/`, or `release/` and preserve teammate branches. Use regular pushes and avoid rewriting published history.
- Keep the top-level `game.jar` current when publishing a playable mainline build. Keep local build, release, runtime, and supervision outputs out of Git. Keep prior portable packets.
- Run `.\Build.ps1 -VerifyAll`. Export packets with the source commit, JAR hash, and actual test results. Record manual playtest observations only when performed.

## Conversation

Preserve partial answers when the user says they are still typing or asks you to wait.

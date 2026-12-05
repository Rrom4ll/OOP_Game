# Project instructions — OOP_Game

This is the Java Swing dungeon game. Do not confuse it with the separate OOP223-game Unity repository.

## Required coding workflow

The user explicitly requires **Antigravity CLI for all game code work**. Use `agy.exe`, discoverable through `Get-Command agy.exe`; the current machine has it at `C:\Users\jemss\AppData\Local\agy\bin\agy.exe`.

- Delegate production code, tests and build/launcher code changes to Antigravity through its headless CLI. Use its documented `--help` and `--mode accept-edits`/print mode as appropriate.
- Codex owns task briefs, documentation, scope control, code review, executing checks, Git operations and packaging. Do not silently write delegated code yourself when Antigravity is unavailable; report the actual problem and pause coding. Useful documentation/read-only checks may continue.
- **Do not control the screen, IDE UI, browser or keyboard/mouse to operate Antigravity.** The user explicitly rejected GUI automation. `antigravity-ide chat` that merely opens a GUI is not the required headless workflow.
- Give Antigravity exact files/scope and the current user decisions. Keep CLI transcripts/task prompts under ignored `supervision/`, never commit credentials or logs. Do not select a different model without user instruction.
- Have Antigravity author scoped file changes; Codex runs commands and inspects results. Do not let it commit/push or modify other projects.

## Phases and user tests

See `docs/PHASE_PLAN.md`, `docs/PLAYTEST_GUIDE.md`, `docs/ROGUELIKE_PROPOSAL.md` and `docs/REWARD_SYSTEM_PROPOSAL.md`.

- Keep main stable. One active phase at a time on its own `codex/` branch. Candidate integration uses `codex/roguelike-integration`.
- Latest user instruction (5 December 2026) explicitly authorizes **continuing all remaining phases autonomously until finished**. This overrides the older per-phase WAITING_FOR_USER_TEST gates in the planning documents. Review and run appropriate checks each phase, then merge verified work into integration and proceed without waiting for manual acceptance. Manual user tests remain unperformed until actually reported. Complete the final release and publish the finished integration normally, without force pushes.
- Use only the current item/skill pool for now. Do not invent additional content to pad choices; keep definitions/catalogs and empty future pools easy to extend. Existing skill duplicates remain meaningful upgrades.
- Keep the existing team branches; never force push. Unused phase branches may need a fast-forward to the latest accepted integration state before work starts.
- A branch or plan existing is not proof that its feature is implemented. Distinguish automated verification from manual user acceptance.
- Preserve prior playtest folders. Each packet includes launchers/runtime, TEST-THIS.txt, RESULT.txt and BUILD-INFO with code commit, JAR hash and actual check results. User should not need Java or Git commands to play.

## Conversation

While the user is answering design questions, preserve partial answers and do not settle unanswered details yourself. If they say they are still typing or ask you to wait, do not jump ahead with a completed analysis or start dependent work.

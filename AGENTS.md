# Project instructions — OOP_Game

This is the Java Swing dungeon game. Do not confuse it with the separate OOP223-game Unity repository.

## Required coding workflow

Latest user instruction (5 December 2026) authorizes **Codex to write and fix code directly while continuing to use Antigravity CLI for useful coding/review work**. This supersedes the earlier Antigravity-only authoring rule. The user explicitly selected **Claude** for Antigravity. Use `agy.exe`, discoverable through `Get-Command agy.exe`; the current machine has it at `C:\Users\jemss\AppData\Local\agy\bin\agy.exe`.

- Codex may author production code, tests and build/launcher changes directly. Continue assigning scoped useful tasks to Antigravity through its headless CLI, using a discovered Claude model ID and documented `--mode accept-edits`/print mode as appropriate.
- Codex owns integration, review, checks, documentation, Git and packaging. If Antigravity is unavailable or quota-limited, report the actual problem and continue authorized local work; do not treat its availability as a gate that stops Codex coding.
- **Do not control the screen, IDE UI, browser or keyboard/mouse to operate Antigravity.** The user explicitly rejected GUI automation. `antigravity-ide chat` that merely opens a GUI is not the required headless workflow.
- Give Antigravity exact files/scope and the current user decisions. Keep CLI transcripts/task prompts under ignored `supervision/`, never commit credentials or logs. Do not select a different model without user instruction.
- Have Antigravity author scoped file changes; Codex runs commands and inspects results. Do not let it commit/push or modify other projects.

## Phases and user tests

See `docs/PHASE_PLAN.md`, `docs/PLAYTEST_GUIDE.md`, `docs/ROGUELIKE_PROPOSAL.md` and `docs/REWARD_SYSTEM_PROPOSAL.md`.

- Keep main stable. One active phase at a time on its own `codex/` branch. Candidate integration uses `codex/roguelike-integration`.
- Latest user instruction (5 December 2026) explicitly authorizes **continuing all remaining phases autonomously until finished**. This overrides the older per-phase WAITING_FOR_USER_TEST gates in the planning documents. Review and run appropriate checks each phase, then merge verified work into integration and proceed without waiting for manual acceptance. Manual user tests remain unperformed until actually reported. Complete the final release and publish the finished integration normally, without force pushes.
- The 6 December 2026 approved endless-progression plan supersedes the former Surge-only pool restriction: see `docs/ENDLESS_PLAN.md` and `docs/GAME_DESIGN.md`. Keep catalogs extensible, chest hoarding allowed, and the same non-compounding half-base duplicate rule.
- Current feature work is on `codex/skill-inventory-ui`, based on published main `2ecd7fb`; the earlier Endless work is already promoted. Preserve teammate `feat/dark-fantasy-audio` (initially `b49e026`); never reset/rebase/force-push teammate branches or silently merge the unfinished audio work. Keep shared Swing file edits localized and document integration seams.
- The user explicitly authorized merging the reviewed audio commit on `origin/main` (`4eab0cf`) into Endless on 6 December 2026. Preserve skill hotkeys 1–4, run the combined checks and export a new packet. The user subsequently authorized promoting the finished candidate to main; `2ecd7fb` was fast-forwarded and its main CI passed. Keep the original teammate branch intact.
- Keep the existing team branches; never force push. Unused phase branches may need a fast-forward to the latest accepted integration state before work starts.
- A branch or plan existing is not proof that its feature is implemented. Distinguish automated verification from manual user acceptance.
- Preserve prior playtest folders. Each packet includes launchers/runtime, TEST-THIS.txt, RESULT.txt and BUILD-INFO with code commit, JAR hash and actual check results. User should not need Java or Git commands to play.

## Conversation

While the user is answering design questions, preserve partial answers and do not settle unanswered details yourself. If they say they are still typing or ask you to wait, do not jump ahead with a completed analysis or start dependent work.

## Current UI / inventory decisions (6 December 2026)

- Skill keys 1–4 cast on the game screen; in E they assign the selected learned skill. Show actual key + short Ready/Active/CD/No mana/No target state.
- Separate reserve capacities start Weapon 3 / Armor 3 / Consumable 5. Equipped gear and keys do not use slots. Identical class/artId/rarity/power consumables stack three per slot. No gameplay ceiling on capacity upgrades.
- Capacity cards are Status rewards in level-up and green Status chests: weapon, armor, consumable, all categories. All-category card is Rare+; per-rarity increments 1/2/3/4 are provisional balance settings.
- Replace a spare/full stack only after confirmation, or leave the incoming reward. X discard is permanent and requires confirmation; keys and worn gear cannot be discarded.
- Inventory numbers restart within each category and are presentation only; no digit shortcuts in the Swing inventory. All item-name interiors must be solid light text. Rarity is conveyed by a thin subdued glyph outline (neutral dark for Normal), never hollow letters, heavy glow or a small rectangular name frame.
- Esc skips the current level-up offer permanently. Esc leaves a chest offer stored on that chest, preserving cards/reveals/selection and paid curse; reopening only inspects, later collection pays one turn. An already-paid opening phase completes once when claiming or leaving. Collected chests are removed and their tile becomes walkable.
- Preserve older portable packets; run all 16 suites and export a new candidate. Manual user approval/visual balance remains distinct from automated checks.

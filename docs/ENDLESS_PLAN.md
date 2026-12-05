# Endless progression — implementation record

Approved 6 December 2026. Work branch: `codex/endless-progression`, isolated worktree based on `5902692`. Keep teammate branch `origin/feat/dark-fantasy-audio` (`b49e026`, based on `23c0d79`) separate; it edits controller/animator/overlays. Never reset, overwrite, rebase or force-push teammate refs.

## Accepted rules

- Floor 1: no locked doors and no keys. Floor 2: maximum Copper; floor 3: Copper/Silver; floor 4+: Copper/Silver/Iron. Rare shorter prefixes. Endless descent; death resets the entire run.
- Preserve the same player, HP/Mana, EXP, inventory, learned skills and skill capacity on descent. Clear only floor keys/world/discovery/enemy state. No free full heal.
- **Chest hoarding is allowed.** Use current player level when opened. Generate each offer once; no interface reopen rerolls. Never snapshot chest rarity at floor entry.
- Remove rarity rerolls that bias a small content pool. Level curve: x=clamp((L-1)/19,0,1); R=9+11x, E=.9+6.1*x^1.5, Legendary=.1+.9*x*x, Normal=remainder. Risk bonuses bounded; no default guaranteed Rare.
- One equipped skill slot initially, +1 through selected cards, maximum four. Learned collection is independent; retain displaced skills. Swapping loadouts only outside active threat. Regular offers require WP; chest acquisition remains free.
- Approved content: Surge/Cleave/Brace/Frost Bind regular; Fire Bolt/Life Drain chest-exclusive. Sword/dagger/spear/axe/staff; cloth/leather/plate. HP/Mana/antidote/bomb consumables. Goblin/guard/archer/brute/venom crawler/mage roles; optional dormant elites.
- Separate item level (depth) from rarity. Keep Normal equipment useful. Definitions/configs remain extensible, no GUI-specific combat formulas.
- Organize tooling in `scripts/build/` and `scripts/launch/`; retain root Build.ps1 as compatibility entry point and flat portable launchers.

## Execution

1. AUTO_VERIFIED — scripts and unbiased current-level rarity.
2. AUTO_VERIFIED — floor policies, post-transform validation, persistent run and typed descent.
3. AUTO_VERIFIED — slots, six real skill effects, eight gear definitions, consumables, enemy roles and silhouettes.
4. AUTO_VERIFIED / RELEASE_CANDIDATE — 13 suites, 1,050 transformed-floor corpus, ten-floor bots, real UI previews and current docs. Commit-specific clean export, portable packet and remote CI are recorded in the delivered BUILD-INFO / draft PR; manual acceptance remains pending.

Codex authors/integrates; Antigravity Claude supplies scoped reviews. Automated results and manual user results stay separate. Main checkout and teammate work are preserved while this feature is developed.

## Audio integration — 6 December 2026

User explicitly authorized merging reviewed main 4eab0cf into Endless. Resolve README and GameController conflicts by retaining Endless rules, numeric skill slots 1–4, and teammate global E/audio controls. SoundManager and WAVs are preserved. ActionSoundPolicy adds spell/bomb/poison/side-kill cues without touching core turns. Add a 14th AudioIntegrationVerification suite and optional real-device playback smoke. Export a new versioned packet; main is updated by the user, never by this task.

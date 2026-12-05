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

## Item art / early floors / seed codes — 6 December 2026

Accepted: maximum size at F9; mixed 8-character replay codes. Replace random size at every depth with F1–2 17x13, F3–4 25x19, F5–8 35x25, F9+ 45x31. Compact two-ward layouts have protected paths, early gear/resources, hidden chest types and optional risks. Existing forced-size/fixed-map review fixtures remain explicit overrides.

Use stable domain art IDs and original ASCII resources for all 16 current items; share world/inventory/revealed-card portraits. Held weapons retain their identity through attack poses. SeedCode is a reversible bounded domain, with explicit normalization for legacy integer input. 15th suite adds 3,000 floor samples, 10,000 code round trips, unique rendered silhouettes, idle/strike identity, compact spawn checks and read-only inventory browsing. The normal progressive route joins the ten-floor command bots.

Antigravity Claude CLI was attempted for scoped sprite authoring in this phase, but returned no code; its log reports not logged in, followed by print timeout. Codex completed authorized implementation and checks. No GUI control or model substitution. Keep old packets, export a new candidate, leave main to the user.

Follow-up UI feedback: remove equipment comparison/Equip vs box, duplicate category tags and repeated instructions. Equipment cards retain rarity, name, larger art, ATK/DEF and selection; portrait/stat/footer occupy separate regions.

## Skill/inventory iteration after main promotion

Main 2ecd7fb was promoted at the user's explicit request and its CI passed. New work is isolated on codex/skill-inventory-ui. Accepted scope: four visible skill hotkeys with real cast state; display-only category numbering; glyph-shaped rarity outlines; bounded category bags starting 3/3/5 with three-per-slot consumables and free equipped/key storage; unbounded per-run capacity cards in Status; atomic spare/stack replacement and confirmed permanent discard; Esc skips the current level-up offer or stores chest rewards unchanged; consumed chests disappear and stop blocking movement.

Antigravity Claude CLI authored SkillStatusView and InventoryPolicy with scoped prompts. Codex reviewed/integrated the code, owns Game transactions, UI, regressions, docs and release. The 16th suite exercises full bags, functional stack identity, atomic failure, one-turn effects, persistent growth/death reset, card/chest dismissal, curse non-repayment and actual skill inputs/statuses. Existing fixtures are updated for intentional user-visible rule changes, not to weaken production capacity checks. Explicit tactical gallery alone bypasses bag limits to show all content; inventory-capacity is a playable limited-bag review scenario.

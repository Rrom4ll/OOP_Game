THE SUNKEN WARD — Endless Swing v2

Double-click Play.vbs to open the main menu, then choose New Run. The bundled runtime includes Java.
Keep the entire folder together, including runtime/. Play.cmd shows launch errors.
Press P to inspect your character. Up/Down selects a slot. Left/Right compares items.
Enter equips or removes the selected piece for one turn. Press I for the bag or Esc to return.
Rings, gloves, boots and amulets share six spaces including equipped items.

ReviewScenarios.vbs opens separate test scenarios. Select:
  Accessory Workshop (gear-gallery, gear-duelist, gear-arcanist)
  From the entrance, A then F opens fusion. D then T opens trade. Walk forward for combat.
  New Skills, Gear & Enemy Roles (tactical-loadout)
for learned skills, four slots, gear and the new enemy roles, or choose
  Bow & Crossbow Range (archery-range)
to try both weapons and all five arrow and bolt effects. Ranged Weapons Gallery (ranged-gallery)
has all four ranged weapons, darts, fixed targets, and spare ammunition in one room. W fires at a target, and R loads the crossbow. For firearms, R opens, loads each round, and closes when full or out of rounds. C closes the chamber early.
This scenario supplies test resources; normal Play starts with one skill slot.

Controls: W move/attack/open; A/D turn; E skills; I inventory; M map; F3 log; T trade; F fuse;
Esc closes panels or opens Pause. Select Quit to exit a run. R restarts after death.
In E select a learned skill and press or click an unlocked slot [1-4] to assign it.
Cards: reveal 1/2/3 one at a time, select one after all revealed, Enter to claim.

Maps grow: F1-2 17x13, F3-4 25x19, boss floors 17x13, F6-8 35x25, F9+ 45x31.
Log/end summary shows an 8-character replay code. Paste it in ReviewScenarios
Custom Seed with Progressive Size to replay the same version/settings.
All 25 base item types have distinct art; tactical-loadout includes the collection.
Optional floor loot sites appear 55% of the time and use standard chest rarity odds
at floor entry. Healing Potion and Mana Potion come in four rarities.

Normal Play: F1 has no keys/locked doors. F2 max Copper, F3 max Copper/Silver,
From F4, procedural floors use at most Copper/Silver/Iron. Descend until death.
Stairs are one-way; HP/Mana/build carry over without free healing. Death resets.
Hoarding unopened chests is allowed: current level at opening controls rarity.
Opened offers are stored once. Normal remains common; no default Rare guarantee.

Optional flags through Play.cmd:
  --seed K7MP4X9R
  --map-size small|medium|large
  --scenario fusion-table
  --scenario merchant-stall
  --scenario tactical-loadout
  --scenario archery-range
  --list-scenarios
  --fixed-map
  --cli --plain

--fixed-map and review map-small/medium/large are focused three-lock geometry
fixtures that end in victory. They are separate from normal endless Play.
The duplicate-surge scenario has a focused Surge-only registry.

คู่มือทดสอบอยู่ TEST-THIS.txt ใน playtest packet; บันทึกผลใน RESULT.txt
ดู source commit / JAR hash / suites ใน BUILD-INFO.json

Font: Pixelify Sans (SIL OFL), license OFL.txt. Numeric text uses system bold monospace.
Audio: Esc Pause -> M mute/unmute; Left/Right adjust volume. Skills [1-4] preserved.
New magic skills share the existing surge.wav; chest-open falls back to door.wav.

Keys 1-4 cast the corresponding skill in the game; E + 1-4 assigns the selected learned skill.
Inventory uses mouse/arrows + Enter, not digit shortcuts; X asks before permanent discard.
Bags start at Weapons 3 / Armor 3 / Consumables 5. Each item uses one slot,
including equipped gear and identical consumables. Keys have no capacity limit.
Status capacity cards increase these bags without a gameplay cap.
Esc skips the current level-up offer; chest offers remain stored for later, without rerolling.
Collected chests disappear and their tile is walkable.
ReviewScenarios -> Skill Hotkeys & Full Bags (inventory-capacity) tests these rules directly.

Main Menu pans and zooms through randomly ordered game scenes. New Run starts with 10 Gold and 0 WP.
Gain 1 WP per level. Settings saves volume and mute for future runs.
Open ReviewScenarios.vbs next to game.jar to try the merchant, fusion table, Warden, or Dragon.
Gate Warden - Floor 5 also opens from ReviewScenarios.vbs or with --scenario warden-arena.
Dragon - Floor 5 is available with --scenario dragon-arena.
Normal Play starts its boss rotation at Floor 5. Warden and Dragon alternate every five floors.
At a Fusion Table, press F in Inventory to select a matching item as the first ingredient.
Fusing equipped gear equips the result. Two 10 HP Healing Potions create one 20 HP potion.

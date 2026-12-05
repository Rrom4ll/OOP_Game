THE SUNKEN WARD — Endless Swing v2

Double-click Play.vbs to start a normal endless run (no Java install needed).
Keep the entire folder together, including runtime/. Play.cmd shows launch errors.
ReviewScenarios.vbs opens separate test scenarios. Select:
  New Skills, Gear & Enemy Roles (tactical-loadout)
for six learned skills, four slots, all gear and the new enemy roles.
This scenario supplies test resources; normal Play starts with one skill slot.

Controls: W move/attack/open; A/D turn; E skills; I inventory; M map; F3 log;
Esc close/pause; R restart after death; Q quit. No Enter for moving, no S retreat.
In E select a learned skill then press/click a slot [1-4] to replace while safe.
Cards: reveal 1/2/3 one at a time, select one after all revealed, Enter to claim.

Normal Play: F1 has no keys/locked doors. F2 max Copper, F3 max Copper/Silver,
F4+ max Copper/Silver/Iron, with occasional shorter prefixes. Descend until death.
Stairs are one-way; HP/Mana/build carry over without free healing. Death resets.
Hoarding unopened chests is allowed: current level at opening controls rarity.
Opened offers are stored once. Normal remains common; no default Rare guarantee.

Optional flags through Play.cmd:
  --seed 42
  --map-size small|medium|large
  --scenario tactical-loadout
  --list-scenarios
  --fixed-map
  --cli --plain

--fixed-map and review map-small/medium/large are focused three-lock geometry
fixtures that end in victory. They are separate from normal endless Play.
The duplicate-surge scenario has a focused Surge-only registry.

คู่มือทดสอบอยู่ TEST-THIS.txt ใน playtest packet; บันทึกผลใน RESULT.txt
ดู source commit / JAR hash / suites ใน BUILD-INFO.json
งานเสียงยังอยู่ branch ของเพื่อนและยังไม่รวมรุ่นนี้ Relic/save/shop ยังพักไว้
Font: Pixelify Sans (SIL OFL), license OFL.txt. Numeric text uses system bold monospace.
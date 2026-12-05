# โครงสร้างและการต่อยอด

อัปเดต 6 ธันวาคม 2026 สำหรับ endless Swing v2 ดู [กติกา](GAME_DESIGN.md), [แผนงาน](ENDLESS_PLAN.md), [ต้นฉบับ P7](history/PROJECT_PLAN_P7.md)

## โฟลเดอร์

```text
src/dungeon/          Core Java: player, world, rewards, skills, AI, floor policies
src/dungeon/swing/    View/controller, ASCII art, presentation animation, input
resources/fonts/     Pixelify Sans + OFL
scripts/build/       Build.ps1 ตัวจริง (root Build.ps1 เป็น wrapper)
scripts/launch/      ต้นฉบับ launchers; build คัดลอกไป release แบบ flat
scripts/test/        ทางเข้า Verify All
scripts/playtest/    ส่งออก packet ใหม่พร้อม runtime / TEST-THIS / RESULT / BUILD-INFO
 test/               16 verification suites + focused fixtures + win-route
 docs/               กติกา/คู่มือปัจจุบัน
 docs/history/       เอกสาร P7 ก่อนเปลี่ยนเป็น endless (ไม่ใช่ spec ปัจจุบัน)
 build/ release/ supervision/   ผลสร้างและ CLI logs, ไม่ commit
```

## ขอบเขต OOP

```mermaid
flowchart LR
  Input[GameController / Terminal] --> G[Game: authoritative turns + reward queue]
  G --> Player[Player: run state]
  Player --> Loadout[SkillLoadout: equipped IDs / capacity]
  Player --> Progress[SkillProgress: exact half units]
  G --> Floor[RunFloorFactory]
  Floor --> Plan[FloorPlan: depth / lock prefix]
  Floor --> Layout[ProceduralDungeonGenerator]
  Floor --> Validator[FloorValidator: transformed reachability]
  G --> Loot[RewardGenerator]
  Loot --> Policy[RarityPolicy]
  Policy --> Level[LevelRarityPolicy: current level]
  Policy --> Fixed[ConfiguredRarityPolicy: scripted tests]
  Loot --> Catalogs[Reward / Equipment / Skill catalogs]
  G --> AI[EnemyTurnScheduler]
  AI --> Roles[EnemyBehavior / RoleBehavior]
  Input --> Typed[ActionOutcome: typed before/after]
  Typed --> Animator[GameAnimator: presentation only]
  Animator --> Scene[SceneRenderer / OverlayRenderer]
```

Core ไม่มี Swing dependency. Game เป็นเจ้าของโลกและตรวจเงื่อนไขก่อนเสียทรัพยากร/เทิร์น Player เก็บค่ารอบเล่น; DungeonMap เก็บค่าชั้น Game.descend แทน world แต่เก็บ Player คนเดิม ไม่สร้างสูตร damage ใน GUI

## จุดเพิ่มเนื้อหา

- `SkillCatalog` + `TacticalSkill.Effect`: ใช้ effect ที่มีอยู่เพิ่มด้วย definition; effect ใหม่จริงต้องเพิ่ม core resolution และ tests
- `EquipmentCatalog` + `ItemDefinition`: base/rarity/trait/Mana modifier; createItem สร้าง instance ใหม่พร้อม iLv
- `EnemyCatalog` + `EnemyArchetype`: min floor, base stats, behavior; AI ใหม่ implement EnemyBehavior
- `RewardDefinition` / `RewardCard`: eligibility, rarity support, preview และ apply ผ่าน RewardOffer ครั้งเดียว
- `FloorPlan` / `LevelRarityPolicy`: ปรับ balance โดยไม่แก้ UI
- `RoleAsciiArt` / `AsciiArt` / `ScenePalette`: ภาพเท่านั้น ไม่กำหนดกติกา

## ตรวจและรัน

```powershell
.\Build.ps1 -VerifyAll
.\scripts\test\Verify.ps1
.\release\Play.cmd --seed 42
.\release\Play.cmd --scenario tactical-loadout
```

Build ใช้ JDK 21+ คอมไพล์ `--release 21`, รวมฟอนต์และใบอนุญาต, สร้าง runtime ผ่าน jlink, ตรวจ hash JAR สองตำแหน่ง แล้วรัน suites แบบ fail-fast

`TestFixtures` อยู่ test เท่านั้น ใช้ registry Surge เดี่ยวสำหรับ regression เฉพาะ และ raw 3-gate geometry สำหรับ bot เดิม; production paths ใช้ catalogs ใหม่และ endless factory ชุด EndlessProgressionVerification ตรวจ production policies เพิ่มต่างหาก จึงไม่แก้กติกา production เพื่อให้ test เก่าผ่าน

## ทำงานร่วมกัน

งานนี้อยู่ `codex/endless-progression` บน worktree แยก main; audio ของเพื่อนอยู่ `feat/dark-fantasy-audio` อย่า force push / rebase / reset branch เพื่อน รวมเสียง main 4eab0cf ใน Endless ตามคำสั่งผู้ใช้แล้ว ใช้ ActionSoundPolicy/animation beats สำหรับเสียง, คง FLOOR_DESCENDED และ hotkeys 1–4 โดยไม่ย้ายกติกาไป Timer; ผู้ใช้เป็นผู้อัปเดต main
AudioIntegrationVerification เพิ่มเป็น suite ที่ 14: real key presses 1–4, Pause audio controls, typed cue routing, one-hit animation beats, spell/bomb/poison/Cleave side kill และ floor continuity; AudioPlaybackSmoke เป็น optional real-device test แบบ CLI (--play) แยกจาก CI headless

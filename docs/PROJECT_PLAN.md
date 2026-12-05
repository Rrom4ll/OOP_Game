# โครงสร้างและการต่อยอด

โครงสร้าง Java Swing Endless บน main ดู [กติกา](GAME_DESIGN.md) และ [สถานะ](EXECUTION_STATUS.md)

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


## ห้อง Warden

RunFloorFactory เลือกผังชั้น 5 โดยเฉพาะ WardenArena ถือสถานะท่าพุ่งและเสาของแผนที่แต่ละรอบ EnemyTurnScheduler เรียกพฤติกรรม Warden และส่งผลให้ Game กับ UI Game คุมการลงบันไดเมื่อบอสตาย ส่วน Swing แสดงแนวเตือน จังหวะสวน และแอนิเมชันจากผลเทิร์นเดียวกัน

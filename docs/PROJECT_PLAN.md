# โครงสร้างและการต่อยอด

โครงสร้าง Java Swing Endless บน main ดู [กติกา](GAME_DESIGN.md) และ [สถานะ](EXECUTION_STATUS.md)

## โครงสร้างซอร์สโค้ด

ซอร์สเกมจัดอยู่ใน `src/dungeon` และแบ่งเป็นแพ็กเกจ Java ดังนี้

| แพ็กเกจ | หน้าที่ |
|---|---|
| `dungeon.game` | การประสานงานของโลกเกมและเทิร์น (`Game`), `Player` และนโยบายของช่องเก็บของ (inventory) |
| `dungeon.world` | แผนที่ การสร้างด่าน ประตู หีบ seed และสนามต่อสู้ของ Warden |
| `dungeon.enemy` | AI ของศัตรู พฤติกรรม และการทำงานตามเทิร์น |
| `dungeon.item` | อุปกรณ์ ไอเทมใช้สิ้นเปลือง และนิยามของไอเทม |
| `dungeon.skill` | สกิล ความก้าวหน้า และชุดสกิลที่เลือกใช้ (loadout) |
| `dungeon.reward` | การ์ด ความหายาก ตัวเลือกรางวัล และค่าตั้งความเสี่ยง |
| `dungeon.trade` | พ่อค้าและการหลอมรวม (fusion) |
| `dungeon.review` | ฉากทดสอบแบบกำหนดค่าเริ่มต้น |
| `dungeon.cli` | ตัวแสดงผลบนเทอร์มินัล |
| `dungeon.swing` | การรับอินพุตของเกม หน้าต่าง และสถานะของ UI |
| `dungeon.swing.render` | ฉาก (scene) โอเวอร์เลย์ งานภาพ และธีม UI |
| `dungeon.swing.menu` | เมนูหลักและหน้าตั้งค่า |
| `dungeon.swing.audio` | เสียง และการตั้งค่าเสียงที่บันทึกไว้ |

### จุดเริ่มต้นของโปรแกรม

- CLI `dungeon.Main`
- GUI (Swing) `dungeon.swing.SwingMain`
- ตัวเปิดฉากทดสอบ `dungeon.swing.ReviewScenarioLauncherMain`

### ต้องแก้ตรงไหน

- **การสร้างด่าน** แก้ในแพ็กเกจ `dungeon.world` ซึ่งดูแลแผนที่ การสร้างด่าน ประตู หีบ และ seed
- **Warden** แก้สนามและแพตเทิร์นของบอสที่ `dungeon.world.WardenArena`
- **ไอเทมใหม่** แก้นิยามและประเภทไอเทมใน `dungeon.item` หากไอเทมมีผลต่อช่องเก็บของหรือ `Player` ให้ดูนโยบายใน `dungeon.game` ด้วย

## โฟลเดอร์ประกอบ

```text
resources/fonts/     Pixelify Sans + OFL
scripts/build/       Build.ps1 ตัวจริง (root Build.ps1 เป็น wrapper)
scripts/launch/     ตัวเปิดเกมและสคริปต์ที่ใช้ร่วมกัน
ReviewScenarios.vbs ตัวเปิดฉากทดสอบข้าง game.jar
scripts/test/        ทางเข้า Verify All
scripts/playtest/    ส่งออก packet ใหม่พร้อม runtime / TEST-THIS / RESULT / BUILD-INFO
test/                ชุดตรวจ 19 ชุดและข้อมูลทดสอบ
docs/                กติกาและคู่มือปัจจุบัน
build/ release/ supervision/   ผลบิลด์และบันทึกทดสอบ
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

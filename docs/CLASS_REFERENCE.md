> ส่วนเพิ่ม Endless (6 ธันวาคม 2026): RarityPolicy, LevelRarityPolicy, ConfiguredRarityPolicy; FloorPlan, RunFloorFactory, FloorValidator; SkillLoadout, SkillSlotRewardDefinition, TacticalSkill; WeaponTrait, EnemyArchetype, EnemyCatalog, RoleBehavior; Antidote/Bomb; RoleAsciiArt (Swing only). รายละเอียดความสัมพันธ์ปัจจุบันอยู่ [PROJECT_PLAN](PROJECT_PLAN.md) และกติกาอยู่ [GAME_DESIGN](GAME_DESIGN.md)
# Class, Interface, Enum และ Object ของเกม The Sunken Ward

อัปเดต 6 ธันวาคม 2026 อ้างอิง Java Swing Endless และ Terminal fallback ใน main

## 1. แผนภาพ OOP ความสัมพันธ์หลัก (Mermaid)

```mermaid
classDiagram
    Item <|-- Weapon
    Item <|-- Armor
    Item <|-- Potion
    Item <|-- ManaPotion
    Item <|-- KeyItem

    Skill <|-- AttackBoostSkill

    EnemyBehavior <|.. PursuerBehavior
    EnemyBehavior <|.. GuardBehavior

    DungeonMapFactory <|.. ProceduralDungeonGenerator
    DungeonMapFactory <|.. FixedFloor1MapFactory

    RewardDefinition <|.. StatusRewardDefinition
    RewardDefinition <|.. EquipmentRewardDefinition
    RewardDefinition <|.. SkillRewardDefinition

    RewardCard <|-- StatusRewardCard
    RewardCard <|-- EquipmentRewardCard
    RewardCard <|-- SkillRewardCard

    JFrame <|-- GameWindow
    JPanel <|-- GamePanel
    BeatListener <|.. GameController

    class Item {
        <<abstract>>
        +getSummary() String
        +useFromInventory(Player) String
    }
    class Skill {
        <<abstract>>
        +createEffect(int) PendingSkillEffect
        +formatDescriptionForPowerHalves(int) String
    }
    class EnemyBehavior {
        <<interface>>
        +takeTurn(Enemy, EnemyTurnContext) EnemyTurnEvent
    }
    class DungeonMapFactory {
        <<interface>>
        +createMap(long, RewardConfig) DungeonMap
    }
    class RewardDefinition {
        <<interface>>
        +isEligible(Player, RewardConfig) boolean
        +createCard(RewardRarity, RewardConfig) RewardCard
    }
    class RewardCard {
        <<abstract>>
        +preview(Player) RewardPreview
        +apply(Player) String
    }
    class BeatListener {
        <<interface>>
    }
```

> **ข้อควรแยกให้ชัด:** `Item` คือ superclass, `Armor` คือ subclass, `Leather Armor` คือออบเจ็กต์ที่สร้างจาก `Armor` (หรือผ่าน `ItemDefinition.createItem(RewardRarity)`); ส่วน `RewardCard` คือ abstract superclass ของการ์ด และ `EnemyBehavior`, `RewardDefinition`, `DungeonMapFactory` คือ interface ที่ใช้ polymorphism/strategy เพื่อให้ขยายพฤติกรรมและเนื้อหาใหม่โดยไม่ต้องแก้ controller/UI

## 2. กติกา ตัวละคร แผนที่ และไอเทม

| คลาส / Enum / Interface | ชนิด | หน้าที่หลัก |
|---|---|---|
| `Main` (`src/Main.java`) | class (default pkg) | ทางเข้าสำหรับ IDE ส่งต่อไป `dungeon.swing.SwingMain` |
| `dungeon.game.Game` | class | ตัวคุมกติกา, `worldTurn`, คำสั่ง, คิวรางวัล, `RISK_CONFIRM`, reset/scenario preparer, `toStateJson()` |
| `dungeon.game.GameMode` | enum | `EXPLORE`, `INVENTORY`, `MAP`, `REWARD`, `RISK_CONFIRM`, `VICTORY`, `GAME_OVER` |
| `dungeon.game.Player` | class | สถานะผู้เล่น, HP/Mana/WP, EXP/ตัวคูณ/เศษ 1/100, Base ATK/DEF ถาวรในรอบ, อุปกรณ์, กระเป๋า, `SkillProgress` |
| `dungeon.enemy.Enemy` | class | ศัตรูมี `id` คงที่, `homeX/homeY`, พิกัดปัจจุบัน, `EnemyBehavior`, ธง `elite`/`dormant`, `claimReward()` ครั้งเดียว |
| `dungeon.world.DungeonMap` | class | โลกต่อรอบ: ขนาด `width×height`, `walls`, `zoneNames`, `discovered`, `floorItems`, `doors`, `enemies`, `chests`, `copyFresh()` |
| `dungeon.world.Direction` | enum | `NORTH`, `EAST`, `SOUTH`, `WEST` พร้อม `dx/dy`, `turnLeft()`, `turnRight()` |
| `dungeon.world.Door` | class | ประตูและชนิดกุญแจที่ต้องการ (`copper`, `silver`, `iron`), `unlock()`, `isOpen()` |
| `dungeon.item.Item` | abstract class | คลาสแม่ของ `Weapon`, `Armor`, `Potion`, `ManaPotion`, `KeyItem` พร้อม `RewardRarity` |
| `dungeon.item.Weapon` / `Armor` | class extends `Item` | อาวุธ (+ATK) / เกราะ (+DEF) สลับ Equip/Unequip ในกระเป๋า |
| `dungeon.item.Potion` / `ManaPotion` | class extends `Item` | ฟื้น HP / ฟื้น Mana ตามค่าของขวด (ไม่ใช้ทิ้งเมื่อเต็ม) |
| `dungeon.item.KeyItem` | class extends `Item` | กุญแจเปิดประตูชนิดที่ตรงกัน (`copper`, `silver`, `iron`) |

## 3. รางวัล หีบ และสกิล

| คลาส / Enum / Interface | ชนิด | หน้าที่หลัก |
|---|---|---|
| `RewardRarity` | enum | `NORMAL`/`RARE`/`EPIC`/`LEGENDARY`; LevelRarityPolicy ตามเลเวล (L1 90/9/0.9/0.1%) |
| `RewardCategory` / `RewardSource` | enum | 3 หมวด (`STATUS`, `EQUIPMENT`, `SKILL`) และแหล่งที่มา (`LEVEL_UP`, 3 ประเภทหีบ; Relic พักไว้) |
| `RewardQualityTier` | enum | `STANDARD` vs `IMPROVED` (ใช้ระบบ 3 การ์ดและคลังเดิม) |
| `RewardConfig` | class | ค่าทดลองรวมศูนย์: โบนัสอัตโนมัติ (`+1 MaxHP`, `+1 MaxMana`, `+1 WP`, `+0 ATK`), weights, `regularSkillOffersPerLevel`, skill rarity bonus |
| `RewardDefinition` / `RewardCard` | interface / abstract class | สัญญา polymorphism ของนิยามรางวัลและการ์ด (`isEligible`, `createCard`, `preview`, `apply`) |
| `RewardPreview` | record | ค่าก่อน → หลังแบบอ่านอย่างเดียวสำหรับแสดงบนการ์ด |
| `StatusStatType` / `StatusRewardDefinition` / `StatusRewardCard` | enum / class | นิยามและการ์ดสถานะ 7 ชนิด (`Max HP`, `Heal HP`, `Max Mana`, `Restore Mana`, `Base ATK`, `Base DEF`, `EXP Bonus`) |
| `EquipmentSlot` / `ItemDefinition` / `EquipmentCatalog` | enum / class | แค็ตตาล็อกอุปกรณ์ (`Iron Sword`, `Leather Armor`) และ factory `createItem(RewardRarity)` |
| `EquipmentRewardDefinition` / `EquipmentRewardCard` | class | นิยามและการ์ดหีบอุปกรณ์ (สร้างอินสแตนซ์ใหม่เข้ากระเป๋า ไม่ auto-equip) |
| `Skill` / `AttackBoostSkill` / `PendingSkillEffect` | abstract / class | คลาสแม่สกิล, สกิลเพิ่ม ATK, และ snapshot บัฟที่เตรียมไว้ |
| `SkillPoolType` / `SkillRegistry` / `SkillCatalog` | enum / class | แยก REGULAR 4 สกิล กับ CHEST_EXCLUSIVE 2 สกิล; หีบใช้ union |
| `SkillProgress` | class | สถานะสกิลต่อผู้เล่น เก็บ `currentPowerHalves` (ความละเอียดครึ่งหน่วย), `rank`, `highestRarity` |
| `SkillRewardDefinition` / `SkillRewardCard` | class | นิยามและการ์ดหีบสกิล (0 WP, ซ้ำ `+50%` Base ไม่ทบต้น) |
| `RewardCatalog` / `RewardGenerator` / `RewardOffer` | class | แค็ตตาล็อกรวม, ตัวสุ่มกรอง eligibility/improved floor, และสถานะการ์ดซ่อน→เปิด→เลือก→ยืนยัน |
| `ChestType` / `ChestRiskType` / `Chest` | enum / class | หีบ 3 ประเภท (`EQUIPMENT`, `STATUS`, `SKILL`) + modifier (`NONE`, `CURSED`, `ELITE_GUARDED`), ปิดไม่สปอยล์, `hasEligibleOffer` preflight |

## 4. AI แผนที่สุ่ม ห้องเสี่ยง และฉากทดสอบ

| คลาส / Enum / Interface | ชนิด | หน้าที่หลัก |
|---|---|---|
| `EnemyAiConfig` / `EnemyIntent` / `EnemyTurnEvent` | class / enum / record | ค่าทดลอง AI (`detection=4`, `leash=6`, `moveInterval=2`, `windup=1`), สถานะเจตนา และเหตุการณ์เทิร์น |
| `EnemyBehavior` / `PursuerBehavior` / `GuardBehavior` | interface / class | Strategy การไล่ตาม (1 ช่อง/2 เทิร์น, ง้างก่อนตี, หยุดเมื่อหลุด leash) vs ยามประจำจุด |
| `EnemyTurnContext` / `EnemyTurnScheduler` / `EnemyPathfinder` | class | จัดการ 1 action/ตัว/เทิร์น, BFS 4 ทิศ, DDA LOS บังผนัง/ประตูปิด/มุมกำแพง |
| `DungeonSizePreset` / `DungeonGenerationConfig` | enum / class | ขนาดมีขอบเขต `SMALL (25×19)`, `MEDIUM (35×25)`, `LARGE (45×31)`, น้ำหนักสุ่ม และขีดจำกัด retry (`24`) |
| `DungeonMapFactory` / `ProceduralDungeonGenerator` / `FixedFloor1MapFactory` | interface / class | Factory แผนที่สุ่ม 4 โซนแยก RNG streams + fallback และผังอ้างอิง 35×25 สำหรับ regression |
| `DungeonValidator` / `DungeonValidationResult` | class | ตรวจ topology 4 ขั้น (`Copper→Silver→Iron→Stairs`), ไม่มี bypass, จุดเกิดปลอดภัย, ยาม, และความ optional ของห้องเสี่ยง |
| `RiskRewardConfig` / `CurseCostType` / `CurseSpec` / `RiskPrompt` | class / enum | ค่าทดลอง Elite/Cursed/Improved, ตรวจ non-lethal HP / Mana, และข้อความรับรองที่ดึงจาก config จริง |
| `ReviewScenarios` | class | ตัวสร้างฉากทดสอบที่กำหนดผลได้ด้วยกติกาและคลังจริง (ไม่แก้คลังผลิต) |
| `dungeon.Main` / `Renderer` / `RenderSize` / `TerminalDisplay` / `SpriteLibrary` | class / enum | Terminal frontend รอง (ใช้ core ร่วมกันได้ แต่ต้อง Enter ทุกคำสั่งและไม่มีแอนิเมชัน Swing) |

## 5. Swing และแพ็กเกจย่อย render, menu, audio

| คลาส / Enum | ชนิด | หน้าที่หลัก |
|---|---|---|
| `SwingMain` | class | ทางเข้า Swing หลัก รองรับ `--seed`, `--scenario`, `--map-size`, `--fixed-map`, `--list-scenarios` |
| `ReviewScenarioLauncherMain` | class | ทางเข้า Swing แยกต่างหากสำหรับเลือกเปิดฉากทดสอบ (`ReviewScenarios.vbs/.cmd`) |
| `GameWindow` | class extends `JFrame` | หน้าต่างหลักปรับขนาดได้ (`1024×720`–`1440×900+`), จัดการ focus/close |
| `GamePanel` | class extends `JPanel` | พื้นที่วาดฉาก + HUD ล่าง/แถบบน + key bindings (`W/A/D/E/I/M/F3/1-4/T/F/Y/N/Esc/R`; ไม่มี `S/J/F1`) |
| `GameController` | class implements `BeatListener` | ประสาน input (anti-repeat/animation lock), core, animator, overlays, และ context hint |
| `ActionOutcome` / `GameAnimator` / `Presentation` | class | Snapshot ก่อน/หลังคำสั่ง, จังหวะภาพ (กล้อง/ฟัน/เดินมอน/ตี/เปิดหีบ), ข้อมูลภาพแบบอ่านอย่างเดียว |
| `SceneRenderer` / `AsciiArt` / `ScenePalette` / `WallTorch` | class | วาดฉาก First Person ASCII, มอนขยายต่อเนื่อง, ท่าง้าง `WINDUP`, หีบ 3D, คบเพลิง 4 เฟรม |
| `OverlayMode` / `OverlayRenderer` | enum / class | วาด Minimal Map (ปรับสเกล Compact/Small/Medium/Large), Inventory, Skills, Log (มี Seed ที่หัว), Cursed Chest รุ่นกระชับ, Pause, Victory, Game Over |
| `SoundManager` / `SoundManager.Cue` | class / enum | โหลด WAV จาก JAR ผสมเสียงบรรยากาศกับเอฟเฟกต์บนเธรดเสียง และปรับระดับเสียงหรือปิดเสียงจาก Pause |
| `RewardOverlayRenderer` / `RewardUiState` | class | วาดหน้ารางวัล 3 การ์ด, แอนิเมชันพลิกทีละใบ, สีหัวหีบ แดง/เขียว/ฟ้า และ Legendary red burst หลังเปิด |
| `UiTheme` / `MessageFeed` | class | ฟอนต์ Pixelify Sans + ตัวเลข monospace หนา, พาเลตสี, toast 4 วินาที และ journal history |

## 6. ชุดทดสอบอัตโนมัติ (`test/` — รันครบ 21 suites แบบ Fail-Fast ใน `Build.ps1 -VerifyAll`)

| ชุดตรวจ | หน้าที่หลัก |
|---|---|
| `RuleVerifier` | กติกา core, อุปกรณ์, ยา, ประตู, เทิร์นโลก, `test/data/win-route.txt`, JSON export |
| `SwingVerification` | Key bindings, anti-repeat, animation bridge, overlays, reset, bundled font/OFL, win-route ผ่าน Swing |
| `MonsterVisualVerifier` | ตรวจมอนขยายต่อเนื่อง 202 approach frames (0 abrupt shrink) + export PNG |
| `ManaSkillVerification` | Mana/WP/Surge, `[NEW]`, เงื่อนไขเรียน/ใช้, HUD staging |
| `RewardVerification` | การ์ดเลเวลอัป 3 ใบ, ซ่อน rarity, คิวหลายเลเวล, EXP fraction, empty-pool guard + PNG |
| `ChestVerification` | หีบปิดไม่สปอยล์, เอฟเฟกต์เปิดแดง/เขียว, equipment instances/manual equip + PNG |
| `SkillPoolVerification` | สกิลสองสาย (`REGULAR` vs `CHEST_EXCLUSIVE`), หีบสกิลสีฟ้า, ซ้ำ `+50%` Base ครึ่งหน่วย + PNG |
| `EnemyTurnVerification` | `worldTurn`, `PursuerBehavior`/`GuardBehavior`, leash 6, `WINDUP`, threat-gated LEARN + PNG |
| `DungeonGenerationVerification` | 1,000 seeds 3 ขนาด, scaling, RNG stream isolation, fallback, broken-map diagnostics, 10 bot victories + PNG |
| `RiskRewardVerification` | Cursed Chest confirm/decline/non-lethal/atomic empty-pool, Dormant Elite optionality 3 ขนาด+fallback, Improved floor + PNG |
| `FinalIntegrationVerification` | ตรวจ `game.jar`/resources, random diversity, Esc/Pause/Focus, Log Seed header, review scenarios + resets, death/restart, Small/Medium/Large bot victories + full explored map previews + PNG |

ดูแผนภาพลำดับเทิร์นและรางวัลใน [PROJECT_PLAN.md](PROJECT_PLAN.md) และตัวอย่างการเพิ่มเนื้อหาใน [ADDING_CONTENT.md](ADDING_CONTENT.md)

### ภาพ/ขนาด/รหัสรุ่นล่าสุด

| คลาส | หน้าที่ |
|---|---|
| CompactFloorGenerator | ผัง 17×13 สองโซน F1–2 เส้นทางสำรอง จุดเกิดปลอดภัยและ risk ที่เลือกข้ามได้ |
| RunFloorFactory | `createFloor(...)` เลือกขนาดของชั้นทั่วไปและสลับชนิดบอสทุก 5 ชั้น `createWardenFloor(...)` และ `createDragonFloor(...)` สร้างฉากฝึกบอสตามชนิดที่ระบุ |
| SeedCode | encode/parse รหัส 8 ตัวแบบกลับค่าได้ normalize integer เก่าเข้าช่วงรหัส |
| Item / ItemDefinition | artId คงที่ ไม่อิงชื่อ/rarity/iLv |
| ItemArtCatalog / ItemArtPainter | โหลดภาพ ASCII 15 แบบจาก resources/art/items และวาด portrait จริง |
| ItemArtSeedSizeVerification | floor corpus 3,000, code round-trip 10,000, unique rendered portraits/held poses และ preview/browse read-only |

### กระเป๋าและปุ่มสกิล

| คลาส | หน้าที่ |
|---|---|
| InventoryPolicy | จัดประเภทและนับหนึ่งช่องต่อไอเทม รวมอุปกรณ์ที่สวม |
| Player | เก็บ capacity เริ่ม 3/3/5 ต่อรอบ เพิ่มได้เรื่อย ๆ และ commit replacement แบบ atomic |
| InventoryDecision | ถือไอเทมระหว่างรอยืนยัน รับใหม่/เปลี่ยน/ทิ้ง โดยยังไม่ลบของ |
| CapacityRewardDefinition | Status cards เพิ่มความจุอาวุธ เกราะ ของใช้ หรือทุกประเภท |
| SkillStatusView | คีย์จริงและ Ready/Active/CD/No mana/No target อ่านอย่างเดียวจาก core |
| InventoryChoiceRenderer | รายการสำรองที่เปลี่ยนได้และยืนยันถาวร; เมาส์/ล้อ/ลูกศร/Enter/Esc |
| InventoryCapacityVerification / SkillInventoryUiVerification | ชุดตรวจรวมธุรกรรม/เทิร์น/รีเซ็ต/Escหีบและปุ่มจริง พร้อมภาพ UI |

Game เก็บ offer ที่ออกจากหน้าหีบไว้ใน Chest; จบแล้วเอา chest ออกจาก DungeonMap เพื่อคืนช่องเดิน ไม่สร้างสถานะ GameMode ใหม่เพื่อรอเปลี่ยนของ ใช้ InventoryDecision และ OverlayMode.INVENTORY_CHOICE คุมการรับคำสั่งแทน

### พ่อค้าเร่

`RunFloorFactory` สุ่มร้านหลังตรวจแผนที่ `Merchant` ถือราคา สต็อก และสถานะ Sold ส่วน `Player` ถือ Gold ของรอบ `Game` ตรวจระยะและภัยรอบตัวก่อนเปิดร้าน `MerchantRenderer` แสดงแท็บซื้อขายผ่านปุ่มและเมาส์

### โต๊ะฟิวชั่น

`FusionTable` สุ่มตำแหน่งและตรวจคู่ตามชนิดและ rarity พร้อมสร้างผลลัพธ์สำหรับตัวอย่าง `Player.fuseItems` แลกวัตถุดิบสองชิ้นกับผลลัพธ์หนึ่งชิ้น ผลลัพธ์สวมแทนชิ้นที่สวมอยู่และรวมพลังของใช้ทั้งสองชิ้น ส่วน `FusionRenderer` แสดงผลก่อนยืนยัน

### บอส

| Class | หน้าที่และเมธอด | ออบเจ็กต์ |
|---|---|---|
| `WardenArena` | ดูแลเสา แนวเตือน การพุ่ง และการพัก ใช้ `getStatus(...)`, `getPillarsRemaining()` และ `onBossDefeated()` | สร้าง `Enemy` ชื่อ Gate Warden (48 HP) |
| `DragonArena` | ดูแลการเดินสลับพัก การเล็งช่อง พ่นไฟ และลาวา `retreatAfterHit(...)` จัดการการถอยเมื่อรอดจากการโจมตี ใช้ `getStatus(...)`, `getSceneRevision()` และ `onBossDefeated()` สำหรับสถานะ ฉาก และการจบการต่อสู้ | สร้าง `Enemy` ชื่อ Dragon (50 HP) |
| `DungeonMap` | `isBossArena()` ตรวจว่าเป็นห้องบอส `getBoss()` คืนบอสประจำห้อง `isDragonWarning(...)` และ `isLava(...)` ให้ renderer อ่านช่องอันตราย | เก็บสนามและบอสหนึ่งตัวต่อห้องบอส |
| `Player` | `burn(...)` เพิ่มระยะเวลา Burn และ `getBurnTurns()` อ่านจำนวนเทิร์นที่เหลือ | ผู้เล่นประจำรอบ |

บอสแต่ละตัวใช้คลาส `Enemy` กับ `EnemyBehavior` ของสนามตัวเอง ตัวรัน `EnemyTurnScheduler` ส่ง `EnemyTurnEvent` ให้ UI แสดงผล `WardenVerification` และ `DragonVerification` ตรวจทั้งสนามและพฤติกรรมบอส

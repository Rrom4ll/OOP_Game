> Historical P7 snapshot — superseded by [current rules](../GAME_DESIGN.md).

# โครงสร้างระบบ, API และแผนภาพ Mermaid

อัปเดต 5 ธันวาคม 2026 — อ้างอิงโค้ดจริงของ **Swing v2 — Floor 1: The Sunken Ward** (ครบ Phases 0–7)

## 1. โครงสร้างโฟลเดอร์จริง

```text
src/Main.java                       ทางเข้าสำหรับ IDE -> dungeon.swing.SwingMain
src/dungeon/                        Core กติกา, Reward/Chest/Skill/AI/Generator, ReviewScenarios, Terminal fallback
src/dungeon/swing/                  Swing UI, SceneRenderer, OverlayRenderer, RewardOverlayRenderer, ReviewScenarioLauncherMain
resources/fonts/                    PixelifySans.ttf + OFL-PixelifySans.txt
test/                               11 verification suites + data/win-route.txt
launcher/                           Play.vbs, Play.cmd, ReviewScenarios.vbs, ReviewScenarios.cmd, Launch.ps1, README.txt
Build.ps1                           Compile (--release 21), JAR, jlink runtime, copy launchers, fail-fast 11-suite verify
build/ และ release/                 ไฟล์สร้างใหม่จากการ build (ไม่อยู่ใน Git)
```

## 2. แผนภาพคลาสหลัก (Mermaid Class Diagram)

แสดงความสัมพันธ์ OOP หลักของระบบปัจจุบัน: inheritance (`Item`, `Skill`), strategy/polymorphism (`EnemyBehavior`, `RewardDefinition`, `RewardCard`, `DungeonMapFactory`), และ shared reward/turn core (`Game`, `Player`, `DungeonMap`, `Chest`, `RewardOffer`)

```mermaid
classDiagram
    class Game {
        -DungeonMap map
        -Player player
        -int worldTurn
        -RewardGenerator rewardGenerator
        -EnemyTurnScheduler enemyScheduler
        -RiskPrompt activeRiskPrompt
        -RewardOffer activeRewardOffer
        +handleCommand(String) boolean
        +grantExp(int) int
        +reset() void
    }

    class DungeonMapFactory {
        <<interface>>
        +createMap(long, RewardConfig) DungeonMap
    }
    class ProceduralDungeonGenerator
    class FixedFloor1MapFactory
    DungeonMapFactory <|.. ProceduralDungeonGenerator
    DungeonMapFactory <|.. FixedFloor1MapFactory

    class EnemyBehavior {
        <<interface>>
        +takeTurn(Enemy, EnemyTurnContext) EnemyTurnEvent
    }
    class PursuerBehavior
    class GuardBehavior
    EnemyBehavior <|.. PursuerBehavior
    EnemyBehavior <|.. GuardBehavior

    class Item {
        <<abstract>>
        +getSummary() String
        +useFromInventory(Player) String
    }
    Item <|-- Weapon
    Item <|-- Armor
    Item <|-- Potion
    Item <|-- ManaPotion
    Item <|-- KeyItem

    class Skill {
        <<abstract>>
        +createEffect(int) PendingSkillEffect
        +formatDescriptionForPowerHalves(int) String
    }
    Skill <|-- AttackBoostSkill

    class RewardDefinition {
        <<interface>>
        +isEligible(Player, RewardConfig) boolean
        +createCard(RewardRarity, RewardConfig) RewardCard
    }
    RewardDefinition <|.. StatusRewardDefinition
    RewardDefinition <|.. EquipmentRewardDefinition
    RewardDefinition <|.. SkillRewardDefinition

    class RewardCard {
        <<abstract>>
        +preview(Player) RewardPreview
        +apply(Player) String
    }
    RewardCard <|-- StatusRewardCard
    RewardCard <|-- EquipmentRewardCard
    RewardCard <|-- SkillRewardCard

    Game *-- Player
    Game *-- DungeonMap
    Game *-- RewardGenerator
    Game *-- EnemyTurnScheduler
    Game --> DungeonMapFactory
    Game o-- RewardOffer
    Game o-- RiskPrompt
    DungeonMap *-- Enemy
    DungeonMap *-- Chest
    DungeonMap *-- Door
    Enemy --> EnemyBehavior
    Player o-- Item
    Player *-- SkillProgress
    SkillProgress --> Skill
    RewardGenerator --> RewardDefinition
    RewardOffer *-- RewardCard
    Chest o-- CurseSpec
    Chest o-- RewardOffer
```

## 3. แผนภาพลำดับการทำงาน (Mermaid Sequence Diagrams)

### 3.1 ลำดับ 1 เทิร์นโลก, การต่อสู้, AI ศัตรู และเลเวลอัป

```mermaid
sequenceDiagram
    participant UI as GamePanel / GameController
    participant Out as ActionOutcome
    participant G as Game (Core)
    participant E as Enemy / EnemyTurnScheduler
    participant P as Player
    participant Anim as GameAnimator

    UI->>Out: execute(game, "W")
    Out->>G: handleCommand("W")
    G->>E: enemy.engage() / takeDamage(playerAtk)
    alt Enemy defeated
        G->>E: claimReward() (once-only EXP + WP)
        G->>P: addWishdomPoints + gainExp (enqueue RewardRequest)
    end
    G->>G: worldTurn++
    G->>E: runEnemyPhase(map, player, worldTurn)
    Note over E: PursuerBehavior (1 step/2 turns, windup>=1, leash 6)<br/>GuardBehavior (stationary, windup>=1)<br/>Dormant Elite stays IDLE until struck
    alt Player dies in enemy phase
        G->>G: clearPendingRewards() -> GAME_OVER
    else Survived & rewards queued
        G->>G: activateNextRewardOfferIfNeeded() -> REWARD
    end
    Out-->>UI: ActionOutcome snapshot (before/after + enemyEvents)
    UI->>Anim: startOutcome(outcome, game)
    Note over Anim: Plays sword swing -> impact -> enemy steps/strikes -> death<br/>Then opens REWARD or GAME_OVER (never re-applies damage)
```

### 3.2 ลำดับหีบต้องสาป (`RISK_CONFIRM`) และการรับรางวัลร่วม (`RewardOffer`)

```mermaid
sequenceDiagram
    participant UI as GameController / OverlayRenderer
    participant G as Game
    participant C as Chest
    participant Gen as RewardGenerator
    participant O as RewardOffer
    participant P as Player

    UI->>G: handleCommand("W") facing Cursed Chest
    G->>G: activeRiskPrompt = new RiskPrompt(...) -> RISK_CONFIRM
    Note over UI: Simplified modal shows exact HP/Mana transition & config guarantee<br/>Category & card rarities remain hidden
    alt Player clicks Leave / Esc / N
        UI->>G: handleCommand("DECLINE")
        G->>G: mode = EXPLORE (0 cost, 0 turns, no reroll)
    else Player clicks Pay & Open / Enter / Y
        UI->>G: handleCommand("CONFIRM")
        G->>C: hasEligibleOffer(player, rewardGenerator)
        alt Pool empty
            G->>G: mode = EXPLORE (0 cost, 0 turns, chest stays UNOPENED)
        else Pool eligible
            G->>C: markCursePaid() (atomic once) + deduct HP/Mana
            G->>C: open(player, Gen, seededRng, riskConfig)
            C->>Gen: generateOffer(..., IMPROVED, riskConfig)
            G->>G: worldTurn++ (enemy phase deferred until claim) -> REWARD
            loop Card 1..3 (one at a time)
                UI->>G: REVEAL n -> O.revealCard(n-1)
            end
            UI->>G: SELECT k -> CONFIRM
            G->>O: claimSelected(player) -> RewardCard.apply(P)
            G->>C: markClaimed()
            G->>G: executeEnemyPhase(null) once (no extra worldTurn++)
        end
    end
```

## 4. จุดเชื่อม API หลัก

| ระบบ | คลาสและเมธอดหลัก |
|---|---|
| Core Entry | `Game()`, `Game(long seed)`, `createRandomRun(...)`, `createSeededRun(...)`, `createFixedMapFixture(...)`, `createTestScenario(...)`, `handleCommand(String)`, `reset()`, `getWorldTurn()`, `getSeed()`, `toStateJson()` |
| Player & Skills | `Player`: `getAttack()`, `getBaseAttack()`, `getDefense()`, `getBaseDefense()`, `gainExp(int)`, `learnSkill(Skill)`, `activateSkill(Skill)`, `getSkillProgress(Skill)`, `getSkillPowerHalves(Skill)`, `getSkillDescription(Skill)`; `SkillRegistry`, `SkillCatalog`, `SkillProgress` |
| Rewards & Chests | `RewardConfig`, `RewardCatalog`, `EquipmentCatalog`, `ItemDefinition`, `RewardGenerator`, `RewardOffer` (`getRevealedCard(i)` คืน `null` ขณะซ่อน), `Chest` (`createCursed`, `createEliteGuarded`, `getRevealedType()` คืน `null` ขณะปิด) |
| Risk & Balance | `RiskRewardConfig`, `CurseSpec`, `RiskPrompt`, `RewardQualityTier`, `ChestRiskType`, `CurseCostType` |
| AI & Turns | `EnemyAiConfig`, `EnemyBehavior` (`PursuerBehavior`, `GuardBehavior`), `EnemyTurnScheduler`, `EnemyTurnContext`, `EnemyPathfinder`, `EnemyTurnEvent`, `EnemyIntent` |
| Procedural Maps | `DungeonSizePreset`, `DungeonGenerationConfig`, `DungeonMapFactory` (`ProceduralDungeonGenerator`, `FixedFloor1MapFactory`), `DungeonValidator`, `DungeonValidationResult`, `DungeonMap.copyFresh()` |
| Review Scenarios | `ReviewScenarios` (`createScenario(id, seedOverride)`, `getAll()`, `formatScenarioList()`), `ReviewScenarioLauncherMain` |
| Swing UI | `SwingMain` (`createGameFromArgs`), `GameWindow`, `GamePanel`, `GameController`, `ActionOutcome`, `GameAnimator`, `Presentation`, `SceneRenderer`, `OverlayRenderer`, `RewardOverlayRenderer`, `RewardUiState`, `WallTorch`, `UiTheme`, `MessageFeed` |

## 5. คำสั่งทดสอบและ Seed / Scenario สำหรับทำซ้ำ

```powershell
# Build และตรวจอัตโนมัติครบทั้ง 11 suites แบบ fail-fast (โหลด game.jar ก่อน)
powershell -NoProfile -ExecutionPolicy Bypass -File .\Build.ps1 -VerifyAll

# เปิดเกมรอบสุ่มปกติ (ไม่มี debug HUD)
.\release\Play.vbs

# เปิดหน้าเลือกฉากทดสอบแยกต่างหาก
.\release\ReviewScenarios.vbs

# รันฉากทดสอบหรือ seed เฉพาะทาง CLI
.\release\ReviewScenarios.cmd --list-scenarios
.\release\ReviewScenarios.cmd --scenario reward-rarities-queue
.\release\ReviewScenarios.cmd --scenario chests-three-types
.\release\ReviewScenarios.cmd --scenario duplicate-surge
.\release\ReviewScenarios.cmd --scenario pursuit-and-guard
.\release\ReviewScenarios.cmd --scenario optional-risk-rooms
.\release\Play.cmd --seed 1001 --map-size small
.\release\Play.cmd --seed 2002 --map-size medium
.\release\Play.cmd --seed 3003 --map-size large
.\release\Play.cmd --fixed-map
```

วิธีเพิ่ม Item / Skill / Config โดยไม่แก้ UI/Controller ดู [ADDING_CONTENT.md](../ADDING_CONTENT.md) · รายชื่อคลาสครบทุกไฟล์ดู [CLASS_REFERENCE.md](../CLASS_REFERENCE.md)

> Historical P7 snapshot — superseded by [current rules](../GAME_DESIGN.md).

# Adding Content — Extensibility Guide (OOP_Game)

This guide explains how to extend **Floor 1: The Sunken Ward** with new equipment items, regular skills, chest-exclusive skills, or balance/map configuration values **without editing `GameController`, `GamePanel`, `OverlayRenderer`, or `RewardOverlayRenderer`**.

> **Important — Production Pool Policy:**
> The code snippets below are **documentation examples only** and are **NOT** registered in the current production catalogs. The shipped release intentionally retains only the existing content:
> - Equipment (`EquipmentCatalog`): `Iron Sword` and `Leather Armor`
> - Skills (`SkillCatalog`): `Surge` in `REGULAR`; `CHEST_EXCLUSIVE` is intentionally empty
> - Chest categories (`ChestType`): `EQUIPMENT`, `STATUS`, `SKILL` (Relics remain deferred)

---

## 1. Architecture: Definitions & Factories vs Per-Player Mutable State

Content definitions are immutable templates. Mutable per-run state lives strictly on `Player`, `DungeonMap`, and newly constructed item/progress instances:

| Layer | Immutable Definition / Catalog | Mutable Per-Run / Per-Player Instance |
|---|---|---|
| Equipment | `ItemDefinition` registered in `EquipmentCatalog` | `Weapon` / `Armor` created via `ItemDefinition.createItem(RewardRarity)` and stored in `Player.inventory` |
| Status Rewards | `StatusRewardDefinition` registered in `RewardCatalog` | `StatusRewardCard` rolled into a `RewardOffer`; applied once to `Player` fields (`maxHp`, `bonusBaseAttack`, `bonusBaseDefense`, `expBonusPercent`, etc.) |
| Skills | `Skill` subclass (e.g. `AttackBoostSkill`) registered in `SkillCatalog` / `SkillRegistry` | `SkillProgress` inside `Player.learnedSkills` (tracks per-player half-unit power, rank, highest rarity) and cast-time `PendingSkillEffect` snapshot |
| Balance & Maps | `RewardConfig`, `RiskRewardConfig`, `EnemyAiConfig`, `DungeonGenerationConfig`, `DungeonSizePreset` | Per-run `DungeonMap`, `Chest`, `Enemy`, `Game.worldTurn`, `Game.gameplayRng` |

Because `RewardCatalog.buildEquipmentPool()` reads `EquipmentCatalog.getAll()` and `RewardCatalog.buildSkillPool(SkillRegistry)` reads `registry.getAllSkills()`, registering a new definition automatically makes it flow through `RewardGenerator`, `Chest`, `RewardOffer`, `RewardOverlayRenderer`, `Inventory`, and `Skills` overlays with zero UI or controller changes.

---

## 2. Adding a New Equipment Item (Weapon or Armor)

Edit **only** `src/dungeon/EquipmentCatalog.java` (do not touch `GameController` or `OverlayRenderer`).

### Copyable Example (Documentation Only — Not Registered in Production)

```java
// Inside src/dungeon/EquipmentCatalog.java:

// Example Weapon: base +6 ATK -> Normal +6 / Rare +8 / Epic +10 / Legendary +13
public static final ItemDefinition STEEL_DAGGER = new ItemDefinition(
        "equip_steel_dagger",
        "Steel Dagger",
        'W',
        EquipmentSlot.WEAPON,
        6,
        0, 2, 4, 7,
        "Added to your Inventory. Equip manually to raise ATK."
);

// Example Armor: base +3 DEF -> Normal +3 / Rare +4 / Epic +6 / Legendary +8
public static final ItemDefinition CHAIN_SHIRT = new ItemDefinition(
        "equip_chain_shirt",
        "Chain Shirt",
        'A',
        EquipmentSlot.ARMOR,
        3,
        0, 1, 3, 5,
        "Added to your Inventory. Equip manually to raise DEF."
);

// Add the new definitions to the ALL list in EquipmentCatalog:
private static final List<ItemDefinition> ALL = List.of(
        IRON_SWORD,
        LEATHER_ARMOR,
        STEEL_DAGGER,
        CHAIN_SHIRT
);
```

### How It Works Automatically
- `RewardCatalog.buildEquipmentPool()` wraps every `ItemDefinition` in `EquipmentRewardDefinition`.
- When an `EQUIPMENT` chest rolls a card, `EquipmentRewardDefinition.createCard(rarity, config)` creates an `EquipmentRewardCard`.
- When the player confirms the card, `EquipmentRewardCard.apply(player)` calls `definition.createItem(rarity)`, constructing a **brand-new** `Weapon` or `Armor` instance with its rolled `RewardRarity` and bonus (`basePower + rarityBonus`), and adds it to `Player.inventory` (**never auto-equipped**).
- `Inventory` automatically shows the item's rarity tag, color border, equipped comparison delta, and manual Equip/Unequip toggle.

---

## 3. Adding a New Regular Skill or Chest-Exclusive Skill

Skills are separated by `SkillPoolType`:
- `SkillPoolType.REGULAR`: eligible for both **level-up WP offers** (`Player.rollRegularSkillOffersForCurrentLevel`) and **Skill Chests** (free of WP).
- `SkillPoolType.CHEST_EXCLUSIVE`: eligible **only** inside **Skill Chests** (never enters regular level-up WP offers, enforced by `SkillRegistry` and `Player`).

Edit **only** `src/dungeon/SkillCatalog.java` (and add a new `Skill` subclass only if the skill needs a brand-new effect type beyond `AttackBoostSkill`).

### Copyable Example (Documentation Only — Not Registered in Production)

```java
// Inside src/dungeon/SkillCatalog.java:

// 1) Example REGULAR skill (offered on level-up at Level 3+, unlockable with WP, and also in Skill Chests):
public static final Skill HEAVY_STRIKE = new AttackBoostSkill(
        "heavy_strike",
        "Heavy Strike",
        3,                      // requiredLevel for regular WP offers
        4,                      // wpCost to learn from level-up offer
        6,                      // manaCost per cast
        "Channels full momentum, +7 ATK for the next attack.",
        7,                      // base attackBonus (used for Normal & +50% duplicate scaling)
        SkillPoolType.REGULAR
);

// 2) Example CHEST_EXCLUSIVE skill (ONLY appears in Skill Chests; NEVER offered on level-up):
public static final Skill CRIMSON_EDGE = new AttackBoostSkill(
        "crimson_edge",
        "Crimson Edge",
        1,                      // ignored by Skill Chests (bypasses min-level & 0 WP)
        0,                      // never bought with WP
        7,                      // manaCost per cast
        "Ancient vault technique, +10 ATK for the next attack.",
        10,                     // base attackBonus
        SkillPoolType.CHEST_EXCLUSIVE
);

// Register them into their respective immutable lists:
private static final List<Skill> REGULAR = List.of(SURGE, HEAVY_STRIKE);
private static final List<Skill> CHEST_EXCLUSIVE = List.of(CRIMSON_EDGE);
public static final SkillRegistry DEFAULT_REGISTRY = new SkillRegistry(REGULAR, CHEST_EXCLUSIVE);
```

### Rarity Base Power, Duplicate +50% Base & Half-Unit Rounding
- **Rarity base power (`RewardConfig.getSkillPowerForRarity`):**
  `cardBasePower = max(1, skill.getAttackBonus() + skillRarityBonus)`
  Provisional defaults: Normal `+0`, Rare `+2`, Epic `+4`, Legendary `+6`.
- **First acquisition from a Skill Chest (`Player.acquireOrUpgradeSkillFromChest`):**
  Creates a new per-player `SkillProgress` with `currentPowerHalves = cardBasePower * 2`, `rank = 1`, `0 WP`, bypassing `requiredLevel`.
- **Duplicate acquisition (non-compounding `+50%` of incoming card's base):**
  Adds **exactly half of the incoming card's `cardBasePower`** (including that incoming card's rarity bonus):
  `currentPowerHalves += cardBasePower` (since 1 half-unit = `0.5` power, adding `cardBasePower` half-units equals `+0.5 * cardBasePower`!).
  - Example with Base 10: `10.0 -> 15.0 -> 20.0` (never compounds on 15!).
  - Example with Base 5 (Normal Surge): `5.0 -> 7.5 -> 10.0`.
- **Rounding & cast-time snapshot:**
  Exact half-units are preserved in `SkillProgress` (`7.5` displays as `+7.5 ATK`), and floored to an integer **only when cast** (`7.5 -> +7` combat ATK; the next `+2.5` reaches exact `+10` combat ATK). An already-cast `PendingSkillEffect` is a snapshot and is never mutated by subsequent upgrades.

---

## 4. Map, AI & Balance Configuration (Centralized Defaults)

All provisional tuning constants live in immutable config classes (no hardcoded magic numbers scattered in UI):

| Config Class | What It Controls |
|---|---|
| `src/dungeon/RewardConfig.java` | Auto level-up growth (`+1 MaxHP`, `+1 MaxMana`, `+1 WP`, `+0 ATK`, `0` refill), `offerCardCount` (`3`), EXP bonus cap (`+200%`), ordinary rarity weights (`65/25/8/2`), chest weights (`34/33/33`), `regularSkillOffersPerLevel` (`1`), skill rarity bonuses (`+0/+2/+4/+6`) |
| `src/dungeon/RiskRewardConfig.java` | Elite Goblin multipliers (`1.5x HP`, `1.4x ATK`, `2.0x EXP`, `2.0x WP`), Cursed Chest costs (`-4 HP` weight `60`, `-4 Mana` weight `40`), Improved rarity weights (`20/45/25/10`), guaranteed minimum rarity floor (`1x Rare+`), enable toggles |
| `src/dungeon/EnemyAiConfig.java` | Detection range (`4`), home leash radius (`6`), movement cadence (`1` step per `2` world turns), minimum windup turns (`1`) |
| `src/dungeon/DungeonSizePreset.java` | Bounded map sizes (`SMALL 25x19`, `MEDIUM 35x25`, `LARGE 45x31`) and per-size enemy/chest/potion density bounds |
| `src/dungeon/DungeonGenerationConfig.java` | Size preset weights (`30/45/25`), optional forced size preset, `maxRetries` (`24`), `safeSpawnEnemyDistance` (`5`) |

---

## 5. Empty-Pool Fallback & Atomic Preflight Rules

When a reward category has **zero eligible definitions** (for example, an isolated test with an empty `SkillRegistry`, or a custom status pool containing only heals at full HP/Mana):
1. `RewardGenerator.hasEligibleDefinition(source, player)` returns `false` without mutating state.
2. `RewardGenerator.generateFromPool(...)` returns `null` (never fabricates fake cards or re-adds unusable heals).
3. For a **Cursed Chest**, `Game.confirmActiveRiskPrompt()` runs `chest.hasEligibleOffer(player, rewardGenerator)` **before** calling `chest.markCursePaid()`, deducting HP/Mana, or incrementing `worldTurn`. If ineligible, the chest stays `UNOPENED`, `cursePaid == false`, cost `0`, turns `0`, and category stays hidden.
4. For a small pool (fewer eligible definitions than `offerCardCount`, such as 2 equipment items or 1 skill), `RewardGenerator` picks distinct definitions first and then safely reuses eligible definitions with bounded rarity retry (`MAX_DUPLICATE_PAIR_RETRIES = 4`) so offers never hang or crash.

---

## 6. Required Tests When Expanding Production Pools

Whenever you intentionally add real content to `EquipmentCatalog`, `SkillCatalog`, `RewardCatalog`, or config classes:
1. Run `powershell -NoProfile -ExecutionPolicy Bypass -File .\Build.ps1 -VerifyAll` to execute all 11 fail-fast headless verification suites against the packaged `game.jar`.
2. Update catalog-size assertions **deliberately** in `test/RewardVerification.java`, `test/ChestVerification.java`, `test/SkillPoolVerification.java`, `test/RiskRewardVerification.java`, and `test/FinalIntegrationVerification.java` (those tests intentionally guard against accidental unapproved content changes).
3. Add targeted verification cases covering:
   - New item creation independence (no shared mutable instance across pickups/claims), manual Equip/Unequip, rarity display in Inventory, and Reset cleanup.
   - New skill pool isolation (`CHEST_EXCLUSIVE` never offered on level-up; `REGULAR` offered on level-up and unlockable with WP), duplicate `+50%` base non-compounding math, dynamic description rendering, and Reset cleanup.
   - Isolated custom-registry tests (e.g., `new SkillRegistry(regular, exclusive)`) when testing new mechanics without mutating production `SkillCatalog.DEFAULT_REGISTRY`.

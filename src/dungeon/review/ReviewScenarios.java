package dungeon.review;

import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyAiConfig;
import dungeon.enemy.GuardBehavior;
import dungeon.game.AdventurerClass;
import dungeon.item.Accessory;
import dungeon.enemy.PursuerBehavior;
import dungeon.enemy.RoleBehavior;
import dungeon.game.Game;
import dungeon.game.InventoryPolicy;
import dungeon.game.Player;
import dungeon.item.Antidote;
import dungeon.item.Armor;
import dungeon.item.Ammunition;
import dungeon.item.Bomb;
import dungeon.item.EquipmentCatalog;
import dungeon.item.Item;
import dungeon.item.ItemDefinition;
import dungeon.item.KeyItem;
import dungeon.item.ManaPotion;
import dungeon.item.Potion;
import dungeon.item.Weapon;
import dungeon.reward.RewardCatalog;
import dungeon.reward.RewardConfig;
import dungeon.reward.RewardOffer;
import dungeon.reward.RewardRarity;
import dungeon.reward.RewardSource;
import dungeon.reward.RiskRewardConfig;
import dungeon.skill.Skill;
import dungeon.skill.SkillCatalog;
import dungeon.skill.SkillRegistry;
import dungeon.trade.FusionTable;
import dungeon.trade.Merchant;
import dungeon.world.Chest;
import dungeon.world.ChestType;
import dungeon.world.CurseCostType;
import dungeon.world.CurseSpec;
import dungeon.world.Direction;
import dungeon.world.Door;
import dungeon.world.DungeonGenerationConfig;
import dungeon.world.DungeonBiome;
import dungeon.world.TreantArena;
import dungeon.world.DungeonMap;
import dungeon.world.DungeonSizePreset;
import dungeon.world.ProceduralDungeonGenerator;
import dungeon.world.RunFloorFactory;
import dungeon.world.SeedCode;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Deterministic playable review scenarios built exclusively from existing production
 * content (Iron Sword, Leather Armor, Surge, Potions, Keys, Goblins, Elite Goblin)
 * and the authoritative {@link Game}, reward, AI, and procedural generator rules.
 *
 * Scenarios are invoked ONLY through explicit {@code --scenario <id>} flags or the
 * separate {@code ReviewScenarios} launcher; normal gameplay ({@code Play.vbs}) never
 * shows debug controls or alters production catalogs.
 */
public final class ReviewScenarios {

    public static final class ScenarioDescriptor {
        private final String id;
        private final String title;
        private final String summary;
        private final long defaultSeed;

        public ScenarioDescriptor(String id, String title, String summary, long defaultSeed) {
            this.id = id;
            this.title = title;
            this.summary = summary;
            this.defaultSeed = defaultSeed;
        }

        public String getId() {
            return id;
        }

        public String getTitle() {
            return title;
        }

        public String getSummary() {
            return summary;
        }

        public long getDefaultSeed() {
            return defaultSeed;
        }
    }

    public static final String REWARD_RARITIES_QUEUE = "reward-rarities-queue";
    public static final String CHESTS_THREE_TYPES = "chests-three-types";
    public static final String DUPLICATE_SURGE = "duplicate-surge";
    public static final String PURSUIT_AND_GUARD = "pursuit-and-guard";
    public static final String OPTIONAL_RISK_ROOMS = "optional-risk-rooms";
    public static final String MAP_SMALL = "map-small";
    public static final String MAP_MEDIUM = "map-medium";
    public static final String MAP_LARGE = "map-large";
    public static final String INVENTORY_CAPACITY="inventory-capacity";
    public static final String FUSION_TABLE = "fusion-table";
    public static final String MERCHANT_STALL = "merchant-stall";
    public static final String WARDEN_ARENA = "warden-arena";
    public static final String DRAGON_ARENA = "dragon-arena";
    public static final String ROOTBOUND_GROVE = "rootbound-grove";
    public static final String TREANT_ARENA = "treant-arena";
    public static final String TACTICAL_LOADOUT = "tactical-loadout";
    public static final String REVOLVER_RANGE = "revolver-range";
    public static final String RIFLE_RANGE = "rifle-range";
    public static final String ARCHERY_RANGE = "archery-range";
    public static final String GEAR_GALLERY = "gear-gallery";
    public static final String RANGED_GALLERY = "ranged-gallery";
    private static final SkillRegistry SURGE_REVIEW = new SkillRegistry(List.of(SkillCatalog.SURGE), List.of());

    private static final List<ScenarioDescriptor> DESCRIPTORS = List.of(
            new ScenarioDescriptor(GEAR_GALLERY, "Accessory Workshop | Vanguard",
                    "P compares 12 items. A then F opens fusion. D then T opens the shop. Go straight to test Brace.", 7218L),
            new ScenarioDescriptor("gear-duelist", "Accessory Workshop | Duelist",
                    "P for gear. A then F for fusion. D then T to trade. Dodge the mage in the east hall.", 7218L),
            new ScenarioDescriptor("gear-arcanist", "Accessory Workshop | Arcanist",
                    "P for gear. A then F for fusion. D then T to trade. Chain Arcane Spark into Fire Bolt.", 7218L),
            new ScenarioDescriptor(RANGED_GALLERY, "Ranged Weapons Gallery",
                    "Swap between all four ranged weapons and throw darts. Try R to reload and C to close gun chambers.", 7217L),
            new ScenarioDescriptor(ARCHERY_RANGE, "Bow & Crossbow Range",
                    "Try five arrow and bolt types against guards at five and seven tiles. The bag holds the crossbow and two tactical armors.", 7216L),
            new ScenarioDescriptor(RIFLE_RANGE, "Sniper Rifle Range",
                    "R opens and loads one round. R or C then closes the chamber. Try five round types and a target ten tiles away.", 7215L),
            new ScenarioDescriptor(REVOLVER_RANGE, "Revolver & Ammunition Range",
                    "R opens, loads one round per press, and closes when full or out of rounds. C closes early. W fires with the cylinder closed.", 7214L),
            new ScenarioDescriptor(INVENTORY_CAPACITY,"Skill Hotkeys & Full Bags","Four skill keys, full category bags, replacement/discard and capacity-card Status chest.",7202L),
            new ScenarioDescriptor(
                    REWARD_RARITIES_QUEUE,
                    "Card Rarities & Level Queue",
                    "2 queued level-up offers covering Normal, Rare, Epic & Legendary cards (hidden backs -> 1-by-1 flip -> confirm).",
                    7101L
            ),
            new ScenarioDescriptor(
                    CHESTS_THREE_TYPES,
                    "Equipment, Status & Skill Chests",
                    "3 identical closed chests ahead/left/right: Red Equipment, Green Status, and Blue Skill bursts + manual Equip.",
                    7102L
            ),
            new ScenarioDescriptor(
                    DUPLICATE_SURGE,
                    "Duplicate Surge (+50% Base)",
                    "Starts with Rank 1 Surge (+5 ATK) facing a Skill Chest to verify duplicate +50% Base half-unit upgrade & casting.",
                    7103L
            ),
            new ScenarioDescriptor(
                    PURSUIT_AND_GUARD,
                    "Enemy Pursuit, Windup & Guard",
                    "Armed vs Pursuer Goblin (2-turn move, windup, leash 6 escape loop) and stationary Silver Door Guard.",
                    7104L
            ),
            new ScenarioDescriptor(
                    OPTIONAL_RISK_ROOMS,
                    "Optional Risk Rooms (Curse & Elite)",
                    "Blood/Arcane Cursed Chests (simplified modal), dormant Elite Goblin + sealed Elite Chest, plus ordinary chest & exit.",
                    7105L
            ),
            new ScenarioDescriptor(
                    MAP_SMALL,
                    "Seeded Procedural Map — Small (25x19)",
                    "Deterministic verified Small (25x19) random dungeon run with full progression, chests, and optional risks.",
                    1001L
            ),
            new ScenarioDescriptor(
                    MAP_MEDIUM,
                    "Seeded Procedural Map — Medium (35x25)",
                    "Deterministic verified Medium (35x25) random dungeon run with full progression, chests, and optional risks.",
                    2002L
            ),
            new ScenarioDescriptor(
                    MAP_LARGE,
                    "Seeded Procedural Map — Large (45x31)",
                    "Deterministic verified Large (45x31) random dungeon run with full progression, chests, and optional risks.",
                    3003L
            ),
            new ScenarioDescriptor(TACTICAL_LOADOUT, "New Skills, Gear & Enemy Roles",
                    "Combat sandbox: ten learned skills, four slots, all gear, Archer/Brute/Crawler/Mage. Select a learned skill in E and press 1-4 to assign its hotkey.", 7201L),
            new ScenarioDescriptor(FUSION_TABLE, "Fusion Table",
                    "Fuse equipped gear or combine two 10 HP potions into one 20 HP potion.", 7205L),
            new ScenarioDescriptor(MERCHANT_STALL, "Wandering Merchant",
                    "Press T to trade with a merchant directly ahead. Buy from fixed stock or sell spare items.", 7204L),
            new ScenarioDescriptor(WARDEN_ARENA, "Gate Warden - Floor 5",
                    "Fight the Gate Warden in its Floor 5 arena.", 7203L),
            new ScenarioDescriptor(DRAGON_ARENA, "Dragon - Floor 5",
                    "Dodge the Dragon's telegraphed breath and avoid the lava it leaves behind.", 7206L),
            new ScenarioDescriptor(ROOTBOUND_GROVE, "Rootbound Grove - Floor 11",
                    "Explore the forest, challenge the Rootbound Skill Chest and try the grove's skills.", 7212L),
            new ScenarioDescriptor(TREANT_ARENA, "Hollow Treant - Floor 15",
                    "Dodge marked root attacks and bait the slam into a trunk to open the bark.", 7213L)
    );

    private static final Map<String, ScenarioDescriptor> BY_ID = indexDescriptors();

    private ReviewScenarios() {
    }

    private static Map<String, ScenarioDescriptor> indexDescriptors() {
        Map<String, ScenarioDescriptor> map = new LinkedHashMap<>();
        for (ScenarioDescriptor desc : DESCRIPTORS) {
            map.put(desc.getId(), desc);
        }
        return Collections.unmodifiableMap(map);
    }

    public static List<ScenarioDescriptor> getAll() {
        return DESCRIPTORS;
    }

    public static ScenarioDescriptor findById(String id) {
        if (id == null) {
            return null;
        }
        return BY_ID.get(id.trim().toLowerCase(Locale.ROOT));
    }

    public static Game createScenario(String id) {
        return createScenario(id, null);
    }

    public static Game createScenario(String id, Long seedOverride) {
        ScenarioDescriptor desc = findById(id);
        if (desc == null) {
            throw new IllegalArgumentException(
                    "Unknown scenario '" + id + "'. Use --list-scenarios to see available IDs.");
        }
        long seed = SeedCode.normalize(seedOverride != null ? seedOverride : desc.getDefaultSeed());
        switch (desc.getId()) {
            case REVOLVER_RANGE:
                return buildRevolverRange(desc, seed);
            case RIFLE_RANGE:
                return buildRifleRange(desc, seed);
            case ARCHERY_RANGE:
                return buildArcheryRange(desc, seed);
            case GEAR_GALLERY, "gear-duelist", "gear-arcanist":
                return buildWorkshop(desc, seed);
            case RANGED_GALLERY:
                return buildRangedGallery(desc, seed);
            case FUSION_TABLE:
                return buildFusionTable(desc, seed);
            case MERCHANT_STALL:
                return buildMerchantStall(desc, seed);
            case ROOTBOUND_GROVE, TREANT_ARENA:
                return buildGroveTrial(desc, seed);
            case WARDEN_ARENA, DRAGON_ARENA:
                return buildBossArena(desc, seed);
            case INVENTORY_CAPACITY:
                return buildInventoryCapacity(desc,seed);
            case TACTICAL_LOADOUT:
                return buildTacticalLoadout(desc, seed);
            case REWARD_RARITIES_QUEUE:
                return buildRewardRaritiesQueueScenario(desc, seed);
            case CHESTS_THREE_TYPES:
                return buildThreeChestTypesScenario(desc, seed);
            case DUPLICATE_SURGE:
                return buildDuplicateSurgeScenario(desc, seed);
            case PURSUIT_AND_GUARD:
                return buildPursuitAndGuardScenario(desc, seed);
            case OPTIONAL_RISK_ROOMS:
                return buildOptionalRiskRoomsScenario(desc, seed);
            case MAP_SMALL:
                return buildSeededSizeScenario(desc, seed, DungeonSizePreset.SMALL);
            case MAP_MEDIUM:
                return buildSeededSizeScenario(desc, seed, DungeonSizePreset.MEDIUM);
            case MAP_LARGE:
                return buildSeededSizeScenario(desc, seed, DungeonSizePreset.LARGE);
            default:
                throw new IllegalArgumentException("Unhandled scenario: " + desc.getId());
        }
    }

    public static String formatScenarioList() {
        StringBuilder sb = new StringBuilder();
        sb.append("Available deterministic review scenarios (--scenario <id>):\n");
        for (ScenarioDescriptor desc : DESCRIPTORS) {
            sb.append(String.format("  %-24s  %s (default seed %s)%n",
                    desc.getId(), desc.getTitle(), SeedCode.encode(desc.getDefaultSeed())));
            sb.append("      ").append(desc.getSummary()).append('\n');
        }
        return sb.toString();
    }

    // =========================================================================
    // Scenario Builders (authoritative Game/Reward/AI rules, zero invented pool)
    // =========================================================================

    private static Game buildRevolverRange(ScenarioDescriptor desc, long seed) {
        String[] rows = {
                "#################",
                "#...............#",
                "#........##.....#",
                "#...............#",
                "#........##.....#",
                "#...............#",
                "#################"
        };
        List<Enemy> targets = List.of(
                new Enemy("range_front", 4, 3, "Front Guard", 24, 3, 0, 0, GuardBehavior.INSTANCE),
                new Enemy("range_rear", 6, 3, "Rear Guard", 24, 3, 0, 0, GuardBehavior.INSTANCE),
                new Enemy("range_left", 4, 2, "Left Guard", 14, 3, 0, 0, GuardBehavior.INSTANCE),
                new Enemy("range_right", 4, 4, "Right Guard", 14, 3, 0, 0, GuardBehavior.INSTANCE),
                new Enemy("range_far", 14, 1, "Far Guard", 16, 4, 0, 0, GuardBehavior.INSTANCE)
        );
        Item[][] supplies = new Item[rows.length][rows[0].length()];
        supplies[1][1] = new Ammunition(Ammunition.Family.ROUND, Ammunition.Effect.STANDARD, 5);
        supplies[5][1] = new Ammunition(Ammunition.Family.ROUND, Ammunition.Effect.PIERCING, 3);
        supplies[4][1] = new Potion(RewardRarity.NORMAL);
        DungeonMap map = DungeonMap.createScenarioMap(rows, 2, 3, Direction.EAST, 15, 5,
                supplies, List.of(), targets, List.of());
        return Game.createPlayableScenario(desc.getId(), desc.getTitle(), seed, null, map, true,
                2, 3, Direction.EAST, RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT,
                SkillCatalog.DEFAULT_REGISTRY, EnemyAiConfig.DEFAULT, game -> {
                    var player = game.getPlayer();
                    player.increaseMaxHp(36);
                    player.heal(36);
                    player.equipWeapon((Weapon) EquipmentCatalog.REVOLVER.createItem(RewardRarity.NORMAL));
                    for (Ammunition.Effect effect : Ammunition.Effect.values()) {
                        player.addItem(new Ammunition(Ammunition.Family.ROUND, effect));
                        player.addItem(new Ammunition(Ammunition.Family.DART, effect));
                    }
                });
    }

    private static Game buildRifleRange(ScenarioDescriptor desc, long seed) {
        String[] rows = {
                "#######################",
                "#.....................#",
                "#..............###....#",
                "#.....................#",
                "#.....................#",
                "#.....................#",
                "#.....................#",
                "#.....................#",
                "#######################"
        };
        List<Enemy> targets = List.of(
                new Enemy("rifle_near", 9, 4, "Lead Guard", 24, 3, 0, 0, GuardBehavior.INSTANCE),
                new Enemy("rifle_edge", 12, 4, "Ten-Tile Guard", 28, 3, 0, 0, GuardBehavior.INSTANCE),
                new Enemy("rifle_beyond", 14, 4, "Far Target", 28, 3, 0, 0, GuardBehavior.INSTANCE),
                new Enemy("rifle_left", 10, 3, "North Guard", 20, 3, 0, 0, GuardBehavior.INSTANCE),
                new Enemy("rifle_right", 10, 5, "South Guard", 20, 3, 0, 0, GuardBehavior.INSTANCE),
                new Enemy("rifle_patrol", 20, 1, "Rear Patrol", 20, 4, 0, 0, GuardBehavior.INSTANCE)
        );
        DungeonMap map = DungeonMap.createScenarioMap(rows, 2, 4, Direction.EAST, 21, 7,
                null, List.of(), targets, List.of());
        return Game.createPlayableScenario(desc.getId(), desc.getTitle(), seed, null, map, true,
                2, 4, Direction.EAST, RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT,
                SkillCatalog.DEFAULT_REGISTRY, EnemyAiConfig.DEFAULT, game -> {
                    var player = game.getPlayer();
                    player.increaseMaxHp(36);
                    player.heal(36);
                    player.equipWeapon((Weapon) EquipmentCatalog.SNIPER_RIFLE.createItem(RewardRarity.NORMAL));
                    for (Ammunition.Effect effect : Ammunition.Effect.values()) {
                        player.addItem(new Ammunition(Ammunition.Family.ROUND, effect));
                        player.addItem(new Ammunition(Ammunition.Family.ROUND, effect));
                    }
                });
    }

    private static Game buildArcheryRange(ScenarioDescriptor desc, long seed) {
        String[] rows = {
                "#####################",
                "#...................#",
                "#..............###..#",
                "#...................#",
                "#...................#",
                "#...................#",
                "#...................#",
                "#...................#",
                "#####################"
        };
        List<Enemy> targets = List.of(
                new Enemy("archery_near", 7, 4, "5 Tiles", 20, 3, 0, 0, GuardBehavior.INSTANCE),
                new Enemy("archery_edge", 9, 4, "7 Tiles", 24, 3, 0, 0, GuardBehavior.INSTANCE),
                new Enemy("archery_far", 10, 4, "8 Tiles", 24, 3, 0, 0, GuardBehavior.INSTANCE),
                new Enemy("archery_left", 6, 3, "Left", 15, 3, 0, 0, GuardBehavior.INSTANCE),
                new Enemy("archery_right", 6, 5, "Right", 15, 3, 0, 0, GuardBehavior.INSTANCE),
                new Enemy("archery_patrol", 17, 1, "Rear Patrol", 20, 4, 0, 0, PursuerBehavior.INSTANCE)
        );
        DungeonMap map = DungeonMap.createScenarioMap(rows, 2, 4, Direction.EAST, 19, 7,
                null, List.of(), targets, List.of());
        return Game.createPlayableScenario(desc.getId(), desc.getTitle(), seed, null, map, true,
                2, 4, Direction.EAST, RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT,
                SkillCatalog.DEFAULT_REGISTRY, EnemyAiConfig.DEFAULT, game -> {
                    Player player = game.getPlayer();
                    player.increaseMaxHp(36);
                    player.heal(36);
                    Weapon bow = (Weapon) EquipmentCatalog.SHORT_BOW.createItem(RewardRarity.NORMAL);
                    player.addItem(bow);
                    player.equipWeapon(bow);
                    player.addItem(EquipmentCatalog.CROSSBOW.createItem(RewardRarity.NORMAL));
                    player.addItem(EquipmentCatalog.SCOUT_LEATHERS.createItem(RewardRarity.NORMAL));
                    player.addItem(EquipmentCatalog.BULWARK_MAIL.createItem(RewardRarity.NORMAL));
                    for (Ammunition.Effect effect : Ammunition.Effect.values()) {
                        player.addItem(new Ammunition(Ammunition.Family.ARROW, effect));
                        player.addItem(new Ammunition(Ammunition.Family.BOLT, effect));
                    }
                });
    }

    private static Game buildRangedGallery(ScenarioDescriptor desc, long seed) {
        String[] rows = {
                "#####################",
                "#...................#",
                "#...................#",
                "#...................#",
                "#...................#",
                "#...................#",
                "#...................#",
                "#...................#",
                "#...................#",
                "#...................#",
                "#...................#",
                "#...................#",
                "#####################"
        };
        int startX = 3, startY = 7;
        var front = new Enemy("gallery_front", 7, 7, "4 Tiles", 120, 0, 0, 0, GuardBehavior.INSTANCE);
        List<Enemy> targets = List.of(
                front,
                new Enemy("gallery_second", 8, 7, "5 Tiles", 120, 0, 0, 0, GuardBehavior.INSTANCE),
                new Enemy("gallery_left", 6, 6, "Scatter Left", 80, 0, 0, 0, GuardBehavior.INSTANCE),
                new Enemy("gallery_right", 6, 8, "Scatter Right", 80, 0, 0, 0, GuardBehavior.INSTANCE),
                new Enemy("gallery_seven", 10, 3, "7 Tiles", 120, 0, 0, 0, GuardBehavior.INSTANCE),
                new Enemy("gallery_ten", 13, 11, "10 Tiles", 120, 0, 0, 0, GuardBehavior.INSTANCE)
        );
        Item[][] supplies = new Item[rows.length][rows[0].length()];
        supplies[startY][startX - 1] = new Ammunition(Ammunition.Family.ROUND, Ammunition.Effect.STANDARD, 5);
        supplies[startY - 1][startX - 1] = new Ammunition(Ammunition.Family.ARROW, Ammunition.Effect.STANDARD, 5);
        supplies[startY + 1][startX - 1] = new Ammunition(Ammunition.Family.BOLT, Ammunition.Effect.STANDARD, 5);
        supplies[startY + 2][startX - 1] = new Ammunition(Ammunition.Family.DART, Ammunition.Effect.STANDARD, 5);
        DungeonMap map = DungeonMap.createScenarioMap(rows, startX, startY, Direction.EAST, 19, 11,
                supplies, List.of(), targets, List.of());
        return Game.createPlayableScenario(desc.getId(), desc.getTitle(), seed, null, map, true,
                startX, startY, Direction.EAST, RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT,
                SkillCatalog.DEFAULT_REGISTRY, EnemyAiConfig.DEFAULT, game -> {
                    Player player = game.getPlayer();
                    player.increaseInventoryCapacity(InventoryPolicy.Category.WEAPON, 1);
                    player.equipWeapon((Weapon) EquipmentCatalog.REVOLVER.createItem(RewardRarity.NORMAL));
                    for (ItemDefinition definition : List.of(EquipmentCatalog.SNIPER_RIFLE,
                            EquipmentCatalog.SHORT_BOW, EquipmentCatalog.CROSSBOW)) {
                        player.addItem(definition.createItem(RewardRarity.NORMAL));
                    }
                    for (Ammunition.Family family : Ammunition.Family.values()) {
                        for (Ammunition.Effect effect : Ammunition.Effect.values()) {
                            player.addItem(new Ammunition(family, effect));
                        }
                    }
                    // Keep firing distances stable after a gunshot triggers the normal floor alarm.
                    game.getMap().getEnemies().forEach(enemy -> enemy.rootUntil(Integer.MAX_VALUE));
                });
    }

    private static Game buildInventoryCapacity(ScenarioDescriptor desc,long seed) {
        String[] rows={"#############","#...........#","#...........#","#...........#","#...........#","#...........#","#...........#","#...........#","#############"};
        Item[][] items=new Item[9][13];
        items[5][6]=EquipmentCatalog.AXE.createItem(RewardRarity.RARE);
        items[6][7]=new ManaPotion("Mana Potion",'?',12);
        items[6][5]=EquipmentCatalog.CLOTH.createItem(RewardRarity.EPIC);
        DungeonMap map=DungeonMap.createScenarioMap(rows,6,6,Direction.NORTH,11,7,items,List.of(),List.of(),
                List.of(new Chest("full_bag_gear",6,4,ChestType.EQUIPMENT),new Chest("capacity_status",10,5,ChestType.STATUS)));
        return Game.createPlayableScenario(desc.getId(),desc.getTitle(),seed,null,map,true,6,6,Direction.NORTH,
                RewardConfig.DEFAULT,RiskRewardConfig.DEFAULT,SkillCatalog.DEFAULT_REGISTRY,EnemyAiConfig.DEFAULT,game->{
                    Player p=game.getPlayer();p.increaseMaxMana(30);p.restoreMana(30);
                    Weapon spear=(Weapon)EquipmentCatalog.SPEAR.createItem(RewardRarity.NORMAL);p.addItem(spear);p.equipWeapon(spear);
                    Armor armor=(Armor)EquipmentCatalog.LEATHER_ARMOR.createItem(RewardRarity.NORMAL);p.addItem(armor);p.equipArmor(armor);
                    for(ItemDefinition d:List.of(EquipmentCatalog.IRON_SWORD, EquipmentCatalog.DAGGER, EquipmentCatalog.CLOTH, EquipmentCatalog.PLATE)) p.addItem(d.createItem(RewardRarity.NORMAL));
                    for (int n = 0; n < 3; n++) p.addItem(new Potion("Healing Potion", '!', 10));
                    p.addItem(new Antidote());
                    p.addItem(new Bomb());
                    for(int n=0;n<3;n++) p.unlockSkillSlot();
                    for(Skill skill:SkillCatalog.getAll()) p.acquireOrUpgradeSkillFromChest(skill,RewardRarity.NORMAL,skill.getAttackBonus());
                });
    }

    private static Game buildWorkshop(ScenarioDescriptor desc, long seed) {
        String[] rows = {
                "#####################", "#...................#", "#...................#",
                "#...................#", "#...................#", "#...................#",
                "#...................#", "#...................#", "#####################"
        };
        var hero = switch (desc.getId()) {
            case "gear-duelist" -> AdventurerClass.DUELIST;
            case "gear-arcanist" -> AdventurerClass.ARCANIST;
            default -> AdventurerClass.VANGUARD;
        };
        var guards = List.of(
                new Enemy("post", 7, 4, "Iron Guard", 48, 4, 0, 0, GuardBehavior.INSTANCE),
                new Enemy("ember", 7, 3, "Cinder Guard", 12, 3, 0, 0, GuardBehavior.INSTANCE),
                new Enemy("mark", 17, 4, "Ward Mage", 48, 3, 0, 0, RoleBehavior.MAGE));
        var map = DungeonMap.createScenarioMap(rows, 3, 4, Direction.EAST, 19, 6, null, List.of(), guards, List.of());
        map.setFusionTable(new FusionTable(3, 3));
        map.setMerchant(new Merchant(3, 5, List.of(new Accessory(Accessory.Kind.BELL, RewardRarity.RARE),
                new Potion(RewardRarity.NORMAL), new ManaPotion(RewardRarity.NORMAL))));
        return Game.createClassScenario(desc.getId(), desc.getTitle(), seed, map, hero, game -> {
            var p = game.getPlayer();
            p.allowInventoryGallery();
            p.addGold(40);
            for (var k : Accessory.Kind.values()) {
                var item = new Accessory(k, k == Accessory.Kind.EMBER ? RewardRarity.NORMAL
                        : RewardRarity.values()[k.ordinal() % 4]);
                p.addItem(item);
                boolean wear = switch (hero) {
                    case VANGUARD -> k == Accessory.Kind.BELL || k == Accessory.Kind.OATH
                            || k == Accessory.Kind.ANCHOR || k == Accessory.Kind.VOW;
                    case DUELIST -> k == Accessory.Kind.EMBER || k == Accessory.Kind.CINDER
                            || k == Accessory.Kind.SLIP || k == Accessory.Kind.ASH;
                    default -> k == Accessory.Kind.BRIAR || k == Accessory.Kind.PRISM
                            || k == Accessory.Kind.ROOT || k == Accessory.Kind.ECHO;
                };
                if (wear) p.wear(k.slot, item);
            }
            p.addItem(new Accessory(Accessory.Kind.EMBER, RewardRarity.NORMAL));
            p.unlockSkillSlot();
            p.acquireOrUpgradeSkillFromChest(SkillCatalog.FIRE_BOLT, RewardRarity.NORMAL, SkillCatalog.FIRE_BOLT.getAttackBonus());
            p.equipSkill(SkillCatalog.FIRE_BOLT, -1);
            p.heal(p.getMaxHp());
            p.restoreMana(p.getMaxMana());
            p.addItem(new Potion(RewardRarity.NORMAL));
        });
    }

    private static Game buildFusionTable(ScenarioDescriptor desc, long seed) {
        String[] rows = {
                "#############", "#...........#", "#...........#", "#...........#",
                "#...........#", "#...........#", "#...........#", "#...........#", "#############"
        };
        DungeonMap map = DungeonMap.createScenarioMap(rows, 6, 6, Direction.NORTH,
                11, 6, null, List.of(), List.of(), List.of());
        map.setFusionTable(new FusionTable(6, 5));
        return Game.createPlayableScenario(desc.getId(), desc.getTitle(), seed, null, map, false,
                map.getStartX(), map.getStartY(), map.getStartDirection(), RewardConfig.DEFAULT,
                RiskRewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY, EnemyAiConfig.DEFAULT, game -> {
                    Player player = game.getPlayer();
                    player.equipWeapon((Weapon) EquipmentCatalog.IRON_SWORD.createItem(RewardRarity.NORMAL, 1));
                    player.addItem(EquipmentCatalog.IRON_SWORD.createItem(RewardRarity.NORMAL, 3));
                    player.addItem(EquipmentCatalog.IRON_SWORD.createItem(RewardRarity.RARE, 2));
                    player.equipArmor((Armor) EquipmentCatalog.LEATHER_ARMOR.createItem(RewardRarity.RARE));
                    player.addItem(EquipmentCatalog.LEATHER_ARMOR.createItem(RewardRarity.RARE));
                    for (int i = 0; i < 2; i++) {
                        player.addItem(new Potion(RewardRarity.NORMAL));
                        player.addItem(new ManaPotion(RewardRarity.EPIC));
                    }
                });
    }

    private static Game buildMerchantStall(ScenarioDescriptor desc, long seed) {
        String[] rows = {
                "#############", "#...........#", "#...........#", "#...........#",
                "#...........#", "#...........#", "#...........#", "#...........#", "#############"
        };
        DungeonMap map = DungeonMap.createScenarioMap(rows, 6, 6, Direction.NORTH,
                11, 6, null, List.of(), List.of(), List.of());
        map.setMerchant(new Merchant(6, 5, List.of(
                EquipmentCatalog.DAGGER.createItem(RewardRarity.NORMAL),
                EquipmentCatalog.STAFF.createItem(RewardRarity.EPIC),
                EquipmentCatalog.CLOTH.createItem(RewardRarity.RARE),
                EquipmentCatalog.PLATE.createItem(RewardRarity.NORMAL),
                new Potion(RewardRarity.NORMAL), new ManaPotion(RewardRarity.LEGENDARY),
                new Antidote(RewardRarity.RARE)), new Ammunition(Ammunition.Family.ARROW, Ammunition.Effect.PIERCING), 3));
        return Game.createPlayableScenario(desc.getId(), desc.getTitle(), seed, null, map, false,
                map.getStartX(), map.getStartY(), map.getStartDirection(), RewardConfig.DEFAULT,
                RiskRewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY, EnemyAiConfig.DEFAULT, game -> {
                    Player player = game.getPlayer();
                    player.equipWeapon((Weapon) EquipmentCatalog.IRON_SWORD.createItem(RewardRarity.NORMAL));
                    player.addItem(EquipmentCatalog.LEATHER_ARMOR.createItem(RewardRarity.NORMAL));
                    player.addItem(new Bomb());
                    player.addGold(14);
                });
    }

    private static Game buildGroveTrial(ScenarioDescriptor desc, long seed) {
        var floors = new RunFloorFactory(new ProceduralDungeonGenerator());
        boolean treant = TREANT_ARENA.equals(desc.getId());
        DungeonMap map = floors.createFloor(seed, treant ? TreantArena.FLOOR : DungeonBiome.GROVE_FIRST_FLOOR, RewardConfig.DEFAULT);
        return Game.createPlayableScenario(desc.getId(), desc.getTitle(), seed, null, map, false,
                map.getStartX(), map.getStartY(), map.getStartDirection(), RewardConfig.DEFAULT,
                RiskRewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY, EnemyAiConfig.DEFAULT, game -> {
                    Player player = game.getPlayer();
                    player.increaseMaxHp(treant ? 33 : 24);
                    player.heal(player.getMaxHp());
                    player.increaseMaxMana(8);
                    player.restoreMana(8);
                    Weapon spear = (Weapon) EquipmentCatalog.SPEAR.createItem(RewardRarity.RARE, map.getItemLevel());
                    Armor armor = (Armor) EquipmentCatalog.LEATHER_ARMOR.createItem(RewardRarity.RARE, map.getItemLevel());
                    player.addItem(spear);
                    player.equipWeapon(spear);
                    player.addItem(armor);
                    player.equipArmor(armor);
                    player.addItem(new Potion(RewardRarity.RARE));
                    player.addItem(new Antidote());
                    if (treant) player.addItem(new Potion(RewardRarity.RARE));
                    player.acquireOrUpgradeSkillFromChest(SkillCatalog.PINNING_SHOT, RewardRarity.NORMAL,
                            SkillCatalog.PINNING_SHOT.getAttackBonus());
                    player.unlockSkillSlot();
                    player.acquireOrUpgradeSkillFromChest(SkillCatalog.SHOCKWAVE, RewardRarity.NORMAL,
                            SkillCatalog.SHOCKWAVE.getAttackBonus());
                    player.equipSkill(SkillCatalog.SHOCKWAVE, 1);
                    player.unlockSkillSlot();
                    player.acquireOrUpgradeSkillFromChest(SkillCatalog.GRAPPLING_VINE, RewardRarity.NORMAL,
                            SkillCatalog.GRAPPLING_VINE.getAttackBonus());
                    player.equipSkill(SkillCatalog.GRAPPLING_VINE, 2);
                    player.unlockSkillSlot();
                    player.acquireOrUpgradeSkillFromChest(SkillCatalog.SPORE_CLOUD, RewardRarity.NORMAL,
                            SkillCatalog.SPORE_CLOUD.getAttackBonus());
                    player.equipSkill(SkillCatalog.SPORE_CLOUD, 3);
                });
    }

    private static Game buildBossArena(ScenarioDescriptor desc, long seed) {
        RunFloorFactory floors = new RunFloorFactory(new ProceduralDungeonGenerator());
        DungeonMap map = DRAGON_ARENA.equals(desc.getId())
                ? floors.createDragonFloor(seed, 5, RewardConfig.DEFAULT)
                : floors.createWardenFloor(seed, 5, RewardConfig.DEFAULT);
        return Game.createPlayableScenario(desc.getId(), desc.getTitle(), seed, null, map, false,
                map.getStartX(), map.getStartY(), map.getStartDirection(), RewardConfig.DEFAULT,
                RiskRewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY, EnemyAiConfig.DEFAULT, game -> {
                    Player player = game.getPlayer();
                    Weapon spear = (Weapon) EquipmentCatalog.SPEAR.createItem(RewardRarity.NORMAL, map.getItemLevel());
                    Armor armor = (Armor) EquipmentCatalog.LEATHER_ARMOR.createItem(RewardRarity.NORMAL, map.getItemLevel());
                    player.addItem(spear);
                    player.equipWeapon(spear);
                    player.addItem(armor);
                    player.equipArmor(armor);
                    player.addItem(new Potion("Healing Potion", '!', 10));
                    player.addItem(new Potion("Healing Potion", '!', 10));
                    player.acquireOrUpgradeSkillFromChest(SkillCatalog.BRACE, RewardRarity.NORMAL, SkillCatalog.BRACE.getAttackBonus());
                });
    }

    private static Game buildTacticalLoadout(ScenarioDescriptor desc, long seed) {
        String[] rows = {"#############","#...........#","#...........#","#...........#","#...........#","#...........#","#...........#","#...........#","#############"};
        List<Enemy> enemies = List.of(
                new Enemy("review_archer", 6, 1, "Goblin Archer", 9, 4, 6, 1, RoleBehavior.ARCHER),
                new Enemy("review_brute", 10, 3, "Brute", 18, 7, 8, 1, RoleBehavior.BRUTE),
                new Enemy("review_venom", 2, 2, "Venom Crawler", 10, 3, 6, 1, RoleBehavior.VENOM),
                new Enemy("review_mage", 10, 1, "Ward Mage", 11, 6, 8, 1, RoleBehavior.MAGE));
        DungeonMap map = DungeonMap.createScenarioMap(rows, 6, 6, Direction.NORTH, 11, 7, null, List.of(), enemies, List.of());
        return Game.createPlayableScenario(desc.getId(), desc.getTitle(), seed, null, map, true, 6, 6, Direction.NORTH,
                RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY, EnemyAiConfig.DEFAULT, game -> {
                    Player p = game.getPlayer();
                    p.allowInventoryGallery();
                    p.increaseMaxHp(20); p.heal(20); p.increaseMaxMana(30); p.restoreMana(30);
                    for (Skill skill : SkillCatalog.getAll()) p.acquireOrUpgradeSkillFromChest(skill, RewardRarity.NORMAL, skill.getAttackBonus());
                    for (int i=0;i<3;i++) p.unlockSkillSlot();
                    p.equipSkill(SkillCatalog.CLEAVE,-1); p.equipSkill(SkillCatalog.BRACE,-1); p.equipSkill(SkillCatalog.FIRE_BOLT,-1);
                    for (ItemDefinition def : EquipmentCatalog.getAll()) p.addItem(def.createItem(RewardRarity.NORMAL));
                    p.addItem(new Potion("Healing Potion",'!',10)); p.addItem(new ManaPotion("Mana Potion",'?',8));
                    p.addItem(new Antidote()); p.addItem(new Bomb());
                    for(String key:List.of("copper","silver","iron")) p.addItem(new KeyItem(key+" Key",'k',key,key+" Door"));
                });
    }

    private static Game buildRewardRaritiesQueueScenario(ScenarioDescriptor desc, long seed) {
        String[] rows = {
                "###########",
                "#.........#",
                "#.........#",
                "#.........#",
                "#.........#",
                "#.........#",
                "###########"
        };
        Item[][] items = new Item[7][11];
        items[2][5] = new Weapon("Iron Sword", 'W', 5);
        items[2][7] = new Armor("Leather Armor", 'A', 2);
        items[4][8] = new Potion("Healing Potion", '!', 10);
        DungeonMap map = DungeonMap.createScenarioMap(
                rows, 5, 4, Direction.NORTH, 9, 1, items,
                List.of(),
                List.of(new Enemy("sc_gob_1", 2, 2, "Goblin 1", 12, 5, 5, 1, PursuerBehavior.INSTANCE)),
                List.of()
        );
        return Game.createPlayableScenario(
                desc.getId(), desc.getTitle(), seed,
                null, map, true, 5, 4, Direction.NORTH,
                RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT,
                SkillCatalog.DEFAULT_REGISTRY, EnemyAiConfig.DEFAULT,
                game -> {
                    // Prepare realistic mid-run HP/Mana so Heal/Mana previews are meaningful,
                    // then enqueue 2 authoritative level-up offers covering all 4 rarities.
                    Player p = game.getPlayer();
                    p.takeDamage(6);
                    p.spendMana(4);
                    p.gainExp(25); // Level 1 -> Level 3 (regular auto-growth + Surge offer)
                    RewardConfig cfg = game.getRewardConfig();
                    RewardOffer lv2Offer = new RewardOffer(
                            RewardSource.LEVEL_UP,
                            2,
                            "LEVEL 2 REWARD",
                            List.of(
                                    RewardCatalog.MAX_HP.createCard(RewardRarity.NORMAL, cfg),
                                    RewardCatalog.BASE_ATK.createCard(RewardRarity.RARE, cfg),
                                    RewardCatalog.BASE_DEF.createCard(RewardRarity.LEGENDARY, cfg)
                            )
                    );
                    RewardOffer lv3Offer = new RewardOffer(
                            RewardSource.LEVEL_UP,
                            3,
                            "LEVEL 3 REWARD",
                            List.of(
                                    RewardCatalog.HEAL_HP.createCard(RewardRarity.NORMAL, cfg),
                                    RewardCatalog.BASE_ATK.createCard(RewardRarity.EPIC, cfg),
                                    RewardCatalog.EXP_BONUS.createCard(RewardRarity.RARE, cfg)
                            )
                    );
                    game.enqueueScenarioRewardOffer(lv2Offer);
                    game.enqueueScenarioRewardOffer(lv3Offer);
                }
        );
    }

    private static Game buildThreeChestTypesScenario(ScenarioDescriptor desc, long seed) {
        String[] rows = {
                "#############",
                "#...........#",
                "#...........#",
                "#...........#",
                "#...........#",
                "#...........#",
                "#############"
        };
        Item[][] items = new Item[7][13];
        items[4][2] = new Potion("Healing Potion", '!', 10);
        items[4][10] = new ManaPotion("Mana Potion", 'M', 8);
        // Three unopened chests directly adjacent/nearby: straight ahead = Equipment, left = Status, right = Skill.
        // All three render identically while closed (zero category/rarity leak).
        List<Chest> chests = List.of(
                new Chest("sc_chest_equip", 6, 2, ChestType.EQUIPMENT),
                new Chest("sc_chest_status", 5, 3, ChestType.STATUS),
                new Chest("sc_chest_skill", 7, 3, ChestType.SKILL)
        );
        DungeonMap map = DungeonMap.createScenarioMap(
                rows, 6, 3, Direction.NORTH, 11, 1, items,
                List.of(),
                List.of(new Enemy("sc_chest_gob", 2, 1, "Goblin 1", 12, 5, 5, 1, PursuerBehavior.INSTANCE)),
                chests
        );
        return Game.createPlayableScenario(
                desc.getId(), desc.getTitle(), seed,
                null, map, true, 6, 3, Direction.NORTH,
                RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT,
                SkillCatalog.DEFAULT_REGISTRY, EnemyAiConfig.DEFAULT,
                game -> {
                    // Slight HP/Mana dent so Status chest heals can appear when rolled
                    game.getPlayer().takeDamage(4);
                    game.getPlayer().spendMana(3);
                }
        );
    }

    private static Game buildDuplicateSurgeScenario(ScenarioDescriptor desc, long seed) {
        String[] rows = {
                "###########",
                "#.........#",
                "#.........#",
                "#.........#",
                "#.........#",
                "#.........#",
                "###########"
        };
        Item[][] items = new Item[7][11];
        items[4][3] = new ManaPotion("Mana Potion", 'M', 8);
        List<Chest> chests = List.of(
                new Chest("sc_dup_skill_1", 5, 2, ChestType.SKILL),
                new Chest("sc_dup_skill_2", 7, 2, ChestType.SKILL)
        );
        DungeonMap map = DungeonMap.createScenarioMap(
                rows, 5, 3, Direction.NORTH, 9, 5, items,
                List.of(),
                List.of(new Enemy("sc_dup_gob", 2, 2, "Goblin 1", 12, 5, 5, 1, GuardBehavior.INSTANCE)),
                chests
        );
        return Game.createPlayableScenario(
                desc.getId(), desc.getTitle(), seed,
                null, map, true, 5, 3, Direction.NORTH,
                RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT,
                SURGE_REVIEW, EnemyAiConfig.DEFAULT,
                game -> {
                    Player p = game.getPlayer();
                    Weapon sword = new Weapon("Iron Sword", 'W', 5);
                    Armor armor = new Armor("Leather Armor", 'A', 2);
                    p.addItem(sword);
                    p.addItem(armor);
                    p.equipWeapon(sword);
                    p.equipArmor(armor);
                    // Reach Level 2 & learn Surge via authoritative regular WP path (Rank 1, +5 ATK)
                    p.gainExp(10);
                    p.addWishdomPoints(2); // 1 from Level 2 + 2 = 3 WP
                    p.learnSkill(SkillCatalog.SURGE);
                }
        );
    }

    private static Game buildPursuitAndGuardScenario(ScenarioDescriptor desc, long seed) {
        // Long hall + escape loop (exceeds leash 6) + locked Silver Door guarded by stationary Guard Goblin
        String[] rows = {
                "#################",
                "#...............#",
                "#.#####.#####.###",
                "#.#####.#####.###",
                "#.#####.#####.###",
                "#...............#",
                "#.##########.####",
                "#.........#.....#",
                "#.........#.....#",
                "#################"
        };
        Item[][] items = new Item[10][17];
        items[8][2] = new KeyItem("Silver Key", 'l', "silver", "Silver Door");
        items[7][3] = new Potion("Healing Potion", '!', 10);
        items[5][2] = new Potion("Healing Potion", '!', 10);
        List<Door> doors = List.of(
                new Door(12, 6, "Silver Door", 'L', "silver")
        );
        List<Enemy> enemies = List.of(
                // Pursuer Goblin in upper corridor: spots player at distance 4, pursues up to leash 6, winds up before strike
                new Enemy("sc_pursuer_1", 7, 1, "Goblin 1", 12, 5, 5, 1, PursuerBehavior.INSTANCE),
                // Stationary Guard directly behind Silver Door at (12,7): NEVER translates from post
                new Enemy("sc_guard_silver", 12, 7, "Goblin 4", 12, 5, 5, 1, GuardBehavior.INSTANCE)
        );
        DungeonMap map = DungeonMap.createScenarioMap(
                rows, 3, 1, Direction.EAST, 15, 8, items,
                doors, enemies, List.of()
        );
        return Game.createPlayableScenario(
                desc.getId(), desc.getTitle(), seed,
                null, map, true, 3, 1, Direction.EAST,
                RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT,
                SkillCatalog.DEFAULT_REGISTRY, EnemyAiConfig.DEFAULT,
                game -> {
                    Player p = game.getPlayer();
                    Weapon sword = new Weapon("Iron Sword", 'W', 5);
                    Armor armor = new Armor("Leather Armor", 'A', 2);
                    p.addItem(sword);
                    p.addItem(armor);
                    p.equipWeapon(sword);
                    p.equipArmor(armor);
                }
        );
    }

    private static Game buildOptionalRiskRoomsScenario(ScenarioDescriptor desc, long seed) {
        String[] rows = {
                "###############",
                "#......#......#",
                "#......#......#",
                "#.............#",
                "#......#......#",
                "#......#......#",
                "#......#......#",
                "###############"
        };
        Item[][] items = new Item[8][15];
        items[5][2] = new Potion("Healing Potion", '!', 10);
        items[5][4] = new ManaPotion("Mana Potion", 'M', 8);

        Enemy elite = Enemy.createEliteGoblin("sc_elite_1", 11, 3, "Elite Goblin", RiskRewardConfig.DEFAULT);
        List<Chest> chests = List.of(
                Chest.createCursed("sc_cursed_hp", 4, 2, ChestType.EQUIPMENT,
                        new CurseSpec(CurseCostType.HP, RiskRewardConfig.DEFAULT.getCurseHpCost())),
                Chest.createCursed("sc_cursed_mana", 2, 3, ChestType.SKILL,
                        new CurseSpec(CurseCostType.MANA, RiskRewardConfig.DEFAULT.getCurseManaCost())),
                Chest.createEliteGuarded("sc_elite_chest", 13, 3, ChestType.STATUS, elite.getId()),
                new Chest("sc_ordinary_chest", 4, 5, ChestType.STATUS)
        );
        DungeonMap map = DungeonMap.createScenarioMap(
                rows, 4, 3, Direction.NORTH, 13, 6, items,
                List.of(),
                List.of(elite),
                chests
        );
        return Game.createPlayableScenario(
                desc.getId(), desc.getTitle(), seed,
                null, map, true, 4, 3, Direction.NORTH,
                RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT,
                SkillCatalog.DEFAULT_REGISTRY, EnemyAiConfig.DEFAULT,
                game -> {
                    Player p = game.getPlayer();
                    Weapon sword = new Weapon("Iron Sword", 'W', 5);
                    Armor armor = new Armor("Leather Armor", 'A', 2);
                    p.addItem(sword);
                    p.addItem(armor);
                    p.equipWeapon(sword);
                    p.equipArmor(armor);
                    p.addItem(new Potion("Healing Potion", '!', 10));
                }
        );
    }

    private static Game buildSeededSizeScenario(ScenarioDescriptor desc, long seed, DungeonSizePreset preset) {
        DungeonGenerationConfig genConfig = DungeonGenerationConfig.forSizePreset(preset);
        return Game.createPlayableScenario(
                desc.getId(), desc.getTitle(), seed,
                (s, c) -> new ProceduralDungeonGenerator(genConfig, EnemyAiConfig.DEFAULT, RiskRewardConfig.DEFAULT).createMap(s, c),
                null, false, 0, 0, Direction.NORTH,
                RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT,
                SURGE_REVIEW, EnemyAiConfig.DEFAULT,
                null
        );
    }
}

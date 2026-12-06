import dungeon.Main;
import dungeon.cli.RenderSize;
import dungeon.cli.Renderer;
import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyAiConfig;
import dungeon.enemy.EnemyPathfinder;
import dungeon.enemy.GuardBehavior;
import dungeon.enemy.PursuerBehavior;
import dungeon.game.Game;
import dungeon.game.GameMode;
import dungeon.game.Player;
import dungeon.item.Armor;
import dungeon.item.Item;
import dungeon.item.KeyItem;
import dungeon.item.ManaPotion;
import dungeon.item.Potion;
import dungeon.item.Weapon;
import dungeon.reward.RewardCard;
import dungeon.reward.RewardConfig;
import dungeon.reward.RewardOffer;
import dungeon.reward.RiskRewardConfig;
import dungeon.reward.StatusRewardCard;
import dungeon.reward.StatusStatType;
import dungeon.skill.SkillCatalog;
import dungeon.swing.GameController;
import dungeon.swing.GamePanel;
import dungeon.swing.MessageFeed;
import dungeon.swing.OverlayMode;
import dungeon.swing.SwingMain;
import dungeon.world.Chest;
import dungeon.world.ChestType;
import dungeon.world.Direction;
import dungeon.world.Door;
import dungeon.world.DungeonGenerationConfig;
import dungeon.world.DungeonMap;
import dungeon.world.DungeonSizePreset;
import dungeon.world.DungeonValidationResult;
import dungeon.world.DungeonValidator;
import dungeon.world.FixedFloor1MapFactory;
import dungeon.world.ProceduralDungeonGenerator;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

/**
 * Headless Phase 5 verification suite covering:
 * - Production random defaults (varying layouts & map sizes), explicit seed replay vs fresh random Restart,
 *   and custom scenario reset independence audit (no mutable map reuse across resets)
 * - Fixed 1000-seed procedural corpus across Small (25x19), Medium (35x25), and Large (45x31) presets:
 *   closed/open door graph reachability, 3 progression stages with zero bypasses, safe spawn,
 *   dynamic Silver/Iron Guards, zero overlaps, chest non-blocking reachability, density scaling,
 *   same-seed determinism, RNG stream isolation, and layout diversity
 * - Bounded generator retries + validated playable fallback for all 3 sizes + actionable validator diagnostics
 * - Actual engine bot full-run playthroughs (normal move/turn/attack/equip/potion/reward commands only;
 *   zero teleporting/direct unlocks) across representative Small, Medium, and Large seeds
 * - Headless Swing UI & CLI renderer snapshots at all 3 map sizes (1024x720 & 1440x900) and CLI/Swing args
 */
public final class DungeonGenerationVerification {
    private static final int CORPUS_SEEDS = 1000;
    private static final int[] DX = {0, 1, 0, -1};
    private static final int[] DY = {-1, 0, 1, 0};
    private static final Direction[] DIRS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        Path previewDir = args.length > 0
                ? Path.of(args[0])
                : Path.of(System.getProperty("oop.projectRoot", "."), "build", "dungeon-gen-previews");
        Files.createDirectories(previewDir);

        SwingUtilities.invokeAndWait(() -> {
            try {
                verifyProductionRandomDefaultsAndResetAudit();
                List<Long>[] representativeSeeds = verifyFixedCorpus1000Seeds();
                verifyBoundedFallbackAndActionableValidatorViolations();
                verifyActualEngineBotFullRunsAcrossAllSizes(representativeSeeds);
                verifyUiAndCliRenderingAtAllSizesAndEntryPoints(representativeSeeds, previewDir);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });

        System.out.println("DungeonGenerationVerification: ALL " + passed
                + " headless checks passed. Previews -> " + previewDir);
    }

    // =========================================================================
    // 1. Production random defaults, explicit reset policy, and scenario reset audit
    // =========================================================================

    private static void verifyProductionRandomDefaultsAndResetAudit() {
        Set<Long> seeds = new HashSet<>();
        Set<String> dims = new HashSet<>();
        Set<String> layoutHashes = new HashSet<>();

        for (int i = 0; i < 18; i++) {
            Game g = new Game();
            DungeonMap m = g.getMap();
            assertFalse(m.isFixedFixture(), "Default production Game() must NOT use fixed 35x25 fixture");
            assertFalse(g.isReplaySeedOnReset(), "Default production Game() uses fresh random reset policy");
            seeds.add(g.getSeed());
            dims.add(m.getWidth() + "x" + m.getHeight());
            layoutHashes.add(wallFingerprint(m));
            dungeon.world.FloorValidator.requireValid(m, dungeon.world.FloorPlan.roll(g.getSeed(), 1));
            DungeonValidationResult vr = DungeonValidator.validate(new dungeon.world.ProceduralDungeonGenerator(DungeonGenerationConfig.DEFAULT).createMap(m.getSeed(), dungeon.reward.RewardConfig.DEFAULT), g.getAiConfig());
            assertTrue(vr.isValid(), "Default production Game() map valid: " + vr.formatSummary());
        }
        assertTrue(seeds.size() >= 15, "Production Game() produces fresh random seeds (unique=" + seeds.size() + ")");
        assertTrue(dims.equals(Set.of("17x13")), "Production F1 uses compact progressive size (dims=" + dims + ")");
        assertTrue(layoutHashes.size() >= 15, "Production Game() varies layout topology across runs");

        // Normal Restart on default production Game() makes a NEW random run
        Game prod = new Game();
        long seed1 = prod.getSeed();
        DungeonMap map1 = prod.getMap();
        prod.reset();
        assertTrue(prod.getSeed() != seed1, "Normal Restart on production Game() generates a fresh random seed");
        assertTrue(prod.getMap() != map1, "Normal Restart creates a brand-new DungeonMap instance");
        assertEquals(0, prod.getWorldTurn(), "Restart resets worldTurn to 0");
        assertEquals(prod.getMap().getStartX(), prod.getPlayer().getX(), "Restart places player at new map start X");
        assertEquals(prod.getMap().getStartY(), prod.getPlayer().getY(), "Restart places player at new map start Y");

        // Explicitly seeded run deliberately replays exact same seed & identical world on Restart
        Game seeded = new Game(4242L);
        assertTrue(seeded.isReplaySeedOnReset(), "Seeded Game(seed) enables deliberate seed replay on reset");
        String hashBefore = fullMapSnapshot(seeded.getMap());
        DungeonMap seededMap1 = seeded.getMap();
        seeded.handleCommand("A");
        seeded.handleCommand("D");
        seeded.reset();
        assertEquals(4242L, seeded.getSeed(), "Seeded reset replays exact same seed");
        assertTrue(seeded.getMap() != seededMap1, "Seeded reset still builds an independent DungeonMap instance");
        assertEquals(hashBefore, fullMapSnapshot(seeded.getMap()), "Seeded reset reproduces identical initial map");
        seeded.restartFreshRandom();
        assertTrue(seeded.getSeed() != 4242L, "restartFreshRandom() switches to a fresh random seed");

        // RESET AUDIT: Custom scenario Game MUST reconstruct an independent fresh DungeonMap on reset!
        String[] scenarioRows = {
                "###########",
                "#.........#",
                "#....#....#",
                "#.........#",
                "###########"
        };
        Item[][] items = new Item[5][11];
        items[1][3] = new Potion("Healing Potion", '!', 10);
        Door scDoor = new Door(5, 1, "Copper Door", 'K', "copper");
        Enemy scEnemy = new Enemy("sc_gob", 7, 1, "Goblin 1", 12, 5, 5, 1, PursuerBehavior.INSTANCE);
        Chest scChest = new Chest("sc_chest", 3, 3, ChestType.EQUIPMENT);
        DungeonMap scMap = DungeonMap.createScenarioMap(
                scenarioRows, 2, 1, Direction.EAST, 9, 3, items,
                List.of(scDoor), List.of(scEnemy), List.of(scChest));
        Game scGame = Game.createTestScenario(99L, scMap, 2, 1, Direction.EAST,
                RewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY, EnemyAiConfig.DEFAULT);
        GamePanel scPanel = new GamePanel(new GameController(scGame));
        GameController scCtrl = scPanel.getController();

        // Mutate EVERY stateful component on the scenario map: item pickup, door unlock, chest open+claim, enemy damage/move
        scGame.getPlayer().addItem(new KeyItem("Copper Key", 'k', "copper", "Copper Door"));
        scGame.handleCommand("W"); // steps to (3,1), picks up Healing Potion!
        assertTrue(scMap.getFloorItemAt(3, 1) == null, "Potion picked up before scenario reset");
        scGame.handleCommand("W"); // steps to (4,1) facing Copper Door
        scGame.handleCommand("W"); // unlocks Copper Door at (5,1)!
        assertTrue(scDoor.isOpen(), "Scenario door unlocked before reset");
        scEnemy.takeDamage(12);
        scEnemy.claimReward();
        assertFalse(scEnemy.isAlive(), "Scenario enemy killed before reset");
        scGame.getPlayer().setPosition(2, 3);
        while (scGame.getPlayer().getDirection() != Direction.EAST) scGame.getPlayer().turnRight();
        scGame.handleCommand("W"); // opens chest at (3,3)
        scGame.handleCommand("1");
        scGame.handleCommand("2");
        scGame.handleCommand("3");
        scGame.handleCommand("1");
        scGame.handleCommand("CONFIRM");
        assertTrue(scChest.isClaimed(), "Scenario chest claimed before reset");
        scCtrl.completeAnimations();

        // Now reset via Swing GameController -> MUST reconstruct completely independent fresh map!
        scCtrl.restartGame();
        DungeonMap afterReset = scGame.getMap();
        assertTrue(afterReset != scMap, "CRITICAL AUDIT: Scenario reset must NOT reuse the same mutable DungeonMap");
        assertTrue(afterReset.getFloorItemAt(3, 1) instanceof Potion, "Scenario reset restores picked-up floor item");
        Door resetDoor = afterReset.getDoorAt(5, 1);
        assertTrue(resetDoor != null && !resetDoor.isOpen(), "Scenario reset restores door to locked state");
        Chest resetChest = afterReset.getChestAt(3, 3);
        assertTrue(resetChest != null && resetChest.isUnopened() && resetChest.getRevealedType() == null,
                "Scenario reset restores chest to UNOPENED state");
        Enemy resetEnemy = afterReset.getEnemyById("sc_gob");
        assertTrue(resetEnemy != null && resetEnemy.isAlive() && resetEnemy.getHp() == 12
                && resetEnemy.getX() == 7 && resetEnemy.getY() == 1
                && !resetEnemy.isRewardGranted() && !resetEnemy.isAlerted(),
                "Scenario reset restores enemy HP, spawn position, reward state, and IDLE AI");
        assertEquals(2, scGame.getPlayer().getX(), "Scenario reset restores start X");
        assertEquals(1, scGame.getPlayer().getY(), "Scenario reset restores start Y");
        assertEquals(Direction.EAST, scGame.getPlayer().getDirection(), "Scenario reset restores start facing");
        assertEquals(0, scGame.getWorldTurn(), "Scenario reset restores worldTurn=0");
    }

    // =========================================================================
    // 2. Fixed 1000-seed corpus covering all 3 sizes, invariants, scaling, determinism, diversity
    // =========================================================================

    @SuppressWarnings("unchecked")
    private static List<Long>[] verifyFixedCorpus1000Seeds() {
        ProceduralDungeonGenerator generator = new ProceduralDungeonGenerator(
                DungeonGenerationConfig.DEFAULT, EnemyAiConfig.DEFAULT);

        EnumMap<DungeonSizePreset, Integer> sizeCounts = new EnumMap<>(DungeonSizePreset.class);
        EnumMap<DungeonSizePreset, Long> sumArea = new EnumMap<>(DungeonSizePreset.class);
        EnumMap<DungeonSizePreset, Long> sumEnemies = new EnumMap<>(DungeonSizePreset.class);
        EnumMap<DungeonSizePreset, Long> sumChests = new EnumMap<>(DungeonSizePreset.class);
        EnumMap<DungeonSizePreset, Long> sumPotions = new EnumMap<>(DungeonSizePreset.class);
        EnumMap<DungeonSizePreset, Long> sumCriticalPath = new EnumMap<>(DungeonSizePreset.class);
        for (DungeonSizePreset p : DungeonSizePreset.values()) {
            sizeCounts.put(p, 0);
            sumArea.put(p, 0L);
            sumEnemies.put(p, 0L);
            sumChests.put(p, 0L);
            sumPotions.put(p, 0L);
            sumCriticalPath.put(p, 0L);
        }

        List<Long>[] representativeSeeds = new List[3];
        for (int i = 0; i < 3; i++) {
            representativeSeeds[i] = new ArrayList<>();
        }

        Set<String> uniqueWallLayouts = new HashSet<>();
        int fallbackCount = 0;

        for (long seed = 1L; seed <= CORPUS_SEEDS; seed++) {
            DungeonMap map = generator.createMap(seed, RewardConfig.DEFAULT);
            DungeonValidationResult res = DungeonValidator.validate(map, EnemyAiConfig.DEFAULT, DungeonGenerationConfig.DEFAULT);
            if (!res.isValid()) {
                throw new AssertionError("Seed " + seed + " (" + map.getSizeLabel() + ") failed validation: " + res.formatSummary());
            }

            DungeonSizePreset preset = map.getSizePreset();
            if (preset == null) {
                throw new AssertionError("Seed " + seed + " missing sizePreset");
            }
            if (map.getWidth() != preset.getWidth() || map.getHeight() != preset.getHeight()) {
                throw new AssertionError("Seed " + seed + " dimensions mismatch preset " + preset);
            }
            if (map.isFallbackUsed()) {
                fallbackCount++;
            }

            // Verify current item & enemy catalog purity (zero invented species/items; optional Elite Goblin variant allowed)
            RiskRewardConfig rc = RiskRewardConfig.DEFAULT;
            for (Enemy e : map.getEnemies()) {
                if (e.isElite()) {
                    if (!e.getName().contains("Goblin")
                            || e.getMaxHp() != rc.computeEliteHp(12)
                            || e.getAttack() != rc.computeEliteAttack(5)
                            || e.getExpReward() != rc.computeEliteExp(5)
                            || e.getWpReward() != rc.computeEliteWp(1)) {
                        throw new AssertionError("Unexpected elite enemy stats on seed " + seed + ": " + e.getName());
                    }
                } else if (!e.getName().startsWith("Goblin ") || e.getMaxHp() != 12 || e.getAttack() != 5) {
                    throw new AssertionError("Unexpected enemy type on seed " + seed + ": " + e.getName());
                }
            }
            for (int y = 0; y < map.getHeight(); y++) {
                for (int x = 0; x < map.getWidth(); x++) {
                    Item it = map.getFloorItemAt(x, y);
                    if (it != null) {
                        String n = it.getName();
                        boolean known = "Iron Sword".equals(n) || "Leather Armor".equals(n)
                                || "Healing Potion".equals(n)
                                || "Mana Potion".equals(n) || "Copper Key".equals(n)
                                || "Silver Key".equals(n) || "Iron Key".equals(n);
                        if (!known) {
                            throw new AssertionError("Invented floor item on seed " + seed + ": " + n);
                        }
                    }
                }
            }

            sizeCounts.put(preset, sizeCounts.get(preset) + 1);
            sumArea.put(preset, sumArea.get(preset) + res.getTraversableCells());
            sumEnemies.put(preset, sumEnemies.get(preset) + res.getEnemyCount());
            sumChests.put(preset, sumChests.get(preset) + res.getChestCount());
            sumPotions.put(preset, sumPotions.get(preset) + res.getHealingPotionCount());
            sumCriticalPath.put(preset, sumCriticalPath.get(preset) + res.getCriticalPathLength());
            uniqueWallLayouts.add(wallFingerprint(map));

            int idx = preset.ordinal();
            if (representativeSeeds[idx].size() < 10) {
                representativeSeeds[idx].add(seed);
            }
        }
        passed++; // 1000-seed corpus passed zero violations

        // Verify all 3 sizes appear with healthy distribution
        for (DungeonSizePreset p : DungeonSizePreset.values()) {
            int count = sizeCounts.get(p);
            assertTrue(count >= 150, p.getLabel() + " preset well represented in 1000-seed corpus (count=" + count + ")");
        }
        assertTrue(fallbackCount <= 5, "Primary procedural generator succeeds cleanly with minimal/zero fallbacks (fallbacks=" + fallbackCount + ")");
        assertTrue(uniqueWallLayouts.size() >= 950,
                "High topological layout diversity across 1000 seeds (unique=" + uniqueWallLayouts.size() + ")");

        // Verify scaling across Small < Medium < Large
        double avgAreaS = (double) sumArea.get(DungeonSizePreset.SMALL) / sizeCounts.get(DungeonSizePreset.SMALL);
        double avgAreaM = (double) sumArea.get(DungeonSizePreset.MEDIUM) / sizeCounts.get(DungeonSizePreset.MEDIUM);
        double avgAreaL = (double) sumArea.get(DungeonSizePreset.LARGE) / sizeCounts.get(DungeonSizePreset.LARGE);
        assertTrue(avgAreaS < avgAreaM && avgAreaM < avgAreaL,
                String.format(Locale.ROOT, "Traversable area scales S < M < L (%.1f < %.1f < %.1f)", avgAreaS, avgAreaM, avgAreaL));

        double avgEnS = (double) sumEnemies.get(DungeonSizePreset.SMALL) / sizeCounts.get(DungeonSizePreset.SMALL);
        double avgEnM = (double) sumEnemies.get(DungeonSizePreset.MEDIUM) / sizeCounts.get(DungeonSizePreset.MEDIUM);
        double avgEnL = (double) sumEnemies.get(DungeonSizePreset.LARGE) / sizeCounts.get(DungeonSizePreset.LARGE);
        assertTrue(avgEnS < avgEnM && avgEnM < avgEnL,
                String.format(Locale.ROOT, "Enemy density scales S < M < L (%.2f < %.2f < %.2f)", avgEnS, avgEnM, avgEnL));

        double avgChS = (double) sumChests.get(DungeonSizePreset.SMALL) / sizeCounts.get(DungeonSizePreset.SMALL);
        double avgChM = (double) sumChests.get(DungeonSizePreset.MEDIUM) / sizeCounts.get(DungeonSizePreset.MEDIUM);
        double avgChL = (double) sumChests.get(DungeonSizePreset.LARGE) / sizeCounts.get(DungeonSizePreset.LARGE);
        assertTrue(avgChS < avgChM && avgChM < avgChL,
                String.format(Locale.ROOT, "Chest count scales S < M < L (%.2f < %.2f < %.2f)", avgChS, avgChM, avgChL));

        double avgPotS = (double) sumPotions.get(DungeonSizePreset.SMALL) / sizeCounts.get(DungeonSizePreset.SMALL);
        double avgPotM = (double) sumPotions.get(DungeonSizePreset.MEDIUM) / sizeCounts.get(DungeonSizePreset.MEDIUM);
        double avgPotL = (double) sumPotions.get(DungeonSizePreset.LARGE) / sizeCounts.get(DungeonSizePreset.LARGE);
        assertTrue(avgPotS < avgPotM && avgPotM < avgPotL,
                String.format(Locale.ROOT, "Healing potion count scales S < M < L (%.2f < %.2f < %.2f)", avgPotS, avgPotM, avgPotL));

        double avgCritS = (double) sumCriticalPath.get(DungeonSizePreset.SMALL) / sizeCounts.get(DungeonSizePreset.SMALL);
        double avgCritM = (double) sumCriticalPath.get(DungeonSizePreset.MEDIUM) / sizeCounts.get(DungeonSizePreset.MEDIUM);
        double avgCritL = (double) sumCriticalPath.get(DungeonSizePreset.LARGE) / sizeCounts.get(DungeonSizePreset.LARGE);
        assertTrue(avgCritS < avgCritM && avgCritM < avgCritL,
                String.format(Locale.ROOT, "Critical path length scales S < M < L (%.1f < %.1f < %.1f)", avgCritS, avgCritM, avgCritL));

        // Same-seed determinism across 30 sampled seeds (10 Small, 10 Medium, 10 Large)
        for (int pIdx = 0; pIdx < 3; pIdx++) {
            for (long s : representativeSeeds[pIdx]) {
                DungeonMap a = generator.createMap(s, RewardConfig.DEFAULT);
                DungeonMap b = generator.createMap(s, RewardConfig.DEFAULT);
                assertEquals(fullMapSnapshot(a), fullMapSnapshot(b), "Same seed " + s + " produces byte-identical dungeon");
            }
        }

        // RNG stream separation: changing reward/chest-type weights NEVER changes topology or placement!
        EnumMap<ChestType, Integer> allEquipChests = new EnumMap<>(ChestType.class);
        allEquipChests.put(ChestType.EQUIPMENT, 100);
        allEquipChests.put(ChestType.STATUS, 0);
        allEquipChests.put(ChestType.SKILL, 0);
        RewardConfig altReward = new RewardConfig(1, 1, 1, 0, 0, 0, 3, 200,
                RewardConfig.defaultRarityWeights(), allEquipChests);
        long probeSeed = representativeSeeds[1].get(0);
        DungeonMap mDef = generator.createMap(probeSeed, RewardConfig.DEFAULT);
        DungeonMap mAlt = generator.createMap(probeSeed, altReward);
        assertEquals(fullMapSnapshot(mDef), fullMapSnapshot(mAlt),
                "Separate RNG streams: changing chest-type reward config does NOT alter topology/placement");

        return representativeSeeds;
    }

    // =========================================================================
    // 3. Bounded fallback & actionable validator diagnostics
    // =========================================================================

    private static void verifyBoundedFallbackAndActionableValidatorViolations() {
        // Explicit Fixed Floor 1 fixture also passes DungeonValidator cleanly!
        DungeonMap fixedMap = FixedFloor1MapFactory.INSTANCE.createMap(1L, RewardConfig.DEFAULT);
        DungeonValidationResult fixedRes = DungeonValidator.validate(fixedMap, EnemyAiConfig.DEFAULT);
        assertTrue(fixedRes.isValid(), "Explicit Fixed Floor 1 fixture passes DungeonValidator: " + fixedRes.formatSummary());

        // Bounded retries == 0 triggers validated playable fallback immediately for ALL 3 size presets
        for (DungeonSizePreset preset : DungeonSizePreset.values()) {
            DungeonGenerationConfig zeroRetry = DungeonGenerationConfig.forSizePreset(preset).withMaxRetries(0);
            ProceduralDungeonGenerator fbGen = new ProceduralDungeonGenerator(zeroRetry, EnemyAiConfig.DEFAULT);
            DungeonMap fb = fbGen.createMap(777L, RewardConfig.DEFAULT);
            assertTrue(fb.isFallbackUsed(), preset.getLabel() + " maxRetries=0 activates validated fallback");
            assertEquals(preset.getWidth(), fb.getWidth(), preset.getLabel() + " fallback width exact");
            assertEquals(preset.getHeight(), fb.getHeight(), preset.getLabel() + " fallback height exact");
            DungeonValidationResult fbRes = DungeonValidator.validate(fb, EnemyAiConfig.DEFAULT, zeroRetry);
            assertTrue(fbRes.isValid(), preset.getLabel() + " fallback passes all invariants: " + fbRes.formatSummary());
        }

        // Actionable validator diagnostics on deliberately broken maps:
        // Case 0: Undersized map (< 9x9) is explicitly rejected
        String[] tinyRows = {
                "#####",
                "#...#",
                "#####"
        };
        DungeonMap tinyMap = DungeonMap.createScenarioMap(
                tinyRows, 1, 1, Direction.EAST, 3, 1, null, List.of(), List.of(), List.of());
        DungeonValidationResult tinyRes = DungeonValidator.validate(tinyMap, EnemyAiConfig.DEFAULT);
        assertFalse(tinyRes.isValid(), "Undersized map fails validation");
        assertTrue(tinyRes.formatSummary().contains("Map dimensions too small"),
                "Validator reports undersized dimensions explicitly: " + tinyRes.formatSummary());

        // Case A (valid 11x9 size): Bypass corridor around Copper Door + missing guards + enemy adjacent to start
        String[] bypassRows = {
                "###########",
                "#....K....#",
                "#.........#", // open row bypasses Copper Door!
                "#....#....#",
                "#....L....#",
                "#....#....#",
                "#....M....#",
                "#.........#",
                "###########"
        };
        Item[][] bypassItems = new Item[9][11];
        bypassItems[1][2] = new KeyItem("Copper Key", 'k', "copper", "Copper Door");
        bypassItems[1][8] = new KeyItem("Silver Key", 'l', "silver", "Silver Door");
        bypassItems[4][8] = new KeyItem("Iron Key", 'm', "iron", "Iron Door");
        bypassItems[3][2] = new Weapon("Iron Sword", 'W', 5);
        bypassItems[5][2] = new Armor("Leather Armor", 'A', 2);
        bypassItems[6][2] = new Potion("Healing Potion", '!', 10);
        bypassItems[7][2] = new Potion("Healing Potion", '!', 10);
        DungeonMap brokenBypass = DungeonMap.createScenarioMap(
                bypassRows, 1, 1, Direction.EAST, 9, 7, bypassItems,
                List.of(
                        new Door(5, 1, "Copper Door", 'K', "copper"),
                        new Door(5, 4, "Silver Door", 'L', "silver"),
                        new Door(5, 6, "Iron Door", 'M', "iron")
                ),
                List.of(new Enemy("too_close", 2, 2, "Goblin 1", 12, 5, 5, 1, PursuerBehavior.INSTANCE)),
                List.of()
        );
        DungeonValidationResult brokenRes = DungeonValidator.validate(brokenBypass, EnemyAiConfig.DEFAULT);
        assertFalse(brokenRes.isValid(), "Broken bypass map fails validation");
        String summary = brokenRes.formatSummary();
        assertTrue(summary.contains("Bypass violation"), "Validator detects accidental door bypass: " + summary);
        assertTrue(summary.contains("dangerously close") || summary.contains("immediate detection LOS"),
                "Validator detects unsafe spawn proximity: " + summary);
        assertTrue(summary.contains("Silver Door") && summary.contains("Iron Door"),
                "Validator detects missing Silver/Iron Guards: " + summary);

        // Case B (valid 13x9 size): Chest blocking the only 1-tile corridor to Copper Key
        String[] blockedRows = {
                "#############",
                "#.....#.....#",
                "#.....K.....#",
                "##.####.....#",
                "#.....###L###",
                "#.....#.....#",
                "#.....#M#####",
                "#.....#.....#",
                "#############"
        };
        Item[][] blockedItems = new Item[9][13];
        blockedItems[1][3] = new Weapon("Iron Sword", 'W', 5);
        blockedItems[1][4] = new Armor("Leather Armor", 'A', 2);
        blockedItems[1][5] = new Potion("Healing Potion", '!', 10);
        blockedItems[6][2] = new KeyItem("Copper Key", 'k', "copper", "Copper Door");
        blockedItems[1][10] = new KeyItem("Silver Key", 'l', "silver", "Silver Door");
        blockedItems[1][11] = new Potion("Healing Potion", '!', 10);
        blockedItems[5][11] = new KeyItem("Iron Key", 'm', "iron", "Iron Door");
        List<Door> blockedDoors = List.of(
                new Door(6, 2, "Copper Door", 'K', "copper"),
                new Door(9, 4, "Silver Door", 'L', "silver"),
                new Door(7, 6, "Iron Door", 'M', "iron")
        );
        List<Enemy> blockedGuards = List.of(
                new Enemy("bg_silver", 9, 5, "Goblin 1", 12, 5, 5, 1, GuardBehavior.INSTANCE),
                new Enemy("bg_iron", 7, 7, "Goblin 2", 12, 5, 5, 1, GuardBehavior.INSTANCE)
        );
        // Control check: without the corridor-blocking chest, this 13x9 map passes every invariant cleanly
        DungeonMap unblockedControl = DungeonMap.createScenarioMap(
                blockedRows, 1, 1, Direction.EAST, 11, 7, blockedItems,
                blockedDoors, blockedGuards, List.of()
        );
        DungeonValidationResult controlRes = DungeonValidator.validate(unblockedControl, EnemyAiConfig.DEFAULT);
        assertTrue(controlRes.isValid(), "Unblocked 13x9 control fixture passes validation: " + controlRes.formatSummary());

        // Now place a chest directly in the 1-tile choke (2,3) -> must fail reachability for Copper Key!
        DungeonMap blockedMap = DungeonMap.createScenarioMap(
                blockedRows, 1, 1, Direction.EAST, 11, 7, blockedItems,
                List.of(
                        new Door(6, 2, "Copper Door", 'K', "copper"),
                        new Door(9, 4, "Silver Door", 'L', "silver"),
                        new Door(7, 6, "Iron Door", 'M', "iron")
                ),
                List.of(
                        new Enemy("bg_silver", 9, 5, "Goblin 1", 12, 5, 5, 1, GuardBehavior.INSTANCE),
                        new Enemy("bg_iron", 7, 7, "Goblin 2", 12, 5, 5, 1, GuardBehavior.INSTANCE)
                ),
                List.of(new Chest("blocker", 2, 3, ChestType.STATUS))
        );
        DungeonValidationResult blockedRes = DungeonValidator.validate(blockedMap, EnemyAiConfig.DEFAULT);
        assertFalse(blockedRes.isValid(), "Chest-blocked corridor map fails validation");
        String blockedSummary = blockedRes.formatSummary();
        assertTrue(blockedSummary.contains("Copper Key") && blockedSummary.contains("unreachable"),
                "Validator specifically catches chest blocking Copper Key corridor: " + blockedSummary);
    }

    // =========================================================================
    // 4. Actual Engine Bot Full-Run Playthroughs across Small, Medium, Large seeds
    // =========================================================================

    private static void verifyActualEngineBotFullRunsAcrossAllSizes(List<Long>[] representativeSeeds) {
        // Run actual engine bot on 3 SMALL + 3 MEDIUM + 3 LARGE seeds (9 full runs!) + 1 fallback run!
        for (int pIdx = 0; pIdx < 3; pIdx++) {
            DungeonSizePreset preset = DungeonSizePreset.values()[pIdx];
            for (int k = 0; k < 3; k++) {
                long seed = representativeSeeds[pIdx].get(k);
                Game game = TestFixtures.layoutFixture(seed, DungeonGenerationConfig.DEFAULT, true);
                assertEquals(preset, game.getMap().getSizePreset(), "Bot seed " + seed + " matches " + preset);
                runBotToVictory(game, preset.getLabel() + " seed=" + seed, 3000);
            }
        }

        // Also prove validated fallback for MEDIUM is genuinely winnable by the engine bot!
        Game fbGame = TestFixtures.layoutFixture(9001L,
                DungeonGenerationConfig.forSizePreset(DungeonSizePreset.MEDIUM).withMaxRetries(0), true);
        assertTrue(fbGame.getMap().isFallbackUsed(), "Fallback bot run uses validated fallback");
        runBotToVictory(fbGame, "Fallback Medium seed=9001", 3000);
    }

    /**
     * Drives {@link Game} purely through ordinary {@link Game#handleCommand(String)} inputs
     * (W, A, D, I, slot, 0, 1/2/3, SELECT, CONFIRM, CAST) with BFS navigation — zero teleporting,
     * zero direct unlocks, zero direct HP/damage cheats.
     */
    private static void runBotToVictory(Game game, String label, int maxCommands) {
        int steps = 0;
        int chestsClaimedBeforeRun = countClaimedChests(game.getMap());
        int rewardsClaimed = 0;
        while (game.isRunning() && !game.isWon() && !game.isGameOver() && steps < maxCommands) {
            steps++;
            GameMode mode = game.getMode();
            if (mode == GameMode.RISK_CONFIRM) {
                game.handleCommand("DECLINE");
                continue;
            }
            if (mode == GameMode.REWARD) {
                if (driveRewardChoice(game)) {
                    rewardsClaimed++;
                }
                continue;
            }
            if (mode == GameMode.INVENTORY) {
                game.handleCommand("0");
                continue;
            }
            if (mode == GameMode.MAP) {
                game.handleCommand("0");
                continue;
            }

            Player p = game.getPlayer();
            DungeonMap map = game.getMap();

            // 1. Equip better weapon / armor via normal Inventory commands
            int bestWeaponSlot = findBetterWeaponSlot(p);
            if (bestWeaponSlot > 0) {
                game.handleCommand("I");
                game.handleCommand(String.valueOf(bestWeaponSlot));
                game.handleCommand("0");
                steps += 2;
                continue;
            }
            int bestArmorSlot = findBetterArmorSlot(p);
            if (bestArmorSlot > 0) {
                game.handleCommand("I");
                game.handleCommand(String.valueOf(bestArmorSlot));
                game.handleCommand("0");
                steps += 2;
                continue;
            }

            // 2. Drink Healing Potion if HP is meaningfully below max (keeps comfortable safety margin!)
            int potionSlot = findHealingPotionSlot(p);
            if (potionSlot > 0 && (p.getHp() <= p.getMaxHp() - 9 || (p.getHp() <= 11 && map.hasLivingEnemyAdjacentTo(p.getX(), p.getY())))) {
                game.handleCommand("I");
                game.handleCommand(String.valueOf(potionSlot));
                game.handleCommand("0");
                steps += 2;
                continue;
            }

            // 3. Fight adjacent living enemies cleanly via normal turn + W commands (plus Surge if learned!)
            int fx = p.getX() + p.getDirection().getDx();
            int fy = p.getY() + p.getDirection().getDy();
            Enemy frontEnemy = map.getLivingEnemyAt(fx, fy);
            if (frontEnemy != null) {
                if (p.getPendingAttackBonus() == 0 && frontEnemy.getHp() >= 10
                        && p.hasLearnedSkill(SkillCatalog.SURGE) && p.getMana() >= SkillCatalog.SURGE.getManaCost()) {
                    game.handleCommand("CAST surge");
                } else {
                    game.handleCommand("W");
                }
                continue;
            }
            Direction adjEnemyDir = findAdjacentEnemyDirection(map, p.getX(), p.getY());
            if (adjEnemyDir != null) {
                turnToward(game, adjEnemyDir);
                continue;
            }

            // 4. Plan next navigation objective via BFS over currently traversable tiles
            boolean wantChest = (countClaimedChests(map) - chestsClaimedBeforeRun) < 1;
            int[] target = chooseNextBotTarget(map, p, wantChest);
            if (target == null) {
                throw new AssertionError("Bot had no reachable target on " + label + " at step " + steps
                        + " pos=(" + p.getX() + "," + p.getY() + ") doors=" + game.getUnlockedDoorOrder());
            }
            int tx = target[0];
            int ty = target[1];
            boolean interactAdjacent = target[2] == 1;

            if (interactAdjacent && EnemyPathfinder.manhattan(p.getX(), p.getY(), tx, ty) == 1) {
                Direction faceDir = directionToAdjacent(p.getX(), p.getY(), tx, ty);
                if (p.getDirection() == faceDir) {
                    game.handleCommand("W"); // unlocks door or opens chest
                } else {
                    turnToward(game, faceDir);
                }
                continue;
            }

            Direction nextStep = findFirstStepBfs(map, p.getX(), p.getY(), tx, ty, interactAdjacent);
            if (nextStep == null) {
                throw new AssertionError("Bot BFS failed to find path to (" + tx + "," + ty + ") on " + label
                        + " from (" + p.getX() + "," + p.getY() + ")");
            }
            if (p.getDirection() == nextStep) {
                game.handleCommand("W");
            } else {
                turnToward(game, nextStep);
            }
        }

        assertTrue(game.isWon(), "Bot must reach VICTORY on " + label + " (mode=" + game.getMode()
                + ", steps=" + steps + ", hp=" + game.getPlayer().getHp()
                + ", doors=" + game.getUnlockedDoorOrder() + ")");
        assertTrue(game.getPlayer().isAlive(), "Bot survived run on " + label);
        assertEquals(List.of("copper", "silver", "iron"), game.getUnlockedDoorOrder(),
                "Bot unlocked all 3 doors in exact Copper->Silver->Iron order on " + label);
        assertEquals(game.getMap().getStairsX(), game.getPlayer().getX(), "Bot reached stairs X on " + label);
        assertEquals(game.getMap().getStairsY(), game.getPlayer().getY(), "Bot reached stairs Y on " + label);
        assertTrue(rewardsClaimed >= 1, "Bot revealed and claimed at least one chest/level-up reward on " + label);
        assertTrue(game.getWorldTurn() > 0, "Bot advanced real world turns on " + label);
    }

    private static boolean driveRewardChoice(Game game) {
        RewardOffer offer = game.getActiveRewardOffer();
        if (offer == null) {
            return false;
        }
        for (int i = 0; i < offer.getCardCount(); i++) {
            if (!offer.isRevealed(i)) {
                game.handleCommand(String.valueOf(i + 1));
                return false;
            }
        }
        if (offer.getSelectedIndex() < 0) {
            Player p = game.getPlayer();
            int bestIdx = 0;
            int bestScore = Integer.MIN_VALUE;
            for (int i = 0; i < offer.getCardCount(); i++) {
                RewardCard card = offer.getRevealedCard(i);
                int score = card.getRarity().ordinal() * 10 + card.getMagnitude();
                if (card instanceof StatusRewardCard sc) {
                    if (sc.getStatType() == StatusStatType.HEAL_HP && p.getHp() < p.getMaxHp() - 4) {
                        score += 50;
                    } else if (sc.getStatType() == StatusStatType.BASE_DEF || sc.getStatType() == StatusStatType.BASE_ATK) {
                        score += 30;
                    } else if (sc.getStatType() == StatusStatType.MAX_HP) {
                        score += 20;
                    }
                }
                if (score > bestScore) {
                    bestScore = score;
                    bestIdx = i;
                }
            }
            game.handleCommand("SELECT " + (bestIdx + 1));
            return false;
        }
        game.handleCommand("CONFIRM");
        return true;
    }

    private static int[] chooseNextBotTarget(DungeonMap map, Player p, boolean wantChest) {
        int[][] dist = botBfsDistances(map, p.getX(), p.getY());

        // Priority 1: Pick up Iron Sword if unarmed
        if (p.getEquippedWeapon() == null) {
            int[] sw = findNearestReachableItem(map, dist, Weapon.class, null);
            if (sw != null) return new int[]{sw[0], sw[1], 0};
        }
        // Priority 2: Pick up Leather Armor if unarmored
        if (p.getEquippedArmor() == null) {
            int[] ar = findNearestReachableItem(map, dist, Armor.class, null);
            if (ar != null) return new int[]{ar[0], ar[1], 0};
        }
        // Priority 3: Grab reachable Healing Potions when carrying fewer than 2 (keeps resource buffer healthy)
        if (countHealingPotions(p) < 2) {
            int[] pot = findNearestReachableHealingPotion(map, dist);
            if (pot != null) return new int[]{pot[0], pot[1], 0};
        }
        // Priority 3.5: Open & claim at least one reachable world chest per run to exercise chest/reward flow
        if (wantChest) {
            int[] ch = findNearestReachableUnopenedChest(map, dist);
            if (ch != null) return new int[]{ch[0], ch[1], 1};
        }

        // Priority 4: Progression keys & doors in exact Copper -> Silver -> Iron order
        for (String keyType : new String[]{"copper", "silver", "iron"}) {
            Door door = map.getDoorByKeyType(keyType);
            if (door != null && !door.isOpen()) {
                if (p.countKeys(keyType) > 0) {
                    return new int[]{door.getX(), door.getY(), 1};
                }
                int[] keyPos = findNearestReachableItem(map, dist, KeyItem.class, keyType);
                if (keyPos != null) {
                    return new int[]{keyPos[0], keyPos[1], 0};
                }
            }
        }

        // Priority 5: Descend stairs!
        if (dist[map.getStairsY()][map.getStairsX()] >= 0) {
            return new int[]{map.getStairsX(), map.getStairsY(), 0};
        }
        return null;
    }

    private static int countClaimedChests(DungeonMap map) {
        int count = 0;
        for (Chest c : map.getChests()) {
            if (c.isClaimed()) {
                count++;
            }
        }
        return count;
    }

    private static int[] findNearestReachableUnopenedChest(DungeonMap map, int[][] dist) {
        int bestDist = Integer.MAX_VALUE;
        int[] best = null;
        for (Chest c : map.getChests()) {
            if (!c.isUnopened() || c.isCursed() || c.isEliteGuarded()) {
                continue;
            }
            for (int i = 0; i < 4; i++) {
                int ax = c.getX() + DX[i];
                int ay = c.getY() + DY[i];
                if (map.inBounds(ax, ay) && dist[ay][ax] >= 0 && dist[ay][ax] < bestDist) {
                    bestDist = dist[ay][ax];
                    best = new int[]{c.getX(), c.getY()};
                }
            }
        }
        return best;
    }

    private static int[][] botBfsDistances(DungeonMap map, int sx, int sy) {
        int h = map.getHeight();
        int w = map.getWidth();
        int[][] dist = new int[h][w];
        for (int[] row : dist) {
            Arrays.fill(row, -1);
        }
        ArrayDeque<int[]> q = new ArrayDeque<>();
        dist[sy][sx] = 0;
        q.addLast(new int[]{sx, sy});
        while (!q.isEmpty()) {
            int[] cur = q.pollFirst();
            int nd = dist[cur[1]][cur[0]] + 1;
            for (int i = 0; i < 4; i++) {
                int nx = cur[0] + DX[i];
                int ny = cur[1] + DY[i];
                if (!map.inBounds(nx, ny) || dist[ny][nx] >= 0 || map.isWall(nx, ny)) {
                    continue;
                }
                Door d = map.getDoorAt(nx, ny);
                if (d != null && !d.isOpen()) {
                    continue;
                }
                if (map.getChestAt(nx, ny) != null) {
                    continue;
                }
                dist[ny][nx] = nd;
                q.addLast(new int[]{nx, ny});
            }
        }
        return dist;
    }

    private static Direction findFirstStepBfs(DungeonMap map, int sx, int sy, int tx, int ty, boolean stopAdjacent) {
        int h = map.getHeight();
        int w = map.getWidth();
        boolean[][] vis = new boolean[h][w];
        vis[sy][sx] = true;
        record Node(int x, int y, Direction first) {}
        ArrayDeque<Node> q = new ArrayDeque<>();
        for (int i = 0; i < 4; i++) {
            int nx = sx + DX[i];
            int ny = sy + DY[i];
            if (!map.inBounds(nx, ny) || map.isWall(nx, ny) || map.getChestAt(nx, ny) != null) {
                continue;
            }
            Door d = map.getDoorAt(nx, ny);
            if (d != null && !d.isOpen()) {
                continue;
            }
            if ((nx == tx && ny == ty) || (stopAdjacent && EnemyPathfinder.manhattan(nx, ny, tx, ty) == 1)) {
                return DIRS[i];
            }
            vis[ny][nx] = true;
            q.addLast(new Node(nx, ny, DIRS[i]));
        }
        while (!q.isEmpty()) {
            Node n = q.pollFirst();
            for (int i = 0; i < 4; i++) {
                int nx = n.x + DX[i];
                int ny = n.y + DY[i];
                if (!map.inBounds(nx, ny) || vis[ny][nx] || map.isWall(nx, ny) || map.getChestAt(nx, ny) != null) {
                    continue;
                }
                Door d = map.getDoorAt(nx, ny);
                if (d != null && !d.isOpen()) {
                    continue;
                }
                if ((nx == tx && ny == ty) || (stopAdjacent && EnemyPathfinder.manhattan(nx, ny, tx, ty) == 1)) {
                    return n.first;
                }
                vis[ny][nx] = true;
                q.addLast(new Node(nx, ny, n.first));
            }
        }
        return null;
    }

    private static int[] findNearestReachableItem(DungeonMap map, int[][] dist, Class<?> itemClass, String keyTypeFilter) {
        int bestDist = Integer.MAX_VALUE;
        int[] best = null;
        for (int y = 0; y < map.getHeight(); y++) {
            for (int x = 0; x < map.getWidth(); x++) {
                if (dist[y][x] < 0 || dist[y][x] >= bestDist) {
                    continue;
                }
                Item it = map.getFloorItemAt(x, y);
                if (it != null && itemClass.isInstance(it)) {
                    if (keyTypeFilter != null && it instanceof KeyItem ki) {
                        if (!keyTypeFilter.equalsIgnoreCase(ki.getKeyType())) {
                            continue;
                        }
                    }
                    bestDist = dist[y][x];
                    best = new int[]{x, y};
                }
            }
        }
        return best;
    }

    private static int[] findNearestReachableHealingPotion(DungeonMap map, int[][] dist) {
        int bestDist = Integer.MAX_VALUE;
        int[] best = null;
        for (int y = 0; y < map.getHeight(); y++) {
            for (int x = 0; x < map.getWidth(); x++) {
                if (dist[y][x] < 0 || dist[y][x] >= bestDist) {
                    continue;
                }
                Item it = map.getFloorItemAt(x, y);
                if (it instanceof Potion && !(it instanceof ManaPotion)) {
                    bestDist = dist[y][x];
                    best = new int[]{x, y};
                }
            }
        }
        return best;
    }

    private static int findBetterWeaponSlot(Player p) {
        int currentAtk = p.getEquippedWeapon() != null ? p.getEquippedWeapon().getAttackBonus() : 0;
        List<Item> inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            if (inv.get(i) instanceof Weapon w && w.getAttackBonus() > currentAtk) {
                return i + 1;
            }
        }
        return -1;
    }

    private static int findBetterArmorSlot(Player p) {
        int currentDef = p.getEquippedArmor() != null ? p.getEquippedArmor().getDefenseBonus() : 0;
        List<Item> inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            if (inv.get(i) instanceof Armor a && a.getDefenseBonus() > currentDef) {
                return i + 1;
            }
        }
        return -1;
    }

    private static int findHealingPotionSlot(Player p) {
        List<Item> inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            if (inv.get(i) instanceof Potion && !(inv.get(i) instanceof ManaPotion)) {
                return i + 1;
            }
        }
        return -1;
    }

    private static int countHealingPotions(Player p) {
        int c = 0;
        for (Item it : p.getInventory()) {
            if (it instanceof Potion && !(it instanceof ManaPotion)) {
                c++;
            }
        }
        return c;
    }

    private static Direction findAdjacentEnemyDirection(DungeonMap map, int px, int py) {
        for (int i = 0; i < 4; i++) {
            if (map.getLivingEnemyAt(px + DX[i], py + DY[i]) != null) {
                return DIRS[i];
            }
        }
        return null;
    }

    private static Direction directionToAdjacent(int px, int py, int tx, int ty) {
        for (int i = 0; i < 4; i++) {
            if (px + DX[i] == tx && py + DY[i] == ty) {
                return DIRS[i];
            }
        }
        return Direction.NORTH;
    }

    private static void turnToward(Game game, Direction target) {
        Direction cur = game.getPlayer().getDirection();
        if (cur == target) {
            return;
        }
        if (cur.turnLeft() == target) {
            game.handleCommand("A");
        } else {
            game.handleCommand("D");
        }
    }

    // =========================================================================
    // 5. Headless Swing UI + CLI Renderers across all 3 map sizes + CLI/Swing args
    // =========================================================================

    private static void verifyUiAndCliRenderingAtAllSizesAndEntryPoints(
            List<Long>[] representativeSeeds, Path previewDir) throws Exception {
        // Verify SwingMain & CLI Main argument parsing cleanly
        Game swDefault = SwingMain.createGameFromArgs(new String[0]);
        assertTrue(swDefault != null && !swDefault.getMap().isFixedFixture(), "SwingMain default creates random non-fixed run");
        Game swSeeded = SwingMain.createGameFromArgs(new String[]{"--seed", "777", "--map-size", "large"});
        assertEquals(777L, swSeeded.getSeed(), "SwingMain --seed honored");
        assertEquals(45, swSeeded.getMap().getWidth(), "SwingMain --map-size large width=45");
        assertEquals(31, swSeeded.getMap().getHeight(), "SwingMain --map-size large height=31");
        Game swFixed = SwingMain.createGameFromArgs(new String[]{"--fixed-map"});
        assertTrue(swFixed.getMap().isFixedFixture(), "SwingMain --fixed-map creates fixed fixture");
        assertTrue(SwingMain.createGameFromArgs(new String[]{"--help"}) == null, "SwingMain --help returns null without opening UI");

        Game cliSmall = Main.createGame(123L, false, DungeonSizePreset.SMALL);
        assertEquals(25, cliSmall.getMap().getWidth(), "CLI Main small map width=25");
        assertEquals(19, cliSmall.getMap().getHeight(), "CLI Main small map height=19");
        Game cliFixed = Main.createGame(123L, true, null);
        assertTrue(cliFixed.getMap().isFixedFixture(), "CLI Main --fixed-map creates fixed fixture");

        // Render CLI frames across ALL 3 map sizes x ALL 3 RenderSizes x EXPLORE/MAP/INVENTORY/VICTORY
        Renderer cliRenderer = new Renderer();
        for (int pIdx = 0; pIdx < 3; pIdx++) {
            DungeonSizePreset preset = DungeonSizePreset.values()[pIdx];
            long seed = representativeSeeds[pIdx].get(0);
            Game cliGame = new Game(seed);
            for (RenderSize rs : RenderSize.values()) {
                assertCliFrameValid(cliRenderer.render(cliGame, rs), rs, preset.getLabel() + " EXPLORE");
                cliGame.handleCommand("M");
                assertCliFrameValid(cliRenderer.render(cliGame, rs), rs, preset.getLabel() + " MAP");
                cliGame.handleCommand("0");
                cliGame.handleCommand("I");
                assertCliFrameValid(cliRenderer.render(cliGame, rs), rs, preset.getLabel() + " INVENTORY");
                cliGame.handleCommand("0");
            }

            // Headless Swing UI snapshots (Explore + Minimal Map at 1024x720 & 1440x900)
            Game uiGame = new Game(seed);
            GamePanel panel = new GamePanel(new GameController(uiGame));
            GameController ctrl = panel.getController();

            // Verify seed recorded in Log/Journal (NOT added as extra HUD chrome)
            boolean seedInJournal = false;
            for (MessageFeed.Entry entry : ctrl.getMessageFeed().getJournalEntries()) {
                if (entry.text.contains("Seed: " + dungeon.world.SeedCode.encode(seed))) {
                    seedInJournal = true;
                    break;
                }
            }
            assertTrue(seedInJournal, preset.getLabel() + " records run seed in Log/Journal");

            // Walk a couple safe steps / turn so discovered geometry is rich on the Map snapshot
            uiGame.getMap().updateDiscovery(uiGame.getPlayer().getX(), uiGame.getPlayer().getY(), Direction.NORTH);
            uiGame.getMap().updateDiscovery(uiGame.getPlayer().getX(), uiGame.getPlayer().getY(), Direction.EAST);
            uiGame.getMap().updateDiscovery(uiGame.getPlayer().getX(), uiGame.getPlayer().getY(), Direction.SOUTH);
            uiGame.getMap().updateDiscovery(uiGame.getPlayer().getX(), uiGame.getPlayer().getY(), Direction.WEST);

            String tag = preset.getLabel().toLowerCase(Locale.ROOT) + "-" + preset.getDimensionsLabel();
            writePreview(panel, previewDir.resolve("0" + (pIdx * 2 + 1) + "-" + tag + "-explore-1440.png"), 1440, 900);
            BufferedImage exp1024 = renderPanel(panel, 1024, 720);
            assertTrue(countDistinctColors(exp1024) > 10, preset.getLabel() + " 1024x720 explore renders cleanly");

            ctrl.openMap();
            assertEquals(OverlayMode.MAP, ctrl.getOverlay(), preset.getLabel() + " opened Map overlay");
            BufferedImage map1024 = writePreview(panel, previewDir.resolve("0" + (pIdx * 2 + 2) + "-" + tag + "-map-1024.png"), 1024, 720);
            assertTrue(countDistinctColors(map1024) >= 4, preset.getLabel() + " 1024x720 Map overlay renders discovered geometry & player");
            if (preset == DungeonSizePreset.LARGE) {
                writePreview(panel, previewDir.resolve("07-" + tag + "-map-1440.png"), 1440, 900);
            }
            ctrl.closeOverlay();
        }

        // Export Victory run summary preview with seed & map dimensions on a real completed random run!
        long vicSeed = representativeSeeds[0].get(0);
        Game vicGame = TestFixtures.layoutFixture(vicSeed, DungeonGenerationConfig.DEFAULT, true);
        runBotToVictory(vicGame, "Victory preview Small seed=" + vicSeed, 2600);
        // Verify CLI Victory frame includes seed & dimensions
        String[] cliVicFrame = cliRenderer.render(vicGame, RenderSize.LARGE);
        assertCliFrameValid(cliVicFrame, RenderSize.LARGE, "CLI VICTORY");
        assertTrue(String.join("\n", cliVicFrame).contains("Seed: " + dungeon.world.SeedCode.encode(vicSeed)),
                "CLI Victory summary displays run seed");

        GamePanel vicPanel = new GamePanel(new GameController(vicGame));
        vicPanel.completeAnimations();
        assertEquals(OverlayMode.VICTORY, vicPanel.getController().getOverlay(), "Swing shows VICTORY summary overlay");
        writePreview(vicPanel, previewDir.resolve("08-victory-summary-seed-1440.png"), 1440, 900);
        BufferedImage vic1024 = renderPanel(vicPanel, 1024, 720);
        assertTrue(countDistinctColors(vic1024) > 10, "Victory summary renders cleanly at 1024x720");
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private static void assertCliFrameValid(String[] frame, RenderSize size, String ctx) {
        assertEquals(size.getRows(), frame.length, ctx + " " + size.getLabel() + " row count");
        for (int r = 0; r < frame.length; r++) {
            if (frame[r].length() != size.getCols()) {
                throw new AssertionError(ctx + " " + size.getLabel() + " row " + r
                        + " width mismatch: expected=" + size.getCols() + ", actual=" + frame[r].length());
            }
        }
        passed++;
    }

    private static String wallFingerprint(DungeonMap map) {
        StringBuilder sb = new StringBuilder(map.getWidth() * map.getHeight() + 16);
        sb.append(map.getWidth()).append('x').append(map.getHeight()).append(':');
        for (int y = 0; y < map.getHeight(); y++) {
            for (int x = 0; x < map.getWidth(); x++) {
                sb.append(map.isWall(x, y) ? '#' : '.');
            }
        }
        return sb.toString();
    }

    private static String fullMapSnapshot(DungeonMap map) {
        StringBuilder sb = new StringBuilder(wallFingerprint(map));
        sb.append("|S=").append(map.getStartX()).append(',').append(map.getStartY()).append(',').append(map.getStartDirection());
        sb.append("|G=").append(map.getStairsX()).append(',').append(map.getStairsY());
        for (Door d : map.getDoors()) {
            sb.append("|D=").append(d.getRequiredKeyType()).append('@').append(d.getX()).append(',').append(d.getY());
        }
        for (Enemy e : map.getEnemies()) {
            sb.append("|E=").append(e.getId()).append(':').append(e.isGuard() ? 'G' : (e.isElite() ? 'X' : 'P'))
                    .append('@').append(e.getX()).append(',').append(e.getY());
        }
        for (Chest c : map.getChests()) {
            sb.append("|C=").append(c.getId()).append(':').append(c.getRiskType().name())
                    .append('@').append(c.getX()).append(',').append(c.getY());
        }
        for (int y = 0; y < map.getHeight(); y++) {
            for (int x = 0; x < map.getWidth(); x++) {
                Item it = map.getFloorItemAt(x, y);
                if (it != null) {
                    sb.append("|I=").append(it.getName()).append('@').append(x).append(',').append(y);
                }
            }
        }
        return sb.toString();
    }

    private static BufferedImage renderPanel(GamePanel panel, int w, int h) {
        panel.setSize(w, h);
        panel.doLayout();
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        try {
            panel.printAll(g2);
        } finally {
            g2.dispose();
        }
        return img;
    }

    private static BufferedImage writePreview(GamePanel panel, Path outFile, int w, int h) throws Exception {
        BufferedImage img = renderPanel(panel, w, h);
        ImageIO.write(img, "png", outFile.toFile());
        assertTrue(Files.exists(outFile) && Files.size(outFile) > 512, "Exported preview PNG: " + outFile.getFileName());
        return img;
    }

    private static int countDistinctColors(BufferedImage img) {
        Set<Integer> colors = new HashSet<>();
        int stepX = Math.max(1, img.getWidth() / 160);
        int stepY = Math.max(1, img.getHeight() / 120);
        for (int y = 0; y < img.getHeight(); y += stepY) {
            for (int x = 0; x < img.getWidth(); x += stepX) {
                colors.add(img.getRGB(x, y));
            }
        }
        return colors.size();
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError("FAILED: " + msg);
        }
        passed++;
    }

    private static void assertFalse(boolean cond, String msg) {
        if (cond) {
            throw new AssertionError("FAILED: " + msg);
        }
        passed++;
    }

    private static void assertEquals(Object expected, Object actual, String msg) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("FAILED: " + msg + " (expected=" + expected + ", actual=" + actual + ")");
        }
        passed++;
    }
}

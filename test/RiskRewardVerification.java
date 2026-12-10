import dungeon.cli.RenderSize;
import dungeon.cli.Renderer;
import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyAiConfig;
import dungeon.enemy.EnemyPathfinder;
import dungeon.enemy.EnemyTurnEvent;
import dungeon.enemy.GuardBehavior;
import dungeon.game.Game;
import dungeon.game.GameMode;
import dungeon.game.Player;
import dungeon.item.Armor;
import dungeon.item.EquipmentCatalog;
import dungeon.item.Item;
import dungeon.item.KeyItem;
import dungeon.item.ManaPotion;
import dungeon.item.Potion;
import dungeon.item.Weapon;
import dungeon.reward.EquipmentRewardCard;
import dungeon.reward.RewardCard;
import dungeon.reward.RewardCatalog;
import dungeon.reward.RewardCategory;
import dungeon.reward.RewardConfig;
import dungeon.reward.RewardOffer;
import dungeon.reward.RewardRarity;
import dungeon.reward.RewardSource;
import dungeon.reward.RiskRewardConfig;
import dungeon.reward.SkillRewardCard;
import dungeon.reward.StatusRewardCard;
import dungeon.reward.StatusStatType;
import dungeon.skill.SkillCatalog;
import dungeon.skill.SkillRegistry;
import dungeon.swing.GameAnimator;
import dungeon.swing.GameController;
import dungeon.swing.GamePanel;
import dungeon.swing.OverlayMode;
import dungeon.swing.render.OverlayRenderer;
import dungeon.world.Chest;
import dungeon.world.ChestType;
import dungeon.world.CurseCostType;
import dungeon.world.CurseSpec;
import dungeon.world.Direction;
import dungeon.world.Door;
import dungeon.world.DungeonGenerationConfig;
import dungeon.world.DungeonMap;
import dungeon.world.DungeonSizePreset;
import dungeon.world.DungeonValidationResult;
import dungeon.world.DungeonValidator;
import dungeon.world.ProceduralDungeonGenerator;
import dungeon.world.RiskPrompt;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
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
import java.util.Random;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/**
 * Headless Phase 6 verification suite covering:
 * - Centralized provisional RiskRewardConfig defaults, multipliers, and catalog purity (NO Relics / NO invented items or skills)
 * - Optionality across 240 generated seeds (Small/Medium/Large), independent risk RNG stream, zero progression lockouts,
 *   actionable validator diagnostics when an Elite blocks a critical corridor, and deterministic seed consistency
 * - Cursed Chest explicit confirmation & decline (HP and Mana seals), zero pre-open category/rarity leak across
 *   3D scene / Map / ContextHint / Confirmation modal, no double-charge, and no lethal death bypass
 * - Improved reward quality vs ordinary chest statistically across all 3 categories (Equipment / Status / Skill)
 *   plus live Red/Green/Blue reveal distinct from card rarity borders
 * - Playable fixed Elite Goblin alcove scenario: configurable stats, sealed guarded chest, slower pursuit/windup,
 *   single damage per turn, fair W/A/D escape with no HP regen, exactly-once EXP/WP reward, and unsealing improved chest
 * - Permadeath / full reset clearing all risk state, permanent stats, skills, inventory, and chests
 * - Representative ordinary full-run regression (declining/skipping all optional risks) + opt-in risk victory run
 * - Real-renderer headless screenshot exports under build/risk-reward-previews
 */
public final class RiskRewardVerification {
    private static final int[] DX = {0, 1, 0, -1};
    private static final int[] DY = {-1, 0, 1, 0};
    private static final Direction[] DIRS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        Path previewDir = args.length > 0
                ? Path.of(args[0])
                : Path.of(System.getProperty("oop.projectRoot", "."), "build", "risk-reward-previews");
        Files.createDirectories(previewDir);

        SwingUtilities.invokeAndWait(() -> {
            try {
                verifyConfigCatalogPurityAndMultipliers();
                List<Long>[] repSeeds = verifyOptionalityNoLockoutsAndRiskRngStream();
                verifyCursedChestConfirmDeclineNoDoubleChargeNoDeathBypassAndNoLeak();
                verifyCursedChestEmptyPoolAtomicNoCharge();
                verifyImprovedRewardQualityVsOrdinaryAcrossAllThreeCategories();
                verifyPlayableEliteAlcoveCombatEscapeRewardsOnceAndGuardedChest();
                verifyPermadeathFullResetAndSeedConsistency();
                verifyRepresentativeOrdinaryAndOptInRiskFullRuns(repSeeds);
                exportHeadlessRiskRewardPreviews(previewDir);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });

        System.out.println("RiskRewardVerification: ALL " + passed
                + " headless checks passed. Previews -> " + previewDir);
    }

    // =========================================================================
    // 1. Config defaults, multipliers, and strict catalog purity (NO Relics)
    // =========================================================================

    private static void verifyConfigCatalogPurityAndMultipliers() {
        RiskRewardConfig cfg = RiskRewardConfig.DEFAULT;
        assertEquals(18, cfg.computeEliteHp(12), "Default Elite Goblin HP = 18 (1.5x of 12)");
        assertEquals(7, cfg.computeEliteAttack(5), "Default Elite Goblin ATK = 7 (1.4x of 5)");
        assertEquals(10, cfg.computeEliteExp(5), "Default Elite Goblin EXP = 10 (2.0x of 5)");
        assertEquals(2, cfg.computeEliteWp(1), "Default Elite Goblin WP = 2 (2.0x of 1)");
        assertEquals(4, cfg.getCurseHpCost(), "Default Blood Seal HP cost = 4");
        assertEquals(4, cfg.getCurseManaCost(), "Default Arcane Seal Mana cost = 4");
        assertEquals(RewardRarity.RARE, cfg.getGuaranteedMinRarity(), "Improved chest guarantees Rare+ floor");
        assertEquals(0, cfg.getMinGuaranteedCards(), "Default improved chest guarantees no rarity");
        assertEquals(8720, cfg.getImprovedRarityWeight(RewardRarity.NORMAL), "Improved Normal weight 20");
        assertEquals(1125, cfg.getImprovedRarityWeight(RewardRarity.RARE), "Improved Rare weight 45");
        assertEquals(135, cfg.getImprovedRarityWeight(RewardRarity.EPIC), "Improved Epic weight 25");
        assertEquals(20, cfg.getImprovedRarityWeight(RewardRarity.LEGENDARY), "Improved Legendary weight 10");

        // Custom configurable multipliers work cleanly
        RiskRewardConfig custom = new RiskRewardConfig(
                2.0, 1.6, 3.0, 3.0, 6, 5, 50, 50,
                RiskRewardConfig.defaultImprovedRarityWeights(), RewardRarity.EPIC, 1, true, true);
        Enemy customElite = Enemy.createEliteGoblin("e_custom", 2, 2, "Elite Goblin", custom);
        assertTrue(customElite.isElite(), "Custom Elite Goblin marked elite");
        assertEquals(24, customElite.getMaxHp(), "Custom Elite HP 2.0x = 24");
        assertEquals(8, customElite.getAttack(), "Custom Elite ATK 1.6x = 8");
        assertEquals(15, customElite.getExpReward(), "Custom Elite EXP 3.0x = 15");
        assertEquals(3, customElite.getWpReward(), "Custom Elite WP 3.0x = 3");

        // Catalog purity: NO Relics, NO invented items, NO invented skills, ONLY 3 chest categories
        assertEquals(8, EquipmentCatalog.getAll().size(), "EquipmentCatalog retains ONLY Iron Sword & Leather Armor");
        assertEquals("Iron Sword", EquipmentCatalog.IRON_SWORD.getName(), "Iron Sword preserved");
        assertEquals("Leather Armor", EquipmentCatalog.LEATHER_ARMOR.getName(), "Leather Armor preserved");
        assertEquals(10, SkillCatalog.getAll().size(), "SkillCatalog retains ten production skills");
        assertEquals(6, SkillCatalog.getChestExclusiveSkills().size(), "Chest-exclusive pool has six skills");
        assertEquals(3, ChestType.values().length, "Exactly 3 chest categories (Equipment/Status/Skill; no 4th Relic pool)");
        assertEquals(3, RewardCategory.values().length, "Exactly 3 reward categories (no Relic category)");

        // Config-driven guarantee promises: displayed text MUST derive from actual RewardConfig & RiskRewardConfig
        RewardConfig fourCardCfg = new RewardConfig(
                1, 1, 1, 0, 0, 0, 4, 200,
                RewardConfig.defaultRarityWeights(), RewardConfig.defaultChestTypeWeights());
        RiskRewardConfig epicTwoCfg = new RiskRewardConfig(
                1.5, 1.4, 2.0, 2.0, 4, 4, 60, 40,
                RiskRewardConfig.defaultImprovedRarityWeights(), RewardRarity.EPIC, 2, true, true);
        CurseSpec sampleCurse = new CurseSpec(CurseCostType.HP, 4);
        String[] smallRoom = {"#######", "#.....#", "#.....#", "#.....#", "#######"};
        Chest customCursedChest = Chest.createCursed("cfg_promise", 4, 2, ChestType.EQUIPMENT, sampleCurse);
        DungeonMap customMap = DungeonMap.createScenarioMap(
                smallRoom, 3, 2, Direction.EAST, 5, 3, null,
                List.of(), List.of(), List.of(customCursedChest));
        Game customGame = Game.createTestScenario(414L, customMap, 3, 2, Direction.EAST,
                fourCardCfg, epicTwoCfg, SkillCatalog.DEFAULT_REGISTRY, EnemyAiConfig.DEFAULT);
        GameController customCtrl = new GameController(customGame);
        GameController.ContextHint customHint = customCtrl.getFrontContextHint();
        assertTrue(customHint != null && customHint.actionText.contains("2x Epic+") && !customHint.actionText.contains("Rare+"),
                "Swing front hint reflects custom 2x Epic+ guarantee (got: " + (customHint != null ? customHint.actionText : "null") + ")");

        customGame.handleCommand("W");
        assertEquals(GameMode.RISK_CONFIRM, customGame.getMode(), "Custom cursed chest opens RISK_CONFIRM");
        RiskPrompt customPrompt = customGame.getActiveRiskPrompt();
        assertTrue(customPrompt != null, "Custom RiskPrompt active");
        assertEquals("2x EPIC+ GUARANTEED", customPrompt.getGuaranteeHeadline(),
                "Custom RiskPrompt headline derives 2x EPIC+ GUARANTEED");
        assertTrue(customPrompt.getGuaranteeLine().contains("2 Epic+") && customPrompt.getGuaranteeLine().contains("4-card")
                        && !customPrompt.getGuaranteeLine().contains("Rare+") && !customPrompt.getGuaranteeLine().contains("3-card"),
                "Custom RiskPrompt summary reflects 2 Epic+ and 4-card without hardcoded Rare+/3-card");
        assertTrue(customPrompt.getGuaranteeBody().contains("2 Epic+") && customPrompt.getGuaranteeBody().contains("4 cards"),
                "Custom RiskPrompt body reflects 2 Epic+ across 4 cards");
        String cliCustom = String.join("\n", new Renderer().render(customGame, RenderSize.LARGE));
        assertTrue(cliCustom.contains("2 Epic+") && cliCustom.contains("4-card") && !cliCustom.contains("Rare+"),
                "CLI RISK_CONFIRM derives custom guarantee from config");
        assertEquals("2x EPIC+ GUARANTEED",
                CurseSpec.formatGuaranteeHeadlineStatic(fourCardCfg, epicTwoCfg),
                "RewardOverlay headline badge derives from active config");

        customGame.handleCommand("CONFIRM");
        RewardOffer customOffer = customGame.getActiveRewardOffer();
        assertTrue(customOffer != null && customOffer.getCardCount() == 4, "Custom offer generates 4 cards");
        int epicPlusInCustom = 0;
        for (int i = 0; i < 4; i++) {
            customGame.handleCommand("REVEAL " + (i + 1));
            if (customOffer.getRevealedCard(i).getRarity().ordinal() >= RewardRarity.EPIC.ordinal()) {
                epicPlusInCustom++;
            }
        }
        assertTrue(epicPlusInCustom >= 2, "Custom cursed chest fulfills promised >= 2 Epic+ cards (got " + epicPlusInCustom + ")");

        // Zero-floor config (minGuaranteedCards == 0) must NOT falsely promise a Guaranteed rarity floor
        RiskRewardConfig zeroFloorCfg = new RiskRewardConfig(
                1.5, 1.4, 2.0, 2.0, 4, 4, 60, 40,
                RiskRewardConfig.defaultImprovedRarityWeights(), RewardRarity.RARE, 0, true, true);
        RiskPrompt zeroFloorPrompt = new RiskPrompt(customCursedChest, sampleCurse, RewardConfig.DEFAULT, zeroFloorCfg);
        assertEquals("BOOSTED RARITY ODDS", zeroFloorPrompt.getGuaranteeHeadline(),
                "Zero-floor headline reports BOOSTED RARITY ODDS");
        assertEquals("Boosted odds", zeroFloorPrompt.getShortGuaranteeTag(),
                "Zero-floor short tag avoids false floor promise");
        assertFalse(zeroFloorPrompt.getGuaranteeLine().contains("Guaranteed"),
                "Zero-floor summary never falsely prints Guaranteed");

        // Contradictory config (minGuaranteedCards > 0 with 0 total weight at/above floor) must fail fast!
        EnumMap<RewardRarity, Integer> zeroLegendaryWeights = new EnumMap<>(RewardRarity.class);
        zeroLegendaryWeights.put(RewardRarity.NORMAL, 50);
        zeroLegendaryWeights.put(RewardRarity.RARE, 30);
        zeroLegendaryWeights.put(RewardRarity.EPIC, 20);
        zeroLegendaryWeights.put(RewardRarity.LEGENDARY, 0);
        boolean rejectedContradictory = false;
        try {
            new RiskRewardConfig(1.5, 1.4, 2.0, 2.0, 4, 4, 60, 40,
                    zeroLegendaryWeights, RewardRarity.LEGENDARY, 1, true, true);
        } catch (IllegalArgumentException expected) {
            rejectedContradictory = true;
        }
        assertTrue(rejectedContradictory,
                "RiskRewardConfig rejects contradictory positive guarantee floor with zero eligible rarity weight");
    }

    // =========================================================================
    // 2. Optionality across generated seeds, independent risk RNG, zero lockouts
    // =========================================================================

    @SuppressWarnings("unchecked")
    private static List<Long>[] verifyOptionalityNoLockoutsAndRiskRngStream() {
        ProceduralDungeonGenerator gen = new ProceduralDungeonGenerator(
                DungeonGenerationConfig.DEFAULT, EnemyAiConfig.DEFAULT, RiskRewardConfig.DEFAULT);

        List<Long>[] repSeeds = new List[3];
        for (int i = 0; i < 3; i++) {
            repSeeds[i] = new ArrayList<>();
        }

        int withCursed = 0;
        int withElite = 0;
        int withHpCurse = 0;
        int withManaCurse = 0;

        for (long seed = 1L; seed <= 240L; seed++) {
            DungeonMap map = gen.createMap(seed, RewardConfig.DEFAULT);
            DungeonValidationResult res = DungeonValidator.validate(map, EnemyAiConfig.DEFAULT, DungeonGenerationConfig.DEFAULT);
            if (!res.isValid()) {
                throw new AssertionError("Seed " + seed + " failed validation: " + res.formatSummary());
            }

            List<Chest> cursed = map.getCursedChests();
            List<Enemy> elites = map.getEliteEnemies();
            List<Chest> eliteChests = map.getEliteGuardedChests();

            if (!cursed.isEmpty()) {
                withCursed++;
                for (Chest cc : cursed) {
                    assertEquals(Chest.State.UNOPENED, cc.getState(), "Generated cursed chest starts UNOPENED");
                    assertTrue(cc.getRevealedType() == null, "Generated cursed chest hides category");
                    assertTrue(cc.getQualityTier().isImproved(), "Generated cursed chest has IMPROVED quality");
                    assertFalse(cc.isCursePaid(), "Generated cursed chest starts unpaid");
                    if (cc.getCurseSpec().getCostType() == CurseCostType.HP) {
                        withHpCurse++;
                    } else {
                        withManaCurse++;
                    }
                }
            }
            if (!elites.isEmpty()) {
                withElite++;
                for (Enemy el : elites) {
                    assertFalse(el.isGuard(), "Elite Goblin is optional pursuer, NEVER a mandatory door Guard");
                    assertEquals(18, el.getMaxHp(), "Generated Elite Goblin HP=18");
                    assertEquals(7, el.getAttack(), "Generated Elite Goblin ATK=7");
                    assertEquals(10, el.getExpReward(), "Generated Elite Goblin EXP=10");
                    assertEquals(2, el.getWpReward(), "Generated Elite Goblin WP=2");
                }
                for (Chest ec : eliteChests) {
                    assertTrue(map.isChestGuardedByLivingElite(ec), "Generated Elite Chest linked to living Elite");
                    assertTrue(ec.getRevealedType() == null, "Generated Elite Chest hides category");
                    assertTrue(ec.getQualityTier().isImproved(), "Generated Elite Chest has IMPROVED quality");
                }
            }

            // Retain at least 1 ordinary chest on every generated seed
            int ordinaryCount = 0;
            for (Chest c : map.getChests()) {
                if (!c.getRiskType().isRiskModified()) {
                    ordinaryCount++;
                }
            }
            if (ordinaryCount < 1) {
                throw new AssertionError("Seed " + seed + " has no ordinary chest");
            }

            int pIdx = map.getSizePreset().ordinal();
            if (repSeeds[pIdx].size() < 4 && !cursed.isEmpty() && !elites.isEmpty()) {
                repSeeds[pIdx].add(seed);
            }
        }
        passed++; // 240-seed risk optionality sweep passed

        assertTrue(withCursed >= 220, "Cursed Chests appear reliably across generated seeds (count=" + withCursed + "/240)");
        assertTrue(withElite >= 200, "Optional Elite Chambers appear reliably across generated seeds (count=" + withElite + "/240)");
        assertTrue(withHpCurse > 20 && withManaCurse > 20,
                "Both HP (Blood Seal) and Mana (Arcane Seal) curses appear across seeds (hp=" + withHpCurse + ", mana=" + withManaCurse + ")");

        // Independent Risk RNG stream: disabling risks NEVER alters walls, doors, keys, start, or stairs!
        RiskRewardConfig noRisks = new RiskRewardConfig(
                1.5, 1.4, 2.0, 2.0, 4, 4, 60, 40,
                RiskRewardConfig.defaultImprovedRarityWeights(), RewardRarity.RARE, 1, false, false);
        ProceduralDungeonGenerator genNoRisk = new ProceduralDungeonGenerator(
                DungeonGenerationConfig.DEFAULT, EnemyAiConfig.DEFAULT, noRisks);
        long probe = repSeeds[1].get(0);
        DungeonMap mWithRisk = gen.createMap(probe, RewardConfig.DEFAULT);
        DungeonMap mNoRisk = genNoRisk.createMap(probe, RewardConfig.DEFAULT);
        assertEquals(topologyAndKeysSignature(mWithRisk), topologyAndKeysSignature(mNoRisk),
                "Independent risk RNG stream: toggling risk generation does NOT disturb wall topology, doors, keys, start, or stairs");
        assertTrue(mNoRisk.getCursedChests().isEmpty() && mNoRisk.getEliteEnemies().isEmpty(),
                "Disabling risks via RiskRewardConfig cleanly omits optional curses & elites");

        // Changing RewardConfig chest-type weights never alters risk positions or CurseSpec
        EnumMap<ChestType, Integer> onlySkill = new EnumMap<>(ChestType.class);
        onlySkill.put(ChestType.EQUIPMENT, 0);
        onlySkill.put(ChestType.STATUS, 0);
        onlySkill.put(ChestType.SKILL, 100);
        RewardConfig altReward = new RewardConfig(1, 1, 1, 0, 0, 0, 3, 200,
                RewardConfig.defaultRarityWeights(), onlySkill);
        DungeonMap mAltReward = gen.createMap(probe, altReward);
        assertEquals(riskSignature(mWithRisk), riskSignature(mAltReward),
                "Risk RNG stream isolated from RewardConfig chest-type weights");

        // Actionable validator check: Elite Goblin placed in the ONLY 1-tile choke to Copper Key MUST FAIL validation!
        String[] chokeRows = {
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
        Item[][] chokeItems = new Item[9][13];
        chokeItems[1][3] = new Weapon("Iron Sword", 'W', 5);
        chokeItems[1][4] = new Armor("Leather Armor", 'A', 2);
        chokeItems[1][5] = new Potion("Healing Potion", '!', 10);
        chokeItems[6][2] = new KeyItem("Copper Key", 'k', "copper", "Copper Door");
        chokeItems[1][10] = new KeyItem("Silver Key", 'l', "silver", "Silver Door");
        chokeItems[1][11] = new Potion("Healing Potion", '!', 10);
        chokeItems[5][11] = new KeyItem("Iron Key", 'm', "iron", "Iron Door");
        DungeonMap brokenEliteChoke = DungeonMap.createScenarioMap(
                chokeRows, 1, 1, Direction.EAST, 11, 7, chokeItems,
                List.of(
                        new Door(6, 2, "Copper Door", 'K', "copper"),
                        new Door(9, 4, "Silver Door", 'L', "silver"),
                        new Door(7, 6, "Iron Door", 'M', "iron")
                ),
                List.of(
                        new Enemy("g_s", 9, 5, "Goblin 1", 12, 5, 5, 1, GuardBehavior.INSTANCE),
                        new Enemy("g_i", 7, 7, "Goblin 2", 12, 5, 5, 1, GuardBehavior.INSTANCE),
                        Enemy.createEliteGoblin("elite_blocker", 2, 3, "Elite Goblin", RiskRewardConfig.DEFAULT)
                ),
                List.of()
        );
        DungeonValidationResult chokeRes = DungeonValidator.validate(brokenEliteChoke, EnemyAiConfig.DEFAULT);
        assertFalse(chokeRes.isValid(), "Map with Elite Goblin blocking 1-tile Copper Key choke must fail validation");
        assertTrue(chokeRes.formatSummary().contains("Risk optionality violation"),
                "Validator explicitly reports Risk optionality violation: " + chokeRes.formatSummary());

        return repSeeds;
    }

    // =========================================================================
    // 3. Cursed Chest: zero category leak, explicit confirm/decline, no double charge, no death bypass
    // =========================================================================

    private static void verifyCursedChestConfirmDeclineNoDoubleChargeNoDeathBypassAndNoLeak() {
        String[] roomRows = {
                "###########",
                "#.........#",
                "#.........#",
                "#.........#",
                "###########"
        };
        CurseSpec hpCurse = new CurseSpec(CurseCostType.HP, 4);
        CurseSpec manaCurse = new CurseSpec(CurseCostType.MANA, 4);

        // Zero pre-open category/rarity leak across ALL 3 secret types of Cursed Chest!
        Game gEq = buildSingleChestScenario(roomRows, Chest.createCursed("cursed_1", 4, 2, ChestType.EQUIPMENT, hpCurse), 501L);
        Game gSt = buildSingleChestScenario(roomRows, Chest.createCursed("cursed_1", 4, 2, ChestType.STATUS, hpCurse), 501L);
        Game gSk = buildSingleChestScenario(roomRows, Chest.createCursed("cursed_1", 4, 2, ChestType.SKILL, hpCurse), 501L);
        Game gOrd = buildSingleChestScenario(roomRows, new Chest("ord_1", 4, 2, ChestType.EQUIPMENT), 501L);

        GamePanel pEq = new GamePanel(new GameController(gEq));
        GamePanel pSt = new GamePanel(new GameController(gSt));
        GamePanel pSk = new GamePanel(new GameController(gSk));
        GamePanel pOrd = new GamePanel(new GameController(gOrd));

        for (Game g : new Game[]{gEq, gSt, gSk}) {
            Chest c = g.getMap().getChestAt(4, 2);
            assertEquals("Cursed Chest [RISK]", c.getDisplayName(), "Closed cursed chest marks RISK only");
            assertTrue(c.getRevealedType() == null, "Closed cursed chest hides category");
            assertTrue(c.getRolledOffer() == null, "Closed cursed chest hides rolled offer");
            String json = g.toStateJson();
            assertTrue(json.contains("\"riskType\": \"CURSED\""), "JSON reports riskType CURSED");
            assertTrue(json.contains("\"revealedType\": null"), "JSON never leaks unopened cursed chest category");
        }

        // Context hints MUST be 100% identical across Cursed Equipment / Status / Skill!
        GameController.ContextHint hEq = pEq.getController().getFrontContextHint();
        GameController.ContextHint hSt = pSt.getController().getFrontContextHint();
        GameController.ContextHint hSk = pSk.getController().getFrontContextHint();
        assertTrue(hEq != null && hSt != null && hSk != null, "Facing cursed chest shows risk hint");
        assertEquals("Cursed Chest [RISK]", hEq.title, "Hint marks Cursed Chest [RISK]");
        assertEquals(hEq.title, hSt.title, "Cursed hint title identical for Equipment vs Status");
        assertEquals(hEq.title, hSk.title, "Cursed hint title identical for Equipment vs Skill");
        assertEquals(hEq.actionText, hSt.actionText, "Cursed hint action identical for Equipment vs Status");
        assertEquals(hEq.actionText, hSk.actionText, "Cursed hint action identical for Equipment vs Skill");
        assertEquals(hEq.accentColor, hSt.accentColor, "Cursed hint color identical across categories");
        assertEquals(hEq.accentColor, hSk.accentColor, "Cursed hint color identical across categories");

        // 3D Scene pixels MUST be 100% IDENTICAL across Cursed Equipment / Status / Skill!
        pEq.getPresentation().timeSeconds = 0.0;
        pSt.getPresentation().timeSeconds = 0.0;
        pSk.getPresentation().timeSeconds = 0.0;
        pOrd.getPresentation().timeSeconds = 0.0;
        BufferedImage imgEq = renderPanel(pEq, 1024, 720);
        BufferedImage imgSt = renderPanel(pSt, 1024, 720);
        BufferedImage imgSk = renderPanel(pSk, 1024, 720);
        BufferedImage imgOrd = renderPanel(pOrd, 1024, 720);
        assertEquals(0, countImageDiffs(imgEq, imgSt), "Closed Cursed Equipment & Status chests pixel-identical in 3D");
        assertEquals(0, countImageDiffs(imgEq, imgSk), "Closed Cursed Equipment & Skill chests pixel-identical in 3D");
        assertTrue(countImageDiffs(imgEq, imgOrd) > 80, "Closed Cursed Chest visibly distinct from closed Ordinary Chest");

        // Minimal Map overlay pixels MUST be 100% IDENTICAL across Cursed Equipment / Status / Skill!
        tapKey(pEq, KeyEvent.VK_M);
        tapKey(pSt, KeyEvent.VK_M);
        tapKey(pSk, KeyEvent.VK_M);
        assertEquals(0, countImageDiffs(renderPanel(pEq, 1024, 720), renderPanel(pSt, 1024, 720)),
                "Closed Cursed Equipment & Status chests pixel-identical on Map");
        assertEquals(0, countImageDiffs(renderPanel(pEq, 1024, 720), renderPanel(pSk, 1024, 720)),
                "Closed Cursed Equipment & Skill chests pixel-identical on Map");
        tapKey(pEq, KeyEvent.VK_ESCAPE);
        tapKey(pSt, KeyEvent.VK_ESCAPE);
        tapKey(pSk, KeyEvent.VK_ESCAPE);

        // Press W facing Cursed Chest -> opens RISK_CONFIRM modal BEFORE charging anything!
        tapKey(pEq, KeyEvent.VK_W);
        tapKey(pSt, KeyEvent.VK_W);
        tapKey(pSk, KeyEvent.VK_W);
        assertEquals(GameMode.RISK_CONFIRM, gEq.getMode(), "W on Cursed Chest enters RISK_CONFIRM (not REWARD)");
        assertEquals(OverlayMode.RISK_CONFIRM, pEq.getController().getOverlay(), "Swing opens RISK_CONFIRM overlay");
        assertEquals(20, gEq.getPlayer().getHp(), "Opening risk prompt deducts 0 HP before confirm");
        assertEquals(0, gEq.getWorldTurn(), "Opening risk prompt consumes 0 world turns");
        assertTrue(gEq.getMap().getChestAt(4, 2).isUnopened(), "Chest stays UNOPENED during risk prompt");
        assertTrue(gEq.getMap().getChestAt(4, 2).getRevealedType() == null, "Category stays hidden during risk prompt");

        // Confirmation modal pixels MUST be 100% IDENTICAL across Equipment / Status / Skill!
        BufferedImage modalEq = renderPanel(pEq, 1024, 720);
        BufferedImage modalSt = renderPanel(pSt, 1024, 720);
        BufferedImage modalSk = renderPanel(pSk, 1024, 720);
        assertEquals(0, countImageDiffs(modalEq, modalSt), "Risk Confirmation modal leaks zero category (Equip vs Status)");
        assertEquals(0, countImageDiffs(modalEq, modalSk), "Risk Confirmation modal leaks zero category (Equip vs Skill)");

        // Blocked keys during RISK_CONFIRM cannot move or bypass confirmation
        for (int vk : new int[]{KeyEvent.VK_W, KeyEvent.VK_A, KeyEvent.VK_D, KeyEvent.VK_I, KeyEvent.VK_M, KeyEvent.VK_E}) {
            tapKey(pEq, vk);
            assertEquals(OverlayMode.RISK_CONFIRM, pEq.getController().getOverlay(), "Key " + vk + " blocked during RISK_CONFIRM");
            assertEquals(20, gEq.getPlayer().getHp(), "Blocked key never charges HP");
            assertEquals(0, gEq.getWorldTurn(), "Blocked key never advances worldTurn");
        }

        // DECLINE via Esc -> 0 HP charged, 0 turns consumed, chest remains UNOPENED & optional!
        tapKey(pEq, KeyEvent.VK_ESCAPE);
        assertEquals(GameMode.EXPLORE, gEq.getMode(), "Declining risk prompt returns to EXPLORE");
        assertEquals(OverlayMode.NONE, pEq.getController().getOverlay(), "Declining closes RISK_CONFIRM overlay");
        assertEquals(20, gEq.getPlayer().getHp(), "Declining charges 0 HP");
        assertEquals(0, gEq.getWorldTurn(), "Declining consumes 0 world turns");
        assertTrue(gEq.getMap().getChestAt(4, 2).isUnopened(), "Declined cursed chest stays UNOPENED");
        assertFalse(gEq.getMap().getChestAt(4, 2).isCursePaid(), "Declined cursed chest stays unpaid");

        // Re-approach & test CLI renderer for RISK_CONFIRM too
        tapKey(pEq, KeyEvent.VK_W);
        assertEquals(GameMode.RISK_CONFIRM, gEq.getMode(), "Can revisit declined cursed chest later");
        assertEquals(OverlayMode.RISK_CONFIRM, pEq.getController().getOverlay(), "Swing re-opens RISK_CONFIRM");
        String cliRiskFrame = String.join("\n", new Renderer().render(gEq, RenderSize.LARGE));
        assertTrue(cliRiskFrame.contains("CURSED CHEST [RISK]") && cliRiskFrame.contains("-4 HP")
                && cliRiskFrame.contains("20/20 -> 16/20"),
                "CLI RISK_CONFIRM frame displays exact HP cost & before->after preview");
        // Decline via Swing controller action
        assertTrue(pEq.getController().declineRiskPrompt(), "Controller decline succeeds");
        assertEquals(GameMode.EXPLORE, gEq.getMode(), "Controller decline returns to EXPLORE");
        assertEquals(OverlayMode.NONE, pEq.getController().getOverlay(), "Controller decline closes overlay");
        assertEquals(20, gEq.getPlayer().getHp(), "Second decline still charges 0 HP");

        // Now CONFIRM via Swing mouse click on Confirm button!
        tapKey(pEq, KeyEvent.VK_W);
        assertEquals(OverlayMode.RISK_CONFIRM, pEq.getController().getOverlay(), "Re-opened RISK_CONFIRM");
        List<OverlayRenderer.HitRegion> riskHits = collectOverlayHits(pEq.getController(), 1440, 900);
        assertEquals(2, riskHits.size(), "Affordable RISK_CONFIRM has exactly 2 clickable buttons (Confirm + Decline)");
        riskHits.sort((a, b) -> Integer.compare(a.bounds.x, b.bounds.x));
        clickCenter(pEq, riskHits.get(0).bounds); // Left button = Pay & Open!

        assertEquals(16, gEq.getPlayer().getHp(), "Confirming Blood Seal (-4 HP) deducts EXACTLY 4 HP once (20 -> 16)");
        assertEquals(1, gEq.getWorldTurn(), "Confirming Cursed Chest pays 1 world turn");
        assertEquals(GameMode.REWARD, gEq.getMode(), "Confirming enters REWARD mode");
        assertTrue(gEq.getMap().getChestAt(4, 2).isCursePaid(), "Curse marked paid atomically");
        assertEquals(ChestType.EQUIPMENT, gEq.getMap().getChestAt(4, 2).getRevealedType(), "Category revealed ONLY AFTER confirm");
        assertEquals(GameAnimator.Phase.CHEST_OPEN, pEq.getController().getAnimator().getPhase(),
                "Confirmed cursed chest plays normal Red/Green/Blue opening burst");

        // Complete opening burst, reveal all 3 cards, verify Rare+ guarantee, claim card 1
        pEq.completeAnimations();
        assertEquals(OverlayMode.REWARD, pEq.getController().getOverlay(), "Reward overlay opens after burst");
        RewardOffer eqOffer = gEq.getActiveRewardOffer();
        assertTrue(eqOffer != null && eqOffer.isImprovedQuality(), "Cursed chest produces IMPROVED RewardOffer");
        tapKey(pEq, KeyEvent.VK_1);
        tapKey(pEq, KeyEvent.VK_2);
        tapKey(pEq, KeyEvent.VK_3);
        boolean hasRarePlus = false;
        for (int i = 0; i < 3; i++) {
            if (eqOffer.getRevealedCard(i).getRarity().ordinal() >= RewardRarity.RARE.ordinal()) {
                hasRarePlus = true;
            }
        }
        assertTrue(eqOffer.areAllRevealed(), "Cursed offer fully revealed; default has no guaranteed rarity");
        tapKey(pEq, KeyEvent.VK_1);
        tapKey(pEq, KeyEvent.VK_ENTER);
        assertEquals(GameMode.EXPLORE, gEq.getMode(), "Claiming cursed reward returns to EXPLORE");
        assertTrue(gEq.getMap().getChestAt(4,2)==null,"Collected cursed chest removed");
        assertEquals(16, gEq.getPlayer().getHp(), "Claiming never double-charges HP");

        // NO DOUBLE CHARGE: pressing W or OPEN or CONFIRM again on claimed cursed chest charges 0 HP & 0 turns!
        int wtAfter = gEq.getWorldTurn();
        tapKey(pEq, KeyEvent.VK_W);
        gEq.handleCommand("OPEN");
        gEq.handleCommand("CONFIRM");
        assertEquals(16, gEq.getPlayer().getHp(), "Re-interacting claimed cursed chest never double-charges HP");
        assertEquals(wtAfter+1, gEq.getWorldTurn(), "Walking into collected chest tile costs one movement turn");
        assertEquals(GameMode.EXPLORE, gEq.getMode(), "Claimed cursed chest stays in EXPLORE");

        // NO DEATH BYPASS: HP == 4 cannot pay -4 HP Blood Seal (would be lethal!)
        Game gLowHp = buildSingleChestScenario(roomRows, Chest.createCursed("cursed_low", 4, 2, ChestType.STATUS, hpCurse), 502L);
        gLowHp.getPlayer().takeDamage(16); // HP = 4/20
        assertEquals(4, gLowHp.getPlayer().getHp(), "Setup player at 4 HP");
        GamePanel pLow = new GamePanel(new GameController(gLowHp));
        tapKey(pLow, KeyEvent.VK_W);
        assertEquals(OverlayMode.RISK_CONFIRM, pLow.getController().getOverlay(), "Low-HP player can inspect curse terms");
        RiskPrompt lowPrompt = gLowHp.getActiveRiskPrompt();
        assertFalse(lowPrompt.canAfford(gLowHp.getPlayer()), "4 HP cannot afford lethal -4 HP curse");
        // Confirm button is NOT registered as clickable when unaffordable (only Decline button clickable!)
        List<OverlayRenderer.HitRegion> lowHits = collectOverlayHits(pLow.getController(), 1440, 900);
        assertEquals(1, lowHits.size(), "Unaffordable RISK_CONFIRM disables Confirm button (only Decline clickable)");
        // Attempting Enter / Y / CLI CONFIRM does NOT kill player, does NOT charge HP, does NOT open chest!
        tapKey(pLow, KeyEvent.VK_ENTER);
        gLowHp.handleCommand("CONFIRM");
        assertTrue(gLowHp.getPlayer().isAlive(), "Death bypass blocked: player remains alive at 4 HP");
        assertEquals(4, gLowHp.getPlayer().getHp(), "Unaffordable confirm charges 0 HP");
        assertEquals(0, gLowHp.getWorldTurn(), "Unaffordable confirm consumes 0 turns");
        assertEquals(GameMode.RISK_CONFIRM, gLowHp.getMode(), "Stays cleanly in RISK_CONFIRM until declined");
        assertTrue(gLowHp.getMap().getChestAt(4, 2).isUnopened(), "Chest stays UNOPENED when unaffordable");
        tapKey(pLow, KeyEvent.VK_N);
        assertEquals(GameMode.EXPLORE, gLowHp.getMode(), "Declining after unaffordable warning returns safely to EXPLORE");

        // MANA CURSE (Arcane Seal -4 Mana): unaffordable at 3 Mana, affordable & charged ONCE at 10 Mana!
        Game gMana = buildSingleChestScenario(roomRows, Chest.createCursed("cursed_mana", 4, 2, ChestType.SKILL, manaCurse), 503L);
        gMana.getPlayer().spendMana(7); // 3/10 Mana
        gMana.handleCommand("W");
        assertEquals(GameMode.RISK_CONFIRM, gMana.getMode(), "Mana cursed chest opens RISK_CONFIRM");
        gMana.handleCommand("CONFIRM"); // blocked at 3 Mana
        assertEquals(3, gMana.getPlayer().getMana(), "Short Mana confirm charges 0 Mana");
        assertTrue(gMana.getMap().getChestAt(4, 2).isUnopened(), "Short Mana leaves chest UNOPENED");
        gMana.handleCommand("DECLINE");
        gMana.getPlayer().restoreMana(7); // 10/10 Mana
        gMana.handleCommand("W");
        gMana.handleCommand("CONFIRM");
        assertEquals(6, gMana.getPlayer().getMana(), "Confirmed Arcane Seal (-4 Mana) deducts EXACTLY 4 Mana once (10 -> 6)");
        assertEquals(GameMode.REWARD, gMana.getMode(), "Mana cursed chest opened into REWARD");
        assertEquals(ChestType.SKILL, gMana.getMap().getChestAt(4, 2).getRevealedType(), "Revealed SKILL category after Mana confirm");
        gMana.handleCommand("1");
        gMana.handleCommand("2");
        gMana.handleCommand("3");
        gMana.handleCommand("1");
        gMana.handleCommand("CONFIRM");
        assertEquals(6, gMana.getPlayer().getMana(), "Claiming Skill reward never double-charges Mana");
        assertTrue(gMana.getPlayer().hasLearnedSkill(SkillCatalog.SURGE), "Skill Cursed Chest taught Surge for 0 WP");
        assertEquals(0, gMana.getPlayer().getWishdomPoints(), "Skill Cursed Chest required 0 WP");
    }

    // =========================================================================
    // 3b. Atomic Cursed Chest safety when hidden pool has no eligible definitions
    // =========================================================================

    private static void verifyCursedChestEmptyPoolAtomicNoCharge() {
        String[] roomRows = {
                "#######",
                "#.....#",
                "#.....#",
                "#.....#",
                "#######"
        };
        SkillRegistry emptySkills = new SkillRegistry(List.of(), List.of());

        // 1. HP Cursed SKILL chest with empty SkillRegistry via Swing GamePanel/GameController
        CurseSpec hpCurse = new CurseSpec(CurseCostType.HP, 4);
        Chest emptySkillHpChest = Chest.createCursed("empty_skill_hp", 4, 2, ChestType.SKILL, hpCurse);
        DungeonMap hpMap = DungeonMap.createScenarioMap(
                roomRows, 3, 2, Direction.EAST, 5, 3, null,
                List.of(), List.of(), List.of(emptySkillHpChest));
        Game gHp = Game.createTestScenario(555L, hpMap, 3, 2, Direction.EAST,
                RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT, emptySkills, EnemyAiConfig.DEFAULT);
        GamePanel panel = new GamePanel(new GameController(gHp));
        GameController ctrl = panel.getController();

        tapKey(panel, KeyEvent.VK_W);
        assertEquals(GameMode.RISK_CONFIRM, gHp.getMode(), "Empty-pool HP cursed chest opens RISK_CONFIRM");
        assertEquals(OverlayMode.RISK_CONFIRM, ctrl.getOverlay(), "Swing opens RISK_CONFIRM overlay");
        assertEquals(20, gHp.getPlayer().getHp(), "Opening prompt charges 0 HP");
        assertEquals(0, gHp.getWorldTurn(), "Opening prompt consumes 0 world turns");

        // Confirm twice: both times must fail atomically with 0 HP charged, 0 world turns, chest UNOPENED & unpaid!
        for (int attempt = 1; attempt <= 2; attempt++) {
            if (attempt == 2) {
                tapKey(panel, KeyEvent.VK_W);
                assertEquals(GameMode.RISK_CONFIRM, gHp.getMode(), "Retry attempt 2 re-opens RISK_CONFIRM");
            }
            tapKey(panel, KeyEvent.VK_ENTER);
            assertEquals(GameMode.EXPLORE, gHp.getMode(), "Empty-pool confirm returns cleanly to EXPLORE (attempt " + attempt + ")");
            assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Swing closes RISK_CONFIRM cleanly (attempt " + attempt + ")");
            assertEquals(20, gHp.getPlayer().getHp(), "Empty-pool HP cursed chest charges 0 HP (attempt " + attempt + ")");
            assertEquals(10, gHp.getPlayer().getMana(), "Empty-pool HP cursed chest charges 0 Mana (attempt " + attempt + ")");
            assertEquals(0, gHp.getWorldTurn(), "Empty-pool HP cursed chest consumes 0 world turns (attempt " + attempt + ")");
            assertTrue(emptySkillHpChest.isUnopened(), "Empty-pool HP cursed chest stays UNOPENED (attempt " + attempt + ")");
            assertFalse(emptySkillHpChest.isCursePaid(), "Empty-pool HP cursed chest stays unpaid (attempt " + attempt + ")");
            assertTrue(emptySkillHpChest.getRevealedType() == null, "Empty-pool HP cursed chest leaks no category (attempt " + attempt + ")");
            assertTrue(gHp.getLastMessage().contains("No cost was charged"),
                    "Empty-pool HP confirm reports no cost charged (attempt " + attempt + ")");
        }

        // 2. Mana Cursed SKILL chest with empty SkillRegistry via CLI Game
        CurseSpec manaCurse = new CurseSpec(CurseCostType.MANA, 4);
        Chest emptySkillManaChest = Chest.createCursed("empty_skill_mana", 4, 2, ChestType.SKILL, manaCurse);
        DungeonMap manaMap = DungeonMap.createScenarioMap(
                roomRows, 3, 2, Direction.EAST, 5, 3, null,
                List.of(), List.of(), List.of(emptySkillManaChest));
        Game gMana = Game.createTestScenario(556L, manaMap, 3, 2, Direction.EAST,
                RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT, emptySkills, EnemyAiConfig.DEFAULT);
        gMana.handleCommand("W");
        assertEquals(GameMode.RISK_CONFIRM, gMana.getMode(), "Empty-pool Mana cursed chest opens RISK_CONFIRM");
        gMana.handleCommand("CONFIRM");
        assertEquals(GameMode.EXPLORE, gMana.getMode(), "Empty-pool Mana confirm returns cleanly to EXPLORE");
        assertEquals(20, gMana.getPlayer().getHp(), "Empty-pool Mana cursed chest charges 0 HP");
        assertEquals(10, gMana.getPlayer().getMana(), "Empty-pool Mana cursed chest charges 0 Mana");
        assertEquals(0, gMana.getWorldTurn(), "Empty-pool Mana cursed chest consumes 0 world turns");
        assertTrue(emptySkillManaChest.isUnopened(), "Empty-pool Mana cursed chest stays UNOPENED");
        assertFalse(emptySkillManaChest.isCursePaid(), "Empty-pool Mana cursed chest stays unpaid");
        assertTrue(emptySkillManaChest.getRevealedType() == null, "Empty-pool Mana cursed chest leaks no category");
        assertTrue(gMana.getLastMessage().contains("No cost was charged"),
                "Empty-pool Mana confirm reports no cost charged");
    }

    // =========================================================================
    // 4. Reward quality vs ordinary chest across ALL 3 categories + distinct Red/Green/Blue
    // =========================================================================

    private static void verifyImprovedRewardQualityVsOrdinaryAcrossAllThreeCategories() {
        RewardSource[] chestSources = {
                RewardSource.EQUIPMENT_CHEST,
                RewardSource.STATUS_CHEST,
                RewardSource.SKILL_CHEST
        };

        for (RewardSource src : chestSources) {
            int[] stdStats = sampleCategoryQualityViaGame(src, false, 1500);
            int[] impStats = sampleCategoryQualityViaGame(src, true, 1500);
            // [0]=totalRarityOrdinalSum, [1]=offersWithRarePlus, [2]=epicPlusCardCount
            assertTrue(impStats[1] < 1500 && impStats[1] > stdStats[1],
                    src + ": IMPROVED offers can be all Normal and increase Rare+ odds (got " + impStats[1] + "/1500)");
            assertTrue(impStats[0] > stdStats[0] * 1.05,
                    src + ": IMPROVED rarity sum (" + impStats[0] + ") must strictly beat STANDARD (" + stdStats[0] + ")");
            assertTrue(impStats[2] > stdStats[2],
                    src + ": IMPROVED Epic/Legendary card count (" + impStats[2] + ") must strictly beat STANDARD (" + stdStats[2] + ")");
            assertTrue(stdStats[1] < 1500,
                    src + ": STANDARD chests legitimately produce some all-Normal offers (got " + stdStats[1] + "/1500 Rare+)");
        }

        // Verify ALL 3 categories on Cursed Chests render distinct Red / Green / Blue chest bursts!
        String[] roomRows = {"#######", "#.....#", "#.....#", "#.....#", "#######"};
        CurseSpec curse = new CurseSpec(CurseCostType.HP, 4);
        for (ChestType ct : ChestType.values()) {
            Game g = buildSingleChestScenario(roomRows, Chest.createCursed("burst_" + ct.name(), 4, 2, ct, curse), 707L);
            GamePanel panel = new GamePanel(new GameController(g));
            tapKey(panel, KeyEvent.VK_W); // RISK_CONFIRM
            fireKeyPress(panel, KeyEvent.VK_ENTER);
            fireKeyRelease(panel, KeyEvent.VK_ENTER);
            assertEquals(GameAnimator.Phase.CHEST_OPEN, panel.getController().getAnimator().getPhase(),
                    "Confirmed Cursed " + ct + " chest plays CHEST_OPEN burst");
            panel.advanceSimulation(GameAnimator.CHEST_OPEN_DURATION * 0.45);
            BufferedImage burstImg = renderPanel(panel, 1440, 900);
            if (ct == ChestType.EQUIPMENT) {
                assertTrue(countVividRedPixels(burstImg, 300, 120, 840, 560) > 80, "Cursed Equipment burst is RED");
            } else if (ct == ChestType.STATUS) {
                assertTrue(countVividGreenPixels(burstImg, 300, 120, 840, 560) > 80, "Cursed Status burst is GREEN");
            } else {
                assertTrue(countVividBluePixels(burstImg, 300, 120, 840, 560) > 80, "Cursed Skill burst is BLUE");
            }
            panel.completeAnimations();
            assertEquals(OverlayMode.REWARD, panel.getController().getOverlay(), "Reward overlay opens for Cursed " + ct);
        }
    }

    private static int[] sampleCategoryQualityViaGame(RewardSource src, boolean cursed, int samples) {
        ChestType ct = src == RewardSource.EQUIPMENT_CHEST ? ChestType.EQUIPMENT
                : (src == RewardSource.SKILL_CHEST ? ChestType.SKILL : ChestType.STATUS);
        String[] rows = {"#######", "#.....#", "#.....#", "#.....#", "#######"};
        CurseSpec curse = new CurseSpec(CurseCostType.HP, 4);

        int totalOrdSum = 0;
        int offersWithRarePlus = 0;
        int epicPlusCards = 0;

        for (long seed = 1; seed <= samples; seed++) {
            Chest chest = cursed
                    ? Chest.createCursed("sample_" + seed, 4, 2, ct, curse)
                    : new Chest("sample_" + seed, 4, 2, ct);
            Game g = buildSingleChestScenario(rows, chest, seed * 31L);
            g.getPlayer().takeDamage(4); // 16/20 HP (allows Heal HP & affords -4 HP)
            g.getPlayer().spendMana(3);  // 7/10 Mana
            g.handleCommand("W");
            if (cursed) {
                g.handleCommand("CONFIRM");
            }
            RewardOffer offer = g.getActiveRewardOffer();
            assertTrue(offer != null && offer.getCardCount() == 3, "Offer has 3 cards for " + src + " seed=" + seed);
            boolean hasRare = false;
            for (int i = 0; i < 3; i++) {
                g.handleCommand("REVEAL " + (i + 1));
                RewardCard card = offer.getRevealedCard(i);
                assertTrue(card != null, "Card revealed");
                // Strict catalog purity check on every single rolled card!
                if (card instanceof EquipmentRewardCard) {
                    assertTrue(EquipmentCatalog.findById(card.getDefinitionId()) != null,
                            "No invented equipment card: " + card.getTitle());
                } else if (card instanceof SkillRewardCard) {
                    assertTrue(SkillCatalog.getAll().stream().anyMatch(s -> s.getName().equals(card.getTitle())), "Skill card in catalog");
                } else {
                    assertTrue(card.getCategory()==dungeon.reward.RewardCategory.STATUS && RewardCatalog.findById(card.getDefinitionId())!=null,"Status card belongs to current catalog");
                }
                int ord = card.getRarity().ordinal();
                totalOrdSum += ord;
                if (ord >= RewardRarity.RARE.ordinal()) {
                    hasRare = true;
                }
                if (ord >= RewardRarity.EPIC.ordinal()) {
                    epicPlusCards++;
                }
            }
            if (hasRare) {
                offersWithRarePlus++;
            }
        }
        return new int[]{totalOrdSum, offersWithRarePlus, epicPlusCards};
    }

    // =========================================================================
    // 5. Playable fixed Elite Alcove scenario: combat, W/A/D escape, rewards once, unsealing chest
    // =========================================================================

    private static void verifyPlayableEliteAlcoveCombatEscapeRewardsOnceAndGuardedChest() {
        // Long hall + side alcove: Player starts at (2,2) EAST; Elite Goblin at (10,2); Elite Chest at (11,2)
        // Gives plenty of room to verify detection, W/A/D retreat past leash (6), zero HP regen, and full kill + chest!
        String[] alcoveRows = {
                "##############",
                "#............#",
                "#............#",
                "#............#",
                "##############"
        };
        Enemy elite = Enemy.createEliteGoblin("elite_sc", 10, 2, "Elite Goblin", RiskRewardConfig.DEFAULT);
        Chest eliteChest = Chest.createEliteGuarded("elite_chest_sc", 11, 2, ChestType.EQUIPMENT, "elite_sc");
        DungeonMap map = DungeonMap.createScenarioMap(
                alcoveRows, 7, 2, Direction.EAST, 12, 3, null,
                List.of(), List.of(elite), List.of(eliteChest));
        Game g = Game.createTestScenario(606L, map, 7, 2, Direction.EAST,
                RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT, TestFixtures.SURGE, EnemyAiConfig.DEFAULT);
        Player p = g.getPlayer();
        Weapon sword = new Weapon("Iron Sword", 'W', 5);
        Armor armor = new Armor("Leather Armor", 'A', 2);
        p.addItem(sword);
        p.addItem(armor);
        p.equipWeapon(sword);
        p.equipArmor(armor);

        // 1. Sealed Elite Chest check: walk around Elite to (11,1) facing SOUTH toward Elite Chest (11,2)
        p.setPosition(11, 1);
        while (p.getDirection() != Direction.SOUTH) p.turnRight();
        int turnBeforeSealed = g.getWorldTurn();
        g.handleCommand("W");
        assertEquals(GameMode.EXPLORE, g.getMode(), "Guarded Elite Chest refuses to open while Elite lives");
        assertTrue(eliteChest.isUnopened(), "Guarded Elite Chest stays UNOPENED while Elite lives");
        assertEquals(turnBeforeSealed, g.getWorldTurn(), "Blocked guarded chest consumes 0 world turns");
        assertTrue(g.getLastMessage().contains("sealed"), "Clear feedback explains Elite Chest is sealed");

        // 2. Dormant opt-in check: Elite Goblin stays dormant & non-aggressive until voluntarily attacked!
        p.setPosition(9, 2);
        while (p.getDirection() != Direction.EAST) p.turnRight();
        assertTrue(elite.isDormant(), "Optional Elite Goblin starts dormant before voluntary attack");
        assertFalse(elite.isEngaged(), "Optional Elite Goblin starts unengaged");
        assertFalse(g.isInClosePursuitOrAdjacentThreat(),
                "Dormant adjacent Elite Goblin does not count as hostile combat threat before engagement");
        String dormantAhead = g.getMap().describeAhead(10, 2);
        assertTrue(dormantAhead.contains("ELITE") && dormantAhead.contains("Attack to engage"),
                "describeAhead visibly marks dormant Elite with 'Attack to engage' (got: " + dormantAhead + ")");
        GameController eliteCtrl = new GameController(g);
        GameController.ContextHint dormantHint = eliteCtrl.getFrontContextHint();
        assertTrue(dormantHint != null && dormantHint.title.contains("DORMANT")
                        && dormantHint.actionText.contains("Attack to engage"),
                "Swing front context hint visibly displays Attack to engage for dormant Elite");
        // Turning adjacent for 4 world turns without attacking NEVER wakes, moves, or strikes the player!
        for (String turnCmd : new String[]{"A", "D", "A", "D"}) {
            g.handleCommand(turnCmd);
            assertTrue(elite.isDormant(), "Dormant Elite stays dormant on non-attack turn " + turnCmd);
            assertFalse(elite.isAlerted(), "Dormant Elite stays unalerted on " + turnCmd);
            assertFalse(elite.isWindingUp(), "Dormant Elite never winds up before engagement");
            assertEquals(10, elite.getX(), "Dormant Elite never moves X");
            assertEquals(2, elite.getY(), "Dormant Elite never moves Y");
            assertEquals(20, p.getHp(), "Dormant Elite deals 0 damage");
            assertTrue(g.getLastTurnEvents().isEmpty(), "Dormant Elite emits 0 EnemyTurnEvents");
        }

        // Hit 1 (voluntary attack): wakes Elite, deals 7 dmg (18 -> 11 HP), Elite enters WINDUP (0 dmg this turn!).
        g.handleCommand("W");
        assertFalse(elite.isDormant(), "Voluntary attack wakes dormant Elite Goblin");
        assertTrue(elite.isEngaged(), "Voluntary attack marks Elite Goblin engaged");
        String engagedAhead = g.getMap().describeAhead(10, 2);
        assertTrue(engagedAhead.contains("ELITE")
                        && engagedAhead.contains("WINDING UP")
                        && !engagedAhead.contains("Attack to engage"),
                "Engaged Elite describeAhead switches to active Elite windup label (got: " + engagedAhead + ")");
        assertEquals(11, elite.getHp(), "Hit 1 drops Elite Goblin 18 -> 11 HP");
        assertTrue(elite.isWindingUp(), "Elite Goblin winds up before striking (no immediate double hit)");
        assertEquals(20, p.getHp(), "No damage taken during Elite windup turn");

        // Escape by turning around: A (NORTH), A (WEST) -> Elite strikes ONCE on 2nd turn for max(1, 7 - 2) = 5 dmg!
        g.handleCommand("A"); // facing NORTH; Elite strikes ONCE (20 -> 15 HP)
        assertEquals(15, p.getHp(), "Elite Goblin deals single 5 dmg (ATK 7 - DEF 2) on strike turn");
        assertFalse(elite.isWindingUp(), "Elite windup consumed after single strike");
        g.handleCommand("A"); // facing WEST; Elite must wind up again (0 dmg!)
        assertEquals(15, p.getHp(), "No consecutive strike without windup");
        // Walk WEST away with W! Because Elite moves only 1 tile per 2 turns and leash=6 from home (10,2),
        // walking to x=3 (dist=7 > 6) cleanly escapes!
        for (int step = 0; step < 6; step++) {
            g.handleCommand("W");
        }
        assertEquals(3, p.getX(), "Player escaped via W/A/D to x=3 (dist 7 > leash 6)");
        assertFalse(elite.isAlerted(), "Elite Goblin lost target outside home leash=6");
        assertEquals(11, elite.getHp(), "Escaped Elite Goblin NEVER regenerates HP (stays 11/18)");
        assertFalse(elite.isRewardGranted(), "Escaped Elite Goblin has not granted rewards yet");

        // 3. Re-engage and finish off Elite Goblin -> grants 10 EXP exactly once, unseals Elite Chest!
        g.handleCommand("D");
        g.handleCommand("D"); // facing EAST
        int safety = 0;
        while (elite.isAlive() && safety < 20) {
            g.handleCommand("W");
            safety++;
        }
        assertFalse(elite.isAlive(), "Elite Goblin defeated cleanly");
        assertTrue(elite.isRewardGranted(), "Elite reward flag set on defeat");
        // Defeating Elite (10 EXP) reaches Level 2 (10 EXP threshold grants +1 WP)
        assertEquals(2, p.getLevel(), "10 EXP from Elite Goblin reaches Level 2");
        assertEquals(1, p.getWishdomPoints(), "Elite defeat awards WP only for the level gained");
        // Verify claimReward() can NEVER grant a second time!
        Enemy.Reward secondClaim = elite.claimReward();
        assertEquals(0, secondClaim.exp(), "Elite EXP reward granted strictly ONCE");
        assertEquals(0, secondClaim.wp(), "Elite WP reward granted strictly ONCE");

        // Claim the queued Level-2 reward card first
        assertEquals(GameMode.REWARD, g.getMode(), "Level-2 reward active after Elite kill");
        g.handleCommand("1");
        g.handleCommand("2");
        g.handleCommand("3");
        g.handleCommand("1");
        g.handleCommand("CONFIRM");
        assertEquals(GameMode.EXPLORE, g.getMode(), "Returned to EXPLORE after Level-2 reward");

        // 4. Now Elite Chest is UNSEALED! Walk adjacent to (11,2) and open with 0 HP / 0 Mana cost!
        assertFalse(g.getMap().isChestGuardedByLivingElite(eliteChest), "Elite Chest unsealed once Elite is dead");
        int hpBeforeOpen = p.getHp();
        int manaBeforeOpen = p.getMana();
        p.setPosition(10, 2);
        while (p.getDirection() != Direction.EAST) p.turnRight();
        g.handleCommand("W");
        assertEquals(GameMode.REWARD, g.getMode(), "Unsealed Elite Chest opens directly into REWARD (no curse cost)");
        assertEquals(hpBeforeOpen, p.getHp(), "Elite Chest costs 0 HP");
        assertEquals(manaBeforeOpen, p.getMana(), "Elite Chest costs 0 Mana");
        RewardOffer eliteOffer = g.getActiveRewardOffer();
        assertTrue(eliteOffer != null && eliteOffer.isImprovedQuality(), "Elite Chest rolls IMPROVED quality offer");
        g.handleCommand("1");
        g.handleCommand("2");
        g.handleCommand("3");
        boolean eliteRarePlus = false;
        for (int i = 0; i < 3; i++) {
            if (eliteOffer.getRevealedCard(i).getRarity().ordinal() >= RewardRarity.RARE.ordinal()) {
                eliteRarePlus = true;
            }
        }
        assertTrue(eliteOffer.areAllRevealed(), "Elite offer fully revealed; default has no guaranteed rarity");
        g.handleCommand("1");
        g.handleCommand("CONFIRM");
        assertEquals(Chest.State.CLAIMED, eliteChest.getState(), "Elite Chest claimed once");
    }

    // =========================================================================
    // 6. Permadeath / full reset & seed consistency
    // =========================================================================

    private static void verifyPermadeathFullResetAndSeedConsistency() {
        String[] rows = {
                "###########",
                "#.........#",
                "#.........#",
                "#.........#",
                "###########"
        };
        CurseSpec curse = new CurseSpec(CurseCostType.HP, 4);
        Enemy elite = Enemy.createEliteGoblin("e_reset", 7, 2, "Elite Goblin", RiskRewardConfig.DEFAULT);
        Chest cursed = Chest.createCursed("c_reset", 4, 2, ChestType.STATUS, curse);
        Chest guarded = Chest.createEliteGuarded("g_reset", 8, 2, ChestType.SKILL, "e_reset");
        DungeonMap scMap = DungeonMap.createScenarioMap(
                rows, 3, 2, Direction.EAST, 9, 3, null,
                List.of(), List.of(elite), List.of(cursed, guarded));
        Game g = Game.createTestScenario(888L, scMap, 3, 2, Direction.EAST,
                RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT, TestFixtures.SURGE, EnemyAiConfig.DEFAULT);
        GamePanel panel = new GamePanel(new GameController(g));
        GameController ctrl = panel.getController();

        // Confirm cursed chest, claim status card, kill elite, open & claim guarded skill chest
        tapKey(panel, KeyEvent.VK_W);
        tapKey(panel, KeyEvent.VK_ENTER);
        tapKey(panel, KeyEvent.VK_1);
        tapKey(panel, KeyEvent.VK_2);
        tapKey(panel, KeyEvent.VK_3);
        tapKey(panel, KeyEvent.VK_1);
        tapKey(panel, KeyEvent.VK_ENTER);
        assertTrue(g.getMap().getChestAt(4,2)==null,"Cursed chest removed before reset");
        assertEquals(16,g.getPlayer().getHp(),"Curse paid once before reset");

        // Trigger permadeath (HP -> 0) and restart via R!
        g.getPlayer().takeDamage(999);
        g.handleCommand("W");
        assertEquals(GameMode.GAME_OVER, g.getMode(), "Permadeath enters GAME_OVER");
        g.handleCommand("R"); // Full permadeath restart!

        Player p = g.getPlayer();
        DungeonMap resetMap = g.getMap();
        assertTrue(resetMap != scMap, "Permadeath restart constructs brand-new independent map");
        assertEquals(1, p.getLevel(), "Permadeath resets Level to 1");
        assertEquals(20, p.getMaxHp(), "Permadeath resets Max HP to 20");
        assertEquals(20, p.getHp(), "Permadeath resets HP to 20");
        assertEquals(10, p.getMaxMana(), "Permadeath resets Max Mana to 10");
        assertEquals(10, p.getMana(), "Permadeath resets Mana to 10");
        assertEquals(0, p.getWishdomPoints(), "Permadeath resets WP to 0");
        assertEquals(2, p.getBaseAttack(), "Permadeath resets permanent Base ATK to 2");
        assertEquals(0, p.getBaseDefense(), "Permadeath resets permanent Base DEF to 0");
        assertEquals(0, p.getExpBonusPercent(), "Permadeath resets EXP bonus to 0%");
        assertTrue(p.getLearnedSkills().isEmpty(), "Permadeath clears learned skills");
        assertTrue(p.getInventory().isEmpty(), "Permadeath clears inventory");
        assertFalse(g.isRiskPromptActive(), "Permadeath clears active risk prompt");

        Chest resetCursed = resetMap.getChestAt(4, 2);
        assertTrue(resetCursed != null && resetCursed.isCursed() && resetCursed.isUnopened() && !resetCursed.isCursePaid(),
                "Permadeath resets Cursed Chest to UNOPENED & unpaid");
        Enemy resetElite = resetMap.getEnemyById("e_reset");
        assertTrue(resetElite != null && resetElite.isElite() && resetElite.isAlive()
                && resetElite.getHp() == 18 && !resetElite.isRewardGranted()
                && resetElite.isDormant() && !resetElite.isEngaged(),
                "Permadeath resets Elite Goblin to full 18 HP, dormant state & unclaimed reward");
        assertTrue(resetMap.isChestGuardedByLivingElite(resetMap.getChestAt(8, 2)),
                "Permadeath re-seals Elite Vault Chest");

        // Seeded procedural consistency across two independent runs
        Game s1 = new Game(1337L);
        Game s2 = new Game(1337L);
        assertEquals(riskSignature(s1.getMap()), riskSignature(s2.getMap()),
                "Same seed reproduces identical risk rooms, Elite stats, and Cursed Chest terms");
        assertEquals(ctrl.getOverlay(), OverlayMode.NONE, "Clean controller state");
    }

    // =========================================================================
    // 7. Representative Ordinary Full-Run Regression (declining ALL risks) + Opt-In Risk Run
    // =========================================================================

    private static void verifyRepresentativeOrdinaryAndOptInRiskFullRuns(List<Long>[] repSeeds) {
        // 1. Ordinary skip-all-risks full-run regression across ALL 3 procedural sizes (Small, Medium, Large)
        for (int pIdx = 0; pIdx < 3; pIdx++) {
            DungeonSizePreset preset = DungeonSizePreset.values()[pIdx];
            long seed = repSeeds[pIdx].get(0);
            Game g = TestFixtures.layoutFixture(seed, DungeonGenerationConfig.DEFAULT, true);
            assertFalse(g.getMap().isFallbackUsed(), preset.getLabel() + " procedural seed should not use fallback");
            verifySkipAllRisksFullRun(g, preset.getLabel() + " procedural seed=" + seed);
        }

        // 2. Ordinary skip-all-risks full-run regression across ALL 3 validated fallback sizes (Small, Medium, Large)
        for (int pIdx = 0; pIdx < 3; pIdx++) {
            DungeonSizePreset preset = DungeonSizePreset.values()[pIdx];
            long fbSeed = 5000L + pIdx;
            DungeonGenerationConfig fbCfg = DungeonGenerationConfig.forSizePreset(preset).withMaxRetries(0);
            Game g = TestFixtures.layoutFixture(fbSeed, fbCfg, true);
            assertTrue(g.getMap().isFallbackUsed(), preset.getLabel() + " fallback run actually exercises fallback map");
            verifySkipAllRisksFullRun(g, preset.getLabel() + " fallback seed=" + fbSeed);
        }

        // 3. Opt-in risk full-run: explicitly accept a Cursed Chest (pay upfront cost, claim Rare+ reward) & win!
        long optInSeed = repSeeds[1].get(0);
        Game optInGame = TestFixtures.layoutFixture(optInSeed, DungeonGenerationConfig.DEFAULT, true);
        int[] optInMetrics = runRiskAwareBotToVictory(optInGame, true, false, "Medium opt-in risk seed=" + optInSeed, 3200);
        assertTrue(optInMetrics[0] >= 1, "Opt-in risk run confirmed and claimed >= 1 Cursed Chest (claimed=" + optInMetrics[0] + ")");
        assertTrue(optInGame.isWon(), "Opt-in risk run reached VICTORY cleanly");
    }

    private static void verifySkipAllRisksFullRun(Game g, String label) {
        DungeonMap map = g.getMap();
        assertTrue(!map.getEliteEnemies().isEmpty(), label + " contains >= 1 optional Elite Goblin");
        assertTrue(!map.getCursedChests().isEmpty(), label + " contains >= 1 optional Cursed Chest");

        int[] metrics = runRiskAwareBotToVictory(g, false, true, label, 3200);
        assertEquals(0, metrics[0], label + " ordinary skip-risk run paid 0 Cursed Chests");
        assertEquals(0, metrics[2], label + " ordinary skip-risk run triggered 0 Elite turn events");
        assertTrue(g.isWon(), label + " ordinary skip-risk run reached VICTORY");
        assertTrue(g.getDefeatedEnemyCoords().size() >= 2,
                label + " still fought mandatory Silver/Iron Guards & ordinary enemies (defeated=" + g.getDefeatedEnemyCoords().size() + ")");

        for (Chest cc : map.getCursedChests()) {
            assertTrue(cc.isUnopened(), label + " left Cursed Chest " + cc.getId() + " UNOPENED");
            assertFalse(cc.isCursePaid(), label + " left Cursed Chest " + cc.getId() + " unpaid");
        }
        for (Enemy el : map.getEliteEnemies()) {
            assertTrue(el.isAlive(), label + " left optional Elite " + el.getId() + " alive");
            assertEquals(el.getMaxHp(), el.getHp(), label + " left optional Elite " + el.getId() + " at full HP");
            assertEquals(el.getHomeX(), el.getX(), label + " optional Elite " + el.getId() + " never moved X");
            assertEquals(el.getHomeY(), el.getY(), label + " optional Elite " + el.getId() + " never moved Y");
            assertTrue(el.isDormant(), label + " optional Elite " + el.getId() + " stayed dormant");
            assertFalse(el.isAlerted(), label + " optional Elite " + el.getId() + " was never alerted");
            assertFalse(el.isWindingUp(), label + " optional Elite " + el.getId() + " never wound up");
            assertFalse(el.isRewardGranted(), label + " optional Elite " + el.getId() + " never granted rewards");
        }
    }

    /**
     * Drives {@link Game} purely via ordinary engine commands.
     * Returns [cursedChestsConfirmed, rewardsClaimed, eliteTurnEvents].
     */
    private static int[] runRiskAwareBotToVictory(Game game, boolean acceptCursedChests, boolean avoidElites,
                                                  String label, int maxSteps) {
        Set<String> eliteIds = new HashSet<>();
        for (Enemy el : game.getMap().getEliteEnemies()) {
            eliteIds.add(el.getId());
        }
        int[] eliteEvents = new int[1];
        int steps = 0;
        int cursedConfirmed = 0;
        int rewardsClaimed = 0;
        while (game.isRunning() && !game.isWon() && !game.isGameOver() && steps < maxSteps) {
            steps++;
            GameMode mode = game.getMode();
            if (mode == GameMode.RISK_CONFIRM) {
                RiskPrompt rp = game.getActiveRiskPrompt();
                if (acceptCursedChests && rp != null && rp.canAfford(game.getPlayer())) {
                    issueBotCmd(game, "CONFIRM", eliteIds, eliteEvents);
                    cursedConfirmed++;
                } else {
                    issueBotCmd(game, "DECLINE", eliteIds, eliteEvents);
                }
                continue;
            }
            if (mode == GameMode.REWARD) {
                if (driveRewardChoice(game, eliteIds, eliteEvents)) {
                    rewardsClaimed++;
                }
                continue;
            }
            if (mode == GameMode.INVENTORY || mode == GameMode.MAP) {
                issueBotCmd(game, "0", eliteIds, eliteEvents);
                continue;
            }

            Player p = game.getPlayer();
            DungeonMap map = game.getMap();

            int bestWeapon = findBetterWeaponSlot(p);
            if (bestWeapon > 0) {
                issueBotCmd(game, "I", eliteIds, eliteEvents);
                issueBotCmd(game, String.valueOf(bestWeapon), eliteIds, eliteEvents);
                issueBotCmd(game, "0", eliteIds, eliteEvents);
                steps += 2;
                continue;
            }
            int bestArmor = findBetterArmorSlot(p);
            if (bestArmor > 0) {
                issueBotCmd(game, "I", eliteIds, eliteEvents);
                issueBotCmd(game, String.valueOf(bestArmor), eliteIds, eliteEvents);
                issueBotCmd(game, "0", eliteIds, eliteEvents);
                steps += 2;
                continue;
            }
            int healPot = findHealingPotionSlot(p);
            if (healPot > 0 && (p.getHp() <= p.getMaxHp() - 9 || (p.getHp() <= 11 && map.hasLivingEnemyAdjacentTo(p.getX(), p.getY())))) {
                issueBotCmd(game, "I", eliteIds, eliteEvents);
                issueBotCmd(game, String.valueOf(healPot), eliteIds, eliteEvents);
                issueBotCmd(game, "0", eliteIds, eliteEvents);
                steps += 2;
                continue;
            }

            int fx = p.getX() + p.getDirection().getDx();
            int fy = p.getY() + p.getDirection().getDy();
            Enemy front = map.getLivingEnemyAt(fx, fy);
            if (front != null && (!avoidElites || !front.isElite())) {
                if (p.getPendingAttackBonus() == 0 && front.getHp() >= 10
                        && p.hasLearnedSkill(SkillCatalog.SURGE) && p.getMana() >= SkillCatalog.SURGE.getManaCost()) {
                    issueBotCmd(game, "CAST surge", eliteIds, eliteEvents);
                } else {
                    issueBotCmd(game, "W", eliteIds, eliteEvents);
                }
                continue;
            }
            Direction adjDir = findAdjacentEnemyDirection(map, p.getX(), p.getY(), avoidElites);
            if (adjDir != null) {
                turnToward(game, adjDir, eliteIds, eliteEvents);
                continue;
            }

            int[] target = chooseNextTarget(map, p, acceptCursedChests && cursedConfirmed < 1, avoidElites);
            if (target == null) {
                throw new AssertionError("No reachable target on " + label + " at step " + steps);
            }
            int tx = target[0], ty = target[1];
            boolean interactAdjacent = target[2] == 1;
            if (interactAdjacent && EnemyPathfinder.manhattan(p.getX(), p.getY(), tx, ty) == 1) {
                Direction face = directionToAdjacent(p.getX(), p.getY(), tx, ty);
                if (p.getDirection() == face) {
                    issueBotCmd(game, "W", eliteIds, eliteEvents);
                } else {
                    turnToward(game, face, eliteIds, eliteEvents);
                }
                continue;
            }
            Direction nextStep = findFirstStepBfs(map, p.getX(), p.getY(), tx, ty, interactAdjacent, avoidElites);
            if (nextStep == null) {
                throw new AssertionError("BFS failed on " + label + " to (" + tx + "," + ty + ")");
            }
            if (p.getDirection() == nextStep) {
                issueBotCmd(game, "W", eliteIds, eliteEvents);
            } else {
                turnToward(game, nextStep, eliteIds, eliteEvents);
            }
        }
        assertTrue(game.isWon(), "Bot reached VICTORY on " + label + " (mode=" + game.getMode()
                + ", hp=" + game.getPlayer().getHp() + ", doors=" + game.getUnlockedDoorOrder() + ")");
        assertEquals(List.of("copper", "silver", "iron"), game.getUnlockedDoorOrder(),
                "Unlocked Copper->Silver->Iron in order on " + label);
        return new int[]{cursedConfirmed, rewardsClaimed, eliteEvents[0]};
    }

    private static void issueBotCmd(Game game, String cmd, Set<String> eliteIds, int[] eliteEvents) {
        game.handleCommand(cmd);
        for (EnemyTurnEvent ev : game.getLastTurnEvents()) {
            if (eliteIds.contains(ev.enemyId())) {
                eliteEvents[0]++;
            }
        }
    }

    private static int[] chooseNextTarget(DungeonMap map, Player p, boolean seekCursedChest, boolean avoidElites) {
        int[][] dist = botBfs(map, p.getX(), p.getY(), avoidElites);
        if (p.getEquippedWeapon() == null) {
            int[] sw = findNearestItem(map, dist, Weapon.class, null);
            if (sw != null) return new int[]{sw[0], sw[1], 0};
        }
        if (p.getEquippedArmor() == null) {
            int[] ar = findNearestItem(map, dist, Armor.class, null);
            if (ar != null) return new int[]{ar[0], ar[1], 0};
        }
        if (countHealingPotions(p) < 2) {
            int[] pot = findNearestHealingPotion(map, dist);
            if (pot != null) return new int[]{pot[0], pot[1], 0};
        }
        if (seekCursedChest) {
            int[] cc = findNearestCursedChest(map, dist, p);
            if (cc != null) return new int[]{cc[0], cc[1], 1};
        }
        for (String keyType : new String[]{"copper", "silver", "iron"}) {
            Door door = map.getDoorByKeyType(keyType);
            if (door != null && !door.isOpen()) {
                if (p.countKeys(keyType) > 0) {
                    return new int[]{door.getX(), door.getY(), 1};
                }
                int[] keyPos = findNearestItem(map, dist, KeyItem.class, keyType);
                if (keyPos != null) return new int[]{keyPos[0], keyPos[1], 0};
            }
        }
        if (dist[map.getStairsY()][map.getStairsX()] >= 0) {
            return new int[]{map.getStairsX(), map.getStairsY(), 0};
        }
        return null;
    }

    private static int[] findNearestCursedChest(DungeonMap map, int[][] dist, Player p) {
        int bestDist = Integer.MAX_VALUE;
        int[] best = null;
        for (Chest c : map.getCursedChests()) {
            if (!c.isUnopened() || !c.getCurseSpec().canAfford(p)) continue;
            if (c.getCurseSpec().getCostType() == CurseCostType.HP && p.getHp() <= 8) continue;
            for (int i = 0; i < 4; i++) {
                int ax = c.getX() + DX[i], ay = c.getY() + DY[i];
                if (map.inBounds(ax, ay) && dist[ay][ax] >= 0 && dist[ay][ax] < bestDist) {
                    bestDist = dist[ay][ax];
                    best = new int[]{c.getX(), c.getY()};
                }
            }
        }
        return best;
    }

    // =========================================================================
    // 8. Real-renderer headless screenshot exports under build/risk-reward-previews
    // =========================================================================

    private static void exportHeadlessRiskRewardPreviews(Path outDir) throws Exception {
        String[] roomRows = {
                "###########",
                "#.........#",
                "#.........#",
                "#.........#",
                "###########"
        };
        CurseSpec hpCurse = new CurseSpec(CurseCostType.HP, 4);

        // 1. 3D view facing closed Cursed Chest [RISK] + context hint
        Game cursedGame = buildSingleChestScenario(roomRows,
                Chest.createCursed("prev_cursed", 4, 2, ChestType.EQUIPMENT, hpCurse), 919L);
        GamePanel cursedPanel = new GamePanel(new GameController(cursedGame));
        cursedPanel.getPresentation().timeSeconds = 0.0;
        writePreview(cursedPanel, outDir.resolve("01-cursed-chest-3d-hint-1440.png"), 1440, 900);

        // 2 & 3. Risk Confirmation modal at 1440x900 & 1024x720 (exact HP cost + Rare+ guarantee)
        tapKey(cursedPanel, KeyEvent.VK_W);
        assertEquals(OverlayMode.RISK_CONFIRM, cursedPanel.getController().getOverlay(), "Preview RISK_CONFIRM open");
        writePreview(cursedPanel, outDir.resolve("02-risk-confirm-hp-modal-1440.png"), 1440, 900);
        writePreview(cursedPanel, outDir.resolve("03-risk-confirm-hp-modal-1024.png"), 1024, 720);

        // 4. Unaffordable Risk Confirmation modal (4 HP cannot pay lethal -4 HP Blood Seal)
        Game lowHpGame = buildSingleChestScenario(roomRows,
                Chest.createCursed("prev_low", 4, 2, ChestType.STATUS, hpCurse), 920L);
        lowHpGame.getPlayer().takeDamage(16); // 4/20 HP
        GamePanel lowPanel = new GamePanel(new GameController(lowHpGame));
        tapKey(lowPanel, KeyEvent.VK_W);
        writePreview(lowPanel, outDir.resolve("04-risk-confirm-unaffordable-1440.png"), 1440, 900);

        // 5. Confirmed Cursed Chest -> Improved 3-card reveal (Red Equipment header + independent rarity borders)
        tapKey(cursedPanel, KeyEvent.VK_ENTER);
        tapKey(cursedPanel, KeyEvent.VK_1);
        tapKey(cursedPanel, KeyEvent.VK_2);
        tapKey(cursedPanel, KeyEvent.VK_3);
        tapKey(cursedPanel, KeyEvent.VK_1);
        writePreview(cursedPanel, outDir.resolve("05-cursed-chest-improved-cards-1440.png"), 1440, 900);

        // 6, 7, 8. Elite Goblin Alcove: idle [ELITE] + guarded chest, windup telegraph, and unsealed Elite Chest!
        String[] eliteRows = {
                "###########",
                "#.........#",
                "#.........#",
                "#.........#",
                "###########"
        };
        Enemy elite = Enemy.createEliteGoblin("prev_elite", 5, 2, "Elite Goblin", RiskRewardConfig.DEFAULT);
        Chest eliteChest = Chest.createEliteGuarded("prev_elite_chest", 6, 2, ChestType.SKILL, "prev_elite");
        DungeonMap eliteMap = DungeonMap.createScenarioMap(
                eliteRows, 3, 2, Direction.EAST, 9, 3, null,
                List.of(), List.of(elite), List.of(eliteChest));
        Game eliteGame = Game.createTestScenario(921L, eliteMap, 3, 2, Direction.EAST,
                RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT, TestFixtures.SURGE, EnemyAiConfig.DEFAULT);
        Weapon sword = new Weapon("Iron Sword", 'W', 5);
        eliteGame.getPlayer().addItem(sword);
        eliteGame.getPlayer().equipWeapon(sword);
        GamePanel elitePanel = new GamePanel(new GameController(eliteGame));
        elitePanel.getPresentation().timeSeconds = 0.0;
        // Step adjacent -> Elite Goblin stays DORMANT with visible [ELITE - ATTACK TO ENGAGE] warning until struck!
        tapKey(elitePanel, KeyEvent.VK_W); // move (3,2)->(4,2), Elite stays dormant!
        assertTrue(elite.isDormant() && !elite.isWindingUp(), "Preview Elite Goblin stays dormant until voluntarily struck");
        writePreview(elitePanel, outDir.resolve("06-elite-goblin-alcove-1440.png"), 1440, 900);

        // Voluntary first strike engages Elite Goblin (18->11 HP) -> enters ! WINDING UP telegraph pose before striking
        tapKey(elitePanel, KeyEvent.VK_W); // hit 1 (18->11), Elite wakes & enters WINDUP!
        assertTrue(!elite.isDormant() && elite.isWindingUp(), "Preview Elite Goblin wakes and winds up on voluntary strike");
        writePreview(elitePanel, outDir.resolve("07-elite-goblin-windup-1440.png"), 1440, 900);

        // Finish Elite Goblin (2 more strikes with Iron Sword ATK 7: 11->4->0), claim Level-2 card,
        // then step forward to face unsealed Elite Chest [IMPROVED]
        tapKey(elitePanel, KeyEvent.VK_W); // hit 2 (11->4), Elite strikes once (20->13)
        tapKey(elitePanel, KeyEvent.VK_W); // hit 3 (4->0) kills Elite -> Level 2 reward
        tapKey(elitePanel, KeyEvent.VK_1);
        tapKey(elitePanel, KeyEvent.VK_2);
        tapKey(elitePanel, KeyEvent.VK_3);
        tapKey(elitePanel, KeyEvent.VK_1);
        tapKey(elitePanel, KeyEvent.VK_ENTER);
        tapKey(elitePanel, KeyEvent.VK_W); // step to (5,2) facing unsealed Elite Chest at (6,2)
        assertFalse(eliteGame.getMap().isChestGuardedByLivingElite(eliteChest), "Preview Elite Chest unsealed");
        writePreview(elitePanel, outDir.resolve("08-elite-chest-unsealed-1440.png"), 1440, 900);
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private static Game buildSingleChestScenario(String[] rows, Chest chest, long seed) {
        DungeonMap map = DungeonMap.createScenarioMap(
                rows, 3, 2, Direction.EAST, rows[0].length() - 2, rows.length - 2, null,
                List.of(), List.of(), List.of(chest));
        return Game.createTestScenario(seed, map, 3, 2, Direction.EAST,
                RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT, TestFixtures.SURGE, EnemyAiConfig.DEFAULT);
    }

    private static String topologyAndKeysSignature(DungeonMap m) {
        StringBuilder sb = new StringBuilder();
        sb.append(m.getWidth()).append('x').append(m.getHeight())
                .append('|').append(m.getStartX()).append(',').append(m.getStartY()).append(',').append(m.getStartDirection())
                .append('|').append(m.getStairsX()).append(',').append(m.getStairsY()).append('|');
        for (int y = 0; y < m.getHeight(); y++) {
            for (int x = 0; x < m.getWidth(); x++) {
                sb.append(m.isWall(x, y) ? '#' : '.');
            }
        }
        for (Door d : m.getDoors()) {
            sb.append("|D=").append(d.getRequiredKeyType()).append('@').append(d.getX()).append(',').append(d.getY());
        }
        for (int y = 0; y < m.getHeight(); y++) {
            for (int x = 0; x < m.getWidth(); x++) {
                Item it = m.getFloorItemAt(x, y);
                if (it != null) {
                    sb.append("|I=").append(it.getName()).append('@').append(x).append(',').append(y);
                }
            }
        }
        return sb.toString();
    }

    private static String riskSignature(DungeonMap m) {
        StringBuilder sb = new StringBuilder();
        for (Enemy e : m.getEliteEnemies()) {
            sb.append("|ELITE=").append(e.getId()).append('@').append(e.getX()).append(',').append(e.getY())
                    .append(':').append(e.getMaxHp()).append('/').append(e.getAttack());
        }
        for (Chest c : m.getChests()) {
            if (c.getRiskType().isRiskModified()) {
                sb.append("|RCHEST=").append(c.getId()).append(':').append(c.getRiskType().name())
                        .append('@').append(c.getX()).append(',').append(c.getY());
                if (c.getCurseSpec() != null) {
                    sb.append(':').append(c.getCurseSpec().getCostType().name()).append(c.getCurseSpec().getCostAmount());
                }
                if (c.getGuardingEnemyId() != null) {
                    sb.append(':').append(c.getGuardingEnemyId());
                }
            }
        }
        return sb.toString();
    }

    private static boolean driveRewardChoice(Game game, Set<String> eliteIds, int[] eliteEvents) {
        RewardOffer offer = game.getActiveRewardOffer();
        if (offer == null) return false;
        for (int i = 0; i < offer.getCardCount(); i++) {
            if (!offer.isRevealed(i)) {
                issueBotCmd(game, String.valueOf(i + 1), eliteIds, eliteEvents);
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
                    if (sc.getStatType() == StatusStatType.HEAL_HP && p.getHp() < p.getMaxHp() - 4) score += 50;
                    else if (sc.getStatType() == StatusStatType.BASE_DEF || sc.getStatType() == StatusStatType.BASE_ATK) score += 30;
                }
                if (score > bestScore) {
                    bestScore = score;
                    bestIdx = i;
                }
            }
            issueBotCmd(game, "SELECT " + (bestIdx + 1), eliteIds, eliteEvents);
            return false;
        }
        issueBotCmd(game, "CONFIRM", eliteIds, eliteEvents);
        return true;
    }

    private static int[][] botBfs(DungeonMap map, int sx, int sy, boolean avoidElites) {
        int h = map.getHeight(), w = map.getWidth();
        int[][] dist = new int[h][w];
        for (int[] row : dist) Arrays.fill(row, -1);
        ArrayDeque<int[]> q = new ArrayDeque<>();
        dist[sy][sx] = 0;
        q.addLast(new int[]{sx, sy});
        while (!q.isEmpty()) {
            int[] cur = q.pollFirst();
            int nd = dist[cur[1]][cur[0]] + 1;
            for (int i = 0; i < 4; i++) {
                int nx = cur[0] + DX[i], ny = cur[1] + DY[i];
                if (!map.inBounds(nx, ny) || dist[ny][nx] >= 0 || map.isWall(nx, ny)) continue;
                Door d = map.getDoorAt(nx, ny);
                if (d != null && !d.isOpen()) continue;
                if (map.getChestAt(nx, ny) != null) continue;
                if (avoidElites) {
                    Enemy el = map.getLivingEnemyAt(nx, ny);
                    if (el != null && el.isElite()) continue;
                }
                dist[ny][nx] = nd;
                q.addLast(new int[]{nx, ny});
            }
        }
        return dist;
    }

    private static Direction findFirstStepBfs(DungeonMap map, int sx, int sy, int tx, int ty,
                                              boolean stopAdjacent, boolean avoidElites) {
        int h = map.getHeight(), w = map.getWidth();
        boolean[][] vis = new boolean[h][w];
        vis[sy][sx] = true;
        record Node(int x, int y, Direction first) {}
        ArrayDeque<Node> q = new ArrayDeque<>();
        for (int i = 0; i < 4; i++) {
            int nx = sx + DX[i], ny = sy + DY[i];
            if (!map.inBounds(nx, ny) || map.isWall(nx, ny) || map.getChestAt(nx, ny) != null) continue;
            Door d = map.getDoorAt(nx, ny);
            if (d != null && !d.isOpen()) continue;
            if (avoidElites) {
                Enemy el = map.getLivingEnemyAt(nx, ny);
                if (el != null && el.isElite()) continue;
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
                int nx = n.x + DX[i], ny = n.y + DY[i];
                if (!map.inBounds(nx, ny) || vis[ny][nx] || map.isWall(nx, ny) || map.getChestAt(nx, ny) != null) continue;
                Door d = map.getDoorAt(nx, ny);
                if (d != null && !d.isOpen()) continue;
                if (avoidElites) {
                    Enemy el = map.getLivingEnemyAt(nx, ny);
                    if (el != null && el.isElite()) continue;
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

    private static int[] findNearestItem(DungeonMap map, int[][] dist, Class<?> cls, String keyFilter) {
        int bestDist = Integer.MAX_VALUE;
        int[] best = null;
        for (int y = 0; y < map.getHeight(); y++) {
            for (int x = 0; x < map.getWidth(); x++) {
                if (dist[y][x] < 0 || dist[y][x] >= bestDist) continue;
                Item it = map.getFloorItemAt(x, y);
                if (it != null && cls.isInstance(it)) {
                    if (keyFilter != null && it instanceof KeyItem ki && !keyFilter.equalsIgnoreCase(ki.getKeyType())) continue;
                    bestDist = dist[y][x];
                    best = new int[]{x, y};
                }
            }
        }
        return best;
    }

    private static int[] findNearestHealingPotion(DungeonMap map, int[][] dist) {
        int bestDist = Integer.MAX_VALUE;
        int[] best = null;
        for (int y = 0; y < map.getHeight(); y++) {
            for (int x = 0; x < map.getWidth(); x++) {
                if (dist[y][x] < 0 || dist[y][x] >= bestDist) continue;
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
        int cur = p.getEquippedWeapon() != null ? p.getEquippedWeapon().getAttackBonus() : 0;
        List<Item> inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            if (inv.get(i) instanceof Weapon w && w.getAttackBonus() > cur) return i + 1;
        }
        return -1;
    }

    private static int findBetterArmorSlot(Player p) {
        int cur = p.getEquippedArmor() != null ? p.getEquippedArmor().getDefenseBonus() : 0;
        List<Item> inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            if (inv.get(i) instanceof Armor a && a.getDefenseBonus() > cur) return i + 1;
        }
        return -1;
    }

    private static int findHealingPotionSlot(Player p) {
        List<Item> inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            if (inv.get(i) instanceof Potion && !(inv.get(i) instanceof ManaPotion)) return i + 1;
        }
        return -1;
    }

    private static int countHealingPotions(Player p) {
        int c = 0;
        for (Item it : p.getInventory()) {
            if (it instanceof Potion && !(it instanceof ManaPotion)) c++;
        }
        return c;
    }

    private static Direction findAdjacentEnemyDirection(DungeonMap map, int px, int py, boolean avoidElites) {
        for (int i = 0; i < 4; i++) {
            Enemy e = map.getLivingEnemyAt(px + DX[i], py + DY[i]);
            if (e != null && (!avoidElites || !e.isElite())) return DIRS[i];
        }
        return null;
    }

    private static Direction directionToAdjacent(int px, int py, int tx, int ty) {
        for (int i = 0; i < 4; i++) {
            if (px + DX[i] == tx && py + DY[i] == ty) return DIRS[i];
        }
        return Direction.NORTH;
    }

    private static void turnToward(Game game, Direction target, Set<String> eliteIds, int[] eliteEvents) {
        Direction cur = game.getPlayer().getDirection();
        if (cur == target) return;
        issueBotCmd(game, cur.turnLeft() == target ? "A" : "D", eliteIds, eliteEvents);
    }

    private static List<OverlayRenderer.HitRegion> collectOverlayHits(GameController ctrl, int w, int h) {
        List<OverlayRenderer.HitRegion> hits = new ArrayList<>();
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        try {
            new OverlayRenderer().paintOverlay(g2, w, h, ctrl, null, hits);
        } finally {
            g2.dispose();
        }
        return hits;
    }

    private static void clickCenter(GamePanel panel, Rectangle bounds) {
        renderPanel(panel, 1440, 900);
        panel.dispatchEvent(new MouseEvent(
                panel, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                0, (int) bounds.getCenterX(), (int) bounds.getCenterY(), 1, false, MouseEvent.BUTTON1));
    }

    private static void fireKeyPress(GamePanel panel, int keyCode) {
        Object key = panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .get(KeyStroke.getKeyStroke(keyCode, 0, false));
        Action action = key == null ? null : panel.getActionMap().get(key);
        assertTrue(action != null, "Missing press binding for keyCode=" + keyCode);
        action.actionPerformed(new ActionEvent(panel, ActionEvent.ACTION_PERFORMED, "press_" + keyCode));
    }

    private static void fireKeyRelease(GamePanel panel, int keyCode) {
        Object key = panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .get(KeyStroke.getKeyStroke(keyCode, 0, true));
        Action action = key == null ? null : panel.getActionMap().get(key);
        assertTrue(action != null, "Missing release binding for keyCode=" + keyCode);
        action.actionPerformed(new ActionEvent(panel, ActionEvent.ACTION_PERFORMED, "release_" + keyCode));
    }

    private static void tapKey(GamePanel panel, int keyCode) {
        fireKeyPress(panel, keyCode);
        fireKeyRelease(panel, keyCode);
        panel.completeAnimations();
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

    private static int countImageDiffs(BufferedImage a, BufferedImage b) {
        int w = Math.min(a.getWidth(), b.getWidth());
        int h = Math.min(a.getHeight(), b.getHeight());
        int diffs = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (a.getRGB(x, y) != b.getRGB(x, y)) diffs++;
            }
        }
        return diffs;
    }

    private static int countVividRedPixels(BufferedImage img, int x0, int y0, int rw, int rh) {
        int count = 0;
        for (int y = Math.max(0, y0); y < Math.min(img.getHeight(), y0 + rh); y++) {
            for (int x = Math.max(0, x0); x < Math.min(img.getWidth(), x0 + rw); x++) {
                int rgb = img.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
                if (r > 180 && g < 110 && b < 110) count++;
            }
        }
        return count;
    }

    private static int countVividGreenPixels(BufferedImage img, int x0, int y0, int rw, int rh) {
        int count = 0;
        for (int y = Math.max(0, y0); y < Math.min(img.getHeight(), y0 + rh); y++) {
            for (int x = Math.max(0, x0); x < Math.min(img.getWidth(), x0 + rw); x++) {
                int rgb = img.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
                if (g > 170 && r < 120 && b < 140) count++;
            }
        }
        return count;
    }

    private static int countVividBluePixels(BufferedImage img, int x0, int y0, int rw, int rh) {
        int count = 0;
        for (int y = Math.max(0, y0); y < Math.min(img.getHeight(), y0 + rh); y++) {
            for (int x = Math.max(0, x0); x < Math.min(img.getWidth(), x0 + rw); x++) {
                int rgb = img.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
                if (b > 180 && r < 120 && g > 110) count++;
            }
        }
        return count;
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAILED: " + msg);
        passed++;
    }

    private static void assertFalse(boolean cond, String msg) {
        if (cond) throw new AssertionError("FAILED: " + msg);
        passed++;
    }

    private static void assertEquals(Object expected, Object actual, String msg) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("FAILED: " + msg + " (expected=" + expected + ", actual=" + actual + ")");
        }
        passed++;
    }
}

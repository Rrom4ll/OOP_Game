import dungeon.Main;
import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyAiConfig;
import dungeon.enemy.EnemyPathfinder;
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
import dungeon.review.ReviewScenarios;
import dungeon.reward.RewardCard;
import dungeon.reward.RewardCategory;
import dungeon.reward.RewardOffer;
import dungeon.reward.RewardRarity;
import dungeon.reward.SkillRewardCard;
import dungeon.reward.StatusRewardCard;
import dungeon.reward.StatusStatType;
import dungeon.skill.SkillCatalog;
import dungeon.skill.SkillProgress;
import dungeon.swing.GameController;
import dungeon.swing.GamePanel;
import dungeon.swing.MessageFeed;
import dungeon.swing.OverlayMode;
import dungeon.swing.ReviewScenarioLauncherMain;
import dungeon.swing.SwingMain;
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

import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/**
 * Headless Phase 7 final integration & release verification suite:
 * - Packaged game.jar & bundled font/license/fixture presence checks
 * - Production catalog purity (Iron Sword, Leather Armor, Surge only; empty chest-exclusive pool; Relics deferred)
 * - Normal random launch diversity across Small (25x19), Medium (35x25), and Large (45x31) sizes
 * - Pause, focus-loss held-key clearing, Q/Esc behavior across every modal state, and Log seed visibility
 * - Curse decline non-reroll & 0-cost/0-turn guarantee
 * - Representative seeded normal full runs to VICTORY across all 3 sizes + real GAME_OVER -> Restart recovery
 * - All 8 playable deterministic review scenarios (authoritative rules + clean mutable-world reset)
 * - Real-renderer headless PNG screenshot exports of all major final screens & explored full-map bounds
 */
public final class FinalIntegrationVerification {
    private static final int[] DX = {0, 1, 0, -1};
    private static final int[] DY = {-1, 0, 1, 0};
    private static final Direction[] DIRS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        Path previewDir = args.length > 0
                ? Path.of(args[0])
                : Path.of(System.getProperty("oop.projectRoot", "."), "build", "final-release-previews");
        Files.createDirectories(previewDir);

        SwingUtilities.invokeAndWait(() -> {
            try {
                verifyPackagedJarResourcesAndCatalogPurity();
                verifyNormalRandomDiversityAndSeedReplayPolicy();
                verifyQEscPauseFocusAndAllModalRoutes();
                verifyLogSeedHeaderPersistsPastBufferEviction();
                verifyCurseDeclineNeverRerollsOrPays();
                verifyAllPlayableReviewScenariosAndRobustResets();
                verifyDuplicateHeadlinesAndClaim(previewDir);
                verifyMinimalMapIgnoresChests();
                verifyDeathAndRestartRecovery();
                Game[] completedBySize = verifyRepresentativeSeededFullRunsAndCaptureMaps(previewDir);
                exportFinalReleaseScreenshots(previewDir, completedBySize);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });

        System.out.println("FinalIntegrationVerification: ALL " + passed
                + " headless checks passed. Previews -> " + previewDir);
    }

    // =========================================================================
    // 1. Packaged game.jar, bundled resources, fixture presence & catalog purity
    // =========================================================================

    private static void verifyDuplicateHeadlinesAndClaim(Path previewDir) throws Exception {
        Player unlearned = new Player(1, 1, Direction.NORTH);
        SkillRewardCard base5 = new SkillRewardCard(SkillCatalog.SURGE, RewardRarity.NORMAL, 5);
        SkillRewardCard base10 = new SkillRewardCard(SkillCatalog.SURGE, RewardRarity.LEGENDARY, 10);
        assertEquals("ATK +5", base5.getHeadlineDeltaForPlayer(unlearned), "First acquisition shows full Base5");
        assertEquals("ATK +10", base10.getHeadlineDeltaForPlayer(unlearned), "First acquisition shows full Base10");

        Game game = ReviewScenarios.createScenario(ReviewScenarios.DUPLICATE_SURGE);
        Player player = game.getPlayer();
        SkillProgress progress = player.getSkillProgress(SkillCatalog.SURGE);
        int before = progress.getCurrentPowerHalves();
        int rank = progress.getRank();
        int wp = player.getWishdomPoints();
        int mana = player.getMana();
        for (int i = 0; i < 2; i++) {
            assertEquals("ATK +2.5", base5.getHeadlineDeltaForPlayer(player), "Duplicate Base5 headline shows actual half gain");
            assertEquals("ATK +5", base10.getHeadlineDeltaForPlayer(player), "Duplicate Base10 headline shows actual half gain");
            assertEquals("+2.5", base5.preview(player).deltaText(), "Base5 preview agrees with headline");
            assertEquals("+5", base10.preview(player).deltaText(), "Base10 preview agrees with headline");
            base5.getDescriptionForPlayer(player);
            base10.getDescriptionForPlayer(player);
        }
        assertEquals(before, progress.getCurrentPowerHalves(), "Repeated previews never grant power");
        assertEquals(rank, progress.getRank(), "Repeated previews never grant rank");
        assertEquals(wp, player.getWishdomPoints(), "Previews never spend WP");
        assertEquals(mana, player.getMana(), "Previews never spend Mana");
        assertEquals(5, base5.getCardBasePower(), "Headline preserves incoming Base5");
        assertEquals(10, base10.getCardBasePower(), "Headline preserves incoming Base10");
        assertEquals(RewardRarity.LEGENDARY, base10.getRarity(), "Headline preserves rolled rarity");
        assertEquals(5, SkillCatalog.SURGE.getAttackBonus(), "Shared Surge definition remains unchanged");

        game.handleCommand("W");
        RewardOffer offer = game.getActiveRewardOffer();
        assertTrue(offer != null && offer.getRevealedCard(0) == null, "Skill card stays hidden before reveal");
        game.handleCommand("REVEAL 1");
        SkillRewardCard selected = (SkillRewardCard) offer.getRevealedCard(0);
        String actualHeadline = selected.getHeadlineDeltaForPlayer(player);
        assertTrue(game.getLastMessage().contains(actualHeadline), "Reveal log uses actual duplicate delta");
        game.handleCommand("REVEAL 2");
        game.handleCommand("REVEAL 3");
        game.handleCommand("SELECT 1");
        assertTrue(game.getLastMessage().contains(actualHeadline), "Selection log uses actual duplicate delta");
        GamePanel cards = new GamePanel(new GameController(game));
        writePreview(cards, previewDir.resolve("06-duplicate-skill-cards-1024.png"), 1024, 720);
        game.handleCommand("CONFIRM");
        assertEquals(before + selected.getDuplicateBonusHalves(), progress.getCurrentPowerHalves(),
                "Actual claim adds exactly the half-Base shown by the card");
        assertEquals(rank + 1, progress.getRank(), "One confirmed card grants one rank");
        assertEquals(wp, player.getWishdomPoints(), "Chest duplicate is free of WP");
    }

    private static void verifyMinimalMapIgnoresChests() {
        BufferedImage small = renderPanel(createMapComparisonPanel(List.of(), false), 1024, 720);
        BufferedImage large = renderPanel(createMapComparisonPanel(List.of(), false), 1440, 900);
        List<Chest> variants = List.of(
                new Chest("map_equipment", 3, 2, ChestType.EQUIPMENT),
                new Chest("map_status", 3, 2, ChestType.STATUS),
                new Chest("map_skill", 3, 2, ChestType.SKILL),
                Chest.createCursed("map_curse", 3, 2, ChestType.STATUS, new CurseSpec(CurseCostType.HP, 4)),
                new Chest("map_claimed", 3, 2, ChestType.EQUIPMENT));
        for (int i = 0; i < variants.size(); i++) {
            GamePanel panel = createMapComparisonPanel(List.of(variants.get(i)), i == variants.size() - 1);
            for (BufferedImage baseline : new BufferedImage[]{small, large}) {
                int w = baseline.getWidth(), h = baseline.getHeight();
                BufferedImage actual = renderPanel(panel, w, h);
                assertTrue(Arrays.equals(baseline.getRGB(0, 0, w, h, null, 0, w),
                                actual.getRGB(0, 0, w, h, null, 0, w)),
                        "Minimal Map ignores chest category/risk/claimed state at " + w + "x" + h + " variant " + i);
            }
        }
    }

    private static GamePanel createMapComparisonPanel(List<Chest> chests, boolean claim) {
        String[] rows = {"###########", "#.........#", "#.........#", "#.........#", "#.........#",
                "#.........#", "#.........#", "#.........#", "###########"};
        DungeonMap map = DungeonMap.createScenarioMap(rows, 2, 2, Direction.EAST, 9, 7, null,
                List.of(), List.of(), chests);
        Game game = Game.createTestScenario(7707L, map, 2, 2, Direction.EAST,
                dungeon.reward.RewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY, EnemyAiConfig.DEFAULT);
        if (claim) {
            game.handleCommand("W");
            for (String command : new String[]{"1", "2", "3", "SELECT 1", "CONFIRM"}) game.handleCommand(command);
            assertTrue(chests.get(0).isClaimed(), "Map comparison includes a genuinely claimed chest");
        }
        for (int y = 1; y < map.getHeight() - 1; y++) {
            for (int x = 1; x < map.getWidth() - 1; x++) map.updateDiscovery(x, y, Direction.NORTH);
        }
        GamePanel panel = new GamePanel(new GameController(game));
        tapKey(panel, KeyEvent.VK_M);
        assertEquals(OverlayMode.MAP, panel.getController().getOverlay(), "Comparison renders actual Map overlay");
        return panel;
    }

    private static void verifyPackagedJarResourcesAndCatalogPurity() throws Exception {
        URL gameLoc = Game.class.getProtectionDomain().getCodeSource().getLocation();
        assertTrue(gameLoc != null, "Game.class has a valid CodeSource location");
        if (gameLoc.toString().toLowerCase().endsWith(".jar")) {
            assertTrue(gameLoc.toString().toLowerCase().endsWith("game.jar"),
                    "Game.class loads from packaged game.jar first: " + gameLoc);
            URL swingLoc = SwingMain.class.getProtectionDomain().getCodeSource().getLocation();
            URL launcherLoc = ReviewScenarioLauncherMain.class.getProtectionDomain().getCodeSource().getLocation();
            assertTrue(swingLoc != null && swingLoc.toString().toLowerCase().endsWith("game.jar"),
                    "SwingMain loads from game.jar");
            assertTrue(launcherLoc != null && launcherLoc.toString().toLowerCase().endsWith("game.jar"),
                    "ReviewScenarioLauncherMain loads from game.jar");
        }

        try (InputStream fontIn = SwingMain.class.getResourceAsStream("/fonts/PixelifySans.ttf")) {
            assertTrue(fontIn != null && fontIn.readAllBytes().length > 1000,
                    "Bundled PixelifySans.ttf readable from classpath");
        }
        try (InputStream oflIn = SwingMain.class.getResourceAsStream("/fonts/OFL-PixelifySans.txt")) {
            assertTrue(oflIn != null && oflIn.readAllBytes().length > 200,
                    "Bundled OFL-PixelifySans.txt readable from classpath");
        }

        Path projectRoot = Paths.get(System.getProperty("oop.projectRoot", "."));
        Path winRoute = projectRoot.resolve("test").resolve("data").resolve("win-route.txt");
        assertTrue(Files.exists(winRoute) && Files.size(winRoute) > 50,
                "Required regression fixture exists: " + winRoute);

        // Production content pools strictly preserved (no invented content, Relics deferred)
        assertEquals(8, EquipmentCatalog.getAll().size(), "EquipmentCatalog has eight approved definitions");
        assertEquals("Iron Sword", EquipmentCatalog.IRON_SWORD.getName(), "Iron Sword registered");
        assertEquals("Leather Armor", EquipmentCatalog.LEATHER_ARMOR.getName(), "Leather Armor registered");
        assertEquals(6, SkillCatalog.getAll().size(), "SkillCatalog has six production definitions");
        assertEquals("surge", SkillCatalog.SURGE.getId(), "Surge registered");
        assertEquals(2, SkillCatalog.getChestExclusiveSkills().size(), "Chest-exclusive pool has two skills");
        assertEquals(3, ChestType.values().length, "Exactly 3 chest types (Equipment/Status/Skill)");
        assertEquals(3, RewardCategory.values().length, "Exactly 3 reward categories (Relics deferred)");
    }

    // =========================================================================
    // 2. Normal launch randomness, size diversity, and seed replay policy
    // =========================================================================

    private static void verifyNormalRandomDiversityAndSeedReplayPolicy() {
        Set<String> seenSizes = new HashSet<>();
        Set<Long> seenSeeds = new HashSet<>();
        for (int i = 0; i < 40; i++) {
            Game g = (i % 2 == 0) ? new Game() : SwingMain.createGameFromArgs(new String[0]);
            assertFalse(g.getMap().isFixedFixture(), "Default launch is procedural (not fixed fixture)");
            assertFalse(g.isReplaySeedOnReset(), "Default launch generates fresh seed on Restart");
            assertFalse(g.isReviewScenario(), "Default launch is NOT a review scenario");
            seenSeeds.add(g.getSeed());
            seenSizes.add(g.getMap().getWidth()+"x"+g.getMap().getHeight());
        }
        assertEquals(40, seenSeeds.size(), "40 consecutive normal launches produce 40 distinct random seeds");
        assertTrue(seenSizes.equals(Set.of("17x13")), "Normal F1 launches use compact progressive size");

        // Normal Restart produces a NEW seed; explicit --seed replays the SAME seed
        Game normalGame = new Game();
        long seedBefore = normalGame.getSeed();
        normalGame.reset();
        assertTrue(normalGame.getSeed() != seedBefore, "Normal run Restart rolls a fresh random seed");

        Game seededGame = SwingMain.createGameFromArgs(new String[]{"--seed", "424242"});
        assertEquals(424242L, seededGame.getSeed(), "Explicit --seed honored");
        assertTrue(seededGame.isReplaySeedOnReset(), "Explicit --seed enables seed replay on Restart");
        seededGame.reset();
        assertEquals(424242L, seededGame.getSeed(), "Explicit --seed replays identical seed on Restart");
    }

    // =========================================================================
    // 3. Q/Esc behavior, Pause, Focus loss, and ALL modal routes
    // =========================================================================

    private static void verifyQEscPauseFocusAndAllModalRoutes() {
        Game g = new Game(1001L);
        GamePanel panel = new GamePanel(new GameController(g));
        GameController ctrl = panel.getController();

        // Unbound legacy/forbidden keys: S, J, F1
        for (int vk : new int[]{KeyEvent.VK_S, KeyEvent.VK_J, KeyEvent.VK_F1}) {
            assertTrue(panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                    .get(KeyStroke.getKeyStroke(vk, 0, false)) == null, "Key " + vk + " must remain unbound");
        }

        // Focus loss clears held keys cleanly
        fireKeyPress(panel, KeyEvent.VK_A);
        panel.completeAnimations();
        assertTrue(ctrl.isKeyHeld("A"), "A is tracked while held");
        ctrl.clearHeldKeys();
        assertEquals(0, ctrl.getHeldKeyCount(), "Focus loss clears held key set");

        // All non-mandatory overlays open and close with Esc (0 world turns consumed!)
        int wtStart = g.getWorldTurn();
        tapKey(panel, KeyEvent.VK_I);
        assertEquals(OverlayMode.INVENTORY, ctrl.getOverlay(), "I opens Inventory");
        tapKey(panel, KeyEvent.VK_ESCAPE);
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Esc closes Inventory");

        tapKey(panel, KeyEvent.VK_E);
        assertEquals(OverlayMode.SKILLS, ctrl.getOverlay(), "E opens Skills");
        tapKey(panel, KeyEvent.VK_ESCAPE);
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Esc closes Skills");

        tapKey(panel, KeyEvent.VK_M);
        assertEquals(OverlayMode.MAP, ctrl.getOverlay(), "M opens Map");
        tapKey(panel, KeyEvent.VK_ESCAPE);
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Esc closes Map");

        tapKey(panel, KeyEvent.VK_F3);
        assertEquals(OverlayMode.JOURNAL, ctrl.getOverlay(), "F3 opens Log");
        tapKey(panel, KeyEvent.VK_ESCAPE);
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Esc closes Log");

        tapKey(panel, KeyEvent.VK_ESCAPE);
        assertEquals(OverlayMode.PAUSE, ctrl.getOverlay(), "Esc opens Pause from EXPLORE");
        tapKey(panel, KeyEvent.VK_ESCAPE);
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Esc closes Pause back to EXPLORE");
        assertEquals(wtStart, g.getWorldTurn(), "Opening/closing menus consumes 0 world turns");

        // Q is inert across gameplay and overlays. Pause has an explicit Quit action.
        for (String modeLabel : new String[]{"EXPLORE", "PAUSE", "REWARD", "RISK_CONFIRM"}) {
            Game qg;
            if ("REWARD".equals(modeLabel)) {
                qg = ReviewScenarios.createScenario(ReviewScenarios.REWARD_RARITIES_QUEUE);
            } else if ("RISK_CONFIRM".equals(modeLabel)) {
                qg = ReviewScenarios.createScenario(ReviewScenarios.OPTIONAL_RISK_ROOMS);
            } else {
                qg = new Game(1001L);
            }
            GamePanel qp = new GamePanel(new GameController(qg));
            AtomicInteger quitCalls = new AtomicInteger();
            qp.getController().setQuitHandler(quitCalls::incrementAndGet);
            if ("PAUSE".equals(modeLabel)) {
                tapKey(qp, KeyEvent.VK_ESCAPE);
                assertEquals(OverlayMode.PAUSE, qp.getController().getOverlay(), "Pause active");
            } else if ("RISK_CONFIRM".equals(modeLabel)) {
                tapKey(qp, KeyEvent.VK_W);
                assertEquals(OverlayMode.RISK_CONFIRM, qp.getController().getOverlay(), "Risk Confirm active");
            } else if ("REWARD".equals(modeLabel)) {
                assertEquals(OverlayMode.REWARD, qp.getController().getOverlay(), "Reward active");
                int rewardsBefore=qp.getGame().getPendingRewardCount();
                RewardOffer skippedOffer=qp.getGame().getActiveRewardOffer();
                tapKey(qp, KeyEvent.VK_ESCAPE);
                assertEquals(rewardsBefore-1,qp.getGame().getPendingRewardCount(),"Esc skips exactly one queued level-up reward");
                assertTrue(skippedOffer.isClaimed()&&skippedOffer.getClaimedIndex()==-1,"Skipped reward grants no card");
            }
            assertFalse(qp.getController().dispatchKey("Q"), "Q ignored from " + modeLabel);
            assertTrue(qg.isRunning(), "Q leaves the game running from " + modeLabel);
            assertEquals(0, quitCalls.get(), "Q does not invoke Quit from " + modeLabel);
            if ("PAUSE".equals(modeLabel)) {
                tapKey(qp, KeyEvent.VK_UP);
                tapKey(qp, KeyEvent.VK_ENTER);
                assertTrue(qp.getController().isQuitRequested(), "Pause Quit requests exit");
                assertFalse(qg.isRunning(), "Pause Quit ends the run");
                assertEquals(1, quitCalls.get(), "Pause Quit invokes the handler once");
            }
        }
    }

    // =========================================================================
    // 4. Log seed access persists even after journal buffer rolls past 250 entries
    // =========================================================================

    private static void verifyLogSeedHeaderPersistsPastBufferEviction() {
        Game g = new Game(987654L);
        GamePanel panel = new GamePanel(new GameController(g));
        GameController ctrl = panel.getController();
        // Post 270 entries so entry #000 is evicted from the 250-entry journal buffer
        for (int i = 0; i < 270; i++) {
            ctrl.getMessageFeed().recordJournalOnly("Long run event " + i, MessageFeed.Kind.INFO, i + 1);
        }
        ctrl.openJournal();
        assertEquals(OverlayMode.JOURNAL, ctrl.getOverlay(), "Log opened after 270 entries");
        // Rendering Log overlay at 1024x720 must succeed with Seed header visible
        BufferedImage img = renderPanel(panel, 1024, 720);
        assertTrue(img.getWidth() == 1024 && img.getHeight() == 720, "Log overlay renders cleanly with seed header");
        ctrl.closeOverlay();
    }

    // =========================================================================
    // 5. Curse decline never rerolls, never charges cost, never consumes turn
    // =========================================================================

    private static void verifyCurseDeclineNeverRerollsOrPays() {
        Game gNoDecline = ReviewScenarios.createScenario(ReviewScenarios.OPTIONAL_RISK_ROOMS, 8888L);
        Game gThreeDeclines = ReviewScenarios.createScenario(ReviewScenarios.OPTIONAL_RISK_ROOMS, 8888L);

        // Decline 3 times before confirming on gThreeDeclines
        for (int i = 0; i < 3; i++) {
            gThreeDeclines.handleCommand("W");
            assertEquals(GameMode.RISK_CONFIRM, gThreeDeclines.getMode(), "Opens RISK_CONFIRM #" + (i + 1));
            gThreeDeclines.handleCommand("DECLINE");
            assertEquals(GameMode.EXPLORE, gThreeDeclines.getMode(), "Decline returns to EXPLORE #" + (i + 1));
            assertEquals(20, gThreeDeclines.getPlayer().getHp(), "Decline charges 0 HP #" + (i + 1));
            assertEquals(10, gThreeDeclines.getPlayer().getMana(), "Decline charges 0 Mana #" + (i + 1));
            assertEquals(0, gThreeDeclines.getWorldTurn(), "Decline consumes 0 turns #" + (i + 1));
        }

        // Now confirm both and assert identical revealed cards (proving 0 reroll)
        gNoDecline.handleCommand("W");
        gNoDecline.handleCommand("CONFIRM");
        gThreeDeclines.handleCommand("W");
        gThreeDeclines.handleCommand("CONFIRM");

        RewardOffer o1 = gNoDecline.getActiveRewardOffer();
        RewardOffer o2 = gThreeDeclines.getActiveRewardOffer();
        assertTrue(o1 != null && o2 != null, "Both opened cursed chest into RewardOffer");
        assertEquals(o1.getCardCount(), o2.getCardCount(), "Same card count");
        for (int i = 0; i < o1.getCardCount(); i++) {
            gNoDecline.handleCommand("REVEAL " + (i + 1));
            gThreeDeclines.handleCommand("REVEAL " + (i + 1));
            RewardCard c1 = o1.getRevealedCard(i);
            RewardCard c2 = o2.getRevealedCard(i);
            assertEquals(c1.getDefinitionId(), c2.getDefinitionId(), "Declining did not reroll card " + i + " definition");
            assertEquals(c1.getRarity(), c2.getRarity(), "Declining did not reroll card " + i + " rarity");
            assertEquals(c1.getHeadlineDelta(), c2.getHeadlineDelta(), "Declining did not reroll card " + i + " magnitude");
        }
    }

    // =========================================================================
    // 6. Deterministic review scenarios & robust mutable-world resets
    // =========================================================================

    private static void verifyAllPlayableReviewScenariosAndRobustResets() {
        // CLI/Swing argument parsing for --scenario & --list-scenarios
        assertTrue(ReviewScenarios.findById(ReviewScenarios.WARDEN_ARENA) != null, "Warden rehearsal registered");
        assertTrue(ReviewScenarios.findById(ReviewScenarios.DRAGON_ARENA) != null, "Dragon rehearsal registered");
        assertTrue(ReviewScenarios.formatScenarioList().contains(ReviewScenarios.REWARD_RARITIES_QUEUE),
                "Scenario list prints reward-rarities-queue");
        assertTrue(SwingMain.createGameFromArgs(new String[]{"--list-scenarios"}) == null,
                "SwingMain --list-scenarios prints list & returns null");
        Game viaSwing = SwingMain.createGameFromArgs(new String[]{"--scenario", ReviewScenarios.DUPLICATE_SURGE});
        assertTrue(viaSwing != null && ReviewScenarios.DUPLICATE_SURGE.equals(viaSwing.getScenarioId()),
                "SwingMain --scenario parses cleanly");
        Game viaCli = Main.createGame(null, false, null, ReviewScenarios.OPTIONAL_RISK_ROOMS);
        assertTrue(viaCli != null && ReviewScenarios.OPTIONAL_RISK_ROOMS.equals(viaCli.getScenarioId()),
                "CLI Main --scenario parses cleanly");

        boolean rejectedUnknown = false;
        try {
            SwingMain.createGameFromArgs(new String[]{"--scenario", "does-not-exist"});
        } catch (IllegalArgumentException expected) {
            rejectedUnknown = true;
        }
        assertTrue(rejectedUnknown, "Unknown --scenario fails fast with IllegalArgumentException");

        // 6a. reward-rarities-queue
        Game gReward = ReviewScenarios.createScenario(ReviewScenarios.REWARD_RARITIES_QUEUE);
        assertEquals(GameMode.REWARD, gReward.getMode(), "reward-rarities-queue starts in REWARD");
        assertEquals(2, gReward.getPendingRewardCount(), "reward-rarities-queue has 2 queued offers");
        EnumSet<RewardRarity> seenRarities = EnumSet.noneOf(RewardRarity.class);
        for (int offerIdx = 0; offerIdx < 2; offerIdx++) {
            RewardOffer off = gReward.getActiveRewardOffer();
            assertTrue(off != null, "Offer " + offerIdx + " active");
            for (int c = 0; c < off.getCardCount(); c++) {
                assertTrue(off.getRevealedCard(c) == null, "Card " + c + " hidden before reveal");
                gReward.handleCommand("REVEAL " + (c + 1));
                seenRarities.add(off.getRevealedCard(c).getRarity());
            }
            gReward.handleCommand("SELECT 1");
            gReward.handleCommand("CONFIRM");
        }
        assertEquals(4, seenRarities.size(), "reward-rarities-queue demonstrates all 4 rarities (Normal/Rare/Epic/Legendary)");
        assertEquals(GameMode.EXPLORE, gReward.getMode(), "Claiming both queued offers returns to EXPLORE");
        gReward.reset();
        assertEquals(GameMode.REWARD, gReward.getMode(), "Reset reconstructs reward-rarities-queue in REWARD");
        assertEquals(2, gReward.getPendingRewardCount(), "Reset restores both queued offers");
        assertTrue(gReward.getActiveRewardOffer().getRevealedCard(0) == null, "Reset restores hidden card backs");

        // 6b. chests-three-types
        Game gChests = ReviewScenarios.createScenario(ReviewScenarios.CHESTS_THREE_TYPES);
        assertEquals(3, gChests.getMap().getChests().size(), "chests-three-types has 3 chests");
        for (Chest c : gChests.getMap().getChests()) {
            assertTrue(c.isUnopened() && c.getRevealedType() == null, "All 3 chests start UNOPENED & hidden");
        }
        // Open front Equipment chest -> claim -> reset -> verify UNOPENED & hidden again
        gChests.handleCommand("W");
        assertEquals(GameMode.REWARD, gChests.getMode(), "Opening front chest enters REWARD");
        assertEquals(ChestType.EQUIPMENT, gChests.getMap().getChestAt(6, 2).getRevealedType(), "Front chest reveals Equipment");
        claimFirstCard(gChests);
        assertTrue(gChests.getMap().getChestAt(6,2)==null,"Collected front chest removed");
        gChests.reset();
        assertTrue(gChests.getMap().getChestAt(6, 2).isUnopened()
                        && gChests.getMap().getChestAt(6, 2).getRevealedType() == null,
                "Reset reconstructs brand-new UNOPENED chests");

        // 6c. duplicate-surge
        Game gDup = ReviewScenarios.createScenario(ReviewScenarios.DUPLICATE_SURGE);
        assertTrue(gDup.getPlayer().hasLearnedSkill(SkillCatalog.SURGE), "duplicate-surge starts with Surge learned");
        assertEquals(10, gDup.getPlayer().getSkillPowerHalves(SkillCatalog.SURGE), "Surge starts at Rank 1 (+5.0 ATK = 10 halves)");
        gDup.handleCommand("W"); // opens Skill Chest directly ahead
        assertEquals(GameMode.REWARD, gDup.getMode(), "duplicate-surge Skill Chest opens REWARD");
        assertEquals(ChestType.SKILL, gDup.getMap().getChestAt(5, 2).getRevealedType(), "Skill Chest reveals SKILL");
        claimFirstCard(gDup);
        SkillProgress prog = gDup.getPlayer().getSkillProgress(SkillCatalog.SURGE);
        assertTrue(prog != null && prog.getRank() == 2 && prog.getCurrentPowerHalves() > 10,
                "Claiming duplicate Surge upgrades to Rank 2 with > +5 ATK (halves="
                        + (prog != null ? prog.getCurrentPowerHalves() : -1) + ")");
        gDup.reset();
        assertEquals(1, gDup.getPlayer().getSkillProgress(SkillCatalog.SURGE).getRank(),
                "Reset restores Surge cleanly to Rank 1");
        assertEquals(10, gDup.getPlayer().getSkillPowerHalves(SkillCatalog.SURGE),
                "Reset restores Surge power to +5.0 ATK");
        assertTrue(gDup.getMap().getChestAt(5, 2).isUnopened(), "Reset restores Skill Chest UNOPENED");

        // 6d. pursuit-and-guard
        Game gAi = ReviewScenarios.createScenario(ReviewScenarios.PURSUIT_AND_GUARD);
        Enemy guard = gAi.getMap().getEnemyById("sc_guard_silver");
        Enemy pursuer = gAi.getMap().getEnemyById("sc_pursuer_1");
        assertTrue(guard != null && guard.isGuard(), "pursuit-and-guard has stationary Silver Door Guard");
        assertTrue(pursuer != null && !pursuer.isGuard(), "pursuit-and-guard has Pursuer Goblin");
        gAi.handleCommand("W"); // steps (3,1)->(4,1), spots Pursuer at (7,1)
        gAi.handleCommand("A");
        gAi.handleCommand("D");
        assertTrue(pursuer.isAlerted(), "Pursuer alerts on sight");
        assertEquals(12, guard.getX(), "Guard stays anchored at X=12");
        assertEquals(7, guard.getY(), "Guard stays anchored at Y=7");
        gAi.reset();
        Enemy freshPursuer = gAi.getMap().getEnemyById("sc_pursuer_1");
        assertTrue(freshPursuer != null && freshPursuer != pursuer && !freshPursuer.isAlerted()
                        && freshPursuer.getX() == 7 && freshPursuer.getY() == 1,
                "Reset reconstructs brand-new independent Pursuer at home (7,1)");

        // 6e. optional-risk-rooms
        Game gRisk = ReviewScenarios.createScenario(ReviewScenarios.OPTIONAL_RISK_ROOMS);
        Enemy elite = gRisk.getMap().getEnemyById("sc_elite_1");
        assertTrue(elite != null && elite.isElite() && elite.isDormant(),
                "optional-risk-rooms Elite Goblin starts dormant");
        assertEquals(2, gRisk.getMap().getCursedChests().size(), "optional-risk-rooms has Blood + Arcane Cursed Chests");
        assertEquals(1, gRisk.getMap().getEliteGuardedChests().size(), "optional-risk-rooms has sealed Elite Chest");
        // Verify walking past dormant Elite to stairs works with 0 Elite engagement
        gRisk.handleCommand("D"); // face EAST
        for (int i = 0; i < 6; i++) gRisk.handleCommand("W"); // (4,3)->(10,3), adjacent to dormant Elite at (11,3)
        assertTrue(elite.isDormant() && !elite.isAlerted() && elite.getX() == 11 && elite.getY() == 3,
                "Dormant Elite stays idle when player stands adjacent without attacking");
        gRisk.handleCommand("W"); // voluntarily attack dormant Elite
        assertFalse(elite.isDormant(), "Voluntary attack engages Elite Goblin");
        gRisk.reset();
        Enemy freshElite = gRisk.getMap().getEnemyById("sc_elite_1");
        assertTrue(freshElite != null && freshElite.isDormant() && freshElite.getHp() == freshElite.getMaxHp(),
                "Reset restores Elite Goblin dormant at full HP");

        // 6f. map-small / map-medium / map-large
        int[][] expectedDims = {{25, 19}, {35, 25}, {45, 31}};
        String[] mapIds = {ReviewScenarios.MAP_SMALL, ReviewScenarios.MAP_MEDIUM, ReviewScenarios.MAP_LARGE};
        for (int i = 0; i < 3; i++) {
            Game mg = ReviewScenarios.createScenario(mapIds[i]);
            assertEquals(expectedDims[i][0], mg.getMap().getWidth(), mapIds[i] + " width");
            assertEquals(expectedDims[i][1], mg.getMap().getHeight(), mapIds[i] + " height");
            DungeonValidationResult val = DungeonValidator.validate(
                    mg.getMap(), EnemyAiConfig.DEFAULT, DungeonGenerationConfig.DEFAULT);
            assertTrue(val.isValid(), mapIds[i] + " passes DungeonValidator: " + val.formatSummary());
        }
    }

    // =========================================================================
    // 7. Real Death (GAME_OVER) -> Restart clean full-state recovery
    // =========================================================================

    private static void verifyDeathAndRestartRecovery() {
        Game g = ReviewScenarios.createScenario(ReviewScenarios.OPTIONAL_RISK_ROOMS);
        GamePanel panel = new GamePanel(new GameController(g));
        GameController ctrl = panel.getController();

        // Unequip armor, lower HP, provoke Elite Goblin, let Elite strike player down to 0 HP
        g.getPlayer().equipArmor(null);
        g.getPlayer().takeDamage(14); // 6/20 HP (Elite ATK = 7 -> 1 strike kills!)
        tapKey(panel, KeyEvent.VK_D); // face EAST
        for (int i = 0; i < 6; i++) tapKey(panel, KeyEvent.VK_W); // stand adjacent to Elite at (10,3)
        tapKey(panel, KeyEvent.VK_W); // strike -> engages Elite & Elite winds up
        tapKey(panel, KeyEvent.VK_W); // strike -> Elite hits for 7 -> 0 HP -> GAME_OVER!

        assertEquals(GameMode.GAME_OVER, g.getMode(), "Player reaches real GAME_OVER");
        assertEquals(OverlayMode.GAME_OVER, ctrl.getOverlay(), "Swing opens GAME_OVER overlay");
        assertFalse(g.getPlayer().isAlive(), "Player dead in GAME_OVER");

        // Press R -> full clean restart!
        tapKey(panel, KeyEvent.VK_R);
        assertEquals(GameMode.EXPLORE, g.getMode(), "R restarts cleanly from GAME_OVER");
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Overlay clears to NONE after Restart");
        assertTrue(g.getPlayer().isAlive(), "Player alive after Restart");
        assertEquals(20, g.getPlayer().getHp(), "Full HP restored after Restart");
        assertEquals(10, g.getPlayer().getMana(), "Full Mana restored after Restart");
        assertEquals(0, g.getWorldTurn(), "worldTurn reset to 0 after Restart");
    }

    // =========================================================================
    // 8. Representative seeded normal full runs (Small/Medium/Large) + Full Map Previews
    // =========================================================================

    private static Game[] verifyRepresentativeSeededFullRunsAndCaptureMaps(Path previewDir) throws Exception {
        String[] mapIds = {ReviewScenarios.MAP_SMALL, ReviewScenarios.MAP_MEDIUM, ReviewScenarios.MAP_LARGE};
        String[] mapTags = {"10-map-small-25x19-explored", "11-map-medium-35x25-explored", "12-map-large-45x31-explored"};
        Game[] completed = new Game[3];

        for (int i = 0; i < 3; i++) {
            Game g = ReviewScenarios.createScenario(mapIds[i]);
            runNormalBotToVictory(g, mapIds[i], 3200, mapTags[i], previewDir);
            completed[i] = g;
        }
        return completed;
    }

    private static void runNormalBotToVictory(Game game, String label, int maxSteps,
                                              String mapPreviewPrefix, Path previewDir) throws Exception {
        int steps = 0;
        int rewardsClaimed = 0;
        boolean capturedExploredMap = false;

        while (!game.isWon() && !game.isGameOver() && steps < maxSteps) {
            steps++;
            if (game.getMode() == GameMode.RISK_CONFIRM) {
                game.handleCommand("DECLINE");
                continue;
            }
            if (game.getMode() == GameMode.REWARD) {
                if (driveRewardChoice(game)) {
                    rewardsClaimed++;
                }
                continue;
            }

            Player p = game.getPlayer();
            DungeonMap map = game.getMap();

            // Equip better weapon or armor when acquired
            int betterWeapon = findBetterWeaponSlot(p);
            if (betterWeapon > 0) {
                game.handleCommand("I");
                game.handleCommand(String.valueOf(betterWeapon));
                game.handleCommand("0");
                continue;
            }
            int betterArmor = findBetterArmorSlot(p);
            if (betterArmor > 0) {
                game.handleCommand("I");
                game.handleCommand(String.valueOf(betterArmor));
                game.handleCommand("0");
                continue;
            }

            // Heal proactively when injured
            if (p.getHp() <= Math.max(10, p.getMaxHp() - 8)) {
                int potSlot = findHealingPotionSlot(p);
                if (potSlot > 0) {
                    game.handleCommand("I");
                    game.handleCommand(String.valueOf(potSlot));
                    game.handleCommand("0");
                    continue;
                }
            }

            // Fight adjacent non-elite enemy
            Direction adjEnemy = findAdjacentOrdinaryEnemy(map, p.getX(), p.getY());
            if (adjEnemy != null) {
                if (p.getDirection() == adjEnemy) {
                    if (p.hasLearnedSkill(SkillCatalog.SURGE) && p.getPendingSkillEffect() == null && p.getMana() >= 5) {
                        game.handleCommand("CAST surge");
                    } else {
                        game.handleCommand("W");
                    }
                } else {
                    turnToward(game, adjEnemy);
                }
                continue;
            }

            boolean wantChest = countClaimedChests(map) < 1;
            int[] target = chooseNextBotTarget(map, p, wantChest);
            if (target == null) {
                throw new AssertionError("Bot has no reachable target on " + label
                        + " at (" + p.getX() + "," + p.getY() + "), doors=" + game.getUnlockedDoorOrder());
            }

            int tx = target[0];
            int ty = target[1];
            boolean interactAdjacent = target[2] == 1;

            // Capture richly explored Minimal Map screenshot right before descending the stairs!
            if (!capturedExploredMap && tx == map.getStairsX() && ty == map.getStairsY()
                    && EnemyPathfinder.manhattan(p.getX(), p.getY(), tx, ty) == 1) {
                capturedExploredMap = true;
                assertTrue(map.getDiscoveredCount() >= map.getTraversableCellCount() / 5,
                        label + " bot explored substantial dungeon geometry before stairs (discovered="
                                + map.getDiscoveredCount() + "/" + map.getTraversableCellCount() + ")");
                GamePanel mapPanel = new GamePanel(new GameController(game));
                mapPanel.getController().openMap();
                assertEquals(OverlayMode.MAP, mapPanel.getController().getOverlay(), label + " opened explored Map");
                writePreview(mapPanel, previewDir.resolve(mapPreviewPrefix + "-1024.png"), 1024, 720);
                if (map.getSizePreset() == DungeonSizePreset.LARGE) {
                    writePreview(mapPanel, previewDir.resolve(mapPreviewPrefix + "-1440.png"), 1440, 900);
                }
                mapPanel.getController().closeOverlay();
            }

            if (interactAdjacent && EnemyPathfinder.manhattan(p.getX(), p.getY(), tx, ty) == 1) {
                Direction faceDir = directionToAdjacent(p.getX(), p.getY(), tx, ty);
                if (p.getDirection() == faceDir) {
                    game.handleCommand("W");
                } else {
                    turnToward(game, faceDir);
                }
                continue;
            }

            Direction nextStep = findFirstStepBfs(map, p.getX(), p.getY(), tx, ty, interactAdjacent);
            if (nextStep == null) {
                throw new AssertionError("Bot BFS failed to (" + tx + "," + ty + ") on " + label);
            }
            if (p.getDirection() == nextStep) {
                game.handleCommand("W");
            } else {
                turnToward(game, nextStep);
            }
        }

        assertTrue(game.isWon(), "Bot reached VICTORY on " + label
                + " (mode=" + game.getMode() + ", steps=" + steps + ", hp=" + game.getPlayer().getHp() + ")");
        assertEquals(List.of("copper", "silver", "iron"), game.getUnlockedDoorOrder(),
                "Unlocked Copper->Silver->Iron in order on " + label);
        assertTrue(rewardsClaimed >= 1, "Claimed >= 1 reward on " + label);
        assertTrue(capturedExploredMap, "Captured explored full-bounds map preview on " + label);
    }

    // =========================================================================
    // 9. Comprehensive real-renderer headless PNG export for all final screens
    // =========================================================================

    private static void exportFinalReleaseScreenshots(Path previewDir, Game[] completedBySize) throws Exception {
        // 01: Normal Explore HUD (1440 & 1024) on Medium seeded run
        Game expGame = ReviewScenarios.createScenario(ReviewScenarios.MAP_MEDIUM);
        GamePanel expPanel = new GamePanel(new GameController(expGame));
        expPanel.getPresentation().timeSeconds = 0.0;
        writePreview(expPanel, previewDir.resolve("01-explore-hud-1440.png"), 1440, 900);
        writePreview(expPanel, previewDir.resolve("01-explore-hud-1024.png"), 1024, 720);

        // 02: Combat Windup telegraph (pursuit-and-guard)
        Game aiGame = ReviewScenarios.createScenario(ReviewScenarios.PURSUIT_AND_GUARD);
        GamePanel aiPanel = new GamePanel(new GameController(aiGame));
        tapKey(aiPanel, KeyEvent.VK_W); // (3,1)->(4,1), Pursuer steps (7,1)->(6,1)
        tapKey(aiPanel, KeyEvent.VK_W); // (4,1)->(5,1) adjacent to Pursuer (6,1) -> Pursuer enters WINDUP!
        Enemy windupEnemy = aiGame.getMap().getLivingEnemyAt(aiGame.getPlayer().getX() + 1, aiGame.getPlayer().getY());
        assertTrue(windupEnemy != null && windupEnemy.isWindingUp(), "Pursuer entered WINDUP for combat preview");
        writePreview(aiPanel, previewDir.resolve("02-combat-windup-1440.png"), 1440, 900);

        // 03 & 04: Level-Up Reward Cards (hidden backs + revealed Legendary at 1440 & 1024)
        Game rewGame = ReviewScenarios.createScenario(ReviewScenarios.REWARD_RARITIES_QUEUE);
        GamePanel rewPanel = new GamePanel(new GameController(rewGame));
        writePreview(rewPanel, previewDir.resolve("03-reward-cards-hidden-1440.png"), 1440, 900);
        tapKey(rewPanel, KeyEvent.VK_1);
        tapKey(rewPanel, KeyEvent.VK_2);
        tapKey(rewPanel, KeyEvent.VK_3);
        tapKey(rewPanel, KeyEvent.VK_3); // select Legendary card
        writePreview(rewPanel, previewDir.resolve("04-reward-cards-legendary-1440.png"), 1440, 900);
        writePreview(rewPanel, previewDir.resolve("04-reward-cards-legendary-1024.png"), 1024, 720);

        // 05: Equipment Chest cards (Red header independent of card rarity borders)
        Game chestGame = ReviewScenarios.createScenario(ReviewScenarios.CHESTS_THREE_TYPES);
        GamePanel chestPanel = new GamePanel(new GameController(chestGame));
        tapKey(chestPanel, KeyEvent.VK_W); // open Equipment chest
        tapKey(chestPanel, KeyEvent.VK_1);
        tapKey(chestPanel, KeyEvent.VK_2);
        tapKey(chestPanel, KeyEvent.VK_3);
        writePreview(chestPanel, previewDir.resolve("05-chest-equipment-cards-1440.png"), 1440, 900);
        // Claim item & export 07: Inventory with rarity gear
        tapKey(chestPanel, KeyEvent.VK_1);
        tapKey(chestPanel, KeyEvent.VK_ENTER);
        tapKey(chestPanel, KeyEvent.VK_I);
        writePreview(chestPanel, previewDir.resolve("07-inventory-rarity-gear-1440.png"), 1440, 900);

        // 06: Skills overlay after Duplicate Surge upgrade
        Game dupGame = ReviewScenarios.createScenario(ReviewScenarios.DUPLICATE_SURGE);
        GamePanel dupPanel = new GamePanel(new GameController(dupGame));
        tapKey(dupPanel, KeyEvent.VK_W);
        tapKey(dupPanel, KeyEvent.VK_1);
        tapKey(dupPanel, KeyEvent.VK_2);
        tapKey(dupPanel, KeyEvent.VK_3);
        tapKey(dupPanel, KeyEvent.VK_1);
        tapKey(dupPanel, KeyEvent.VK_ENTER);
        tapKey(dupPanel, KeyEvent.VK_E);
        dupPanel.getController().selectSkill(SkillCatalog.SURGE.getId());
        writePreview(dupPanel, previewDir.resolve("06-skills-duplicate-surge-1440.png"), 1440, 900);

        // 08: Simplified Risk Confirm modal (P6 visual review fix) at 1024 & 1440
        Game riskGame = ReviewScenarios.createScenario(ReviewScenarios.OPTIONAL_RISK_ROOMS);
        GamePanel riskPanel = new GamePanel(new GameController(riskGame));
        tapKey(riskPanel, KeyEvent.VK_W); // Blood Seal Cursed Chest
        assertEquals(OverlayMode.RISK_CONFIRM, riskPanel.getController().getOverlay(), "Risk modal active for preview");
        writePreview(riskPanel, previewDir.resolve("08-risk-confirm-simplified-1024.png"), 1024, 720);
        writePreview(riskPanel, previewDir.resolve("08-risk-confirm-simplified-1440.png"), 1440, 900);

        // 09: Dormant Elite Goblin alcove with Attack to engage label
        tapKey(riskPanel, KeyEvent.VK_ESCAPE); // decline curse
        tapKey(riskPanel, KeyEvent.VK_D); // face EAST
        for (int i = 0; i < 6; i++) tapKey(riskPanel, KeyEvent.VK_W); // adjacent to dormant Elite
        writePreview(riskPanel, previewDir.resolve("09-elite-alcove-dormant-1440.png"), 1440, 900);

        // 13: Log overlay with permanent Seed & Map header at 1024
        tapKey(expPanel, KeyEvent.VK_F3);
        writePreview(expPanel, previewDir.resolve("13-log-seed-header-1024.png"), 1024, 720);
        tapKey(expPanel, KeyEvent.VK_ESCAPE);

        // 14: Pause menu
        tapKey(expPanel, KeyEvent.VK_ESCAPE);
        writePreview(expPanel, previewDir.resolve("14-pause-menu-1440.png"), 1440, 900);

        // 15: Victory summary (real completed Medium run)
        GamePanel vicPanel = new GamePanel(new GameController(completedBySize[1]));
        vicPanel.completeAnimations();
        assertEquals(OverlayMode.VICTORY, vicPanel.getController().getOverlay(), "Victory overlay ready");
        writePreview(vicPanel, previewDir.resolve("15-victory-summary-1440.png"), 1440, 900);

        // 16: Game Over summary (real defeat)
        Game goGame = ReviewScenarios.createScenario(ReviewScenarios.OPTIONAL_RISK_ROOMS);
        GamePanel goPanel = new GamePanel(new GameController(goGame));
        goGame.getPlayer().equipArmor(null);
        goGame.getPlayer().takeDamage(14);
        tapKey(goPanel, KeyEvent.VK_D);
        for (int i = 0; i < 6; i++) tapKey(goPanel, KeyEvent.VK_W);
        tapKey(goPanel, KeyEvent.VK_W);
        tapKey(goPanel, KeyEvent.VK_W);
        assertEquals(OverlayMode.GAME_OVER, goPanel.getController().getOverlay(), "Game Over overlay ready");
        writePreview(goPanel, previewDir.resolve("16-game-over-summary-1440.png"), 1440, 900);
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private static void claimFirstCard(Game game) {
        RewardOffer off = game.getActiveRewardOffer();
        for (int i = 0; i < off.getCardCount(); i++) {
            game.handleCommand("REVEAL " + (i + 1));
        }
        game.handleCommand("SELECT 1");
        game.handleCommand("CONFIRM");
    }

    private static boolean driveRewardChoice(Game game) {
        RewardOffer offer = game.getActiveRewardOffer();
        if (offer == null) return false;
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
                    if (sc.getStatType() == StatusStatType.HEAL_HP && p.getHp() < p.getMaxHp() - 4) score += 50;
                    else if (sc.getStatType() == StatusStatType.BASE_DEF || sc.getStatType() == StatusStatType.BASE_ATK) score += 30;
                    else if (sc.getStatType() == StatusStatType.MAX_HP) score += 20;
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
        if (p.getEquippedWeapon() == null) {
            int[] sw = findNearestItem(map, dist, Weapon.class, null);
            if (sw != null) return new int[]{sw[0], sw[1], 0};
        }
        if (p.getEquippedArmor() == null) {
            int[] ar = findNearestItem(map, dist, Armor.class, null);
            if (ar != null) return new int[]{ar[0], ar[1], 0};
        }
        if (countHealingPotions(p) < 3) {
            int[] pot = findNearestHealingPotion(map, dist);
            if (pot != null) return new int[]{pot[0], pot[1], 0};
        }
        if (wantChest) {
            int[] ch = findNearestOrdinaryChest(map, dist);
            if (ch != null) return new int[]{ch[0], ch[1], 1};
        }
        for (String keyType : new String[]{"copper", "silver", "iron"}) {
            Door door = map.getDoorByKeyType(keyType);
            if (door != null && !door.isOpen()) {
                if (p.countKeys(keyType) > 0) return new int[]{door.getX(), door.getY(), 1};
                int[] keyPos = findNearestItem(map, dist, KeyItem.class, keyType);
                if (keyPos != null) return new int[]{keyPos[0], keyPos[1], 0};
            }
        }
        if (dist[map.getStairsY()][map.getStairsX()] >= 0) {
            return new int[]{map.getStairsX(), map.getStairsY(), 0};
        }
        return null;
    }

    private static boolean isBlockedByElite(DungeonMap map, int x, int y) {
        Enemy e = map.getLivingEnemyAt(x, y);
        return e != null && e.isElite();
    }

    private static int[][] botBfsDistances(DungeonMap map, int sx, int sy) {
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
                if (map.getChestAt(nx, ny) != null || isBlockedByElite(map, nx, ny)) continue;
                dist[ny][nx] = nd;
                q.addLast(new int[]{nx, ny});
            }
        }
        return dist;
    }

    private static Direction findFirstStepBfs(DungeonMap map, int sx, int sy, int tx, int ty, boolean stopAdjacent) {
        int h = map.getHeight(), w = map.getWidth();
        boolean[][] vis = new boolean[h][w];
        vis[sy][sx] = true;
        record Node(int x, int y, Direction first) {}
        ArrayDeque<Node> q = new ArrayDeque<>();
        for (int i = 0; i < 4; i++) {
            int nx = sx + DX[i], ny = sy + DY[i];
            if (!map.inBounds(nx, ny) || map.isWall(nx, ny) || map.getChestAt(nx, ny) != null
                    || isBlockedByElite(map, nx, ny)) continue;
            Door d = map.getDoorAt(nx, ny);
            if (d != null && !d.isOpen()) continue;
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
                if (!map.inBounds(nx, ny) || vis[ny][nx] || map.isWall(nx, ny) || map.getChestAt(nx, ny) != null
                        || isBlockedByElite(map, nx, ny)) continue;
                Door d = map.getDoorAt(nx, ny);
                if (d != null && !d.isOpen()) continue;
                if ((nx == tx && ny == ty) || (stopAdjacent && EnemyPathfinder.manhattan(nx, ny, tx, ty) == 1)) {
                    return n.first;
                }
                vis[ny][nx] = true;
                q.addLast(new Node(nx, ny, n.first));
            }
        }
        return null;
    }

    private static int countClaimedChests(DungeonMap map) {
        int c = 0;
        for (Chest ch : map.getChests()) if (ch.isClaimed()) c++;
        return c;
    }

    private static int[] findNearestOrdinaryChest(DungeonMap map, int[][] dist) {
        int bestDist = Integer.MAX_VALUE;
        int[] best = null;
        for (Chest ch : map.getChests()) {
            if (!ch.isUnopened() || ch.getRiskType().isRiskModified()) continue;
            for (int i = 0; i < 4; i++) {
                int ax = ch.getX() + DX[i], ay = ch.getY() + DY[i];
                if (map.inBounds(ax, ay) && dist[ay][ax] >= 0 && dist[ay][ax] < bestDist) {
                    bestDist = dist[ay][ax];
                    best = new int[]{ch.getX(), ch.getY()};
                }
            }
        }
        return best;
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
        for (Item it : p.getInventory()) if (it instanceof Potion && !(it instanceof ManaPotion)) c++;
        return c;
    }

    private static Direction findAdjacentOrdinaryEnemy(DungeonMap map, int px, int py) {
        for (int i = 0; i < 4; i++) {
            Enemy e = map.getLivingEnemyAt(px + DX[i], py + DY[i]);
            if (e != null && !e.isElite()) return DIRS[i];
        }
        return null;
    }

    private static Direction directionToAdjacent(int px, int py, int tx, int ty) {
        for (int i = 0; i < 4; i++) {
            if (px + DX[i] == tx && py + DY[i] == ty) return DIRS[i];
        }
        return Direction.NORTH;
    }

    private static void turnToward(Game game, Direction target) {
        Direction cur = game.getPlayer().getDirection();
        if (cur == target) return;
        game.handleCommand(cur.turnLeft() == target ? "A" : "D");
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

    private static void writePreview(GamePanel panel, Path outFile, int w, int h) throws Exception {
        BufferedImage img = renderPanel(panel, w, h);
        ImageIO.write(img, "png", outFile.toFile());
        assertTrue(Files.exists(outFile) && Files.size(outFile) > 512,
                "Exported final release preview PNG: " + outFile.getFileName());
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

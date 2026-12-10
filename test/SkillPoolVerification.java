import dungeon.enemy.Enemy;
import dungeon.game.Game;
import dungeon.game.GameMode;
import dungeon.game.Player;
import dungeon.reward.RewardCard;
import dungeon.reward.RewardCatalog;
import dungeon.reward.RewardConfig;
import dungeon.reward.RewardOffer;
import dungeon.reward.RewardPreview;
import dungeon.reward.RewardRarity;
import dungeon.reward.RewardSource;
import dungeon.reward.SkillRewardCard;
import dungeon.skill.AttackBoostSkill;
import dungeon.skill.Skill;
import dungeon.skill.SkillCatalog;
import dungeon.skill.SkillPoolType;
import dungeon.skill.SkillRegistry;
import dungeon.swing.GameAnimator;
import dungeon.swing.GameController;
import dungeon.swing.GamePanel;
import dungeon.swing.OverlayMode;
import dungeon.swing.render.OverlayRenderer;
import dungeon.world.Chest;
import dungeon.world.ChestType;
import dungeon.world.Direction;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/**
 * Headless Phase 3 verification suite covering:
 * - Production catalog purity (four regular and six chest-exclusive skills)
 * - Authoritative random regular skill offers on level-up (persistence, min-level, no duplicates, exhaustion, WP cost)
 * - Isolated test-only SkillRegistry injection (regular vs chest-exclusive filtering without leaking into global catalog)
 * - Skill Chest (BLUE burst, 0 WP free learn, immediate Level-1 usability, Mana cost preserved, zero pre-open leak)
 * - Duplicate skill upgrades (+half incoming card base, non-compounding, exact half-unit precision 5->7.5->10 & 10->15->20)
 * - Cast-time PendingSkillEffect snapshot safety across upgrades, dynamic actual-power descriptions, restart reset
 * - Keyboard + mouse flow across all 3 chest categories (Equipment/Status/Skill) and real-renderer preview exports
 */
public final class SkillPoolVerification {
    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        Path previewDir = args.length > 0
                ? Path.of(args[0])
                : Path.of(System.getProperty("oop.projectRoot", "."), "build", "skill-previews");
        Files.createDirectories(previewDir);

        SwingUtilities.invokeAndWait(() -> {
            try {
                verifyProductionCatalogAndThreeChestTypes();
                verifyRegularOffersPersistenceExhaustionAndExclusiveFiltering();
                verifySkillChestBlueBurstFreeWpLevel1UsabilityAndNoLeak();
                verifyDuplicateHalfBaseNonCompoundingAndPrecision();
                verifyPendingBuffSnapshotAndCombatResolution();
                verifyChestAndRegularOfferOverlapNoDoubleWpAndRestart();
                verifyKeyboardMouseAllThreeChestCategories();
                exportHeadlessSkillPreviews(previewDir);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });

        System.out.println("SkillPoolVerification: ALL " + passed + " headless checks passed. Previews -> " + previewDir);
    }

    // =========================================================================
    // 1. Production catalog purity & all 3 chest categories active
    // =========================================================================

    private static void verifyProductionCatalogAndThreeChestTypes() {
        assertEquals(10, SkillCatalog.getAll().size(), "Production catalog has ten approved skills");
        assertEquals(4, SkillCatalog.getRegularSkills().size(), "Production regular pool has four skills");
        assertEquals(6, SkillCatalog.getChestExclusiveSkills().size(), "Production chest-exclusive pool has six skills");
        assertEquals(SkillCatalog.SURGE, SkillCatalog.getAll().get(0), "Surge remains first in the catalog");
        assertEquals(SkillPoolType.REGULAR, SkillCatalog.SURGE.getPoolType(), "Surge belongs to REGULAR pool");
        assertEquals(10, RewardCatalog.getSkillDefinitions().size(), "Skill reward pool mirrors production catalog");

        RewardConfig cfg = RewardConfig.DEFAULT;
        assertTrue(cfg.getChestTypeWeight(ChestType.EQUIPMENT) > 0, "Equipment chest active");
        assertTrue(cfg.getChestTypeWeight(ChestType.STATUS) > 0, "Status chest active");
        assertTrue(cfg.getChestTypeWeight(ChestType.SKILL) > 0, "Skill chest active");
        assertEquals(1, cfg.getRegularSkillOffersPerLevel(), "Default 1 regular skill offer per level");

        // All 3 chest categories actually appear across seeded games
        long eqSeed = findSeedForEntryChestType(ChestType.EQUIPMENT);
        long stSeed = findSeedForEntryChestType(ChestType.STATUS);
        long skSeed = findSeedForEntryChestType(ChestType.SKILL);
        assertTrue(eqSeed > 0 && stSeed > 0 && skSeed > 0, "All 3 chest categories roll from seeded RNG");
    }

    // =========================================================================
    // 2. Authoritative regular offers, persistence, exhaustion & exclusive isolation
    // =========================================================================

    private static void verifyRegularOffersPersistenceExhaustionAndExclusiveFiltering() {
        // Test-only isolated skills — NEVER registered in production SkillCatalog!
        Skill regA = new AttackBoostSkill("test_cleave", "Test Cleave", 2, 2, 4,
                "Test regular skill A, +6 ATK for the next attack.", 6, SkillPoolType.REGULAR);
        Skill regB = new AttackBoostSkill("test_thrust", "Test Thrust", 2, 2, 4,
                "Test regular skill B, +7 ATK for the next attack.", 7, SkillPoolType.REGULAR);
        Skill regHigh = new AttackBoostSkill("test_nova", "Test Nova", 4, 4, 6,
                "High-level regular skill, +10 ATK for the next attack.", 10, SkillPoolType.REGULAR);
        Skill exclLow = new AttackBoostSkill("test_secret_low", "Secret Edge", 1, 3, 5,
                "Chest-exclusive test skill, +10 ATK for the next attack.", 10, SkillPoolType.CHEST_EXCLUSIVE);
        Skill exclMid = new AttackBoostSkill("test_secret_mid", "Secret Fang", 2, 3, 5,
                "Chest-exclusive test skill 2, +8 ATK for the next attack.", 8, SkillPoolType.CHEST_EXCLUSIVE);

        SkillRegistry customRegistry = TestFixtures.SURGE.withAdditionalSkills(
                List.of(regA, regB, regHigh),
                List.of(exclLow, exclMid)
        );

        // Global production SkillCatalog must remain completely uncontaminated!
        assertEquals(10, SkillCatalog.getAll().size(), "Injected test skills must NOT leak into global SkillCatalog");
        assertTrue(SkillCatalog.findById("test_cleave") == null, "Test regular skill absent from global catalog");
        assertTrue(SkillCatalog.findById("test_secret_low") == null, "Test exclusive skill absent from global catalog");
        assertEquals(4, customRegistry.getRegularSkills().size(), "Custom regular pool has Surge + 3 test regular skills");
        assertEquals(2, customRegistry.getChestExclusiveSkills().size(), "Custom exclusive pool has 2 test exclusive skills");
        assertEquals(6, customRegistry.getAllSkills().size(), "Custom all-skills pool has 6 skills");

        Game game = TestFixtures.surgeFixture(505L, RewardConfig.DEFAULT, customRegistry);
        Player p = game.getPlayer();
        p.addWishdomPoints(20);

        // Level 1: nothing offered yet (even exclLow with minLevel=1 must NOT be offered!)
        assertTrue(p.getOfferedRegularSkills().isEmpty(), "No regular skill offers at Level 1");
        assertTrue(p.getAvailableSkills().isEmpty(), "No skills visible at Level 1 before chest");
        game.handleCommand("LEARN test_secret_low");
        assertFalse(p.hasLearnedSkill(exclLow), "Chest-exclusive skill cannot be learned via WP");

        // Level 2: ONLY 1 of the 3 Level-2 regular skills (Surge, regA, regB) is offered!
        p.gainExp(10); // Level 2
        assertEquals(2, p.getLevel(), "Reached Level 2");
        assertEquals(1, p.getOfferedRegularSkills().size(),
                "Level 2 randomly offers ONLY 1 regular skill (not all min-level-2 skills automatically)");
        Skill firstOffered = p.getOfferedRegularSkills().get(0);
        assertFalse(firstOffered.isChestExclusive(), "Offered skill is never chest-exclusive");
        assertTrue(firstOffered.getRequiredLevel() <= 2, "Offered skill respects min-level");
        assertEquals(1, p.getAvailableSkills().size(), "Only the offered skill is visible in Skills");

        // Unoffered Level-2 regular skill CANNOT be learned or viewed!
        Skill unofferedLv2 = firstOffered == regA ? regB : regA;
        assertFalse(p.hasOfferedSkill(unofferedLv2), "Other Level-2 skill was not offered yet");
        game.handleCommand("VIEW " + unofferedLv2.getId());
        assertFalse(p.hasViewedSkill(unofferedLv2), "Cannot view unoffered skill");
        game.handleCommand("LEARN " + unofferedLv2.getId());
        assertFalse(p.hasLearnedSkill(unofferedLv2), "Cannot WP-learn unoffered skill even if level & WP suffice");

        // Level 3: 1 MORE distinct Level-2 regular skill added; first offer persists!
        p.gainExp(15); // Level 3
        assertEquals(2, p.getOfferedRegularSkills().size(), "Level 3 adds 1 more distinct offer (first persists)");
        assertTrue(p.hasOfferedSkill(firstOffered), "First offer persisted across level-up");
        assertFalse(p.hasOfferedSkill(regHigh), "Level 4 regular skill still respects min-level at Level 3");

        // Level 4: 3rd distinct offer (regHigh now eligible too!)
        p.gainExp(20); // Level 4
        assertEquals(3, p.getOfferedRegularSkills().size(), "Level 4 has 3 distinct regular offers");

        // Level 5: 4th distinct offer (all 4 regular skills offered)
        p.gainExp(25); // Level 5
        assertEquals(4, p.getOfferedRegularSkills().size(), "Level 5 has all 4 regular offers");

        // Level 6 & 7: pool exhausted -> gracefully adds 0 offers, no duplicates, NEVER adds chest-exclusive skills!
        p.gainExp(30); // Level 6
        p.gainExp(35); // Level 7
        assertEquals(4, p.getOfferedRegularSkills().size(), "Exhausted regular pool stays at 4 with no duplicates");
        assertFalse(p.hasOfferedSkill(exclLow), "Chest-exclusive skill never leaks into regular offers");
        assertFalse(p.hasOfferedSkill(exclMid), "Chest-exclusive skill 2 never leaks into regular offers");

        // Verify WP learning works on offered regular skill and deducts exact WP
        int wpBefore = p.getWishdomPoints();
        game.handleCommand("LEARN " + firstOffered.getId());
        assertTrue(p.hasLearnedSkill(firstOffered), "Offered regular skill learned via WP");
        assertEquals(wpBefore - firstOffered.getWpCost(), p.getWishdomPoints(), "Regular learning spends exact WP");

        // Verify Skill Chest CAN roll chest-exclusive skills from customRegistry (without changing UI/controller!)
        RewardConfig skillOnlyChestCfg = configWithOnlyChestType(ChestType.SKILL);
        boolean sawExclusiveInChest = false;
        boolean sawRegularInChest = false;
        for (long seed = 1; seed <= 80 && !(sawExclusiveInChest && sawRegularInChest); seed++) {
            Game chestGame = TestFixtures.surgeFixture(seed, skillOnlyChestCfg, customRegistry);
            chestGame.handleCommand("D");
            chestGame.handleCommand("W");
            chestGame.handleCommand("W"); // opens Entry Chest (5,21) -> SKILL chest!
            RewardOffer offer = chestGame.getActiveRewardOffer();
            assertTrue(offer != null && offer.getSource() == RewardSource.SKILL_CHEST, "Opened Skill Chest");
            for (int i = 0; i < offer.getCardCount(); i++) {
                chestGame.handleCommand("REVEAL " + (i + 1));
                RewardCard card = offer.getRevealedCard(i);
                assertTrue(card instanceof SkillRewardCard, "Skill chest produces SkillRewardCard");
                Skill s = ((SkillRewardCard) card).getSkill();
                if (s.isChestExclusive()) sawExclusiveInChest = true;
                else sawRegularInChest = true;
            }
        }
        assertTrue(sawExclusiveInChest, "Skill Chest can roll chest-exclusive skills from all-skills pool");
        assertTrue(sawRegularInChest, "Skill Chest can also roll regular skills from all-skills pool");
    }

    // =========================================================================
    // 3. Skill Chest: BLUE burst, 0 WP learn, Level-1 usability, zero pre-open leak
    // =========================================================================

    private static void verifySkillChestBlueBurstFreeWpLevel1UsabilityAndNoLeak() {
        long skillSeed = findSeedForEntryChestTypeWithRarity(ChestType.SKILL, RewardRarity.RARE);
        long equipSeed = findSeedForEntryChestType(ChestType.EQUIPMENT);

        // Closed Skill Chest vs closed Equipment Chest must be 100% pixel-identical before opening!
        Game skGame = TestFixtures.surgeFixture(skillSeed);
        Game eqGame = TestFixtures.surgeFixture(equipSeed);
        GamePanel skPanel = new GamePanel(new GameController(skGame));
        GamePanel eqPanel = new GamePanel(new GameController(eqGame));
        walkToEntryChest(skPanel);
        walkToEntryChest(eqPanel);
        skPanel.getPresentation().timeSeconds = 0.0;
        eqPanel.getPresentation().timeSeconds = 0.0;
        assertEquals(0, countImageDiffs(renderPanel(skPanel, 1440, 900), renderPanel(eqPanel, 1440, 900)),
                "Closed Skill Chest must be pixel-identical to closed Equipment Chest (zero leak)");

        Player p = skGame.getPlayer();
        assertEquals(1, p.getLevel(), "Player starts at Level 1");
        assertEquals(0, p.getWishdomPoints(), "Player starts with 0 WP");

        // Press W to open Skill Chest -> plays CHEST_OPEN with vivid BLUE burst!
        fireKeyPress(skPanel, KeyEvent.VK_W);
        fireKeyRelease(skPanel, KeyEvent.VK_W);
        Chest chest = skGame.getMap().getChestAt(5, 21);
        assertEquals(ChestType.SKILL, chest.getRevealedType(), "Opened chest reveals SKILL type");
        assertEquals(GameAnimator.Phase.CHEST_OPEN, skPanel.getController().getAnimator().getPhase(),
                "Skill chest plays CHEST_OPEN burst");

        skPanel.advanceSimulation(GameAnimator.CHEST_OPEN_DURATION * 0.45);
        BufferedImage blueBurst = renderPanel(skPanel, 1440, 900);
        int bluePixels = countVividBluePixels(blueBurst, 300, 120, 840, 560);
        assertTrue(bluePixels > 120, "Skill chest opening displays vivid BLUE burst (blue=" + bluePixels + ")");

        skPanel.completeAnimations();
        assertEquals(OverlayMode.REWARD, skPanel.getController().getOverlay(), "Skill chest reward overlay opened");
        RewardOffer offer = skGame.getActiveRewardOffer();
        assertEquals(RewardSource.SKILL_CHEST, offer.getSource(), "Offer source is SKILL_CHEST");
        assertEquals(3, offer.getCardCount(), "Skill chest offers 3 usable choices (no blank options)");

        // Reveal all 3 cards sequentially and pick the Rare Surge card (+7 ATK)
        tapKey(skPanel, KeyEvent.VK_1);
        tapKey(skPanel, KeyEvent.VK_2);
        tapKey(skPanel, KeyEvent.VK_3);

        int rareIdx = -1;
        for (int i = 0; i < 3; i++) {
            RewardCard card = offer.getRevealedCard(i);
            assertTrue(card instanceof SkillRewardCard, "Card " + i + " is SkillRewardCard");
            SkillRewardCard sc = (SkillRewardCard) card;
            assertEquals(SkillCatalog.SURGE, sc.getSkill(), "Production Skill Chest offers real Surge");
            if (sc.getRarity() == RewardRarity.RARE && rareIdx < 0) {
                rareIdx = i;
            }
        }
        assertTrue(rareIdx >= 0, "Seeded Skill Chest includes Rare Surge card");

        tapKey(skPanel, KeyEvent.VK_1 + rareIdx);
        tapKey(skPanel, KeyEvent.VK_ENTER);

        // Learned IMMEDIATELY at Level 1 with 0 WP!
        assertEquals(Chest.State.CLAIMED, chest.getState(), "Skill chest marked CLAIMED");
        assertEquals(OverlayMode.NONE, skPanel.getController().getOverlay(), "Overlay closed after claim");
        assertTrue(p.hasLearnedSkill(SkillCatalog.SURGE), "Surge learned immediately from Skill Chest at Level 1");
        assertEquals(0, p.getWishdomPoints(), "Skill Chest never spends WP (remained 0 WP)");
        assertEquals(1, p.getLevel(), "Still Level 1 (bypassed Surge min-level 2)");
        assertEquals(14, p.getSkillPowerHalves(SkillCatalog.SURGE), "Rare Surge learned at +7 ATK (14 halves)");
        assertEquals(7, p.getEffectiveSkillCombatPower(SkillCatalog.SURGE), "Rare Surge combat power is +7");

        // Verify dynamic actual-power description (NO stale "+5 ATK"!)
        String desc = p.getSkillDescription(SkillCatalog.SURGE);
        assertTrue(desc.contains("+7 ATK"), "Learned Rare Surge description shows actual +7 ATK: " + desc);
        assertFalse(desc.contains("+5 ATK"), "Description must NOT show stale +5 ATK: " + desc);
        assertTrue(SkillCatalog.SURGE.getDescription().contains("+5 ATK"), "Global Surge definition untouched");

        // Immediately viewable & castable at Level 1 via Skills overlay (E) AND commands!
        tapKey(skPanel, KeyEvent.VK_E);
        assertEquals(OverlayMode.SKILLS, skPanel.getController().getOverlay(), "Opened Skills overlay at Level 1");
        assertEquals(List.of(SkillCatalog.SURGE), skPanel.getController().getSkillDisplayOrder(),
                "Chest-acquired Surge visible in Skills overlay at Level 1");
        skPanel.getController().selectSkill("surge");
        assertTrue(p.hasViewedSkill(SkillCatalog.SURGE), "VIEW works on Level-1 chest-acquired skill");
        skPanel.getController().activateSelectedSkill();
        assertEquals(5, p.getMana(), "Casting chest-acquired Surge still costs 5 Mana (10 -> 5)");
        assertEquals(7, p.getPendingAttackBonus(), "Casting Rare Surge prepares actual +7 ATK bonus");
        assertEquals("2 (+7)", p.getAttackDisplay(), "Attack display reflects boosted +7 ATK");
    }

    // =========================================================================
    // 4. Duplicate +half incoming base, non-compounding, exact 5->7.5->10 & 10->15->20
    // =========================================================================

    private static void verifyDuplicateHalfBaseNonCompoundingAndPrecision() {
        // Test A: Base 10 repeated with Normal rarity -> 10 -> 15 -> 20 (non-compounding!)
        Skill base10Skill = new AttackBoostSkill("test_base10", "Heavy Strike", 1, 3, 4,
                "Heavy strike dealing +10 ATK for the next attack.", 10, SkillPoolType.CHEST_EXCLUSIVE);
        SkillRegistry base10Reg = new SkillRegistry(List.of(), List.of(base10Skill));
        RewardConfig normalSkillChestCfg = configWithOnlyChestAndRarity(ChestType.SKILL, RewardRarity.NORMAL);
        Game g10 = TestFixtures.surgeFixture(101L, normalSkillChestCfg, base10Reg);
        Player p10 = g10.getPlayer();

        // Chest 1 (5,21): Learn Base 10 -> 10
        openChestAtAndClaimFirst(g10, 4, 21, Direction.EAST);
        assertEquals(20, p10.getSkillPowerHalves(base10Skill), "Base10 initial = 10 (20 halves)");
        assertEquals("10", p10.getSkillPowerDisplay(base10Skill), "Display = 10");
        assertEquals(10, p10.getEffectiveSkillCombatPower(base10Skill), "Combat = 10");

        // Chest 2 (8,16): Duplicate #1 -> 10 + 5 = 15 (30 halves)
        openChestAtAndClaimFirst(g10, 7, 16, Direction.EAST);
        assertEquals(30, p10.getSkillPowerHalves(base10Skill), "Base10 dup #1 = 15 (30 halves)");
        assertEquals("15", p10.getSkillPowerDisplay(base10Skill), "Display = 15");
        assertEquals(15, p10.getEffectiveSkillCombatPower(base10Skill), "Combat = 15");
        assertEquals(2, p10.getSkillProgress(base10Skill).getRank(), "Rank = 2");
        assertEquals(1, p10.getLearnedSkills().size(), "Duplicate does NOT create a second skill slot");

        // Chest 3 (19,12): Duplicate #2 -> 15 + 5 = 20 (NOT 15 + 7.5 = 22.5 -> proves non-compounding!)
        openChestAtAndClaimFirst(g10, 18, 12, Direction.EAST);
        assertEquals(40, p10.getSkillPowerHalves(base10Skill), "Base10 dup #2 = 20 (40 halves, non-compounding!)");
        assertEquals("20", p10.getSkillPowerDisplay(base10Skill), "Display = 20");
        assertEquals(20, p10.getEffectiveSkillCombatPower(base10Skill), "Combat = 20");
        assertEquals(3, p10.getSkillProgress(base10Skill).getRank(), "Rank = 3");
        assertEquals(10, base10Skill.getAttackBonus(), "Immutable Skill definition never mutated");

        // Test B: Surge Base 5 repeated with Normal rarity -> 5 -> 7.5 -> 10 (half-unit precision preserved!)
        Game g5 = TestFixtures.surgeFixture(202L, normalSkillChestCfg, TestFixtures.SURGE);
        Player p5 = g5.getPlayer();

        // Chest 1: Learn Normal Surge -> 5 (10 halves)
        openChestAtAndClaimFirst(g5, 4, 21, Direction.EAST);
        assertEquals(10, p5.getSkillPowerHalves(SkillCatalog.SURGE), "Surge initial = 5 (10 halves)");
        assertEquals("5", p5.getSkillPowerDisplay(SkillCatalog.SURGE), "Display = 5");

        // Chest 2: Duplicate Normal Surge (incoming base 5 -> +2.5) -> 7.5 (15 halves), floors to 7 in combat!
        g5.getPlayer().setPosition(7, 16);
        while (g5.getPlayer().getDirection() != Direction.EAST) g5.getPlayer().turnRight();
        g5.handleCommand("W");
        g5.handleCommand("1");
        g5.handleCommand("2");
        g5.handleCommand("3");
        RewardPreview dupPreview = g5.getActiveRewardOffer().getRevealedCard(0).preview(p5);
        assertEquals("+5 ATK", dupPreview.beforeValue(), "Duplicate preview shows exact before +5 ATK");
        assertEquals("+7.5 ATK", dupPreview.afterValue(), "Duplicate preview shows exact after +7.5 ATK");
        assertEquals("+2.5", dupPreview.deltaText(), "Duplicate preview shows exact +2.5 delta");
        g5.handleCommand("SELECT 1");
        g5.handleCommand("CONFIRM");

        assertEquals(15, p5.getSkillPowerHalves(SkillCatalog.SURGE), "Surge dup #1 = 7.5 (15 halves)");
        assertEquals("7.5", p5.getSkillPowerDisplay(SkillCatalog.SURGE), "Display = 7.5");
        assertEquals(7, p5.getEffectiveSkillCombatPower(SkillCatalog.SURGE), "7.5 floors to 7 when resolved in combat");
        assertTrue(p5.getSkillDescription(SkillCatalog.SURGE).contains("+7.5 ATK"),
                "Description displays exact +7.5 ATK without losing half-unit");

        // Chest 3: Second duplicate Normal Surge (+2.5) -> 7.5 + 2.5 = 10 (20 halves — fraction NEVER lost!)
        openChestAtAndClaimFirst(g5, 18, 12, Direction.EAST);
        assertEquals(20, p5.getSkillPowerHalves(SkillCatalog.SURGE), "Surge dup #2 = 10 (20 halves, exact!)");
        assertEquals("10", p5.getSkillPowerDisplay(SkillCatalog.SURGE), "Display = 10");
        assertEquals(10, p5.getEffectiveSkillCombatPower(SkillCatalog.SURGE), "Combat = 10");
        assertEquals(3, p5.getSkillProgress(SkillCatalog.SURGE).getRank(), "Rank = 3");
        assertEquals(5, SkillCatalog.SURGE.getAttackBonus(), "Global Surge definition untouched");

        // Test C: Different rarity duplicate -> Normal Surge (5) + Rare Surge card (base 7, half = +3.5) -> 8.5 (17 halves)!
        RewardConfig rareSkillChestCfg = configWithOnlyChestAndRarity(ChestType.SKILL, RewardRarity.RARE);
        Game gMix = TestFixtures.surgeFixture(303L, rareSkillChestCfg, TestFixtures.SURGE);
        Player pMix = gMix.getPlayer();
        pMix.gainExp(10); // Level 2 -> offers Surge
        pMix.addWishdomPoints(2); // total 3 WP
        gMix.handleCommand("LEARN surge"); // Learned via WP at Base 5 (10 halves)
        assertEquals(10, pMix.getSkillPowerHalves(SkillCatalog.SURGE), "WP-learned Surge starts at 5");
        // Open Rare Skill Chest -> incoming card base is 7 (+2 Rare bonus), half is +3.5 (7 halves) -> 5 + 3.5 = 8.5!
        openChestAtAndClaimFirst(gMix, 4, 21, Direction.EAST);
        assertEquals(17, pMix.getSkillPowerHalves(SkillCatalog.SURGE), "Normal 5 + Rare half 3.5 = 8.5 (17 halves)");
        assertEquals("8.5", pMix.getSkillPowerDisplay(SkillCatalog.SURGE), "Display = 8.5");
        assertEquals(8, pMix.getEffectiveSkillCombatPower(SkillCatalog.SURGE), "8.5 floors to 8 in combat");
    }

    // =========================================================================
    // 5. Pending buff cast-time snapshot safety & actual combat resolution
    // =========================================================================

    private static void verifyPendingBuffSnapshotAndCombatResolution() {
        RewardConfig normalSkillChestCfg = configWithOnlyChestAndRarity(ChestType.SKILL, RewardRarity.NORMAL);
        Game g = TestFixtures.surgeFixture(404L, normalSkillChestCfg, TestFixtures.SURGE);
        Player p = g.getPlayer();

        // Learn Normal Surge (+5) from Chest 1 and cast it -> pending snapshot is +5!
        openChestAtAndClaimFirst(g, 4, 21, Direction.EAST);
        g.handleCommand("CAST surge");
        assertEquals(5, p.getPendingAttackBonus(), "Cast-time snapshot is +5 ATK");
        assertEquals(5, p.getMana(), "Cast spent 5 Mana");

        // Upgrade Surge via Chest 2 to 7.5 while pending buff is ALREADY prepared!
        openChestAtAndClaimFirst(g, 7, 16, Direction.EAST);
        assertEquals(15, p.getSkillPowerHalves(SkillCatalog.SURGE), "Skill upgraded to 7.5");
        assertEquals(5, p.getPendingAttackBonus(),
                "Upgrading skill MUST NOT silently mutate or consume existing cast-time pending buff snapshot");

        // Attack Goblin 1 (HP 12) at (7,6) from (7,7) NORTH: Base ATK 2 + snapshot 5 = 7 dmg -> Goblin HP 5!
        p.setPosition(7, 7);
        while (p.getDirection() != Direction.NORTH) p.turnLeft();
        Enemy gob1 = g.getMap().getLivingEnemyAt(7, 6);
        g.handleCommand("W");
        assertEquals(5, gob1.getHp(), "First attack used cast-time snapshot (2 + 5 = 7 dmg)");
        assertEquals(0, p.getPendingAttackBonus(), "Actual attack consumed pending buff once");

        // Subsequent cast NOW uses the upgraded power (7.5 -> floored +7 combat ATK) and consumes 1 world turn!
        g.handleCommand("CAST surge");
        assertEquals(7, p.getPendingAttackBonus(), "Subsequent cast resolves upgraded 7.5 -> +7 combat ATK");
        assertEquals(0, p.getMana(), "Second cast spent remaining 5 Mana");
        boolean loggedUpgradedCast = false;
        for (String msg : g.getMessageLog()) {
            if (msg.contains("Used Surge") && msg.contains("+7")) {
                loggedUpgradedCast = true;
                break;
            }
        }
        assertTrue(loggedUpgradedCast, "Cast log shows actual +7 ATK, not stale +5");
    }

    // =========================================================================
    // 6. Regular offer readability after chest acquire, no double WP, and restart
    // =========================================================================

    private static void verifyChestAndRegularOfferOverlapNoDoubleWpAndRestart() {
        RewardConfig normalSkillChestCfg = configWithOnlyChestAndRarity(ChestType.SKILL, RewardRarity.NORMAL);
        Game game = TestFixtures.surgeFixture(606L, normalSkillChestCfg, TestFixtures.SURGE);
        GamePanel panel = new GamePanel(new GameController(game));
        GameController ctrl = panel.getController();
        Player p = game.getPlayer();

        // Reach Level 2 -> Surge is in regular offered list (NOT yet paid WP)
        p.gainExp(10);
        p.addWishdomPoints(5);
        assertTrue(p.hasOfferedSkill(SkillCatalog.SURGE), "Surge offered at Level 2");
        assertFalse(p.hasLearnedSkill(SkillCatalog.SURGE), "Surge not learned yet");
        int wpBeforeChest = p.getWishdomPoints();

        // Acquire Surge from Skill Chest for FREE (0 WP)
        openChestAtAndClaimFirst(game, 4, 21, Direction.EAST);
        assertTrue(p.hasLearnedSkill(SkillCatalog.SURGE), "Surge learned from Skill Chest");
        assertEquals(wpBeforeChest, p.getWishdomPoints(), "Skill Chest charged 0 WP");
        assertEquals(List.of(SkillCatalog.SURGE), p.getOfferedRegularSkills(), "Regular offer list stays readable");
        assertEquals(1, p.getAvailableSkills().size(), "Available skills has NO duplicate Surge row");

        // Attempting to LEARN surge via WP MUST NOT charge WP!
        game.handleCommand("LEARN surge");
        assertEquals(wpBeforeChest, p.getWishdomPoints(), "Cannot charge WP for skill already learned from chest");

        // Restart resets all learned skills, ranks, regular offers, viewed NEW markers, and chests!
        ctrl.restartGame();
        Player fresh = game.getPlayer();
        assertTrue(fresh.getLearnedSkills().isEmpty(), "Restart clears learned skills");
        assertTrue(fresh.getOfferedRegularSkills().isEmpty(), "Restart clears regular skill offers");
        assertTrue(fresh.getAvailableSkills().isEmpty(), "Restart clears available skills");
        assertFalse(fresh.hasViewedSkill(SkillCatalog.SURGE), "Restart clears viewed NEW flag");
        assertEquals(0, fresh.getPendingAttackBonus(), "Restart clears pending buff");
        assertEquals(4, game.getMap().countUnopenedChests(), "Restart resets all chests");

        // After restart, regular WP learning & NEW marker work cleanly again!
        fresh.gainExp(10);
        fresh.addWishdomPoints(2); // total 3 WP
        assertTrue(fresh.hasOfferedSkill(SkillCatalog.SURGE), "Surge re-offered at Level 2 after restart");
        assertFalse(fresh.hasViewedSkill(SkillCatalog.SURGE), "NEW badge present after restart");
        tapKey(panel, KeyEvent.VK_E);
        ctrl.selectSkill("surge");
        assertTrue(fresh.hasViewedSkill(SkillCatalog.SURGE), "Viewing clears NEW after restart");
        ctrl.activateSelectedSkill();
        assertTrue(fresh.hasLearnedSkill(SkillCatalog.SURGE), "Regular WP learning works after restart");
        assertEquals(0, fresh.getWishdomPoints(), "Spent 3 WP after restart");
    }

    // =========================================================================
    // 7. Keyboard + Mouse flow across all 3 chest categories (Equipment / Status / Skill)
    // =========================================================================

    private static void verifyKeyboardMouseAllThreeChestCategories() {
        for (ChestType type : new ChestType[]{ChestType.EQUIPMENT, ChestType.STATUS, ChestType.SKILL}) {
            long seed = findSeedForEntryChestType(type);
            Game game = TestFixtures.surgeFixture(seed);
            game.getPlayer().takeDamage(5);
            game.getPlayer().spendMana(3);
            GamePanel panel = new GamePanel(new GameController(game));
            GameController ctrl = panel.getController();
            walkToEntryChest(panel);

            // Open with W
            tapKey(panel, KeyEvent.VK_W);
            assertEquals(OverlayMode.REWARD, ctrl.getOverlay(), type + " chest opens shared Reward overlay");
            RewardOffer offer = game.getActiveRewardOffer();
            assertEquals(type.getRewardSource(), offer.getSource(), type + " chest sets matching RewardSource");

            // Reveal card 1 with keyboard '1', cards 2 & 3 with mouse clicks!
            tapKey(panel, KeyEvent.VK_1);
            List<OverlayRenderer.HitRegion> slots = sortHitsByX(findCardSlotHits(ctrl, 1440, 900));
            assertEquals(2, slots.size(), type + ": 2 hidden cards clickable after revealing card 1");
            renderPanel(panel, 1440, 900);
            clickCenter(panel, slots.get(0).bounds);
            panel.completeAnimations();

            slots = sortHitsByX(findCardSlotHits(ctrl, 1440, 900));
            assertEquals(1, slots.size(), type + ": final hidden card clickable");
            renderPanel(panel, 1440, 900);
            clickCenter(panel, slots.get(0).bounds);
            panel.completeAnimations();

            // Select with mouse click on card 1 & confirm with mouse Confirm button!
            slots = sortHitsByX(findCardSlotHits(ctrl, 1440, 900));
            assertEquals(3, slots.size(), type + ": all 3 revealed cards selectable");
            renderPanel(panel, 1440, 900);
            clickCenter(panel, slots.get(0).bounds);
            renderPanel(panel, 1440, 900);
            OverlayRenderer.HitRegion confirm = findConfirmHit(ctrl, 1440, 900);
            assertTrue(confirm != null, type + ": Confirm button enabled");
            clickCenter(panel, confirm.bounds);

            assertEquals(OverlayMode.NONE, ctrl.getOverlay(), type + " chest overlay closes on mouse Confirm");
            assertTrue(game.getMap().getChestAt(5,21)==null,type+" collected chest removed");
        }
    }

    // =========================================================================
    // 8. Real-renderer headless preview exports under build/skill-previews
    // =========================================================================

    private static void exportHeadlessSkillPreviews(Path outDir) throws Exception {
        long skillSeed = findSeedForEntryChestTypeWithRarity(ChestType.SKILL, RewardRarity.RARE);

        // 1. Skill chest BLUE opening burst
        Game g1 = TestFixtures.surgeFixture(skillSeed);
        GamePanel p1 = new GamePanel(new GameController(g1));
        walkToEntryChest(p1);
        fireKeyPress(p1, KeyEvent.VK_W);
        fireKeyRelease(p1, KeyEvent.VK_W);
        p1.advanceSimulation(GameAnimator.CHEST_OPEN_DURATION * 0.45);
        writePreview(p1, outDir.resolve("01-skill-chest-blue-burst-1440.png"), 1440, 900);

        // 2. Skill chest revealed cards (Level 1 unlearned: 0 WP learn preview, independent rarity borders)
        p1.completeAnimations();
        tapKey(p1, KeyEvent.VK_1);
        tapKey(p1, KeyEvent.VK_2);
        tapKey(p1, KeyEvent.VK_3);
        tapKey(p1, KeyEvent.VK_1);
        writePreview(p1, outDir.resolve("02-skill-chest-cards-new-1440.png"), 1440, 900);
        writePreview(p1, outDir.resolve("02-skill-chest-cards-new-1024.png"), 1024, 720);

        // Claim first skill, then open Chest 2 (8,16) on a Skill-only seed to preview DUPLICATE upgrade!
        RewardConfig skillOnlyCfg = configWithOnlyChestType(ChestType.SKILL);
        Game gDup = TestFixtures.surgeFixture(skillSeed, skillOnlyCfg, TestFixtures.SURGE);
        GamePanel pDup = new GamePanel(new GameController(gDup));
        // Learn Normal Surge (+5) at Level 2 first via WP so duplicate shows +5 -> +7.5 / +8.5 / +9.5 clearly!
        gDup.getPlayer().gainExp(10);
        gDup.getPlayer().addWishdomPoints(2);
        gDup.handleCommand("LEARN surge");
        walkToEntryChest(pDup);
        tapKey(pDup, KeyEvent.VK_W);
        tapKey(pDup, KeyEvent.VK_1);
        tapKey(pDup, KeyEvent.VK_2);
        tapKey(pDup, KeyEvent.VK_3);
        tapKey(pDup, KeyEvent.VK_1);
        writePreview(pDup, outDir.resolve("03-skill-chest-duplicate-upgrade-1440.png"), 1440, 900);

        // Claim duplicate upgrade -> open Skills overlay (E) showing Rank 2 actual boosted power (no stale +5!)
        tapKey(pDup, KeyEvent.VK_ENTER);
        tapKey(pDup, KeyEvent.VK_E);
        pDup.getController().selectSkill("surge");
        writePreview(pDup, outDir.resolve("04-skills-overlay-upgraded-1440.png"), 1440, 900);
        writePreview(pDup, outDir.resolve("04-skills-overlay-upgraded-1024.png"), 1024, 720);
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private static RewardConfig configWithOnlyChestType(ChestType onlyType) {
        EnumMap<ChestType, Integer> weights = new EnumMap<>(ChestType.class);
        for (ChestType t : ChestType.values()) {
            weights.put(t, t == onlyType ? 100 : 0);
        }
        return new RewardConfig(1, 1, 1, 0, 0, 0, 3, 200,
                RewardConfig.defaultRarityWeights(), weights);
    }

    private static RewardConfig configWithOnlyChestAndRarity(ChestType onlyType, RewardRarity onlyRarity) {
        EnumMap<ChestType, Integer> cWeights = new EnumMap<>(ChestType.class);
        for (ChestType t : ChestType.values()) {
            cWeights.put(t, t == onlyType ? 100 : 0);
        }
        EnumMap<RewardRarity, Integer> rWeights = new EnumMap<>(RewardRarity.class);
        for (RewardRarity r : RewardRarity.values()) {
            rWeights.put(r, r == onlyRarity ? 100 : 0);
        }
        return new RewardConfig(1, 1, 1, 0, 0, 0, 3, 200, rWeights, cWeights);
    }

    private static void openChestAtAndClaimFirst(Game g, int px, int py, Direction facing) {
        g.getPlayer().setPosition(px, py);
        while (g.getPlayer().getDirection() != facing) {
            g.getPlayer().turnRight();
        }
        g.handleCommand("W");
        assertEquals(GameMode.REWARD, g.getMode(), "Opened chest into REWARD mode");
        g.handleCommand("1");
        g.handleCommand("2");
        g.handleCommand("3");
        g.handleCommand("1");
        g.handleCommand("ENTER");
        assertEquals(GameMode.EXPLORE, g.getMode(), "Claimed chest card and returned to EXPLORE");
    }

    private static void walkToEntryChest(GamePanel panel) {
        tapKey(panel, KeyEvent.VK_D);
        tapKey(panel, KeyEvent.VK_W);
        assertEquals(4, panel.getGame().getPlayer().getX(), "Adjacent to Entry Chest X=4");
        assertEquals(21, panel.getGame().getPlayer().getY(), "Adjacent to Entry Chest Y=21");
    }

    private static long findSeedForEntryChestType(ChestType target) {
        for (long seed = 1; seed <= 10_000; seed++) {
            Game g = TestFixtures.surgeFixture(seed);
            g.handleCommand("D");
            g.handleCommand("W");
            g.handleCommand("W");
            Chest c = g.getMap().getChestAt(5, 21);
            if (c != null && c.getRevealedType() == target) {
                return seed;
            }
        }
        throw new AssertionError("No seed found for Entry Chest type " + target);
    }

    private static long findSeedForEntryChestTypeWithRarity(ChestType target, RewardRarity rarity) {
        for (long seed = 1; seed <= 25_000; seed++) {
            Game g = TestFixtures.surgeFixture(seed);
            g.handleCommand("D");
            g.handleCommand("W");
            g.handleCommand("W");
            Chest c = g.getMap().getChestAt(5, 21);
            RewardOffer offer = g.getActiveRewardOffer();
            if (c != null && c.getRevealedType() == target && offer != null) {
                for (int i = 0; i < offer.getCardCount(); i++) {
                    g.handleCommand("REVEAL " + (i + 1));
                    RewardCard card = offer.getRevealedCard(i);
                    if (card != null && card.getRarity() == rarity) {
                        return seed;
                    }
                }
            }
        }
        throw new AssertionError("No seed found for " + target + " chest with " + rarity);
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

    private static List<OverlayRenderer.HitRegion> findCardSlotHits(GameController ctrl, int w, int h) {
        List<OverlayRenderer.HitRegion> cards = new ArrayList<>();
        for (OverlayRenderer.HitRegion hit : collectOverlayHits(ctrl, w, h)) {
            if (hit.bounds.height >= 200) {
                cards.add(hit);
            }
        }
        return cards;
    }

    private static OverlayRenderer.HitRegion findConfirmHit(GameController ctrl, int w, int h) {
        for (OverlayRenderer.HitRegion hit : collectOverlayHits(ctrl, w, h)) {
            if (hit.bounds.height < 80 && hit.bounds.width >= 200 && hit.bounds.y > h / 2) {
                return hit;
            }
        }
        return null;
    }

    private static List<OverlayRenderer.HitRegion> sortHitsByX(List<OverlayRenderer.HitRegion> hits) {
        List<OverlayRenderer.HitRegion> sorted = new ArrayList<>(hits);
        sorted.sort((a, b) -> Integer.compare(a.bounds.x, b.bounds.x));
        return sorted;
    }

    private static void clickCenter(GamePanel panel, Rectangle bounds) {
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

    private static void writePreview(GamePanel panel, Path outFile, int w, int h) throws Exception {
        BufferedImage img = renderPanel(panel, w, h);
        assertTrue(countDistinctColors(img) > 10, "Preview " + outFile.getFileName() + " has rich visual content");
        ImageIO.write(img, "png", outFile.toFile());
        assertTrue(Files.exists(outFile) && Files.size(outFile) > 500, "Exported preview exists: " + outFile.getFileName());
    }

    private static int countImageDiffs(BufferedImage a, BufferedImage b) {
        int diffs = 0;
        int w = Math.min(a.getWidth(), b.getWidth());
        int h = Math.min(a.getHeight(), b.getHeight());
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (a.getRGB(x, y) != b.getRGB(x, y)) {
                    diffs++;
                }
            }
        }
        return diffs;
    }

    private static int countVividBluePixels(BufferedImage img, int x0, int y0, int w, int h) {
        int count = 0;
        int minX = Math.max(0, x0), minY = Math.max(0, y0);
        int maxX = Math.min(img.getWidth(), x0 + w), maxY = Math.min(img.getHeight(), y0 + h);
        for (int y = minY; y < maxY; y++) {
            for (int x = minX; x < maxX; x++) {
                int rgb = img.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
                if (b >= 200 && r <= 135 && g >= 120 && g <= 215) count++;
            }
        }
        return count;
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

    private static void assertEquals(Object expected, Object actual, String msg) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("FAILED: " + msg + " (expected=" + expected + ", actual=" + actual + ")");
        }
        passed++;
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
}

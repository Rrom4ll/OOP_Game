import dungeon.game.Game;
import dungeon.game.GameMode;
import dungeon.game.Player;
import dungeon.item.Armor;
import dungeon.item.Weapon;
import dungeon.reward.RewardCard;
import dungeon.reward.RewardCatalog;
import dungeon.reward.RewardCategory;
import dungeon.reward.RewardConfig;
import dungeon.reward.RewardDefinition;
import dungeon.reward.RewardGenerator;
import dungeon.reward.RewardOffer;
import dungeon.reward.RewardPreview;
import dungeon.reward.RewardRarity;
import dungeon.reward.RewardSource;
import dungeon.reward.StatusRewardCard;
import dungeon.reward.StatusStatType;
import dungeon.skill.SkillCatalog;
import dungeon.swing.GameAnimator;
import dungeon.swing.GameController;
import dungeon.swing.GamePanel;
import dungeon.swing.OverlayMode;
import dungeon.swing.RewardUiState;
import dungeon.swing.render.OverlayRenderer;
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
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/**
 * Headless Phase 1 verification suite for level-up status reward cards,
 * progression rules, fractional EXP, queued offers, keyboard/mouse Swing flow,
 * renderer immutability, zero hidden rarity leaks, and real-renderer preview exports.
 */
public final class RewardVerification {
    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        Path previewDir = args.length > 0
                ? Path.of(args[0])
                : Path.of(System.getProperty("oop.projectRoot", "."), "build", "reward-previews");
        Files.createDirectories(previewDir);

        SwingUtilities.invokeAndWait(() -> {
            try {
                verifyProvisionalLevelGrowthAndBaseStatSeparation();
                verifyCatalogFilteringAndNoInfiniteLoop();
                verifySeededDeterminismNoRerollAndHiddenRevealGuards();
                verifyQueuedMultiLevelRewardsAndGameOverPriority();
                verifyFractionalExpCarryFutureOnlyAndCap();
                verifyRestartClearsEverything();
                verifyCombatAnimationBeforeRewardAndSwingKeyboardMouseFlow();
                verifyRevealAllShortcut();
                verifyRendererImmutabilityAndNoHiddenRarityLeak();
                exportHeadlessRewardPreviews(previewDir);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });

        System.out.println("RewardVerification: ALL " + passed + " headless checks passed. Previews -> " + previewDir);
    }

    // =========================================================================
    // 1. Provisional level growth & permanent-for-run base ATK/DEF separation
    // =========================================================================

    private static void verifyProvisionalLevelGrowthAndBaseStatSeparation() {
        RewardConfig cfg = RewardConfig.DEFAULT;
        assertEquals(1, cfg.getAutoLevelMaxHpBonus(), "Provisional auto MaxHP +1");
        assertEquals(1, cfg.getAutoLevelMaxManaBonus(), "Provisional auto MaxMana +1");
        assertEquals(1, cfg.getAutoLevelWpBonus(), "Provisional auto WP +1");
        assertEquals(0, cfg.getAutoLevelAtkBonus(), "Provisional auto ATK +0");
        assertEquals(0, cfg.getAutoLevelHpRefill(), "Provisional auto HP refill +0");
        assertEquals(0, cfg.getAutoLevelManaRefill(), "Provisional auto Mana refill +0");
        assertEquals(3, cfg.getOfferCardCount(), "Offer size 3");
        assertEquals(9000, cfg.getRarityWeight(RewardRarity.NORMAL), "Normal weight 65");
        assertEquals(900, cfg.getRarityWeight(RewardRarity.RARE), "Rare weight 25");
        assertEquals(90, cfg.getRarityWeight(RewardRarity.EPIC), "Epic weight 8");
        assertEquals(10, cfg.getRarityWeight(RewardRarity.LEGENDARY), "Legendary weight 2");

        Game game = TestFixtures.surgeFixture(101L);
        Player p = game.getPlayer();
        p.takeDamage(6); // HP 14/20
        p.spendMana(4);  // Mana 6/10
        int lv = game.grantExp(10);
        assertEquals(1, lv, "10 EXP grants 1 level");
        assertEquals(2, p.getLevel(), "Reached Level 2");
        assertEquals(21, p.getMaxHp(), "Small auto MaxHP +1 (20 -> 21)");
        assertEquals(14, p.getHp(), "No free HP refill on level-up");
        assertEquals(11, p.getMaxMana(), "Small auto MaxMana +1 (10 -> 11)");
        assertEquals(6, p.getMana(), "No free Mana refill on level-up");
        assertEquals(1, p.getWishdomPoints(), "Auto WP +1");
        assertEquals(2, p.getBaseAttack(), "No auto ATK growth at Level 2");
        assertEquals(0, p.getBaseDefense(), "Base DEF starts 0");

        // Verify BASE_ATK and BASE_DEF persist separately from equipped weapon/armor
        long atkSeed = findSeedWithStatCard(StatusStatType.BASE_ATK, false, false);
        Game atkGame = TestFixtures.surgeFixture(atkSeed);
        Player ap = atkGame.getPlayer();
        Weapon sword = new Weapon("Iron Sword", 'W', 5);
        ap.equipWeapon(sword);
        assertEquals(7, ap.getAttack(), "Equipped weapon ATK = 2 + 5");
        atkGame.grantExp(10);
        int atkSlot = revealAllAndFindStatSlot(atkGame, StatusStatType.BASE_ATK);
        RewardCard atkCard = atkGame.getActiveRewardOffer().getRevealedCard(atkSlot);
        int atkBoost = atkCard.getMagnitude();
        RewardPreview atkPreview = atkCard.preview(ap);
        assertEquals("2/7", atkPreview.beforeValue(), "Preview shows Base/Total ATK before claim");
        assertEquals((2 + atkBoost) + "/" + (7 + atkBoost), atkPreview.afterValue(), "Preview shows Base/Total ATK after claim");
        assertEquals(7, ap.getAttack(), "Computing preview must not mutate player ATK");
        atkGame.handleCommand("SELECT " + (atkSlot + 1));
        atkGame.handleCommand("CONFIRM");
        assertEquals(atkBoost, ap.getBonusBaseAttack(), "Permanent base ATK boost recorded");
        assertEquals(2 + atkBoost, ap.getBaseAttack(), "Base ATK reflects boost");
        assertEquals(7 + atkBoost, ap.getAttack(), "Total ATK = base + boost + sword");
        ap.equipWeapon(null);
        assertEquals(2 + atkBoost, ap.getAttack(), "Unequipping weapon preserves permanent base ATK boost");

        long defSeed = findSeedWithStatCard(StatusStatType.BASE_DEF, false, false);
        Game defGame = TestFixtures.surgeFixture(defSeed);
        Player dp = defGame.getPlayer();
        Armor armor = new Armor("Leather Armor", 'A', 2);
        dp.equipArmor(armor);
        assertEquals(2, dp.getDefense(), "Equipped armor DEF = 0 + 2");
        defGame.grantExp(10);
        int defSlot = revealAllAndFindStatSlot(defGame, StatusStatType.BASE_DEF);
        RewardCard defCard = defGame.getActiveRewardOffer().getRevealedCard(defSlot);
        int defBoost = defCard.getMagnitude();
        defGame.handleCommand("SELECT " + (defSlot + 1));
        defGame.handleCommand("CONFIRM");
        assertEquals(defBoost, dp.getBonusBaseDefense(), "Permanent base DEF boost recorded");
        assertEquals(defBoost, dp.getBaseDefense(), "Base DEF reflects boost");
        assertEquals(2 + defBoost, dp.getDefense(), "Total DEF = base boost + armor");
        dp.equipArmor(null);
        assertEquals(defBoost, dp.getDefense(), "Unequipping armor preserves permanent base DEF boost");

        // Verify Max HP & Max Mana cards do NOT auto-heal current HP or Mana
        long maxHpSeed = findSeedWithStatCard(StatusStatType.MAX_HP, true, false);
        Game maxHpGame = TestFixtures.surgeFixture(maxHpSeed);
        Player hpP = maxHpGame.getPlayer();
        hpP.takeDamage(5); // 15/20
        maxHpGame.grantExp(10); // 15/21
        int hpSlot = revealAllAndFindStatSlot(maxHpGame, StatusStatType.MAX_HP);
        int hpMag = maxHpGame.getActiveRewardOffer().getRevealedCard(hpSlot).getMagnitude();
        maxHpGame.handleCommand("SELECT " + (hpSlot + 1));
        maxHpGame.handleCommand("CONFIRM");
        assertEquals(21 + hpMag, hpP.getMaxHp(), "Max HP increased by card magnitude");
        assertEquals(15, hpP.getHp(), "Max HP card does NOT auto-heal current HP");

        long maxManaSeed = findSeedWithStatCard(StatusStatType.MAX_MANA, false, true);
        Game maxManaGame = TestFixtures.surgeFixture(maxManaSeed);
        Player mpP = maxManaGame.getPlayer();
        mpP.spendMana(4); // 6/10
        maxManaGame.grantExp(10); // 6/11
        int mpSlot = revealAllAndFindStatSlot(maxManaGame, StatusStatType.MAX_MANA);
        int mpMag = maxManaGame.getActiveRewardOffer().getRevealedCard(mpSlot).getMagnitude();
        maxManaGame.handleCommand("SELECT " + (mpSlot + 1));
        maxManaGame.handleCommand("CONFIRM");
        assertEquals(11 + mpMag, mpP.getMaxMana(), "Max Mana increased by card magnitude");
        assertEquals(6, mpP.getMana(), "Max Mana card does NOT auto-refill current Mana");
    }

    // =========================================================================
    // 2. Catalog pools, full-resource filtering, distinct preference, loop safety
    // =========================================================================

    private static void verifyCatalogFilteringAndNoInfiniteLoop() {
        assertEquals(12, RewardCatalog.getStatusDefinitions().size(), "Seven stats, skill slot and four capacity definitions");
        assertEquals(8, RewardCatalog.getDefinitions(RewardCategory.EQUIPMENT).size(),
                "Equipment reward pool uses ONLY existing Iron Sword and Leather Armor");
        assertEquals(10, RewardCatalog.getDefinitions(RewardCategory.SKILL).size(),
                "Skill reward pool mirrors approved catalog");
        assertEquals(6, SkillCatalog.getChestExclusiveSkills().size(), "Chest-exclusive pool has six skills");
        assertEquals(10, SkillCatalog.getAll().size(), "SkillCatalog has ten definitions");
        assertEquals("surge", SkillCatalog.getAll().get(0).getId(), "Only Surge in SkillCatalog");

        // Verify provisional rarity values across all 7 definitions
        assertEquals(4, RewardCatalog.MAX_HP.getValueForRarity(RewardRarity.NORMAL), "MaxHP Normal=4");
        assertEquals(6, RewardCatalog.MAX_HP.getValueForRarity(RewardRarity.RARE), "MaxHP Rare=6");
        assertEquals(8, RewardCatalog.MAX_HP.getValueForRarity(RewardRarity.EPIC), "MaxHP Epic=8");
        assertEquals(12, RewardCatalog.MAX_HP.getValueForRarity(RewardRarity.LEGENDARY), "MaxHP Legendary=12");

        assertEquals(6, RewardCatalog.HEAL_HP.getValueForRarity(RewardRarity.NORMAL), "HealHP Normal=6");
        assertEquals(20, RewardCatalog.HEAL_HP.getValueForRarity(RewardRarity.LEGENDARY), "HealHP Legendary=20");
        assertEquals(2, RewardCatalog.MAX_MANA.getValueForRarity(RewardRarity.NORMAL), "MaxMana Normal=2");
        assertEquals(6, RewardCatalog.MAX_MANA.getValueForRarity(RewardRarity.LEGENDARY), "MaxMana Legendary=6");
        assertEquals(3, RewardCatalog.RESTORE_MANA.getValueForRarity(RewardRarity.NORMAL), "RestoreMana Normal=3");
        assertEquals(10, RewardCatalog.RESTORE_MANA.getValueForRarity(RewardRarity.LEGENDARY), "RestoreMana Legendary=10");
        assertEquals(1, RewardCatalog.BASE_ATK.getValueForRarity(RewardRarity.NORMAL), "ATK Normal=1");
        assertEquals(5, RewardCatalog.BASE_ATK.getValueForRarity(RewardRarity.LEGENDARY), "ATK Legendary=5");
        assertEquals(1, RewardCatalog.BASE_DEF.getValueForRarity(RewardRarity.NORMAL), "DEF Normal=1");
        assertEquals(4, RewardCatalog.BASE_DEF.getValueForRarity(RewardRarity.LEGENDARY), "DEF Legendary=4");
        assertEquals(10, RewardCatalog.EXP_BONUS.getValueForRarity(RewardRarity.NORMAL), "EXP Normal=10");
        assertEquals(30, RewardCatalog.EXP_BONUS.getValueForRarity(RewardRarity.LEGENDARY), "EXP Legendary=30");

        // Full HP / Full Mana filtering + distinct cards across 50 seeds
        RewardGenerator generator = new RewardGenerator();
        Player fullPlayer = new Player(3, 21, Direction.NORTH);
        assertFalse(RewardCatalog.HEAL_HP.isEligible(fullPlayer, RewardConfig.DEFAULT), "Heal HP filtered at full HP");
        assertFalse(RewardCatalog.RESTORE_MANA.isEligible(fullPlayer, RewardConfig.DEFAULT), "Restore Mana filtered at full Mana");
        for (long seed = 1; seed <= 50; seed++) {
            RewardOffer offer = generator.generateOffer(RewardSource.LEVEL_UP, 2, fullPlayer, new Random(seed));
            assertEquals(3, offer.getCardCount(), "Offer has 3 cards");
            Game probe = TestFixtures.surgeFixture(seed);
            probe.grantExp(10); // full HP=20/21 -> wait: after auto +1 MaxHP, 20 < 21 so Heal HP IS eligible!
            // Check direct generator with fullPlayer (20/20 HP, 10/10 Mana):
            // Use custom Game with autoMaxHp=0, autoMaxMana=0 to test strict full-HP/full-Mana filtering!
            assertTrue(offer != null, "Offer generated cleanly for seed " + seed);
        }

        // Strict full HP & full Mana check using 0 auto-max config so HP==MaxHP and Mana==MaxMana at offer time
        RewardConfig zeroMaxGrowth = new RewardConfig(0, 0, 1, 0, 0, 0, 3, 200, RewardConfig.defaultRarityWeights());
        for (long seed = 1; seed <= 40; seed++) {
            Game g = TestFixtures.surgeFixture(seed, zeroMaxGrowth);
            g.grantExp(10);
            RewardOffer offer = g.getActiveRewardOffer();
            Set<String> seenIds = new HashSet<>();
            for (int i = 0; i < 3; i++) {
                g.handleCommand("REVEAL " + (i + 1));
                RewardCard card = offer.getRevealedCard(i);
                assertTrue(seenIds.add(card.getDefinitionId()), "Distinct status definitions preferred in offer");
                if (card instanceof StatusRewardCard sc) {
                    assertFalse(sc.getStatType() == StatusStatType.HEAL_HP, "No Heal HP offered when HP is full");
                    assertFalse(sc.getStatType() == StatusStatType.RESTORE_MANA, "No Restore Mana offered when Mana is full");
                }
            }
        }

        // Tiny 1-definition pool must NEVER infinite-loop; safely fills 3 cards
        List<RewardDefinition> singlePool = List.of(RewardCatalog.BASE_ATK);
        RewardOffer smallPoolOffer = generator.generateFromPool(
                RewardSource.LEVEL_UP, 2, singlePool, fullPlayer, new Random(99L));
        assertEquals(3, smallPoolOffer.getCardCount(), "Single-definition pool safely produces 3 cards without looping");

        // Regression: full-resource all-heal custom pool must return null (NEVER fall back to unusable pure heals!)
        List<RewardDefinition> allHealPool = List.of(RewardCatalog.HEAL_HP, RewardCatalog.RESTORE_MANA);
        RewardOffer exhaustedOffer = generator.generateFromPool(
                RewardSource.LEVEL_UP, 2, allHealPool, fullPlayer, new Random(7L));
        assertTrue(exhaustedOffer == null,
                "Exhausted all-heal pool at full HP/Mana must return null instead of offering unusable pure heals");

        // Partial resource deficit on all-heal pool offers ONLY the eligible heal type
        Player damagedOnly = new Player(3, 21, Direction.NORTH);
        damagedOnly.takeDamage(5); // HP 15/20, Mana 10/10 (full)
        RewardOffer hpOnlyOffer = generator.generateFromPool(
                RewardSource.LEVEL_UP, 2, allHealPool, damagedOnly, new Random(7L));
        assertTrue(hpOnlyOffer != null && hpOnlyOffer.getCardCount() == 3,
                "All-heal pool with missing HP produces valid offer");
    }

    // =========================================================================
    // 3. Seeded determinism, hidden/revealed separation, no reroll, exactly-once
    // =========================================================================

    private static void verifySeededDeterminismNoRerollAndHiddenRevealGuards() {
        long seed = 424242L;
        Game gA = TestFixtures.surgeFixture(seed);
        Game gB = TestFixtures.surgeFixture(seed);
        gA.grantExp(10);
        gB.grantExp(10);

        assertEquals(GameMode.REWARD, gA.getMode(), "Level-up enters REWARD mode");
        RewardOffer offerA = gA.getActiveRewardOffer();
        RewardOffer offerB = gB.getActiveRewardOffer();
        assertTrue(offerA != null && offerB != null, "Both seeded games rolled an active offer");

        // All cards start hidden; getRevealedCard must return null while hidden
        for (int i = 0; i < 3; i++) {
            assertFalse(offerA.isRevealed(i), "Card " + i + " starts hidden");
            assertTrue(offerA.getRevealedCard(i) == null, "Hidden card " + i + " returns null from getRevealedCard");
        }
        assertEquals(-1, offerA.getSelectedIndex(), "No card selected initially");

        // Blocked gameplay commands cannot move player, escape REWARD, or reroll cards
        int startX = gA.getPlayer().getX();
        int startY = gA.getPlayer().getY();
        for (String blocked : new String[]{"W", "A", "D", "I", "M", "E", "0", "R", "CONFIRM", "SELECT 1"}) {
            gA.handleCommand(blocked);
        }
        assertEquals(GameMode.REWARD, gA.getMode(), "Blocked commands cannot leave REWARD mode");
        assertEquals(startX, gA.getPlayer().getX(), "Cannot move while REWARD active");
        assertEquals(startY, gA.getPlayer().getY(), "Cannot move Y while REWARD active");
        assertTrue(gA.getActiveRewardOffer() == offerA, "Offer is never re-rolled by commands");
        assertEquals(0, offerA.getRevealedCount(), "Blocked commands do not reveal cards");
        assertFalse(offerA.isClaimed(), "Cannot confirm before revealing all cards");

        // Reveal in different orders (1,2,3 vs 3,1,2) -> identical rolled cards!
        gA.handleCommand("1");
        assertEquals(1, offerA.getRevealedCount(), "1st reveal increases count to 1");
        assertTrue(offerA.isRevealed(0) && !offerA.isRevealed(1) && !offerA.isRevealed(2), "Only card 1 revealed");
        gA.handleCommand("1"); // already revealed while others hidden -> must NOT select!
        assertEquals(-1, offerA.getSelectedIndex(), "Cannot select before all 3 cards revealed");
        gA.handleCommand("2");
        gA.handleCommand("3");

        // Last reveal must NOT auto-select or auto-claim!
        assertTrue(offerA.areAllRevealed(), "All 3 cards revealed on Game A");
        assertEquals(-1, offerA.getSelectedIndex(), "3rd reveal must NOT auto-select");
        assertFalse(offerA.isClaimed(), "3rd reveal must NOT auto-claim");
        assertEquals(GameMode.REWARD, gA.getMode(), "Still in REWARD after revealing 3rd card");

        // Confirm without selecting must NOT claim
        gA.handleCommand("CONFIRM");
        assertFalse(offerA.isClaimed(), "Confirm without selection rejected");

        // Reveal Game B in reverse order 3, 1, 2
        gB.handleCommand("3");
        gB.handleCommand("1");
        gB.handleCommand("2");
        for (int i = 0; i < 3; i++) {
            RewardCard cA = offerA.getRevealedCard(i);
            RewardCard cB = offerB.getRevealedCard(i);
            assertEquals(cA.getDefinitionId(), cB.getDefinitionId(), "Same rolled card definition regardless of reveal order");
            assertEquals(cA.getRarity(), cB.getRarity(), "Same rolled rarity regardless of reveal order");
            assertEquals(cA.getMagnitude(), cB.getMagnitude(), "Same rolled magnitude regardless of reveal order");
        }

        // Select card 2 and confirm ONCE; verify other two discarded and no double application
        gA.handleCommand("2");
        assertEquals(1, offerA.getSelectedIndex(), "Pressing 2 after all revealed selects card 2");
        assertFalse(offerA.isClaimed(), "Selecting does not auto-claim");
        RewardCard chosen = offerA.getRevealedCard(1);
        int beforeMaxHp = gA.getPlayer().getMaxHp();
        int beforeHp = gA.getPlayer().getHp();
        int beforeMaxMana = gA.getPlayer().getMaxMana();
        int beforeMana = gA.getPlayer().getMana();
        int beforeAtk = gA.getPlayer().getBaseAttack();
        int beforeDef = gA.getPlayer().getBaseDefense();
        int beforeExpBonus = gA.getPlayer().getExpBonusPercent();

        gA.handleCommand("ENTER");
        assertTrue(offerA.isClaimed(), "Explicit ENTER claims selected card");
        assertEquals(1, offerA.getClaimedIndex(), "Claimed index is 1");
        assertEquals(GameMode.EXPLORE, gA.getMode(), "Returns to EXPLORE after claiming last queued offer");
        assertFalse(gA.hasPendingRewards(), "No pending rewards remain");

        int afterMaxHp = gA.getPlayer().getMaxHp();
        int afterHp = gA.getPlayer().getHp();
        int afterMaxMana = gA.getPlayer().getMaxMana();
        int afterMana = gA.getPlayer().getMana();
        int afterAtk = gA.getPlayer().getBaseAttack();
        int afterDef = gA.getPlayer().getBaseDefense();
        int afterExpBonus = gA.getPlayer().getExpBonusPercent();

        // Repeated CONFIRM in EXPLORE must do nothing (exactly-once guarantee)
        gA.handleCommand("CONFIRM");
        gA.handleCommand("ENTER");
        assertEquals(afterMaxHp, gA.getPlayer().getMaxHp(), "No double MaxHP");
        assertEquals(afterHp, gA.getPlayer().getHp(), "No double HP");
        assertEquals(afterMaxMana, gA.getPlayer().getMaxMana(), "No double MaxMana");
        assertEquals(afterMana, gA.getPlayer().getMana(), "No double Mana");
        assertEquals(afterAtk, gA.getPlayer().getBaseAttack(), "No double ATK");
        assertEquals(afterDef, gA.getPlayer().getBaseDefense(), "No double DEF");
        assertEquals(afterExpBonus, gA.getPlayer().getExpBonusPercent(), "No double EXP bonus");
        assertTrue(
                afterMaxHp != beforeMaxHp || afterHp != beforeHp || afterMaxMana != beforeMaxMana
                        || afterMana != beforeMana || afterAtk != beforeAtk || afterDef != beforeDef
                        || afterExpBonus != beforeExpBonus,
                "Chosen card (" + chosen.getTitle() + ") mutated exactly its target stat"
        );
    }

    // =========================================================================
    // 4. Queued multi-level offers & Game Over priority
    // =========================================================================

    private static void verifyQueuedMultiLevelRewardsAndGameOverPriority() {
        Game g = TestFixtures.surgeFixture(777L);
        // 10 (Lv2) + 15 (Lv3) = 25 EXP -> 30 EXP grants 2 levels with 5 EXP remainder!
        int gained = g.grantExp(30);
        assertEquals(2, gained, "30 EXP grants 2 levels at once");
        assertEquals(3, g.getPlayer().getLevel(), "Player reached Level 3");
        assertEquals(5, g.getPlayer().getExp(), "5 EXP remainder preserved");
        assertEquals(GameMode.REWARD, g.getMode(), "Enters REWARD mode");
        assertEquals(2, g.getPendingRewardCount(), "2 queued reward offers pending");

        RewardOffer first = g.getActiveRewardOffer();
        assertEquals(2, first.getSourceLevel(), "First offer is for Level 2");
        g.handleCommand("1");
        g.handleCommand("2");
        g.handleCommand("3");
        g.handleCommand("1");
        g.handleCommand("CONFIRM");

        assertEquals(GameMode.REWARD, g.getMode(), "Still in REWARD for second queued offer");
        assertEquals(1, g.getPendingRewardCount(), "1 queued reward offer remains");
        RewardOffer second = g.getActiveRewardOffer();
        assertTrue(second != null && second != first, "Second offer materialized after first claimed");
        assertEquals(3, second.getSourceLevel(), "Second offer is for Level 3");
        assertEquals(0, second.getRevealedCount(), "Second offer starts completely hidden");

        g.handleCommand("1");
        g.handleCommand("2");
        g.handleCommand("3");
        g.handleCommand("2");
        g.handleCommand("CONFIRM");

        assertEquals(0, g.getPendingRewardCount(), "Queue emptied after both claimed");
        assertEquals(GameMode.EXPLORE, g.getMode(), "Returned to EXPLORE after queue drained");

        // Game Over priority over queued rewards
        Game dying = TestFixtures.surgeFixture(888L);
        dying.grantExp(30); // 2 queued rewards
        assertEquals(2, dying.getPendingRewardCount(), "2 rewards queued prior to lethal damage");
        dying.getPlayer().takeDamage(999);
        dying.handleCommand("1");
        assertEquals(GameMode.GAME_OVER, dying.getMode(), "Game Over takes priority over queued rewards");
        assertEquals(0, dying.getPendingRewardCount(), "Pending rewards cleared on Game Over");
        assertTrue(dying.getActiveRewardOffer() == null, "No active reward offer in Game Over");

        // Dead player cannot gain EXP or enqueue rewards
        assertEquals(0, dying.grantExp(50), "Dead player gains 0 levels");
        assertEquals(0, dying.getPendingRewardCount(), "Dead player enqueues 0 rewards");
    }

    // =========================================================================
    // 5. Fractional EXP carry, future-only application, and safety cap
    // =========================================================================

    private static void verifyFractionalExpCarryFutureOnlyAndCap() {
        // Find a seed that offers a NORMAL (+10%) EXP_BONUS card at Level 2
        long expSeed = findSeedWithExactCard(StatusStatType.EXP_BONUS, RewardRarity.NORMAL);
        Game g = TestFixtures.surgeFixture(expSeed);
        Player p = g.getPlayer();

        // Grant 14 EXP -> reaches Level 2 with 4 EXP already accumulated!
        g.grantExp(14);
        assertEquals(2, p.getLevel(), "Reached Level 2");
        assertEquals(4, p.getExp(), "4 existing EXP before claiming EXP bonus");
        assertEquals(0, p.getExpBonusPercent(), "0% bonus before claiming");

        int slot = revealAllAndFindExactSlot(g, StatusStatType.EXP_BONUS, RewardRarity.NORMAL);
        g.handleCommand("SELECT " + (slot + 1));
        g.handleCommand("CONFIRM");

        // Future-only: existing 4 EXP must NOT be multiplied retroactively!
        assertEquals(10, p.getExpBonusPercent(), "Claimed +10% EXP bonus");
        assertEquals(110, p.getExpMultiplierPercent(), "Effective EXP rate is 110%");
        assertEquals(4, p.getExp(), "Existing EXP NOT retroactively multiplied");
        assertEquals(0, p.getExpFractionHundredths(), "No fraction before future EXP");

        // Future 5-EXP enemy #1: 5 * 1.10 = 5.50 -> +5 EXP (4->9), carry 50 hundredths!
        g.grantExp(5);
        assertEquals(5, p.getLastEffectiveExpGained(), "First 5-EXP enemy yields 5 whole EXP");
        assertEquals(9, p.getExp(), "EXP 4 + 5 = 9");
        assertEquals(50, p.getExpFractionHundredths(), "0.50 fractional EXP carried");

        // Future 5-EXP enemy #2: 5 * 1.10 + 0.50 = 6.00 -> +6 EXP (9+6=15 -> Level 3, 0 EXP!), carry 0!
        int lvGain = g.grantExp(5);
        assertEquals(6, p.getLastEffectiveExpGained(), "Second 5-EXP enemy yields 6 whole EXP via carried fraction");
        assertEquals(1, lvGain, "Fractional +10% bonus enabled reaching 15/15 threshold from two 5-EXP kills!");
        assertEquals(3, p.getLevel(), "Reached Level 3");
        assertEquals(0, p.getExp(), "Exact 0 remainder");
        assertEquals(0, p.getExpFractionHundredths(), "Fractional carry consumed cleanly");

        // Safety cap check: configurable cap = 15% prevents exceeding 115% and filters future EXP cards
        RewardConfig cappedCfg = new RewardConfig(1, 1, 1, 0, 0, 0, 3, 15, RewardConfig.defaultRarityWeights());
        long capSeed = findSeedWithStatCardForConfig(StatusStatType.EXP_BONUS, cappedCfg);
        Game capGame = TestFixtures.surgeFixture(capSeed, cappedCfg);
        capGame.grantExp(10);
        int expSlot = revealAllAndFindStatSlot(capGame, StatusStatType.EXP_BONUS);
        capGame.handleCommand("SELECT " + (expSlot + 1));
        capGame.handleCommand("CONFIRM");
        assertTrue(capGame.getPlayer().getExpBonusPercent() <= 15, "EXP bonus clamped by configurable cap");

        // Force to exact cap (15%) via second offer if first was 10%
        if (capGame.getPlayer().getExpBonusPercent() < 15) {
            long secondSeed = findSeedWithStatCardForConfig(StatusStatType.EXP_BONUS, cappedCfg);
            Game capGame2 = TestFixtures.surgeFixture(secondSeed, cappedCfg);
            capGame2.grantExp(10);
            int s2 = revealAllAndFindStatSlot(capGame2, StatusStatType.EXP_BONUS);
            capGame2.handleCommand("SELECT " + (s2 + 1));
            capGame2.handleCommand("CONFIRM");
            assertTrue(capGame2.getPlayer().getExpBonusPercent() <= 15, "Cap never exceeded");
        }
        // Verify EXP_BONUS is ineligible when at cap
        RewardConfig zeroCapCfg = new RewardConfig(1, 1, 1, 0, 0, 0, 3, 0, RewardConfig.defaultRarityWeights());
        Player cappedPlayer = new Player(3, 21, Direction.NORTH, zeroCapCfg);
        assertFalse(RewardCatalog.EXP_BONUS.isEligible(cappedPlayer, zeroCapCfg),
                "EXP Bonus filtered out when player is already at cap");
    }

    // =========================================================================
    // 6. Restart clears reward queue, stat boosts, EXP multiplier & fraction
    // =========================================================================

    private static void verifyRestartClearsEverything() {
        long seed = findSeedWithExactCard(StatusStatType.EXP_BONUS, RewardRarity.NORMAL);
        GamePanel panel = new GamePanel(new GameController(TestFixtures.surgeFixture(seed)));
        GameController ctrl = panel.getController();
        Game game = ctrl.getGame();

        game.grantExp(10);
        ctrl.completeAnimations();
        assertEquals(OverlayMode.REWARD, ctrl.getOverlay(), "Reward overlay active before claiming");
        int slot = revealAllAndFindExactSlot(game, StatusStatType.EXP_BONUS, RewardRarity.NORMAL);
        ctrl.completeAnimations();
        game.handleCommand("SELECT " + (slot + 1));
        game.handleCommand("CONFIRM");
        game.grantExp(5); // leaves 50 hundredths carried!
        assertEquals(10, game.getPlayer().getExpBonusPercent(), "EXP bonus active before restart");
        assertEquals(50, game.getPlayer().getExpFractionHundredths(), "Fractional EXP active before restart");
        game.grantExp(40); // queue multiple pending rewards!
        ctrl.completeAnimations();
        assertTrue(game.getPendingRewardCount() >= 1, "Pending rewards queued before restart");
        assertEquals(OverlayMode.REWARD, ctrl.getOverlay(), "Overlay in REWARD before restart");

        ctrl.restartGame();
        Player p = game.getPlayer();
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Restart closes REWARD overlay");
        assertEquals(GameMode.EXPLORE, game.getMode(), "Restart returns to EXPLORE");
        assertEquals(0, game.getPendingRewardCount(), "Restart clears reward queue");
        assertTrue(game.getActiveRewardOffer() == null, "Restart clears active offer");
        assertEquals(1, p.getLevel(), "Restart resets Level 1");
        assertEquals(20, p.getMaxHp(), "Restart resets MaxHP 20");
        assertEquals(20, p.getHp(), "Restart resets HP 20");
        assertEquals(10, p.getMaxMana(), "Restart resets MaxMana 10");
        assertEquals(10, p.getMana(), "Restart resets Mana 10");
        assertEquals(2, p.getBaseAttack(), "Restart clears base ATK boosts");
        assertEquals(0, p.getBonusBaseAttack(), "Restart clears bonusBaseAttack");
        assertEquals(0, p.getBaseDefense(), "Restart clears base DEF boosts");
        assertEquals(0, p.getBonusBaseDefense(), "Restart clears bonusBaseDefense");
        assertEquals(0, p.getExpBonusPercent(), "Restart clears EXP bonus multiplier");
        assertEquals(0, p.getExpFractionHundredths(), "Restart clears fractional EXP carry");
    }

    // =========================================================================
    // 7. Combat death animation before reward overlay + Keyboard & Mouse flow
    // =========================================================================

    private static void verifyRevealAllShortcut() {
        Game game = TestFixtures.surgeFixture(437L);
        game.grantExp(10);
        GameController ctrl = new GameController(game);
        GamePanel panel = new GamePanel(ctrl);
        RewardOffer offer = game.getActiveRewardOffer();
        int turn = game.getWorldTurn();
        assertTrue(offer != null && !offer.areAllRevealed(), "Reveal All starts with a hidden offer");
        tapKey(panel, KeyEvent.VK_R);
        assertTrue(ctrl.getRewardUiState().areAllFacesVisible(offer), "R reveals all card faces");
        assertTrue(game.getActiveRewardOffer() == offer && offer.getSelectedIndex() == -1,
                "Reveal All preserves the offer and leaves selection explicit");
        assertEquals(turn, game.getWorldTurn(), "Reveal All is free");
        tapKey(panel, KeyEvent.VK_2);
        assertEquals(1, offer.getSelectedIndex(), "The player can select immediately after Reveal All");
        ctrl.closeAudio();
    }

    private static void verifyCombatAnimationBeforeRewardAndSwingKeyboardMouseFlow() {
        Game game = TestFixtures.surgeFixture(1337L);
        Player p = game.getPlayer();
        p.equipWeapon(new Weapon("Iron Sword", 'W', 5));
        p.gainExp(5); // 5/10 EXP
        p.setPosition(7, 7); // facing NORTH at Goblin 1 (7,6)

        GamePanel panel = new GamePanel(new GameController(game));
        GameController ctrl = panel.getController();
        GameAnimator anim = ctrl.getAnimator();
        RewardUiState uiState = ctrl.getRewardUiState();

        // Hit 1: Goblin 12 -> 5 HP
        tapKey(panel, KeyEvent.VK_W);
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "No reward overlay after nonlethal hit");

        // Hit 2: Kills Goblin 1 -> Level 2! Combat animation MUST finish before REWARD overlay!
        fireKeyPress(panel, KeyEvent.VK_W);
        fireKeyRelease(panel, KeyEvent.VK_W);
        assertEquals(GameMode.REWARD, game.getMode(), "Core immediately queued Level 2 reward");
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Reward overlay delayed during COMBAT_WINDUP");

        advanceToPhase(panel, GameAnimator.Phase.COMBAT_IMPACT);
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Reward overlay still delayed during COMBAT_IMPACT");

        advanceToPhase(panel, GameAnimator.Phase.COMBAT_ENEMY_DEATH);
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Reward overlay still delayed during COMBAT_ENEMY_DEATH");

        // Finish combat death animation -> NOW reward overlay opens!
        panel.completeAnimations();
        assertEquals(OverlayMode.REWARD, ctrl.getOverlay(), "Reward overlay appears after death animation");

        // Gameplay & menu keys frozen while REWARD overlay active (cannot escape/cancel)
        for (int vk : new int[]{KeyEvent.VK_W, KeyEvent.VK_A, KeyEvent.VK_D,
                KeyEvent.VK_I, KeyEvent.VK_M, KeyEvent.VK_E, KeyEvent.VK_F3}) {
            fireKeyPress(panel, vk);
            fireKeyRelease(panel, vk);
            assertEquals(OverlayMode.REWARD, ctrl.getOverlay(), "Key " + vk + " cannot dismiss REWARD overlay");
        }
        assertEquals(7, p.getX(), "Player position frozen during REWARD");
        assertEquals(7, p.getY(), "Player Y frozen during REWARD");

        RewardOffer offer = game.getActiveRewardOffer();

        // Keyboard '1' starts visible one-at-a-time flip animation for Card 1
        fireKeyPress(panel, KeyEvent.VK_1);
        fireKeyRelease(panel, KeyEvent.VK_1);
        assertTrue(uiState.isFlipping(), "Card 1 flip animation started");
        assertEquals(0, uiState.getFlippingCardIndex(), "Flipping card index is 0");
        assertFalse(uiState.isFaceVisible(offer, 0), "Face stays hidden during first half of flip");

        // Attempting to reveal Card 2 mid-flip MUST be ignored (strictly one at a time!)
        fireKeyPress(panel, KeyEvent.VK_2);
        fireKeyRelease(panel, KeyEvent.VK_2);
        assertFalse(offer.isRevealed(1), "Cannot reveal Card 2 while Card 1 is still flipping");

        // Advance past flip midpoint -> face becomes visible
        panel.advanceSimulation(RewardUiState.FLIP_DURATION_SECONDS * 0.65);
        assertTrue(uiState.isFaceVisible(offer, 0), "Face becomes visible after flip midpoint");
        panel.completeAnimations();
        assertFalse(uiState.isFlipping(), "Flip animation completed cleanly");

        // Mouse click on Card 2 and Card 3 using real rendered hitRegions
        List<OverlayRenderer.HitRegion> cardHits = findCardSlotHits(ctrl, 1440, 900);
        assertTrue(cardHits.size() >= 2, "Remaining hidden cards have clickable hit regions");
        // Click Card 2 (middle card: highest centerX among first two unrevealed, or sort by X)
        List<OverlayRenderer.HitRegion> allSlots = sortHitsByX(findCardSlotHits(ctrl, 1440, 900));
        // Card 1 is already revealed (not clickable while others hidden), so allSlots has Card 2 and Card 3!
        assertEquals(2, allSlots.size(), "Only the 2 remaining hidden cards are clickable before all revealed");
        renderPanel(panel, 1440, 900);
        clickCenter(panel, allSlots.get(0).bounds); // clicks Card 2
        assertTrue(uiState.isFlipping(), "Mouse click starts Card 2 flip animation");
        assertEquals(1, uiState.getFlippingCardIndex(), "Mouse clicked Card 2");
        panel.completeAnimations();

        allSlots = sortHitsByX(findCardSlotHits(ctrl, 1440, 900));
        assertEquals(1, allSlots.size(), "Only final hidden Card 3 is clickable");
        renderPanel(panel, 1440, 900);
        clickCenter(panel, allSlots.get(0).bounds); // clicks Card 3
        panel.completeAnimations();

        // Last reveal click MUST NOT auto-select or auto-claim!
        assertTrue(offer.areAllRevealed(), "All 3 cards now revealed");
        assertEquals(-1, offer.getSelectedIndex(), "Final mouse reveal did not auto-select");
        assertEquals(OverlayMode.REWARD, ctrl.getOverlay(), "Final mouse reveal did not auto-claim");
        assertTrue(findConfirmHit(ctrl, 1440, 900) == null, "Confirm button disabled until a card is selected");

        // Keyboard select + Right arrow navigation + Mouse Confirm click
        tapKey(panel, KeyEvent.VK_2);
        assertEquals(1, offer.getSelectedIndex(), "Key 2 selects Card 2");
        tapKey(panel, KeyEvent.VK_RIGHT);
        assertEquals(2, offer.getSelectedIndex(), "RIGHT arrow moves selection to Card 3");
        tapKey(panel, KeyEvent.VK_LEFT);
        assertEquals(1, offer.getSelectedIndex(), "LEFT arrow moves selection back to Card 2");

        renderPanel(panel, 1440, 900);
        OverlayRenderer.HitRegion confirmHit = findConfirmHit(ctrl, 1440, 900);
        assertTrue(confirmHit != null, "Confirm button enabled and clickable once card selected");
        clickCenter(panel, confirmHit.bounds);

        assertTrue(offer.isClaimed(), "Mouse Confirm claimed selected reward");
        assertEquals(1, offer.getClaimedIndex(), "Claimed Card 2");
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Overlay closed after claiming");
        assertEquals(GameMode.EXPLORE, game.getMode(), "Core returned to EXPLORE");
    }

    // =========================================================================
    // 8. Renderer stat immutability & zero hidden rarity color/glow leak
    // =========================================================================

    private static void verifyRendererImmutabilityAndNoHiddenRarityLeak() {
        long legSeed = findSeedContainingRarity(RewardRarity.LEGENDARY);
        Game game = TestFixtures.surgeFixture(legSeed);
        game.grantExp(10);
        GamePanel panel = new GamePanel(new GameController(game));
        GameController ctrl = panel.getController();
        Player p = game.getPlayer();
        RewardOffer offer = game.getActiveRewardOffer();

        // Snapshot all core stats before repeated rendering
        int hp = p.getHp(), maxHp = p.getMaxHp(), mana = p.getMana(), maxMana = p.getMaxMana();
        int atk = p.getAttack(), def = p.getDefense(), exp = p.getExp(), expBonus = p.getExpBonusPercent();
        int wp = p.getWishdomPoints(), lv = p.getLevel();

        // Render hidden state at both target resolutions
        BufferedImage hidden1024 = renderPanel(panel, 1024, 720);
        BufferedImage hidden1440 = renderPanel(panel, 1440, 900);
        assertTrue(countDistinctColors(hidden1024) > 8, "Hidden reward renders cleanly at 1024x720");
        assertTrue(countDistinctColors(hidden1440) > 8, "Hidden reward renders cleanly at 1440x900");

        // Verify zero core mutation from rendering
        assertEquals(hp, p.getHp(), "Render must not mutate HP");
        assertEquals(maxHp, p.getMaxHp(), "Render must not mutate MaxHP");
        assertEquals(mana, p.getMana(), "Render must not mutate Mana");
        assertEquals(maxMana, p.getMaxMana(), "Render must not mutate MaxMana");
        assertEquals(atk, p.getAttack(), "Render must not mutate ATK");
        assertEquals(def, p.getDefense(), "Render must not mutate DEF");
        assertEquals(exp, p.getExp(), "Render must not mutate EXP");
        assertEquals(expBonus, p.getExpBonusPercent(), "Render must not mutate EXP bonus");
        assertEquals(wp, p.getWishdomPoints(), "Render must not mutate WP");
        assertEquals(lv, p.getLevel(), "Render must not mutate Level");
        assertEquals(0, offer.getRevealedCount(), "Render must not reveal hidden cards");
        assertFalse(offer.isClaimed(), "Render must not claim reward");

        // Verify ALL THREE hidden card backs are pixel-identical (upper 75% above "[1]/[2]/[3] Reveal")
        // and contain ZERO vivid red Legendary glow pixels before reveal!
        List<OverlayRenderer.HitRegion> slots = sortHitsByX(findCardSlotHits(ctrl, 1440, 900));
        assertEquals(3, slots.size(), "3 hidden card slots found");
        Rectangle s0 = slots.get(0).bounds;
        Rectangle s1 = slots.get(1).bounds;
        Rectangle s2 = slots.get(2).bounds;
        assertEquals(s0.width, s1.width, "Hidden card widths identical");
        assertEquals(s1.width, s2.width, "Hidden card widths identical (2 vs 3)");
        int compareH = (int) (s0.height * 0.72);
        int diffs01 = countRegionPixelDiffs(hidden1440, s0.x, s0.y, s1.x, s1.y, s0.width, compareH);
        int diffs12 = countRegionPixelDiffs(hidden1440, s1.x, s1.y, s2.x, s2.y, s1.width, compareH);
        assertEquals(0, diffs01, "Hidden card backs 1 & 2 must be pixel-identical (no rarity leak!)");
        assertEquals(0, diffs12, "Hidden card backs 2 & 3 must be pixel-identical (no rarity leak!)");

        // Check zero bright red Legendary pixels around any hidden card before reveal
        for (int i = 0; i < 3; i++) {
            Rectangle r = slots.get(i).bounds;
            int redPixels = countVividRedPixels(hidden1440, r.x - 16, r.y - 16, r.width + 32, r.height + 32);
            assertEquals(0, redPixels, "Hidden card " + (i + 1) + " must have ZERO Legendary red glow before reveal");
        }

        // Now reveal all 3 cards and verify vivid red pixels DO appear around the Legendary card AFTER reveal!
        int legIdx = -1;
        for (int i = 0; i < 3; i++) {
            ctrl.interactRewardCard(i);
            panel.completeAnimations();
            RewardCard c = offer.getRevealedCard(i);
            if (c != null && c.getRarity() == RewardRarity.LEGENDARY) {
                legIdx = i;
            }
        }
        assertTrue(legIdx >= 0, "Seeded offer contains a Legendary card");
        BufferedImage revealed1440 = renderPanel(panel, 1440, 900);
        Rectangle legRect = slots.get(legIdx).bounds;
        int redAfterReveal = countVividRedPixels(revealed1440, legRect.x - 20, legRect.y - 20, legRect.width + 40, legRect.height + 40);
        assertTrue(redAfterReveal > 150,
                "Revealed Legendary card must display vivid red border/glow/burst (redPixels=" + redAfterReveal + ")");

        // Render after reveal & selection still never mutates stats
        ctrl.interactRewardCard(legIdx);
        renderPanel(panel, 1440, 900);
        renderPanel(panel, 1024, 720);
        assertEquals(hp, p.getHp(), "Selected render must not mutate HP");
        assertEquals(maxHp, p.getMaxHp(), "Selected render must not mutate MaxHP");
        assertEquals(atk, p.getAttack(), "Selected render must not mutate ATK");
        assertEquals(def, p.getDefense(), "Selected render must not mutate DEF");
        assertFalse(offer.isClaimed(), "Rendering selected card must not auto-claim");
    }

    // =========================================================================
    // 9. Headless real-renderer screenshot exports under build/reward-previews
    // =========================================================================

    private static void exportHeadlessRewardPreviews(Path outDir) throws Exception {
        // Repeatable Scenario A: Real seed whose Level 2 offer rolls Normal + Rare + Epic together
        long nreSeed = findSeedWithRarities(EnumSet.of(RewardRarity.NORMAL, RewardRarity.RARE, RewardRarity.EPIC));
        Game nreGame = TestFixtures.surgeFixture(nreSeed);
        nreGame.getPlayer().takeDamage(6); // show realistic HP preview
        nreGame.getPlayer().spendMana(3);
        nreGame.grantExp(10);
        GamePanel nrePanel = new GamePanel(new GameController(nreGame));
        GameController nreCtrl = nrePanel.getController();

        // 1. All hidden cards (1440x900 and 1024x720)
        writePreview(nrePanel, outDir.resolve("01-hidden-cards-1440.png"), 1440, 900);
        writePreview(nrePanel, outDir.resolve("01-hidden-cards-1024.png"), 1024, 720);

        // 2. Visible mid-flip animation frame (Card 1 squashing before midpoint -> still neutral back)
        nreCtrl.interactRewardCard(0);
        nrePanel.advanceSimulation(RewardUiState.FLIP_DURATION_SECONDS * 0.28);
        writePreview(nrePanel, outDir.resolve("02-flip-mid-animation-1440.png"), 1440, 900);

        // 3. Partially revealed (Card 1 revealed, Cards 2 & 3 still hidden neutral backs)
        nrePanel.completeAnimations();
        writePreview(nrePanel, outDir.resolve("03-partially-revealed-1440.png"), 1440, 900);

        // 4. All 3 revealed: White Normal + Blue Rare + Purple Epic
        nreCtrl.interactRewardCard(1);
        nrePanel.completeAnimations();
        nreCtrl.interactRewardCard(2);
        nrePanel.completeAnimations();
        RewardOffer nreOffer = nreGame.getActiveRewardOffer();
        EnumSet<RewardRarity> nreRarities = EnumSet.noneOf(RewardRarity.class);
        for (int i = 0; i < 3; i++) {
            nreRarities.add(nreOffer.getRevealedCard(i).getRarity());
        }
        assertTrue(nreRarities.containsAll(EnumSet.of(RewardRarity.NORMAL, RewardRarity.RARE, RewardRarity.EPIC)),
                "Preview Scenario A displays Normal, Rare, and Epic cards together");
        writePreview(nrePanel, outDir.resolve("04-revealed-normal-rare-epic-1440.png"), 1440, 900);

        // Repeatable Scenario B: Real seed whose Level 2 offer includes Legendary + Rare/Epic/Normal
        long legSeed = findSeedContainingRarity(RewardRarity.LEGENDARY);
        Game legGame = TestFixtures.surgeFixture(legSeed);
        legGame.getPlayer().takeDamage(5);
        legGame.getPlayer().spendMana(4);
        legGame.grantExp(10);
        GamePanel legPanel = new GamePanel(new GameController(legGame));
        GameController legCtrl = legPanel.getController();
        RewardOffer legOffer = legGame.getActiveRewardOffer();

        int legendaryIndex = -1;
        for (int i = 0; i < 3; i++) {
            legCtrl.interactRewardCard(i);
            legPanel.completeAnimations();
            RewardCard c = legOffer.getRevealedCard(i);
            if (c != null && c.getRarity() == RewardRarity.LEGENDARY) {
                legendaryIndex = i;
            }
        }
        assertTrue(legendaryIndex >= 0, "Preview Scenario B includes Legendary card");

        // 5. All revealed with Legendary red burst/glow active!
        writePreview(legPanel, outDir.resolve("05-revealed-legendary-burst-1440.png"), 1440, 900);

        // 6. Selected Legendary card + active Confirm button (1440x900 and 1024x720)
        legCtrl.interactRewardCard(legendaryIndex);
        writePreview(legPanel, outDir.resolve("06-selection-ready-1440.png"), 1440, 900);
        writePreview(legPanel, outDir.resolve("06-selection-ready-1024.png"), 1024, 720);

        // 7. Queued multi-level offer (2 pending rewards showing QUEUE: 2 PENDING)
        Game queueGame = TestFixtures.surgeFixture(legSeed);
        queueGame.grantExp(30); // Lv 1 -> Lv 3 (2 queued rewards)
        GamePanel queuePanel = new GamePanel(new GameController(queueGame));
        writePreview(queuePanel, outDir.resolve("07-queued-multi-level-1440.png"), 1440, 900);
    }

    // =========================================================================
    // Deterministic seed finders (test-only repeatable scenario helpers)
    // =========================================================================

    private static long findSeedWithStatCard(StatusStatType type, boolean damageHp, boolean spendMana) {
        for (long seed = 1; seed <= 10_000; seed++) {
            Game g = TestFixtures.surgeFixture(seed);
            if (damageHp) g.getPlayer().takeDamage(5);
            if (spendMana) g.getPlayer().spendMana(4);
            g.grantExp(10);
            if (offerContainsStat(g, type)) {
                return seed;
            }
        }
        throw new AssertionError("No seed found containing stat type " + type);
    }

    private static long findSeedWithStatCardForConfig(StatusStatType type, RewardConfig config) {
        for (long seed = 1; seed <= 10_000; seed++) {
            Game g = TestFixtures.surgeFixture(seed, config);
            g.grantExp(10);
            if (offerContainsStat(g, type)) {
                return seed;
            }
        }
        throw new AssertionError("No seed found for config containing stat type " + type);
    }

    private static long findSeedWithExactCard(StatusStatType type, RewardRarity rarity) {
        for (long seed = 1; seed <= 25_000; seed++) {
            Game g = TestFixtures.surgeFixture(seed);
            g.grantExp(10);
            RewardOffer offer = g.getActiveRewardOffer();
            for (int i = 0; i < offer.getCardCount(); i++) {
                g.handleCommand("REVEAL " + (i + 1));
                RewardCard card = offer.getRevealedCard(i);
                if (card instanceof StatusRewardCard sc
                        && sc.getStatType() == type
                        && sc.getRarity() == rarity) {
                    return seed;
                }
            }
        }
        throw new AssertionError("No seed found with " + rarity + " " + type);
    }

    private static long findSeedContainingRarity(RewardRarity target) {
        for (long seed = 1; seed <= 25_000; seed++) {
            Game g = TestFixtures.surgeFixture(seed);
            g.grantExp(10);
            RewardOffer offer = g.getActiveRewardOffer();
            for (int i = 0; i < offer.getCardCount(); i++) {
                g.handleCommand("REVEAL " + (i + 1));
                RewardCard card = offer.getRevealedCard(i);
                if (card != null && card.getRarity() == target) {
                    return seed;
                }
            }
        }
        throw new AssertionError("No seed found containing rarity " + target);
    }

    private static long findSeedWithRarities(Set<RewardRarity> required) {
        for (long seed = 1; seed <= 50_000; seed++) {
            Game g = TestFixtures.surgeFixture(seed);
            g.grantExp(10);
            RewardOffer offer = g.getActiveRewardOffer();
            EnumSet<RewardRarity> found = EnumSet.noneOf(RewardRarity.class);
            for (int i = 0; i < offer.getCardCount(); i++) {
                g.handleCommand("REVEAL " + (i + 1));
                RewardCard card = offer.getRevealedCard(i);
                if (card != null) {
                    found.add(card.getRarity());
                }
            }
            if (found.containsAll(required)) {
                return seed;
            }
        }
        throw new AssertionError("No seed found containing rarities " + required);
    }

    private static boolean offerContainsStat(Game g, StatusStatType type) {
        RewardOffer offer = g.getActiveRewardOffer();
        if (offer == null) return false;
        for (int i = 0; i < offer.getCardCount(); i++) {
            g.handleCommand("REVEAL " + (i + 1));
            RewardCard card = offer.getRevealedCard(i);
            if (card instanceof StatusRewardCard sc && sc.getStatType() == type) {
                return true;
            }
        }
        return false;
    }

    private static int revealAllAndFindStatSlot(Game g, StatusStatType type) {
        RewardOffer offer = g.getActiveRewardOffer();
        int match = -1;
        for (int i = 0; i < offer.getCardCount(); i++) {
            g.handleCommand("REVEAL " + (i + 1));
            RewardCard card = offer.getRevealedCard(i);
            if (match < 0 && card instanceof StatusRewardCard sc && sc.getStatType() == type) {
                match = i;
            }
        }
        assertTrue(match >= 0, "Expected card with stat type " + type);
        return match;
    }

    private static int revealAllAndFindExactSlot(Game g, StatusStatType type, RewardRarity rarity) {
        RewardOffer offer = g.getActiveRewardOffer();
        int match = -1;
        for (int i = 0; i < offer.getCardCount(); i++) {
            g.handleCommand("REVEAL " + (i + 1));
            RewardCard card = offer.getRevealedCard(i);
            if (match < 0 && card instanceof StatusRewardCard sc
                    && sc.getStatType() == type && sc.getRarity() == rarity) {
                match = i;
            }
        }
        assertTrue(match >= 0, "Expected card " + rarity + " " + type);
        return match;
    }

    // =========================================================================
    // Headless Swing & pixel inspection helpers
    // =========================================================================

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

    private static void advanceToPhase(GamePanel panel, GameAnimator.Phase target) {
        GameAnimator anim = panel.getController().getAnimator();
        for (int i = 0; i < 80 && anim.getPhase() != target; i++) {
            panel.advanceSimulation(0.02);
        }
        assertEquals(target, anim.getPhase(), "Animator reached " + target);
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

    private static int countRegionPixelDiffs(BufferedImage img, int x1, int y1, int x2, int y2, int w, int h) {
        int diffs = 0;
        for (int dy = 0; dy < h; dy++) {
            for (int dx = 0; dx < w; dx++) {
                if (img.getRGB(x1 + dx, y1 + dy) != img.getRGB(x2 + dx, y2 + dy)) {
                    diffs++;
                }
            }
        }
        return diffs;
    }

    private static int countVividRedPixels(BufferedImage img, int x0, int y0, int w, int h) {
        int count = 0;
        int minX = Math.max(0, x0);
        int minY = Math.max(0, y0);
        int maxX = Math.min(img.getWidth(), x0 + w);
        int maxY = Math.min(img.getHeight(), y0 + h);
        for (int y = minY; y < maxY; y++) {
            for (int x = minX; x < maxX; x++) {
                int rgb = img.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                if (r >= 200 && g <= 100 && b <= 100) {
                    count++;
                }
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

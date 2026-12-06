import dungeon.enemy.Enemy;
import dungeon.game.Game;
import dungeon.game.Player;
import dungeon.item.ManaPotion;
import dungeon.item.Weapon;
import dungeon.reward.RewardRarity;
import dungeon.skill.Skill;
import dungeon.skill.SkillCatalog;
import dungeon.swing.ActionOutcome;
import dungeon.swing.GameAnimator;
import dungeon.swing.GameController;
import dungeon.swing.GamePanel;
import dungeon.swing.OverlayMode;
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
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/** Domain and actual Swing input verification for Mana, WP, Surge and the Skill overlay. */
public final class ManaSkillVerification {
    private static int passed;
    private static Path previewDirectory;

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        if (args.length > 0) {
            previewDirectory = Path.of(args[0]);
            Files.createDirectories(previewDirectory);
        }
        SwingUtilities.invokeAndWait(() -> {
            verifyManaBoundsAndLevelRewards();
            verifySkillLearningGuards();
            verifyNextAttackAndNormalRegeneration();
            verifyKillAndLevelUpAwards();
            verifyEquipmentChangesAndDeath();
            verifyManaPotionsAndSnapshots();
            verifyStagedHudAndBusySkillInput();
            verifySkillOverlayKeyboardMouseAndReset();
        });
        System.out.println("ManaSkillVerification: ALL " + passed + " checks passed.");
    }

    private static void verifyManaBoundsAndLevelRewards() {
        Player player = new Player(3, 21, Direction.NORTH);
        equals(10, player.getMana(), "Start with full Mana 10");
        equals(10, player.getMaxMana(), "Start Max Mana 10");
        equals(0, player.getWishdomPoints(), "Start WP 0");
        check(player.spendMana(7), "Can spend available Mana");
        equals(3, player.getMana(), "Mana deducted once");
        check(!player.spendMana(4), "Cannot overspend Mana");
        equals(3, player.getMana(), "Failed spend preserves Mana");
        equals(2, player.restoreMana(2), "Restore reports actual amount");
        equals(5, player.restoreMana(99), "Restore caps at Max Mana");
        equals(0, player.restoreMana(1), "No restoration at full Mana");
        check(!player.spendMana(-1), "Negative Mana spending rejected");
        equals(0, player.restoreMana(-1), "Negative restoration ignored");

        player.spendMana(8);
        player.takeDamage(3);
        equals(1, player.gainExp(10), "First threshold grants one level");
        equals(2, player.getLevel(), "Reached Level 2");
        equals(11, player.getMaxMana(), "Level up adds small auto Max Mana 1");
        equals(2, player.getMana(), "Level up does not auto-refill Mana");
        equals(1, player.getWishdomPoints(), "Level up adds WP 1");
        equals(17, player.getHp(), "Level up preserves current HP");
        equals(21, player.getMaxHp(), "Level up adds small auto Max HP 1");
        equals(2, player.gainExp(35), "One award can grant multiple levels");
        equals(13, player.getMaxMana(), "Each resulting level increases Max Mana by 1");
        equals(2, player.getMana(), "Multiple level-ups preserve Mana without free refill");
        equals(11, player.restoreMana(99), "Manual Mana restoration caps at new Max Mana 13");
        equals(13, player.getMana(), "Mana reached new Max Mana cap");
        equals(3, player.getWishdomPoints(), "WP awarded for each actual level");
        player.gainExp(0);
        equals(3, player.getWishdomPoints(), "No reward for zero EXP");
    }

    private static void verifySkillLearningGuards() {
        Skill surge = SkillCatalog.SURGE;
        equals("surge", surge.getId(), "Stable Surge identifier");
        equals("Surge", surge.getName(), "Exact Surge name");
        equals(2, surge.getRequiredLevel(), "Surge requires Level 2");
        equals(3, surge.getWpCost(), "Surge learning costs 3 WP");
        equals(5, surge.getManaCost(), "Surge activation costs 5 Mana");
        equals(5, surge.getAttackBonus(), "Surge adds ATK 5");
        equals("Adrenaline surged through the entire body, +5 ATK for the next attack.",
                surge.getDescription(), "Exact requested description");

        Game game = TestFixtures.surgeFixture();
        Player player = game.getPlayer();
        player.addWishdomPoints(5);
        game.handleCommand("LEARN surge");
        check(!player.hasLearnedSkill(surge), "WP alone cannot bypass required Level");
        equals(5, player.getWishdomPoints(), "Locked skill does not spend WP");
        check(player.getAvailableSkills().isEmpty(), "Hide skills above the player's Level");
        game.handleCommand("VIEW surge");
        check(!player.hasViewedSkill(surge), "Hidden skill cannot be marked viewed");
        game.handleCommand("CAST surge");
        equals(10, player.getMana(), "Unlearned cast does not consume Mana");

        Game eligible = TestFixtures.surgeFixture();
        player = eligible.getPlayer();
        player.gainExp(10);
        check(player.getAvailableSkills().contains(surge), "Surge becomes visible at Level 2");
        check(!player.hasViewedSkill(surge), "Eligibility alone leaves NEW unread");
        eligible.handleCommand("LEARN surge");
        check(!player.hasLearnedSkill(surge), "Insufficient WP blocks learning");
        equals(1, player.getWishdomPoints(), "Failed learning keeps WP");
        player.addWishdomPoints(2);
        int mana = player.getMana();
        eligible.handleCommand("LEARN surge");
        check(player.hasLearnedSkill(surge), "Exactly 3 WP unlocks Surge");
        equals(0, player.getWishdomPoints(), "Learning spends WP once");
        equals(mana, player.getMana(), "Learning does not cast or spend Mana");
        player.addWishdomPoints(3);
        eligible.handleCommand("LEARN surge");
        equals(3, player.getWishdomPoints(), "Learning same skill again cannot charge WP");
        eligible.handleCommand("CAST unknown");
        equals(mana, player.getMana(), "Unknown skill does not spend Mana");
    }

    private static void verifyNextAttackAndNormalRegeneration() {
        Game game = learnedSurgeGame();
        Player player = game.getPlayer();
        player.equipWeapon(new Weapon("Iron Sword", 'W', 5));
        equals(7, player.getAttack(), "Level-2 equipped base attack (no auto ATK growth)");
        ActionOutcome cast = ActionOutcome.execute(game, "CAST surge");
        equals(ActionOutcome.Type.SKILL_ACTION, cast.type, "Skill command has typed outcome");
        check(cast.skillActivated, "Successful cast recorded");
        equals(10, cast.beforeMana, "Cast snapshots Mana before spending");
        equals(5, cast.afterMana, "Cast snapshots Mana after spending");
        equals(5, player.getPendingAttackBonus(), "Surge prepares one attack bonus");
        equals("7 (+5)", player.getAttackDisplay(), "Pending bonus displayed beside base ATK");
        equals(7, player.getAttack(), "Reading base ATK does not include or consume pending effect");
        game.handleCommand("CAST surge");
        equals(5, player.getMana(), "Repeated cast does not charge or stack");
        equals(5, player.getPendingAttackBonus(), "Repeated cast preserves original bonus");
        game.handleCommand("A");
        game.handleCommand("D");
        game.handleCommand("I");
        game.handleCommand("0");
        player.setPosition(2, 1);
        game.handleCommand("W"); // northern map border
        player.setPosition(10, 7);
        player.turnRight();
        game.handleCommand("W"); // Copper Door, no key
        game.handleCommand("invalid");
        equals(5, player.getPendingAttackBonus(), "Menu, rotation, wall and locked door preserve Surge");
        equals(5, player.getMana(), "Non-combat commands do not regenerate Mana");
        player.turnLeft();
        player.setPosition(3, 21);
        game.handleCommand("W");
        equals(5, player.getPendingAttackBonus(), "Walking does not consume pending attack");
        equals(5, player.getMana(), "Walking does not regenerate Mana");

        player.setPosition(7, 7);
        Enemy goblin = game.getMap().getLivingEnemyAt(7, 6);
        ActionOutcome strike = ActionOutcome.execute(game, "W");
        check(!goblin.isAlive(), "Surge adds bonus to actual enemy strike");
        equals(12, strike.enemyDamageDealt, "Damage is capped to remaining target HP");
        equals(0, player.getPendingAttackBonus(), "Successful strike consumes Surge once");
        equals(5, player.getMana(), "Boosted strike does not grant normal-attack Mana");
        equals(0, player.getWishdomPoints(), "Kill does not grant WP");
        game.handleCommand("W"); // enter dead enemy tile
        equals(0, player.getWishdomPoints(), "Dead enemy tile cannot grant a reward");
        equals(5, player.getMana(), "Walking onto dead enemy does not regenerate Mana");

        player.setPosition(20, 6);
        ActionOutcome basic = ActionOutcome.execute(game, "W");
        check(!basic.enemyDefeated, "Basic attack can leave enemy alive");
        equals(7, player.getMana(), "Normal hit restores 2 Mana");
        equals(2, basic.manaRestored, "Typed result records normal regeneration");
        equals(5, basic.beforeMana, "Normal strike captures prior Mana");
        equals(7, basic.afterMana, "Normal strike captures restored Mana");
        game.handleCommand("W");
        equals(9, player.getMana(), "Normal killing strike also restores 2 Mana");
        equals(0, player.getWishdomPoints(), "Second kill does not grant WP");
    }

    private static void verifyEquipmentChangesAndDeath() {
        Game game = learnedSurgeGame();
        Player player = game.getPlayer();
        player.equipWeapon(new Weapon("Iron Sword", 'W', 5));
        game.handleCommand("CAST surge");
        player.equipWeapon(null);
        equals("2 (+5)", player.getAttackDisplay(), "Unequipping changes base but preserves prepared bonus");
        player.setPosition(7, 7);
        Enemy goblin = game.getMap().getLivingEnemyAt(7, 6);
        game.handleCommand("W");
        equals(5, goblin.getHp(), "Damage uses current equipment: 2 plus Surge 5");
        equals(2, player.getAttack(), "Temporary bonus never becomes permanent ATK");
        equals(0, player.getPendingAttackBonus(), "Bonus gone after nonlethal attack too");
        equals(5, player.getMana(), "Nonlethal skill strike gives no normal regeneration");
        game.handleCommand("CAST surge");
        player.takeDamage(999);
        equals(0, player.getPendingAttackBonus(), "Death clears prepared skill");
        int mana = player.getMana();
        equals(0, player.restoreMana(99), "Dead player cannot regenerate Mana");
        equals(mana, player.getMana(), "Death does not refill Mana");
        check(!player.activateSkill(SkillCatalog.SURGE), "Dead player cannot cast");
        equals(0, player.gainExp(99), "Dead player cannot gain levels or WP");
    }

    private static void verifyKillAndLevelUpAwards() {
        Game game = TestFixtures.surgeFixture();
        Player player = game.getPlayer();
        equals(10, player.getGold(), "New run starts with 10 Gold");
        equals(0, player.getWishdomPoints(), "New run starts with zero WP");
        player.equipWeapon(new Weapon("Iron Sword", 'W', 5));
        player.spendMana(8);
        player.setPosition(7, 7);
        game.handleCommand("W");
        ActionOutcome firstKill = ActionOutcome.execute(game, "W");
        equals(0, firstKill.wpGained, "Ordinary kill snapshots no WP gain");
        equals(0, player.getWishdomPoints(), "First kill grants no WP");
        player.setPosition(20, 6);
        game.handleCommand("W");
        ActionOutcome secondKill = ActionOutcome.execute(game, "W");
        equals(2, player.getLevel(), "Second Goblin kill crosses first level threshold");
        equals(1, player.getWishdomPoints(), "One level awards exactly one WP");
        equals(1, secondKill.wpGained, "Only the new level awards WP");
        equals(11, secondKill.afterMaxMana, "Killing-level snapshot captures small Max Mana increase");
        equals(10, secondKill.afterMana, "Basic attack caps at prior Max Mana with no free level refill");
        equals(dungeon.game.GameMode.REWARD, game.getMode(), "Level-up kill enters mandatory REWARD mode");

        Enemy enemy = new Enemy(0, 0, "Reward probe", 1, 1, 5, 2);
        equals(new Enemy.Reward(0, 0), enemy.claimReward(), "Living enemy grants no rewards");
        enemy.takeDamage(1);
        equals(new Enemy.Reward(5, 2), enemy.claimReward(), "Defeated enemy grants EXP and WP atomically");
        equals(new Enemy.Reward(0, 0), enemy.claimReward(), "Reward cannot be reclaimed");
        equals(0, enemy.claimExpReward(), "Legacy EXP getter cannot reclaim reward either");
    }

    private static void verifyManaPotionsAndSnapshots() {
        Game game = TestFixtures.surgeFixture();
        Player player = game.getPlayer();
        ManaPotion normal = new ManaPotion(RewardRarity.NORMAL);
        ManaPotion epic = new ManaPotion(RewardRarity.EPIC);
        player.addItem(normal);
        player.addItem(epic);
        equals(RewardRarity.EPIC, epic.getRarity(), "Bottle carries its rolled rarity");
        equals(12, epic.getManaAmount(), "Epic Mana Potion restores more than Normal");
        game.handleCommand("I");
        ActionOutcome full = ActionOutcome.execute(game, "1");
        check(full.manaPotionSkippedFullMana, "Full-Mana potion gets the correct typed skip result");
        equals(2, player.getInventory().size(), "Potion preserved when Mana is full");
        player.spendMana(9);
        ActionOutcome drink = ActionOutcome.execute(game, "1");
        equals(1, drink.beforeMana, "Potion snapshots prior Mana");
        equals(9, drink.afterMana, "Bottle-specific restoration is applied");
        equals(8, drink.manaRestored, "Restored amount reflects Normal rarity");
        check(drink.itemConsumed, "Successful Mana Potion consumed once");
        equals(1, player.getInventory().size(), "Only selected Mana Potion removed");
        ActionOutcome cap = ActionOutcome.execute(game, "1");
        equals(10, player.getMana(), "Epic bottle caps at Max Mana");
        equals(1, cap.manaRestored, "Epic bottle reports actual capped amount");
        equals(0, player.getInventory().size(), "Second bottle consumed after restoration");
        Game map = TestFixtures.surgeFixture();
        equals(11, map.getMap().countRemainingFloorItems(), "Dungeon includes two new Mana bottles");
        check(map.getMap().getFloorItemAt(2, 1) instanceof ManaPotion, "First Mana bottle is on map");
        check(map.getMap().getFloorItemAt(32, 23) instanceof ManaPotion, "Second Mana bottle is on map");
    }

    private static void verifySkillOverlayKeyboardMouseAndReset() {
        GamePanel panel = new GamePanel(new GameController(TestFixtures.surgeFixture()));
        GameController controller = panel.getController();
        Player player = panel.getGame().getPlayer();
        tap(panel, KeyEvent.VK_E);
        equals(OverlayMode.SKILLS, controller.getOverlay(), "E opens Skill overlay without Enter");
        check(controller.getSkillDisplayOrder().isEmpty(), "Skill list hides Surge below Level 2");
        check(controller.getSelectedSkill() == null, "Opening Skills does not select or read a skill");
        preview(panel, "skill-level-1.png", 1440, 900);
        tap(panel, KeyEvent.VK_E);
        equals(OverlayMode.NONE, controller.getOverlay(), "E toggles Skill overlay closed");
        tap(panel, KeyEvent.VK_I);
        tap(panel, KeyEvent.VK_E);
        equals(OverlayMode.SKILLS, controller.getOverlay(), "E switches directly from Inventory to Skill");
        equals(dungeon.game.GameMode.EXPLORE, panel.getGame().getMode(), "Leaving Inventory for Skill restores core EXPLORE");
        tap(panel, KeyEvent.VK_E);

        player.gainExp(10);
        player.addWishdomPoints(2);
        tap(panel, KeyEvent.VK_E);
        equals(List.of(SkillCatalog.SURGE), controller.getSkillDisplayOrder(), "Only eligible skill appears");
        check(!player.hasViewedSkill(SkillCatalog.SURGE), "Opening overlay preserves NEW");
        preview(panel, "skill-new.png", 1440, 900);
        render(panel, 1024, 720);
        check(!player.hasViewedSkill(SkillCatalog.SURGE), "Rendering details layout does not mark NEW read");

        OverlayRenderer.HitRegion row = null;
        for (OverlayRenderer.HitRegion hit : hits(controller, 1024, 720)) {
            if (hit.bounds.getCenterX() < 512 && hit.onClick != null) { row = hit; break; }
        }
        check(row != null, "Eligible locked skill has a clickable row");
        click(panel, row.bounds);
        equals(SkillCatalog.SURGE, controller.getSelectedSkill(), "Click selects Surge details");
        check(player.hasViewedSkill(SkillCatalog.SURGE), "Detail click clears NEW");
        preview(panel, "skill-unlock.png", 1440, 900);
        int manaBeforeLearn = player.getMana();
        clickAction(panel, 1024, 720);
        check(player.hasLearnedSkill(SkillCatalog.SURGE), "Unlock button learns selected skill");
        equals(0, player.getWishdomPoints(), "Unlock spends exactly 3 WP");
        equals(manaBeforeLearn, player.getMana(), "Unlock does not also cast");
        preview(panel, "skill-learned.png", 1440, 900);
        clickAction(panel, 1440, 900);
        equals(manaBeforeLearn - 5, player.getMana(), "Use button spends 5 Mana");
        equals(5, player.getPendingAttackBonus(), "Use prepares Surge");
        check(actionButton(hits(controller, 1440, 900), 1440, 900) == null,
                "In Use action is disabled and cannot be clicked repeatedly");
        controller.activateSelectedSkill();
        equals(manaBeforeLearn - 5, player.getMana(), "Repeated controller action also cannot charge Mana");
        preview(panel, "skill-in-use.png", 1440, 900);
        preview(panel, "skill-in-use-1024.png", 1024, 720);

        tap(panel, KeyEvent.VK_ESCAPE);
        equals(OverlayMode.NONE, controller.getOverlay(), "Escape closes Skill overlay");
        equals(5, player.getPendingAttackBonus(), "Closing menu preserves Surge");
        preview(panel, "hud-surge.png", 1440, 900);
        player.setPosition(7, 7);
        controller.executeCoreAction("W");
        controller.completeAnimations();
        equals(0, player.getPendingAttackBonus(), "UI bridge consumes Surge exactly once");
        player.spendMana(player.getMana());
        tap(panel, KeyEvent.VK_E);
        controller.selectSkill("surge");
        check(actionButton(hits(controller, 1024, 720), 1024, 720) == null,
                "Insufficient Mana disables use button");
        controller.activateSelectedSkill();
        equals(0, player.getMana(), "Rejected cast cannot reduce Mana below zero");
        equals(0, player.getPendingAttackBonus(), "Rejected cast cannot prepare effect");
        preview(panel, "skill-insufficient-mana.png", 1440, 900);

        controller.restartGame();
        player = panel.getGame().getPlayer();
        equals(OverlayMode.NONE, controller.getOverlay(), "Restart closes Skill overlay");
        equals(10, player.getMana(), "Restart restores starting Mana");
        equals(10, player.getMaxMana(), "Restart restores starting Max Mana");
        equals(0, player.getWishdomPoints(), "Restart clears WP");
        check(!player.hasLearnedSkill(SkillCatalog.SURGE), "Restart clears learned skills");
        check(!player.hasViewedSkill(SkillCatalog.SURGE), "Restart clears viewed skills");
        equals(0, player.getPendingAttackBonus(), "Restart clears pending effect");
    }

    private static void verifyStagedHudAndBusySkillInput() {
        Game game = learnedSurgeGame();
        GameController controller = new GameController(game);
        Player player = game.getPlayer();
        controller.executeCoreAction("CAST surge");
        player.setPosition(7, 7);
        controller.executeCoreAction("W");
        equals(0, player.getPendingAttackBonus(), "Core consumes bonus before animation");
        equals(5, controller.getAnimator().getDisplayedPendingAttackBonus(player), "HUD retains prepared bonus during windup");
        check(!controller.onKeyPressed("E"), "Busy animation ignores E");
        controller.onKeyReleased("E");
        equals(OverlayMode.NONE, controller.getOverlay(), "Busy E does not open overlay");
        check(!player.hasViewedSkill(SkillCatalog.SURGE), "Busy E cannot mark NEW read");
        equals(5, player.getMana(), "Busy E does not spend or regenerate Mana");
        advanceTo(controller, GameAnimator.Phase.COMBAT_IMPACT);
        equals(0, controller.getAnimator().getDisplayedPendingAttackBonus(player), "HUD removes bonus on impact");
        controller.completeAnimations();
        controller.executeCoreAction("W");
        equals(7, player.getMana(), "Normal attack restores Mana in core once");
        equals(5, controller.getAnimator().getDisplayedMana(player), "HUD stages Mana until normal impact");
        advanceTo(controller, GameAnimator.Phase.COMBAT_IMPACT);
        equals(7, controller.getAnimator().getDisplayedMana(player), "HUD shows normal recovery at impact");
        controller.completeAnimations();
        controller.tick(1);
        equals(7, player.getMana(), "Idle animation time never grants extra Mana");

        Game leveling = TestFixtures.surgeFixture();
        player = leveling.getPlayer();
        player.gainExp(5);
        player.equipWeapon(new Weapon("Iron Sword", 'W', 5));
        player.spendMana(10);
        player.setPosition(7, 7);
        controller = new GameController(leveling);
        controller.executeCoreAction("W");
        controller.completeAnimations();
        controller.executeCoreAction("W");
        equals(11, player.getMaxMana(), "Killing-level increase already resolved in core");
        equals(10, controller.getAnimator().getDisplayedMaxMana(player), "HUD stages old Max Mana during windup");
        equals(0, controller.getAnimator().getDisplayedWishdomPoints(player), "HUD stages WP until death beat");
        equals(OverlayMode.NONE, controller.getOverlay(), "Reward overlay waits until combat death finishes");
        advanceTo(controller, GameAnimator.Phase.COMBAT_IMPACT);
        equals(4, controller.getAnimator().getDisplayedMana(player), "Impact shows basic attack recovery before level reward");
        advanceTo(controller, GameAnimator.Phase.COMBAT_ENEMY_DEATH);
        equals(11, controller.getAnimator().getDisplayedMaxMana(player), "Death beat reveals new Max Mana");
        equals(4, controller.getAnimator().getDisplayedMana(player), "Death beat keeps Mana at 4 (no free level refill)");
        equals(1, controller.getAnimator().getDisplayedWishdomPoints(player), "Death beat reveals the level-up WP");
        equals(OverlayMode.NONE, controller.getOverlay(), "Reward overlay still waits during enemy death animation");
        controller.completeAnimations();
        equals(OverlayMode.REWARD, controller.getOverlay(), "Reward overlay opens after death animation completes");
    }

    private static void advanceTo(GameController controller, GameAnimator.Phase phase) {
        for (int i = 0; i < 250 && controller.getAnimator().getPhase() != phase; i++) controller.tick(0.01);
        equals(phase, controller.getAnimator().getPhase(), "Animator reaches " + phase);
    }

    private static Game learnedSurgeGame() {
        Game game = TestFixtures.surgeFixture();
        game.getPlayer().gainExp(10);
        game.getPlayer().addWishdomPoints(2);
        game.handleCommand("LEARN surge");
        check(game.getPlayer().hasLearnedSkill(SkillCatalog.SURGE), "Fixture learned Surge");
        return game;
    }

    private static List<OverlayRenderer.HitRegion> hits(GameController controller, int w, int h) {
        List<OverlayRenderer.HitRegion> hits = new ArrayList<>();
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try { new OverlayRenderer().paintOverlay(graphics, w, h, controller, null, hits); }
        finally { graphics.dispose(); }
        return hits;
    }

    private static OverlayRenderer.HitRegion actionButton(List<OverlayRenderer.HitRegion> hits, int w, int h) {
        for (OverlayRenderer.HitRegion hit : hits) {
            if (hit.bounds.getCenterX() > w / 2 && hit.bounds.y > h / 2 && hit.bounds.width > 180) return hit;
        }
        return null;
    }

    private static void clickAction(GamePanel panel, int w, int h) {
        render(panel, w, h);
        OverlayRenderer.HitRegion button = actionButton(hits(panel.getController(), w, h), w, h);
        check(button != null, "Selected skill exposes an enabled action button");
        click(panel, button.bounds);
    }

    private static void click(GamePanel panel, Rectangle bounds) {
        panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                0, (int) bounds.getCenterX(), (int) bounds.getCenterY(), 1, false, MouseEvent.BUTTON1));
        panel.completeAnimations();
    }

    private static void tap(GamePanel panel, int keyCode) {
        for (boolean release : new boolean[]{false, true}) {
            Object binding = panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke(keyCode, 0, release));
            Action action = binding == null ? null : panel.getActionMap().get(binding);
            check(action != null, "Key has press/release binding: " + keyCode);
            action.actionPerformed(new ActionEvent(panel, ActionEvent.ACTION_PERFORMED, "verification"));
        }
        panel.completeAnimations();
    }

    private static BufferedImage render(GamePanel panel, int w, int h) {
        panel.setSize(w, h);
        panel.doLayout();
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try { panel.printAll(graphics); }
        finally { graphics.dispose(); }
        return image;
    }

    private static void preview(GamePanel panel, String name, int w, int h) {
        BufferedImage image = render(panel, w, h);
        if (previewDirectory != null) {
            try { ImageIO.write(image, "png", previewDirectory.resolve(name).toFile()); }
            catch (Exception exception) { throw new RuntimeException(exception); }
        }
    }

    private static void equals(Object expected, Object actual, String message) {
        check(expected == null ? actual == null : expected.equals(actual), message + " (expected=" + expected + ", actual=" + actual + ")");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        passed++;
    }
}

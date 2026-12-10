import dungeon.enemy.Enemy;
import dungeon.game.Game;
import dungeon.game.GameMode;
import dungeon.game.Player;
import dungeon.item.Item;
import dungeon.reward.RewardCard;
import dungeon.reward.RewardOffer;
import dungeon.reward.StatusRewardCard;
import dungeon.swing.GameAnimator;
import dungeon.swing.GameController;
import dungeon.swing.GamePanel;
import dungeon.swing.MessageFeed;
import dungeon.swing.OverlayMode;
import dungeon.swing.audio.SoundManager;
import dungeon.swing.render.OverlayRenderer;
import dungeon.swing.render.Presentation;
import dungeon.swing.render.SceneRenderer;
import dungeon.swing.render.UiTheme;
import dungeon.world.Direction;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.swing.Action;
import javax.swing.ActionMap;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/**
 * Headless Swing verification suite executed on the Swing EDT (-Djava.awt.headless=true).
 * Exercises actual Swing key bindings, controller anti-repeat / busy suppression,
 * game-to-animation bridge, delayed Game Over & Victory overlays, overlay transitions,
 * HUD HP/EXP binding, clean reset, and offscreen rendering at 1024x720 and 1440x900.
 * Never opens a visible window.
 */
public final class SwingVerification {
    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        if (!Boolean.getBoolean("java.awt.headless")) {
            System.setProperty("java.awt.headless", "true");
        }

        SwingUtilities.invokeAndWait(() -> {
            try {
                verifyNoEnterKeyBindingsAndSuppression();
                verifyBackstepKeyBinding();
                verifyGameToAnimationBridgeAndCombatBeats();
                verifyDelayedGameOverPresentation();
                verifyOverlaysInventoryAndJournalPersistence();
                verifyInventoryEquipmentTogglesAndCategories();
                verifyCleanReset();
                verifyOffscreenRenderingAtTargetResolutions();
                verifyWinRouteThroughSwingController();
                verifyStationaryResizePreservesSceneDetails();
                verifyBundledPixelFontAndLicenseFromClasspath();
                verifyBundledAudio();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });

        System.out.println("SwingVerification: ALL " + passed + " headless checks passed.");
    }

    // =========================================================================
    // 1. No-Enter key bindings, one-press/one-action, busy suppression, focus
    // =========================================================================

    private static void verifyBackstepKeyBinding() {
        GamePanel panel = new GamePanel(new GameController(TestFixtures.surgeFixture()));
        Game game = panel.getGame();
        fireKeyPress(panel, KeyEvent.VK_W);
        fireKeyRelease(panel, KeyEvent.VK_W);
        panel.completeAnimations();
        int turn = game.getWorldTurn();
        fireKeyPress(panel, KeyEvent.VK_S);
        fireKeyRelease(panel, KeyEvent.VK_S);
        assertEquals(21, game.getPlayer().getY(), "S steps back through the keyboard binding");
        assertEquals(Direction.NORTH, game.getPlayer().getDirection(), "S preserves the facing");
        assertEquals(turn + 1, game.getWorldTurn(), "S advances the world one turn");
        assertEquals(GameAnimator.Phase.MOVE_STEP, panel.getController().getAnimator().getPhase(),
                "S uses movement interpolation");
        panel.completeAnimations();
    }

    private static void verifyNoEnterKeyBindingsAndSuppression() {
        GamePanel panel = new GamePanel(new GameController(TestFixtures.surgeFixture()));
        GameController ctrl = panel.getController();
        Game game = panel.getGame();
        Player player = game.getPlayer();
        GameAnimator animator = ctrl.getAnimator();
        Presentation pres = ctrl.getPresentation();

        assertTrue(!panel.isTimerRunning(), "Timer should not auto-start before display attachment");
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Initial overlay NONE");
        assertEquals(3, player.getX(), "Initial X");
        assertEquals(21, player.getY(), "Initial Y");
        assertEquals(Direction.NORTH, player.getDirection(), "Initial direction NORTH");

        // Verify InputMap/ActionMap bindings exist for all required keys (press & release)
        int[] requiredKeys = {
                KeyEvent.VK_W, KeyEvent.VK_A, KeyEvent.VK_S, KeyEvent.VK_D,
                KeyEvent.VK_I, KeyEvent.VK_M, KeyEvent.VK_F3,
                KeyEvent.VK_R,
                KeyEvent.VK_ESCAPE, KeyEvent.VK_UP, KeyEvent.VK_DOWN,
                KeyEvent.VK_0, KeyEvent.VK_1, KeyEvent.VK_9
        };
        for (int vk : requiredKeys) {
            assertTrue(findBoundAction(panel, vk, false) != null, "Missing press binding for keyCode " + vk);
            assertTrue(findBoundAction(panel, vk, true) != null, "Missing release binding for keyCode " + vk);
        }
        assertTrue(findBoundAction(panel, KeyEvent.VK_Q, false) == null, "Q has no quit binding");
        // Removed bindings: J and F1 must NOT be bound
        assertTrue(findBoundAction(panel, KeyEvent.VK_J, false) == null, "Removed J press binding must not exist");
        assertTrue(findBoundAction(panel, KeyEvent.VK_F1, false) == null, "Removed F1 press binding must not exist");
        assertTrue(!ctrl.onKeyPressed("J"), "J key is ignored");
        ctrl.onKeyReleased("J");
        assertTrue(!ctrl.onKeyPressed("F1"), "F1 key is ignored");
        ctrl.onKeyReleased("F1");
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Removed J/F1 do not open overlays");

        // Immediate W press (no Enter!) moves player 1 tile and starts MOVE_STEP interpolation
        fireKeyPress(panel, KeyEvent.VK_W);
        assertEquals(3, player.getX(), "W moved X");
        assertEquals(20, player.getY(), "W moved Y immediately without Enter");
        assertTrue(animator.isAnimating(), "Animator active after W move");
        assertEquals(GameAnimator.Phase.MOVE_STEP, animator.getPhase(), "Phase is MOVE_STEP");
        assertTrue(Math.abs(pres.cameraY - 21.5) < 0.01, "Camera starts at pre-move tile center");

        // Repeated key-down while held AND animating must be suppressed
        fireKeyPress(panel, KeyEvent.VK_W);
        assertEquals(20, player.getY(), "Repeated held W ignored while animating");

        // Mid-animation camera interpolation check
        panel.advanceSimulation(GameAnimator.STEP_DURATION * 0.5);
        assertTrue(pres.cameraY < 21.4 && pres.cameraY > 20.6, "Camera interpolates between tiles");

        // Complete step while W is STILL held (no key release yet)
        panel.completeAnimations();
        assertTrue(!animator.isAnimating(), "Animator idle after step completion");
        assertTrue(Math.abs(pres.cameraY - 20.5) < 0.01, "Camera snapped to new tile center");

        // OS key-repeat after animation finishes while key never released -> MUST NOT trigger second step!
        fireKeyPress(panel, KeyEvent.VK_W);
        assertEquals(20, player.getY(), "One-press/one-action: held W does not fire again before release");
        assertTrue(!animator.isAnimating(), "No new animation started from held repeat");

        // Release W, then press D (no Enter!) -> turns right
        fireKeyRelease(panel, KeyEvent.VK_W);
        assertTrue(!ctrl.isKeyHeld("W"), "W released");

        fireKeyPress(panel, KeyEvent.VK_D);
        assertEquals(Direction.EAST, player.getDirection(), "D turns right immediately without Enter");
        assertEquals(GameAnimator.Phase.TURN, animator.getPhase(), "Phase is TURN");

        // Busy input suppression: different keys pressed while turning must NOT execute or queue
        fireKeyPress(panel, KeyEvent.VK_A);
        fireKeyPress(panel, KeyEvent.VK_W);
        fireKeyPress(panel, KeyEvent.VK_I);
        assertEquals(Direction.EAST, player.getDirection(), "A suppressed during TURN");
        assertEquals(3, player.getX(), "W suppressed during TURN");
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "I suppressed during TURN");

        panel.completeAnimations();
        assertEquals(Direction.EAST, player.getDirection(), "Suppressed A was not queued");
        assertEquals(3, player.getX(), "Suppressed W was not queued");
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Suppressed I was not queued");

        // Focus-loss clears held keys cleanly
        assertTrue(ctrl.getHeldKeyCount() > 0, "Keys held prior to focus loss");
        ctrl.clearHeldKeys();
        assertEquals(0, ctrl.getHeldKeyCount(), "clearHeldKeys empties held key state");

        // Pressing W now moves EAST to (4,20)
        tapKey(panel, KeyEvent.VK_W);
        assertEquals(4, player.getX(), "W works again after held keys cleared");
        assertEquals(20, player.getY(), "Y remains 20 moving EAST");
    }

    // =========================================================================
    // 2. Actual game-to-animation bridge, combat beats, HP/EXP staging & binding
    // =========================================================================

    private static void verifyGameToAnimationBridgeAndCombatBeats() {
        GamePanel panel = new GamePanel(new GameController(TestFixtures.surgeFixture()));
        GameController ctrl = panel.getController();
        Game game = panel.getGame();
        Player player = game.getPlayer();
        GameAnimator animator = ctrl.getAnimator();
        Presentation pres = ctrl.getPresentation();

        // Walk to Iron Sword at (3,15):
        // (3,21)N -> W*3 (3,18)N -> A W (2,18)W -> D W*3 (2,15)N -> D W (3,15)E
        tapKeys(panel,
                KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W,
                KeyEvent.VK_A, KeyEvent.VK_W,
                KeyEvent.VK_D, KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W,
                KeyEvent.VK_D, KeyEvent.VK_W);
        assertEquals(3, player.getX(), "Reached Iron Sword X");
        assertEquals(15, player.getY(), "Reached Iron Sword Y");
        assertTrue(player.getEquippedWeapon() == null, "Sword starts unequipped in inventory");

        // Equip Iron Sword via Inventory key I -> 1 -> 0
        tapKey(panel, KeyEvent.VK_I);
        assertEquals(OverlayMode.INVENTORY, ctrl.getOverlay(), "Inventory opened");
        tapKey(panel, KeyEvent.VK_ENTER);
        assertTrue(player.getEquippedWeapon() != null, "Iron Sword equipped");
        assertEquals(7, player.getAttack(), "ATK increased to 7 with Iron Sword");
        tapKey(panel, KeyEvent.VK_0);
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Inventory closed");

        // Walk to (5,6) facing EAST directly at pursuing Goblin 1 (stepped from (7,6) to (6,6) and wound up):
        // From (3,15)E -> A (N) -> W*3 (3,12)N -> A W (2,12)W -> D W*6 (2,6)N -> D W*3 (5,6)E
        tapKeys(panel,
                KeyEvent.VK_A, KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W,
                KeyEvent.VK_A, KeyEvent.VK_W,
                KeyEvent.VK_D,
                KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W,
                KeyEvent.VK_D,
                KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W);
        assertEquals(5, player.getX(), "In front of Goblin 1 X");
        assertEquals(6, player.getY(), "In front of Goblin 1 Y");
        assertEquals(Direction.EAST, player.getDirection(), "Facing Goblin 1 EAST");

        Enemy goblin = game.getMap().getLivingEnemyAt(6, 6);
        assertTrue(goblin != null && goblin.getHp() == 12 && goblin.isWindingUp(),
                "Goblin 1 closed in to (6,6) at 12/12 HP and entered WINDUP");
        assertTrue(ctrl.getFrontContextHint() != null && ctrl.getFrontContextHint().title.contains("Goblin 1")
                && ctrl.getFrontContextHint().title.contains("WINDING UP"),
                "Front context hint names Goblin 1 and signals WINDING UP");

        // --- Strike 1: Goblin survives (12 -> 5 HP), counterattacks player (20 -> 15 HP) ---
        fireKeyPress(panel, KeyEvent.VK_W);
        fireKeyRelease(panel, KeyEvent.VK_W);

        // Core resolved ONCE immediately:
        assertEquals(5, goblin.getHp(), "Core Goblin HP dropped 12 -> 5 once");
        assertEquals(15, player.getHp(), "Core Player HP dropped 20 -> 15 once");

        // Windup beat: visual enemy still at pre-hit 12 HP, HUD player HP still staged at 20!
        assertEquals(GameAnimator.Phase.COMBAT_WINDUP, animator.getPhase(), "Starts in COMBAT_WINDUP");
        assertTrue(pres.combatEnemy != null, "Transient combatEnemy snapshot active");
        assertEquals(12, pres.combatEnemy.hp, "Visual enemy HP remains 12 during windup");
        assertEquals(20, animator.getDisplayedHp(player), "HUD HP stays staged at 20 during windup");
        assertTrue(pres.swordSwing >= 0.0, "Sword swing active");

        // Advance into COMBAT_IMPACT: enemy HP drops visually to 5, floating damage shown, player HUD HP still 20
        advanceUntilPhase(panel, GameAnimator.Phase.COMBAT_IMPACT, 20);
        assertEquals(5, pres.combatEnemy.hp, "Visual enemy HP drops to 5 at impact beat");
        assertEquals("-7", pres.floatingText, "Floating damage text matches actual damage dealt");
        assertEquals(20, animator.getDisplayedHp(player), "HUD HP still 20 during enemy impact");

        // Advance into COMBAT_ENEMY_LUNGE
        advanceUntilPhase(panel, GameAnimator.Phase.COMBAT_ENEMY_LUNGE, 20);
        panel.advanceSimulation(0.05);
        assertTrue(pres.combatEnemy != null && pres.combatEnemy.lunge > 0.0, "Surviving enemy lunges");

        // Advance into COMBAT_PLAYER_HURT: NOW HUD HP updates to 15 and player hurt vignette fires!
        advanceUntilPhase(panel, GameAnimator.Phase.COMBAT_PLAYER_HURT, 20);
        assertEquals(15, animator.getDisplayedHp(player), "HUD HP drops to 15 at counterattack beat");
        assertTrue(pres.playerHurt > 0.0, "Player hurt vignette active");
        assertEquals("-5 HP", animator.getHpDeltaLabel(), "HUD delta badge shows -5 HP");

        // Finish Strike 1: core damage was NEVER reapplied
        panel.completeAnimations();
        assertEquals(GameAnimator.Phase.IDLE, animator.getPhase(), "Combat beat 1 returned to IDLE");
        assertEquals(5, goblin.getHp(), "Goblin HP not re-decremented by animation");
        assertEquals(15, player.getHp(), "Player HP not re-decremented by animation");
        assertTrue(pres.combatEnemy == null, "Transient enemy cleared after idle");

        // --- Strike 2: Lethal strike kills Goblin 1 (5 -> 0 HP), NO counterattack, +5 EXP ---
        fireKeyPress(panel, KeyEvent.VK_W);
        fireKeyRelease(panel, KeyEvent.VK_W);

        assertTrue(!goblin.isAlive(), "Goblin 1 dead in core");
        assertEquals(15, player.getHp(), "Player took no counterattack damage on kill");
        assertEquals(5, player.getExp(), "Core player gained 5 EXP");
        assertEquals(0, animator.getDisplayedExp(player), "HUD EXP stays staged at 0 until enemy death beat");

        // Verify transition goes WINDUP -> IMPACT -> ENEMY_DEATH (skipping LUNGE & PLAYER_HURT)
        boolean sawDeath = false;
        boolean sawLungeOrHurt = false;
        for (int i = 0; i < 60 && animator.isAnimating(); i++) {
            panel.advanceSimulation(0.03);
            GameAnimator.Phase ph = animator.getPhase();
            if (ph == GameAnimator.Phase.COMBAT_ENEMY_DEATH) {
                sawDeath = true;
                assertEquals(5, animator.getDisplayedExp(player), "HUD EXP updated to 5 at death beat");
                assertTrue(pres.floatingText != null && pres.floatingText.contains("+5 EXP"),
                        "Floating EXP label displayed during enemy death");
            }
            if (ph == GameAnimator.Phase.COMBAT_ENEMY_LUNGE || ph == GameAnimator.Phase.COMBAT_PLAYER_HURT) {
                sawLungeOrHurt = true;
            }
        }
        assertTrue(sawDeath, "Lethal strike played COMBAT_ENEMY_DEATH");
        assertTrue(!sawLungeOrHurt, "Dead enemy must NOT lunge or hurt player");
        assertEquals(GameAnimator.Phase.IDLE, animator.getPhase(), "Lethal strike finished cleanly");
        assertEquals(5, animator.getDisplayedExp(player), "Displayed EXP bound to 5");
        assertEquals(1, animator.getDisplayedLevel(player), "Displayed Level bound to 1");
        assertEquals(10, animator.getDisplayedExpThreshold(player), "Displayed EXP threshold 10 at Lv 1");
    }

    // =========================================================================
    // 3. Delayed Game Over presentation (hurt animation finishes before overlay)
    // =========================================================================

    private static void verifyDelayedGameOverPresentation() {
        GamePanel panel = new GamePanel(new GameController(TestFixtures.surgeFixture()));
        GameController ctrl = panel.getController();
        Game game = panel.getGame();
        Player player = game.getPlayer();
        GameAnimator animator = ctrl.getAnimator();
        Presentation pres = ctrl.getPresentation();

        // Walk empty-handed to (5,6) facing EAST directly at pursuing Goblin 1 (6,6, WINDING UP):
        // (3,21)N -> W*3 (3,18)N -> A W (2,18)W -> D W*12 (2,6)N -> D W*3 (5,6)E
        tapKeys(panel,
                KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W,
                KeyEvent.VK_A, KeyEvent.VK_W,
                KeyEvent.VK_D,
                KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W,
                KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W,
                KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W,
                KeyEvent.VK_D,
                KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W);
        assertEquals(5, player.getX(), "Unarmed at Goblin X");
        assertEquals(6, player.getY(), "Unarmed at Goblin Y");
        assertTrue(player.getEquippedWeapon() == null, "Unarmed combat test");

        // Wait through 3 windup->strike cycles via A/D turns (HP: 20 -> 15 -> 10 -> 5, Goblin back in WINDUP)
        tapKeys(panel,
                KeyEvent.VK_A, KeyEvent.VK_D,
                KeyEvent.VK_A, KeyEvent.VK_D,
                KeyEvent.VK_A, KeyEvent.VK_D);
        assertEquals(5, player.getHp(), "Player at 5 HP before fatal blow");
        assertEquals(GameMode.EXPLORE, game.getMode(), "Still exploring before fatal blow");

        // 4th blow is fatal (HP 5 -> 0, core mode becomes GAME_OVER immediately)
        fireKeyPress(panel, KeyEvent.VK_W);
        fireKeyRelease(panel, KeyEvent.VK_W);

        assertEquals(0, player.getHp(), "Core player HP is 0");
        assertEquals(GameMode.GAME_OVER, game.getMode(), "Core Game mode is GAME_OVER");

        // Delayed Game Over: overlay MUST NOT appear while windup/impact/lunge/fatal hurt play out!
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Game Over overlay delayed during windup");
        assertTrue(!animator.isEndOverlayReady(game), "End overlay not ready during windup");

        advanceUntilPhase(panel, GameAnimator.Phase.COMBAT_PLAYER_HURT, 40);
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Game Over overlay still delayed at start of fatal hurt");
        assertTrue(pres.playerHurt > 0.3, "Fatal hurt vignette visible");

        // Pressing R while fatal hurt animation is in progress must be suppressed
        fireKeyPress(panel, KeyEvent.VK_R);
        fireKeyRelease(panel, KeyEvent.VK_R);
        assertEquals(GameMode.GAME_OVER, game.getMode(), "R suppressed while fatal animation plays");
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Still waiting for fatal hurt beat to finish");

        // Render mid-fatal-hurt frame offscreen to ensure live world paints cleanly during core GAME_OVER
        BufferedImage duringFatal = renderPanel(panel, 1024, 720);
        assertTrue(countDistinctColors(duringFatal) > 5, "Live world renders cleanly during fatal hurt");

        // Complete fatal animation -> NOW Game Over overlay appears
        panel.completeAnimations();
        assertTrue(animator.isEndOverlayReady(game), "End overlay ready after fatal animation");
        assertEquals(OverlayMode.GAME_OVER, ctrl.getOverlay(), "Game Over overlay shown after hit feedback");
    }

    // =========================================================================
    // 4. Overlay transitions (Inventory, Map, Journal, Help, Pause) & bindings
    // =========================================================================

    private static void verifyOverlaysInventoryAndJournalPersistence() {
        GamePanel panel = new GamePanel(new GameController(TestFixtures.surgeFixture()));
        GameController ctrl = panel.getController();
        Game game = panel.getGame();
        Player player = game.getPlayer();

        // Pick up Healing Potion at (7,20): (3,21)N -> W (3,20) -> D (E) -> W*4 (7,20)
        tapKeys(panel, KeyEvent.VK_W, KeyEvent.VK_D, KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W);
        assertEquals(1, player.getInventory().size(), "Picked up Healing Potion");

        // Walk to Iron Sword at (3,15):
        // From (7,20)E -> D (S), D (W), W*5 (2,20), D (N), W*5 (2,15), D (E), W (3,15)
        tapKeys(panel,
                KeyEvent.VK_D, KeyEvent.VK_D,
                KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W,
                KeyEvent.VK_D,
                KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W,
                KeyEvent.VK_D, KeyEvent.VK_W);
        assertEquals(2, player.getInventory().size(), "Inventory has Potion + Iron Sword");

        // Inventory overlay: I opens, UP/DOWN selects, details readable, numbered key equips, ESC closes
        tapKey(panel, KeyEvent.VK_I);
        assertEquals(OverlayMode.INVENTORY, ctrl.getOverlay(), "I opens Inventory");
        assertEquals(GameMode.INVENTORY, game.getMode(), "Core enters INVENTORY mode");
        assertEquals(1, ctrl.getSelectedInventoryIndex(), "Selection starts on the Weapon category");

        tapKey(panel, KeyEvent.VK_DOWN);
        assertEquals(0, ctrl.getSelectedInventoryIndex(), "DOWN follows category order to Potion");
        tapKey(panel, KeyEvent.VK_UP);
        assertEquals(1, ctrl.getSelectedInventoryIndex(), "UP returns to Iron Sword");
        Item selected = player.getInventory().get(1);
        String details = ctrl.describeItemDetails(selected);
        assertTrue(details != null && details.contains("ATK") && details.contains("+5"),
                "Inventory details describe Iron Sword stats");

        // Equip via numbered key 2 (immediate equip without Enter)
        tapKey(panel, KeyEvent.VK_ENTER);
        assertTrue(player.getEquippedWeapon() != null && "Iron Sword".equals(player.getEquippedWeapon().getName()),
                "Enter equipped selected Iron Sword");

        // Close Inventory with ESCAPE
        tapKey(panel, KeyEvent.VK_ESCAPE);
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "ESCAPE closes Inventory");
        assertEquals(GameMode.EXPLORE, game.getMode(), "Core returned to EXPLORE");

        // Map overlay: M opens, M closes; also verify ESCAPE closes even without visible hint
        tapKey(panel, KeyEvent.VK_M);
        assertEquals(OverlayMode.MAP, ctrl.getOverlay(), "M opens Map");
        assertEquals(GameMode.MAP, game.getMode(), "Core enters MAP mode");
        tapKey(panel, KeyEvent.VK_M);
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "M toggles Map closed");
        assertEquals(GameMode.EXPLORE, game.getMode(), "Core returned to EXPLORE after Map");
        tapKey(panel, KeyEvent.VK_M);
        assertEquals(OverlayMode.MAP, ctrl.getOverlay(), "M reopens Map");
        tapKey(panel, KeyEvent.VK_ESCAPE);
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "ESCAPE closes Map");
        assertEquals(GameMode.EXPLORE, game.getMode(), "Core returned to EXPLORE after ESCAPE from Map");

        // Advance simulation past 4s toast lifetime: toasts expire, Log retains messages
        for (int i = 0; i < 25; i++) {
            panel.advanceSimulation(0.2);
        }
        assertEquals(0, ctrl.getMessageFeed().getActiveToasts().size(), "Toasts expire after 4 seconds");
        assertTrue(ctrl.getMessageFeed().getJournalEntries().size() >= 3,
                "Log retains pickup/equip messages after toasts expire");

        // Log overlay: F3 opens, UP/DOWN scroll, F3 and ESCAPE close
        tapKey(panel, KeyEvent.VK_F3);
        assertEquals(OverlayMode.JOURNAL, ctrl.getOverlay(), "F3 opens Log");
        tapKey(panel, KeyEvent.VK_UP);
        assertTrue(ctrl.getJournalScrollFromBottom() >= 1, "UP scrolls Log");
        tapKey(panel, KeyEvent.VK_DOWN);
        assertEquals(0, ctrl.getJournalScrollFromBottom(), "DOWN scrolls Log back");
        tapKey(panel, KeyEvent.VK_F3);
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "F3 toggles Log closed");
        tapKey(panel, KeyEvent.VK_F3);
        assertEquals(OverlayMode.JOURNAL, ctrl.getOverlay(), "F3 reopens Log");
        tapKey(panel, KeyEvent.VK_ESCAPE);
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "ESCAPE closes Log");

        // Pause overlay: ESCAPE opens from NONE, 3 options (0=Resume, 1=Restart, 2=Quit), ESCAPE closes
        tapKey(panel, KeyEvent.VK_ESCAPE);
        assertEquals(OverlayMode.PAUSE, ctrl.getOverlay(), "ESCAPE opens Pause from exploration");
        assertEquals(0, ctrl.getPauseSelectionIndex(), "Pause starts on Resume (0)");
        int initialVolume = ctrl.getSoundVolume();
        tapKey(panel, KeyEvent.VK_LEFT);
        assertEquals(initialVolume - 10, ctrl.getSoundVolume(), "Pause LEFT lowers sound volume");
        tapKey(panel, KeyEvent.VK_M);
        assertTrue(ctrl.isSoundMuted(), "Pause M mutes audio");
        assertEquals(OverlayMode.PAUSE, ctrl.getOverlay(), "Muting keeps Pause open");
        tapKey(panel, KeyEvent.VK_RIGHT);
        assertEquals(initialVolume, ctrl.getSoundVolume(), "Pause RIGHT adjusts volume while muted");
        tapKey(panel, KeyEvent.VK_M);
        assertTrue(!ctrl.isSoundMuted(), "Pause M unmutes audio");
        tapKey(panel, KeyEvent.VK_DOWN);
        assertEquals(1, ctrl.getPauseSelectionIndex(), "Pause DOWN moves to Restart (1)");
        tapKey(panel, KeyEvent.VK_DOWN);
        assertEquals(2, ctrl.getPauseSelectionIndex(), "Pause DOWN moves to Quit (2)");
        tapKey(panel, KeyEvent.VK_DOWN);
        assertEquals(0, ctrl.getPauseSelectionIndex(), "Pause DOWN wraps from Quit back to Resume (0)");
        tapKey(panel, KeyEvent.VK_UP);
        assertEquals(2, ctrl.getPauseSelectionIndex(), "Pause UP wraps from Resume to Quit (2)");
        tapKey(panel, KeyEvent.VK_ESCAPE);
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "ESCAPE closes Pause");

        assertTrue(!ctrl.dispatchKey("Q") && ctrl.getGame().isRunning(),
                "Q no longer exits from gameplay");

        // Verify 3-option Pause Quit (option index 2) via keyboard UP + ENTER
        GamePanel quitPanel = new GamePanel(new GameController(TestFixtures.surgeFixture()));
        tapKey(quitPanel, KeyEvent.VK_ESCAPE);
        tapKey(quitPanel, KeyEvent.VK_UP);
        assertEquals(2, quitPanel.getController().getPauseSelectionIndex(), "Pause UP selects Quit (2)");
        tapKey(quitPanel, KeyEvent.VK_ENTER);
        assertTrue(quitPanel.getController().isQuitRequested(), "Pause Quit option requests quit cleanly");

        // Mouse click affordance test: render panel at 1280x800 to register hitRegions, then click top-right [F3] Log
        renderPanel(panel, 1280, 800);
        MouseEvent clickLog = new MouseEvent(
                panel, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                0, 1280 - 36, 20, 1, false, MouseEvent.BUTTON1);
        panel.dispatchEvent(clickLog);
        assertEquals(OverlayMode.JOURNAL, ctrl.getOverlay(), "Clicking top-right [F3] Log link opens Log");
        tapKey(panel, KeyEvent.VK_ESCAPE);
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Closed Log after mouse test");
    }

    private static void verifyInventoryEquipmentTogglesAndCategories() {
        GamePanel panel = new GamePanel(new GameController(TestFixtures.surgeFixture()));
        GameController ctrl = panel.getController();
        Game game = panel.getGame();
        Player player = game.getPlayer();
        // Collect all nine real floor items in mixed order; numeric slots retain this order.
        int[][] coordinates = {{7, 20}, {17, 22}, {8, 13}, {14, 8}, {3, 15},
                {3, 2}, {20, 22}, {30, 22}, {26, 22}};
        for (int[] xy : coordinates) player.addItem(game.getMap().takeFloorItemAt(xy[0], xy[1]));
        Item sword = player.getInventory().get(4);
        Item armor = player.getInventory().get(2);
        List<Integer> expectedOrder = List.of(4, 2, 0, 3, 6, 8, 1, 5, 7);

        tapKey(panel, KeyEvent.VK_I);
        assertEquals(expectedOrder, ctrl.getInventoryDisplayOrder(), "All nine items have their own rows in category order");
        assertEquals(4, ctrl.getSelectedInventoryIndex(), "First visible item is the sword");
        int beforeNumberTurn=game.getWorldTurn();
        tapKey(panel,KeyEvent.VK_5);
        assertTrue(player.getEquippedWeapon()==null && game.getWorldTurn()==beforeNumberTurn,"Inventory number is no longer an action");
        tapKey(panel,KeyEvent.VK_ENTER);
        assertTrue(player.getEquippedWeapon()==sword,"Enter equips selected grouped sword");
        assertEquals(7, player.getAttack(), "Equipped sword increases ATK");
        assertTrue(!ctrl.getLastOutcome().unequipped, "Equip outcome is not marked unequip");
        tapKey(panel, KeyEvent.VK_ENTER);
        assertTrue(player.getEquippedWeapon() == null, "Enter unequips selected sword");
        assertTrue(ctrl.getLastOutcome().unequipped, "Snapshot records unequip");
        assertEquals(2, player.getAttack(), "Unequipped sword restores base ATK");
        assertTrue(ctrl.getLastInventoryFeedback().contains("Unequipped"), "Inventory reports unequip");

        tapKey(panel, KeyEvent.VK_ENTER);
        assertTrue(player.getEquippedWeapon() == sword, "Enter re-equips selected sword");
        clickInventoryActionButton(panel, 1024, 720);
        assertTrue(player.getEquippedWeapon() == null, "Same mouse button unequips sword");
        MessageFeed.Entry last = ctrl.getMessageFeed().getJournalEntries().get(
                ctrl.getMessageFeed().getJournalEntries().size() - 1);
        assertTrue(last.text.contains("Unequipped Iron Sword"), "Log reports unequip accurately");
        clickInventoryActionButton(panel, 1024, 720);
        assertTrue(player.getEquippedWeapon() == sword, "Same mouse button re-equips sword");

        tapKey(panel, KeyEvent.VK_DOWN);
        assertEquals(2, ctrl.getSelectedInventoryIndex(), "Down follows display order to armor");
        tapKey(panel, KeyEvent.VK_ENTER);
        assertTrue(player.getEquippedArmor() == armor, "Enter equips armor");
        assertEquals(2, player.getDefense(), "Armor adds DEF");
        tapKey(panel, KeyEvent.VK_SPACE);
        assertTrue(player.getEquippedArmor() == null, "Space unequips armor");
        assertEquals(0, player.getDefense(), "Removing armor restores DEF 0");
        assertTrue(player.getEquippedWeapon() == sword, "Removing armor preserves weapon");
        tapKey(panel, KeyEvent.VK_ENTER);
        clickInventoryActionButton(panel, 1440, 900);
        assertTrue(player.getEquippedArmor() == null, "Mouse also unequips armor");
        assertEquals(9, player.getInventory().size(), "Repeated toggles preserve every item");

        ctrl.selectInventoryIndex(expectedOrder.get(0));
        for (int position = 0; position < expectedOrder.size(); position++) {
            int selected = expectedOrder.get(position);
            assertEquals(selected, ctrl.getSelectedInventoryIndex(), "Keyboard visits grouped item " + position);
            for (int[] size : new int[][]{{1024, 720}, {1440, 900}}) {
                renderPanel(panel, size[0], size[1]);
                boolean visible = false;
                for (OverlayRenderer.HitRegion hit : inventoryHitRegions(ctrl, size[0], size[1])) {
                    if (hit.onDoubleClick == null) continue;
                    hit.onClick.run();
                    if (ctrl.getSelectedInventoryIndex() == selected) {
                        visible = hit.bounds.height == 34;
                        break;
                    }
                }
                ctrl.selectInventoryIndex(selected);
                assertTrue(visible, "Selected item is fully visible and clickable at " + size[0] + "x" + size[1]);
            }
            if (position < expectedOrder.size() - 1) tapKey(panel, KeyEvent.VK_DOWN);
        }
        tapKey(panel, KeyEvent.VK_DOWN);
        assertEquals(7, ctrl.getSelectedInventoryIndex(), "Down stops at final grouped item");
        tapKey(panel, KeyEvent.VK_UP);
        assertEquals(5, ctrl.getSelectedInventoryIndex(), "Up reverses grouped order");

        // Numeric input does nothing; Enter acts on the explicitly selected item.
        ctrl.selectInventoryIndex(1);
        tapKey(panel, KeyEvent.VK_ENTER);
        assertEquals(1, player.countKeys("silver"), "Inspecting grouped key does not consume it");
        ctrl.selectInventoryIndex(0);
        tapKey(panel, KeyEvent.VK_ENTER);
        assertEquals(9, player.getInventory().size(), "Full-HP potion is still preserved");
        player.takeDamage(6);
        tapKey(panel, KeyEvent.VK_ENTER);
        assertEquals(20, player.getHp(), "Selected potion still heals correctly");
        assertEquals(8, player.getInventory().size(), "Potion use consumes exactly one item");
        assertTrue(player.getEquippedWeapon() == sword, "Consuming potion preserves equipped sword");
        assertTrue(ctrl.getSelectedInventoryIndex() < player.getInventory().size(), "Selection remains valid after consumption");
    }

    private static List<OverlayRenderer.HitRegion> inventoryHitRegions(GameController ctrl, int w, int h) {
        List<OverlayRenderer.HitRegion> hits = new ArrayList<>();
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            new OverlayRenderer().paintOverlay(graphics, w, h, ctrl, null, hits);
        } finally {
            graphics.dispose();
        }
        return hits;
    }

    private static void clickInventoryActionButton(GamePanel panel, int w, int h) {
        renderPanel(panel, w, h);
        OverlayRenderer.HitRegion button = null;
        for (OverlayRenderer.HitRegion hit : inventoryHitRegions(panel.getController(), w, h)) {
            if (hit.bounds.getCenterX() >= w / 2 && (button == null || hit.bounds.width > button.bounds.width)) button = hit;
        }
        assertTrue(button != null, "Selected inventory item has a clickable action button");
        panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                0, (int) button.bounds.getCenterX(), (int) button.bounds.getCenterY(), 1, false, MouseEvent.BUTTON1));
    }

    // =========================================================================
    // 5. Clean reset (R ignored in explore, Pause Restart works, R on Game Over)
    // =========================================================================

    private static void verifyCleanReset() {
        GamePanel panel = new GamePanel(new GameController(TestFixtures.surgeFixture()));
        GameController ctrl = panel.getController();
        Game game = panel.getGame();

        // Move and pick up potion
        tapKeys(panel, KeyEvent.VK_W, KeyEvent.VK_D, KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W);
        assertEquals(7, game.getPlayer().getX(), "Moved before reset test");
        assertEquals(1, game.getPlayer().getInventory().size(), "Picked up item before reset");

        // R must NOT restart during normal exploration
        tapKey(panel, KeyEvent.VK_R);
        assertEquals(7, game.getPlayer().getX(), "R ignored during normal EXPLORE");

        // Explicit Pause -> Restart (option index 1: DOWN then ENTER)
        tapKey(panel, KeyEvent.VK_ESCAPE);
        assertEquals(OverlayMode.PAUSE, ctrl.getOverlay(), "Pause opened for Restart");
        tapKey(panel, KeyEvent.VK_DOWN);
        assertEquals(1, ctrl.getPauseSelectionIndex(), "Pause selection on Restart");
        tapKey(panel, KeyEvent.VK_ENTER);

        assertCleanStartState(ctrl, "After Pause Restart");

        // Now trigger Game Over and verify R restarts cleanly from GAME_OVER
        tapKeys(panel,
                KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W,
                KeyEvent.VK_A, KeyEvent.VK_W,
                KeyEvent.VK_D,
                KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W,
                KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W,
                KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W,
                KeyEvent.VK_D,
                KeyEvent.VK_W, KeyEvent.VK_W, KeyEvent.VK_W,
                KeyEvent.VK_A, KeyEvent.VK_D,
                KeyEvent.VK_A, KeyEvent.VK_D,
                KeyEvent.VK_A, KeyEvent.VK_D,
                KeyEvent.VK_W);
        assertEquals(OverlayMode.GAME_OVER, ctrl.getOverlay(), "Reached GAME_OVER overlay");

        tapKey(panel, KeyEvent.VK_R);
        assertCleanStartState(ctrl, "After R on Game Over");
    }

    private static void assertCleanStartState(GameController ctrl, String context) {
        Game game = ctrl.getGame();
        Player p = game.getPlayer();
        Presentation pres = ctrl.getPresentation();
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), context + ": overlay NONE");
        assertEquals(GameMode.EXPLORE, game.getMode(), context + ": mode EXPLORE");
        assertEquals(0, game.getWorldTurn(), context + ": worldTurn=0");
        assertEquals(3, p.getX(), context + ": X=3");
        assertEquals(21, p.getY(), context + ": Y=21");
        assertEquals(Direction.NORTH, p.getDirection(), context + ": NORTH");
        assertEquals(20, p.getHp(), context + ": HP=20");
        assertEquals(20, p.getMaxHp(), context + ": MaxHP=20");
        assertEquals(1, p.getLevel(), context + ": Lv=1");
        assertEquals(0, p.getExp(), context + ": EXP=0");
        assertEquals(2, p.getAttack(), context + ": ATK=2");
        assertEquals(0, p.getBonusBaseAttack(), context + ": BonusBaseATK=0");
        assertEquals(0, p.getDefense(), context + ": DEF=0");
        assertEquals(0, p.getBonusBaseDefense(), context + ": BonusBaseDEF=0");
        assertEquals(0, p.getExpBonusPercent(), context + ": ExpBonus=0");
        assertEquals(0, p.getExpFractionHundredths(), context + ": ExpFraction=0");
        assertTrue(!game.hasPendingRewards(), context + ": no pending rewards");
        assertEquals(4, game.getMap().countUnopenedChests(), context + ": 4 chests unopened");
        assertTrue(p.getInventory().isEmpty(), context + ": empty inventory");
        assertTrue(p.getEquippedWeapon() == null, context + ": empty hands");
        assertTrue(p.getEquippedArmor() == null, context + ": no armor");
        assertTrue(!ctrl.getAnimator().isAnimating(), context + ": animator idle");
        assertEquals(0, ctrl.getHeldKeyCount(), context + ": no held keys");
        assertTrue(Math.abs(pres.cameraX - 3.5) < 0.01 && Math.abs(pres.cameraY - 21.5) < 0.01,
                context + ": camera reset to (3.5, 21.5)");
    }

    // =========================================================================
    // 6. Offscreen rendering at 1024x720 and 1440x900 (plus Graphics2D preservation)
    // =========================================================================

    private static void verifyOffscreenRenderingAtTargetResolutions() {
        int[][] sizes = {{1024, 720}, {1440, 900}};
        GamePanel panel = new GamePanel(new GameController(TestFixtures.surgeFixture()));
        GameController ctrl = panel.getController();

        // Check SceneRenderer Graphics2D clip & transform preservation directly
        SceneRenderer sr = new SceneRenderer();
        BufferedImage probe = new BufferedImage(1024, 720, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = probe.createGraphics();
        Rectangle outerClip = new Rectangle(10, 10, 900, 600);
        g2.setClip(outerClip);
        AffineTransform origTx = g2.getTransform();
        sr.paint(g2, new Rectangle(0, 42, 1024, 614), ctrl.getGame(), ctrl.getPresentation());
        Shape afterClip = g2.getClip();
        assertTrue(outerClip.equals(afterClip), "SceneRenderer preserves Graphics2D clip");
        assertTrue(origTx.equals(g2.getTransform()), "SceneRenderer preserves Graphics2D transform");
        g2.dispose();

        for (int[] sz : sizes) {
            int w = sz[0];
            int h = sz[1];

            // Base exploration view
            BufferedImage exploreImg = renderPanel(panel, w, h);
            assertTrue(countDistinctColors(exploreImg) > 12,
                    "Exploration render at " + w + "x" + h + " has rich visual output");

            // Inventory overlay
            tapKey(panel, KeyEvent.VK_I);
            BufferedImage invImg = renderPanel(panel, w, h);
            assertTrue(imagesDiffer(exploreImg, invImg), "Inventory overlay visibly renders at " + w + "x" + h);
            tapKey(panel, KeyEvent.VK_ESCAPE);

            // Map overlay
            tapKey(panel, KeyEvent.VK_M);
            BufferedImage mapImg = renderPanel(panel, w, h);
            assertTrue(imagesDiffer(exploreImg, mapImg), "Map overlay visibly renders at " + w + "x" + h);
            tapKey(panel, KeyEvent.VK_ESCAPE);

            // Log overlay (F3)
            tapKey(panel, KeyEvent.VK_F3);
            BufferedImage journalImg = renderPanel(panel, w, h);
            assertTrue(imagesDiffer(exploreImg, journalImg), "Log overlay visibly renders at " + w + "x" + h);
            tapKey(panel, KeyEvent.VK_ESCAPE);

            // Pause overlay
            tapKey(panel, KeyEvent.VK_ESCAPE);
            BufferedImage pauseImg = renderPanel(panel, w, h);
            assertTrue(imagesDiffer(exploreImg, pauseImg), "Pause overlay visibly renders at " + w + "x" + h);
            tapKey(panel, KeyEvent.VK_ESCAPE);
        }
    }

    // =========================================================================
    // 7. Full win-route.txt playthrough through Swing GameController
    // =========================================================================

    private static void verifyWinRouteThroughSwingController() throws IOException {
        Path routePath = Paths.get(System.getProperty("oop.projectRoot", "."), "test", "data", "win-route.txt");
        if (!Files.exists(routePath)) {
            throw new IOException("Required ordinary-command win route is missing: " + routePath);
        }

        List<String> lines = Files.readAllLines(routePath, StandardCharsets.UTF_8);
        GamePanel panel = new GamePanel(new GameController(TestFixtures.surgeFixture()));
        GameController ctrl = panel.getController();
        Game game = ctrl.getGame();

        boolean sawLevelUpReward = false;
        int expectedHp = 14;
        int expectedMaxHp = 21;
        int expectedMana = 10;
        int expectedMaxMana = 11;
        int expectedAtk = 7;
        int expectedDef = 2;
        int expectedExpBonus = 0;

        for (String raw : lines) {
            String cmd = raw.trim().toUpperCase();
            if (cmd.isEmpty() || "Q".equals(cmd)) {
                continue;
            }
            if (ctrl.getOverlay() == OverlayMode.REWARD && "ENTER".equals(cmd)) {
                RewardOffer offer = game.getActiveRewardOffer();
                assertTrue(offer != null && offer.areAllRevealed(), "Win route revealed all 3 cards before confirm");
                assertEquals(0, offer.getSelectedIndex(), "Win route selected card 1 before confirm");
                RewardCard chosen = offer.getRevealedCard(0);
                assertEquals(dungeon.reward.RewardCategory.STATUS,chosen.getCategory(),"Level-up status/capacity category");
                if(chosen instanceof StatusRewardCard sc) {
                int mag = sc.getMagnitude();
                switch (sc.getStatType()) {
                    case MAX_HP:
                        expectedMaxHp += mag;
                        break;
                    case HEAL_HP:
                        expectedHp = Math.min(expectedMaxHp, expectedHp + mag);
                        break;
                    case MAX_MANA:
                        expectedMaxMana += mag;
                        break;
                    case RESTORE_MANA:
                        expectedMana = Math.min(expectedMaxMana, expectedMana + mag);
                        break;
                    case BASE_ATK:
                        expectedAtk += mag;
                        break;
                    case BASE_DEF:
                        expectedDef += mag;
                        break;
                    case EXP_BONUS:
                        expectedExpBonus = Math.min(game.getPlayer().getMaxExpBonusPercent(), expectedExpBonus + mag);
                        break;
                    default:
                        break;
                }
                }
                sawLevelUpReward = true;
            }
            if(ctrl.getOverlay()==OverlayMode.INVENTORY && cmd.matches("[1-9]")) {
                ctrl.selectInventoryIndex(Integer.parseInt(cmd)-1);ctrl.onKeyPressed("ENTER");ctrl.onKeyReleased("ENTER");
            } else { ctrl.onKeyPressed(cmd);ctrl.onKeyReleased(cmd); }
            panel.completeAnimations();
        }

        Player p = game.getPlayer();
        assertTrue(sawLevelUpReward, "Swing playthrough triggered and resolved mandatory Level 2 reward card");
        assertTrue(!game.hasPendingRewards(), "No pending rewards remain at VICTORY");
        assertEquals(GameMode.VICTORY, game.getMode(), "Swing playthrough reaches VICTORY");
        assertEquals(OverlayMode.VICTORY, ctrl.getOverlay(), "Swing playthrough shows VICTORY overlay");
        assertEquals(28, p.getX(), "Victory X=28");
        assertEquals(3, p.getY(), "Victory Y=3");
        assertEquals(2, p.getLevel(), "Victory Lv=2");
        assertEquals(expectedHp, p.getHp(), "Victory HP matches pre-reward + chosen card");
        assertEquals(expectedMaxHp, p.getMaxHp(), "Victory MaxHP matches auto growth + chosen card");
        assertEquals(expectedMana, p.getMana(), "Victory Mana matches pre-reward + chosen card");
        assertEquals(expectedMaxMana, p.getMaxMana(), "Victory MaxMana matches auto growth + chosen card");
        assertEquals(0, p.getExp(), "Victory EXP=0");
        assertEquals(expectedAtk, p.getAttack(), "Victory ATK matches weapon + chosen card");
        assertEquals(expectedDef, p.getDefense(), "Victory DEF matches armor + chosen card");
        assertEquals(expectedExpBonus, p.getExpBonusPercent(), "Victory EXP bonus matches chosen card");

        // Render Victory screen at 1440x900
        BufferedImage vicImg = renderPanel(panel, 1440, 900);
        assertTrue(countDistinctColors(vicImg) > 10, "Victory screen renders cleanly at 1440x900");
    }

    // =========================================================================
    // 8. Stationary SceneRenderer resize regression (1440x754 -> 1024x614 -> 1464x800)
    // =========================================================================

    private static void verifyStationaryResizePreservesSceneDetails() {
        SceneRenderer renderer = new SceneRenderer();
        Game game = TestFixtures.surgeFixture();
        Presentation pres = new Presentation();

        int initialDetail = countSceneDetailPixels(renderer, game, pres, 1440, 754);
        int shrunkDetail = countSceneDetailPixels(renderer, game, pres, 1024, 614);
        int enlargedDetail = countSceneDetailPixels(renderer, game, pres, 1464, 800);

        assertTrue(initialDetail >= 300,
                "Initial 1440x754 render must draw dungeon scene details (detailPixels=" + initialDetail + ")");
        assertTrue(shrunkDetail >= 300,
                "Stationary resize 1440x754 -> 1024x614 must preserve dungeon scene details without movement "
                        + "(detailPixels=" + shrunkDetail + ", initial=" + initialDetail + ")");
        assertTrue(enlargedDetail >= 300,
                "Stationary resize 1024x614 -> 1464x800 must preserve dungeon scene details without movement "
                        + "(detailPixels=" + enlargedDetail + ", initial=" + initialDetail + ")");
    }

    private static int countSceneDetailPixels(SceneRenderer renderer, Game game, Presentation pres, int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = img.createGraphics();
        try {
            renderer.paint(g2, new Rectangle(0, 0, w, h), game, pres);
        } finally {
            g2.dispose();
        }
        int detailPixels = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int rgb = img.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                if (r > 35 || g > 35 || b > 45) {
                    detailPixels++;
                }
            }
        }
        return detailPixels;
    }

    // =========================================================================
    // 9. Bundled readable pixel font & OFL license verification from classpath/JAR
    // =========================================================================

    private static void verifyBundledPixelFontAndLicenseFromClasspath() throws IOException {
        assertTrue(UiTheme.isBundledPixelFontLoaded(),
                "Bundled Pixelify Sans font must load from classpath resource");
        String family = UiTheme.getPixelFontFamily();
        assertTrue(family != null && family.toLowerCase().contains("pixelify"),
                "Loaded pixel font family should be Pixelify Sans (actual=" + family + ")");
        assertTrue(UiTheme.FONT_PIXEL_SMALL.getSize() >= 16,
                "Small UI labels must remain readable at 16px or larger");
        assertTrue(UiTheme.FONT_PIXEL_BODY.getSize() >= 18,
                "Body text must remain readable at 18px or larger");

        try (InputStream is = UiTheme.class.getResourceAsStream(UiTheme.PIXEL_LICENSE_RESOURCE)) {
            assertTrue(is != null, "Bundled OFL license resource must exist at " + UiTheme.PIXEL_LICENSE_RESOURCE);
            String licenseText = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(licenseText.contains("SIL OPEN FONT LICENSE"),
                    "OFL license resource must contain SIL Open Font License text");
        }
    }

    private static void verifyBundledAudio() throws Exception {
        String[] clips = {"ambience", "defeat", "door", "enemy-hit", "level-up", "pickup", "player-hurt",
                "potion", "step", "surge", "sword", "ui-click", "ui-equip", "ui-inventory", "ui-skill",
                "ui-unequip", "victory"};
        for (String name : clips) {
            URL resource = SoundManager.class.getResource("/audio/" + name + ".wav");
            assertTrue(resource != null, "Bundled WAV: " + name);
            verifyPlayableAudio(resource, name);
        }
        URL chest = SoundManager.class.getResource("/audio/chest-open.wav");
        if (chest != null) {
            verifyPlayableAudio(chest, "chest-open");
        }
    }

    private static void verifyPlayableAudio(URL resource, String name) throws Exception {
        AudioFormat mixerFormat = new AudioFormat(22_050, 16, 1, true, false);
        try (AudioInputStream decoded = AudioSystem.getAudioInputStream(resource)) {
            if (mixerFormat.matches(decoded.getFormat())) {
                assertTrue(decoded.readNBytes(mixerFormat.getFrameSize()).length == mixerFormat.getFrameSize(),
                        "WAV has playable samples: " + name);
            } else {
                try (AudioInputStream converted = AudioSystem.getAudioInputStream(mixerFormat, decoded)) {
                    assertTrue(converted.readNBytes(mixerFormat.getFrameSize()).length == mixerFormat.getFrameSize(),
                            "WAV has playable samples in the mixer format: " + name);
                }
            }
        }
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private static Action findBoundAction(GamePanel panel, int keyCode, boolean onKeyRelease) {
        InputMap im = panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = panel.getActionMap();
        Object key = im.get(KeyStroke.getKeyStroke(keyCode, 0, onKeyRelease));
        return key == null ? null : am.get(key);
    }

    private static void fireKeyPress(GamePanel panel, int keyCode) {
        Action action = findBoundAction(panel, keyCode, false);
        if (action == null) {
            throw new AssertionError("No press action bound for keyCode=" + keyCode);
        }
        action.actionPerformed(new ActionEvent(panel, ActionEvent.ACTION_PERFORMED, "press_" + keyCode));
    }

    private static void fireKeyRelease(GamePanel panel, int keyCode) {
        Action action = findBoundAction(panel, keyCode, true);
        if (action == null) {
            throw new AssertionError("No release action bound for keyCode=" + keyCode);
        }
        action.actionPerformed(new ActionEvent(panel, ActionEvent.ACTION_PERFORMED, "release_" + keyCode));
    }

    private static void tapKey(GamePanel panel, int keyCode) {
        fireKeyPress(panel, keyCode);
        fireKeyRelease(panel, keyCode);
        panel.completeAnimations();
    }

    private static void tapKeys(GamePanel panel, int... keyCodes) {
        for (int kc : keyCodes) {
            tapKey(panel, kc);
        }
    }

    private static void advanceUntilPhase(GamePanel panel, GameAnimator.Phase target, int maxSteps) {
        GameAnimator anim = panel.getController().getAnimator();
        for (int i = 0; i < maxSteps && anim.getPhase() != target; i++) {
            panel.advanceSimulation(0.03);
        }
        assertEquals(target, anim.getPhase(), "Expected animator to reach phase " + target);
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

    private static boolean imagesDiffer(BufferedImage a, BufferedImage b) {
        if (a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) {
            return true;
        }
        int stepX = Math.max(1, a.getWidth() / 160);
        int stepY = Math.max(1, a.getHeight() / 120);
        for (int y = 0; y < a.getHeight(); y += stepY) {
            for (int x = 0; x < a.getWidth(); x += stepX) {
                if (a.getRGB(x, y) != b.getRGB(x, y)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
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

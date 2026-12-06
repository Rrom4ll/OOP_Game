import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyAiConfig;
import dungeon.enemy.EnemyIntent;
import dungeon.enemy.EnemyPathfinder;
import dungeon.enemy.EnemyTurnEvent;
import dungeon.enemy.GuardBehavior;
import dungeon.enemy.PursuerBehavior;
import dungeon.game.Game;
import dungeon.game.GameMode;
import dungeon.game.Player;
import dungeon.item.Armor;
import dungeon.item.KeyItem;
import dungeon.item.ManaPotion;
import dungeon.item.Potion;
import dungeon.item.Weapon;
import dungeon.reward.RewardConfig;
import dungeon.skill.SkillCatalog;
import dungeon.swing.ActionOutcome;
import dungeon.swing.GameAnimator;
import dungeon.swing.GameController;
import dungeon.swing.GamePanel;
import dungeon.swing.OverlayMode;
import dungeon.swing.render.OverlayRenderer;
import dungeon.swing.render.Presentation;
import dungeon.world.Chest;
import dungeon.world.ChestType;
import dungeon.world.Direction;
import dungeon.world.Door;
import dungeon.world.DungeonMap;

import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.Action;
import javax.swing.ActionMap;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/**
 * Headless Phase 4 verification suite exercising the unified world-turn / enemy-phase system:
 * - Sight/path detection (4), LOS blocking (walls, closed doors, diagonal wall corners), open doors
 * - Home-zone leash (6 from ORIGINAL spawn), last-seen memory inside zone, stop in place outside zone
 *   with zero return-home, zero HP heal, and zero reward reset
 * - Exact action turn costs vs 0-turn failed/invalid/menu/VIEW/LEARN/S commands
 * - WP skill learning blocked during close pursuit / adjacent threat while VIEW stays free
 * - Slower movement (at most 1 cell every 2 world turns), windup >= 1 turn before strike,
 *   no move+strike same turn, no double counterattack, dead enemy never strikes or grants reward twice
 * - Stationary Guards (Goblin 4 Silver & Goblin 6 Iron) telegraphing & striking adjacent threats
 * - Map-owned collision (walls, closed doors, chests, player tile, no enemy stacking), multi-enemy turns
 * - Level-up kill finishes committed enemy phase BEFORE showing reward; death clears reward queue
 * - Chest-open defers its 1 already-paid enemy phase until choice claim, then runs it ONCE
 * - Native Swing UI snapshot integration, smooth fractional multi-enemy interpolation, focus/timer/menu
 *   turn freeze, clean restart reset, deterministic repeatability, and real-renderer preview exports
 */
public final class EnemyTurnVerification {
    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        Path previewDir = args.length > 0
                ? Path.of(args[0])
                : Path.of(System.getProperty("oop.projectRoot", "."), "build", "enemy-turn-previews");
        Files.createDirectories(previewDir);

        SwingUtilities.invokeAndWait(() -> {
            try {
                verifyDetectionLosAndLeashBoundary();
                verifyActionTurnCostsAndSkillLearningGuard();
                verifyMovementCadenceWindupAndNoDoubleCounter();
                verifyGuardsStationaryAndTelegraph();
                verifyCollisionMultiEnemyAndDeterminism();
                verifyLevelUpEnemyPhaseDeathAndChestDeferral();
                verifySwingIntegrationAndExportPreviews(previewDir);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });

        System.out.println("EnemyTurnVerification: ALL " + passed + " headless checks passed. Previews -> " + previewDir);
    }

    // =========================================================================
    // 1. Detection (4), LOS (walls/doors/corners), Leash (6), Last-Seen & Stop
    // =========================================================================

    private static void verifyDetectionLosAndLeashBoundary() {
        EnemyAiConfig cfg = EnemyAiConfig.DEFAULT;
        assertEquals(4, cfg.getDetectionRange(), "Default detection range = 4");
        assertEquals(6, cfg.getLeashRadius(), "Default leash radius = 6");
        assertEquals(2, cfg.getMoveIntervalTurns(), "Default move interval = 2 turns");
        assertEquals(1, cfg.getWindupTurns(), "Default windup = 1 turn");

        // Corridor scenario: long hall y=2 (x=1..14), plus wall alcove and closed door test
        String[] hallLayout = {
                "################",
                "#....#.........#",
                "#..............#",
                "#....#.........#",
                "################"
        };
        Door midDoor = new Door(5, 2, "Copper Door", 'K', "copper");
        Enemy pursuer = new Enemy("p1", 8, 2, "Goblin 1", 12, 5, 5, 1, PursuerBehavior.INSTANCE);
        DungeonMap hallMap = DungeonMap.createScenarioMap(
                hallLayout, 14, 2, List.of(midDoor), List.of(pursuer), List.of());
        Game g = Game.createTestScenario(42L, hallMap, 4, 2, Direction.EAST,
                RewardConfig.DEFAULT, TestFixtures.SURGE, EnemyAiConfig.DEFAULT);
        Player p = g.getPlayer();
        p.addItem(new KeyItem("Copper Key", 'k', "copper", "Copper Door"));

        // Distance is 4 (x=4 -> x=8), but closed door at (5,2) blocks LOS!
        assertFalse(EnemyPathfinder.hasLineOfSight(hallMap, 8, 2, 4, 2), "Closed door blocks LOS");
        g.handleCommand("A"); // turn NORTH (1 world turn)
        g.handleCommand("D"); // turn EAST (1 world turn)
        assertEquals(8, pursuer.getX(), "Pursuer does NOT detect through closed door");
        assertFalse(pursuer.isAlerted(), "Pursuer remains unalerted behind closed door");
        assertEquals(EnemyIntent.IDLE, pursuer.getIntent(), "Intent stays IDLE behind closed door");

        // Unlock door (consumes 1 world turn): LOS now opens at dist 4 -> Pursuer detects & steps west (8->7)!
        g.handleCommand("W");
        assertTrue(midDoor.isOpen(), "Door unlocked");
        assertTrue(EnemyPathfinder.hasLineOfSight(hallMap, 7, 2, 4, 2), "Open door permits LOS");
        assertTrue(pursuer.isAlerted(), "Pursuer detected player after door opened");
        assertEquals(7, pursuer.getX(), "Pursuer stepped toward player (8 -> 7) on detection turn");

        // Test wall & diagonal corner LOS blocking on separate open room with pillar
        String[] pillarLayout = {
                "###########",
                "#.........#",
                "#....#....#",
                "#.........#",
                "###########"
        };
        Enemy cornerEnemy = new Enemy("c1", 6, 1, "Goblin 1", 12, 5, 5, 1, PursuerBehavior.INSTANCE);
        DungeonMap pillarMap = DungeonMap.createScenarioMap(
                pillarLayout, 9, 3, List.of(), List.of(cornerEnemy), List.of());
        assertFalse(EnemyPathfinder.hasLineOfSight(pillarMap, 6, 1, 4, 3),
                "Diagonal ray grazing pillar corner at (5,2) is blocked (no omniscient corner peeking)");
        assertFalse(EnemyPathfinder.hasLineOfSight(pillarMap, 6, 2, 4, 2),
                "Straight wall pillar at (5,2) blocks LOS");
        assertTrue(EnemyPathfinder.hasLineOfSight(pillarMap, 6, 1, 5, 1),
                "Adjacent clear corridor has LOS");

        // Test distance > 4 does NOT detect, distance == 4 DOES detect, last-seen memory inside leash,
        // and losing target outside leash 6 -> stop in place, NO return home, NO HP heal, NO reward reset!
        String[] leashLayout = {
                "##################",
                "#................#",
                "#.......#........#",
                "#................#",
                "##################"
        };
        Enemy runner = new Enemy("r1", 10, 1, "Goblin 1", 12, 5, 5, 1, PursuerBehavior.INSTANCE);
        DungeonMap leashMap = DungeonMap.createScenarioMap(
                leashLayout, 16, 1, List.of(), List.of(runner), List.of());
        Game lg = Game.createTestScenario(77L, leashMap, 5, 1, Direction.EAST,
                RewardConfig.DEFAULT, TestFixtures.SURGE, EnemyAiConfig.DEFAULT);
        Player lp = lg.getPlayer();

        // Start at x=5, runner at x=10 -> dist 5 > 4 -> does NOT detect!
        lg.handleCommand("A");
        lg.handleCommand("D");
        assertEquals(10, runner.getX(), "Dist 5 (> 4) does NOT trigger detection");
        assertFalse(runner.isAlerted(), "Still IDLE at dist 5");

        // Step east to x=6 -> dist 4 <= 4, LOS clear -> runner detects and moves 10 -> 9!
        lg.handleCommand("W");
        assertEquals(6, lp.getX(), "Player at x=6 (dist 4 from home 10)");
        assertTrue(runner.isAlerted(), "Detected at dist 4");
        assertEquals(9, runner.getX(), "Runner moved 10 -> 9");
        assertEquals(6, runner.getLastSeenX(), "Recorded lastSeen X=6");

        // Wound the runner (HP 12 -> 7) so we can later verify NO HP reset on leash drop!
        runner.takeDamage(5);
        assertEquals(7, runner.getHp(), "Runner wounded to 7/12 HP");

        // Duck south behind wall pillar (8,2) while staying inside home zone (dist from (10,1) <= 6):
        // Player at (6,1) -> D(S), W(6,2), W(6,3), A(E), W(7,3) -> dist from (10,1) is 3+2=5 <= 6, wall at (8,2) blocks LOS!
        runCommands(lg, "D", "W", "W"); // now at (6,3), dist from home (10,1) = 4+2=6 (inside home zone!)
        assertTrue(runner.hasLastSeen(), "Runner remembers last seen while player inside home zone");
        assertTrue(runner.getX() < 9, "Runner moved toward last seen inside home zone (x=" + runner.getX() + ")");

        // Now step outside home zone leash 6: turn W (D), move west to x=5, y=3 -> dist from home (10,1) = 5+2 = 7 > 6!
        runCommands(lg, "D", "W");
        assertEquals(5, lp.getX(), "Player stepped to (5,3), dist 7 > 6 from runner original home (10,1)");
        int stopX = runner.getX();
        int stopY = runner.getY();
        assertFalse(runner.isAlerted(), "Runner lost player outside home zone leash");
        assertFalse(runner.hasLastSeen(), "Last-seen cleared when losing player outside zone");
        assertEquals(EnemyIntent.IDLE, runner.getIntent(), "Runner intent reset to IDLE");
        assertEquals(7, runner.getHp(), "CRITICAL: Losing player does NOT heal or reset enemy HP");
        assertFalse(runner.isRewardGranted(), "Reward state untouched");
        assertTrue(stopX != runner.getHomeX() || stopY != runner.getHomeY(),
                "Runner had moved away from original home (10,1)");

        // Pass 6 more world turns outside zone: runner MUST stay stopped at exact (stopX, stopY), NEVER return home!
        for (int i = 0; i < 6; i++) {
            lg.handleCommand("A");
        }
        assertEquals(stopX, runner.getX(), "Runner stays stopped at exact X (no return home)");
        assertEquals(stopY, runner.getY(), "Runner stays stopped at exact Y (no return home)");
        assertEquals(7, runner.getHp(), "HP remains 7 (no regen/reset)");

        // Verify leash is measured from ORIGINAL spawn (10,1), not from current stopX!
        assertEquals(10, runner.getHomeX(), "Original homeX immutable at 10");
        assertEquals(1, runner.getHomeY(), "Original homeY immutable at 1");
    }

    // =========================================================================
    // 2. Exact Action Turn Costs vs Free/Failed Actions & Threat-Gated LEARN
    // =========================================================================

    private static void verifyActionTurnCostsAndSkillLearningGuard() {
        Game g = TestFixtures.surgeFixture(101L);
        Player p = g.getPlayer();
        assertEquals(0, g.getWorldTurn(), "Starts at worldTurn 0");

        // 0-turn commands: empty, invalid, S (no retreat), wall bump, menus, VIEW
        int cmdBefore = g.getCommandCount();
        runCommands(g, "", "   ", "S", "INVALID", "OPEN", "I", "0", "M", "0", "E", "SKILLS");
        assertEquals(0, g.getWorldTurn(), "Invalid, S, empty, OPEN-none, and menus consume 0 world turns");
        assertTrue(g.getCommandCount() > cmdBefore, "commandCount incremented independently of worldTurn");

        // Wall bump (at (3,21) turn WEST toward (2,21), walk to (2,21), bump (1,21) wall)
        g.handleCommand("A"); // turn WEST -> +1 (turn 1)
        assertEquals(1, g.getWorldTurn(), "A turn consumes 1 world turn");
        g.handleCommand("W"); // move (2,21) -> +1 (turn 2)
        assertEquals(2, g.getWorldTurn(), "W move consumes 1 world turn");
        g.handleCommand("W"); // bump wall at (1,21) -> +0!
        assertEquals(2, g.getWorldTurn(), "Failed wall bump consumes 0 world turns");
        g.handleCommand("D"); // turn NORTH -> +1 (turn 3)
        assertEquals(3, g.getWorldTurn(), "D turn consumes 1 world turn");

        // Equip/unequip, potions (full vs needed), Key inspect
        p.addItem(new Weapon("Iron Sword", 'W', 5));
        p.addItem(new Armor("Leather Armor", 'A', 2));
        p.addItem(new Potion("Healing Potion", '!', 10));
        p.addItem(new ManaPotion("Mana Potion", '?', 4));
        p.addItem(new KeyItem("Copper Key", 'k', "copper", "Copper Door"));

        g.handleCommand("I"); // open inventory -> 0 turns
        assertEquals(3, g.getWorldTurn(), "Opening inventory consumes 0 world turns");
        g.handleCommand("9"); // invalid slot -> 0 turns
        assertEquals(3, g.getWorldTurn(), "Invalid inventory slot consumes 0 world turns");
        g.handleCommand("5"); // inspect key -> 0 turns
        assertEquals(3, g.getWorldTurn(), "Inspecting key consumes 0 world turns");
        g.handleCommand("3"); // HP potion at full HP -> 0 turns
        assertEquals(3, g.getWorldTurn(), "Full-HP potion consumes 0 world turns");
        g.handleCommand("4"); // Mana potion at full Mana -> 0 turns
        assertEquals(3, g.getWorldTurn(), "Full-Mana potion consumes 0 world turns");

        g.handleCommand("1"); // equip sword -> +1 (turn 4)
        assertEquals(4, g.getWorldTurn(), "Equipping weapon consumes 1 world turn");
        g.handleCommand("1"); // unequip sword -> +1 (turn 5)
        assertEquals(5, g.getWorldTurn(), "Unequipping weapon consumes 1 world turn");
        g.handleCommand("2"); // equip armor -> +1 (turn 6)
        assertEquals(6, g.getWorldTurn(), "Equipping armor consumes 1 world turn");
        g.handleCommand("2"); // unequip armor -> +1 (turn 7)
        assertEquals(7, g.getWorldTurn(), "Unequipping armor consumes 1 world turn");

        p.takeDamage(5);
        g.handleCommand("3"); // drink HP potion -> +1 (turn 8)
        assertEquals(8, g.getWorldTurn(), "Using Healing Potion consumes 1 world turn");
        p.spendMana(4);
        g.handleCommand("3"); // Mana potion shifted to slot 3 -> +1 (turn 9)
        assertEquals(9, g.getWorldTurn(), "Using Mana Potion consumes 1 world turn");
        g.handleCommand("0"); // close inventory -> 0 turns
        assertEquals(9, g.getWorldTurn(), "Closing inventory consumes 0 world turns");

        // Skill VIEW (free), LEARN (WP only, 0 turns, blocked under threat!), CAST (1 turn when valid, 0 when failed)
        p.gainExp(10); // Level 2 -> offers Surge
        p.addWishdomPoints(2); // total 3 WP
        int tBeforeView = g.getWorldTurn();
        g.handleCommand("VIEW surge");
        assertEquals(tBeforeView, g.getWorldTurn(), "VIEW skill consumes 0 world turns");
        assertTrue(p.hasViewedSkill(SkillCatalog.SURGE), "VIEW marks Surge viewed");

        // Move adjacent to Goblin 1 (7,6) at (7,7) -> threat blocks LEARN, but VIEW stays free!
        p.setPosition(7, 7);
        assertTrue(g.isInClosePursuitOrAdjacentThreat(), "Adjacent Goblin 1 counts as active threat");
        g.handleCommand("LEARN surge");
        assertFalse(p.hasLearnedSkill(SkillCatalog.SURGE), "LEARN disabled during adjacent threat");
        assertEquals(3, p.getWishdomPoints(), "Blocked LEARN spends 0 WP");
        assertEquals(tBeforeView, g.getWorldTurn(), "Blocked LEARN consumes 0 world turns");

        // Also test threat block under active close pursuit (not adjacent, dist 3, alerted pursuer!)
        p.setPosition(4, 6);
        g.handleCommand("A"); // turn -> Goblin 1 detects and pursues!
        Enemy gob1 = g.getMap().getEnemyById("goblin_1");
        assertTrue(gob1.isAlerted() && EnemyPathfinder.manhattan(gob1.getX(), gob1.getY(), p.getX(), p.getY()) > 1,
                "Goblin 1 is actively pursuing from distance > 1");
        assertTrue(g.isInClosePursuitOrAdjacentThreat(), "Active close pursuit blocks LEARN");
        int turnDuringPursuit = g.getWorldTurn();
        g.handleCommand("LEARN surge");
        assertFalse(p.hasLearnedSkill(SkillCatalog.SURGE), "LEARN disabled during active close pursuit");
        assertEquals(3, p.getWishdomPoints(), "Blocked pursuit LEARN spends 0 WP");
        assertEquals(turnDuringPursuit, g.getWorldTurn(), "Blocked pursuit LEARN consumes 0 world turns");

        // Escape outside Goblin 1's home zone (back to (3,21)) -> next turn Goblin 1 drops pursuit -> LEARN succeeds!
        p.setPosition(3, 21);
        g.handleCommand("D"); // Goblin 1 loses player outside home zone -> stops!
        assertFalse(gob1.isAlerted(), "Goblin 1 stopped pursuing outside zone");
        assertFalse(g.isInClosePursuitOrAdjacentThreat(), "No threat once pursuer stopped");
        int turnBeforeLearn = g.getWorldTurn();
        g.handleCommand("LEARN surge");
        assertTrue(p.hasLearnedSkill(SkillCatalog.SURGE), "LEARN succeeds when out of threat");
        assertEquals(0, p.getWishdomPoints(), "LEARN spent 3 WP");
        assertEquals(turnBeforeLearn, g.getWorldTurn(), "Successful LEARN costs WP only (0 world turns)");

        // CAST Surge consumes 1 world turn; second redundant CAST fails and consumes 0 world turns!
        g.handleCommand("CAST surge");
        assertEquals(turnBeforeLearn + 1, g.getWorldTurn(), "Successful CAST consumes 1 world turn");
        assertEquals(5, p.getPendingAttackBonus(), "Surge active");
        g.handleCommand("CAST surge");
        assertEquals(turnBeforeLearn + 1, g.getWorldTurn(), "Failed redundant CAST consumes 0 world turns");

        // Door unlock: failed without key = 0 turns, succeeded with key = 1 turn
        p.setPosition(10, 7);
        while (p.getDirection() != Direction.EAST) p.turnRight();
        p.consumeKey("copper"); // remove key first
        int turnBeforeLocked = g.getWorldTurn();
        g.handleCommand("W");
        assertEquals(turnBeforeLocked, g.getWorldTurn(), "Locked door without key consumes 0 world turns");
        p.addItem(new KeyItem("Copper Key", 'k', "copper", "Copper Door"));
        g.handleCommand("W");
        assertEquals(turnBeforeLocked + 1, g.getWorldTurn(), "Successful door unlock consumes 1 world turn");
    }

    // =========================================================================
    // 3. Slower Movement (1/2 turns), Windup (>=1 turn), No Move+Strike, No Double Counter
    // =========================================================================

    private static void verifyMovementCadenceWindupAndNoDoubleCounter() {
        String[] laneLayout = {
                "###########",
                "#.........#",
                "###########"
        };
        Enemy gob = new Enemy("g_lane", 6, 1, "Goblin 1", 12, 5, 5, 1, PursuerBehavior.INSTANCE);
        DungeonMap laneMap = DungeonMap.createScenarioMap(
                laneLayout, 9, 1, List.of(), List.of(gob), List.of());
        Game g = Game.createTestScenario(55L, laneMap, 2, 1, Direction.EAST,
                RewardConfig.DEFAULT, TestFixtures.SURGE, EnemyAiConfig.DEFAULT);
        Player p = g.getPlayer();

        // Turn 1: dist 4 -> Goblin moves 6 -> 5 (1st move)
        g.handleCommand("A");
        assertEquals(5, gob.getX(), "Turn 1: Goblin moves 6 -> 5");
        assertEquals(20, p.getHp(), "No strike at distance 3");

        // Turn 2: cooldown -> Goblin MUST NOT move!
        g.handleCommand("D");
        assertEquals(5, gob.getX(), "Turn 2: Cooldown prevents moving every turn");

        // Turn 3: Goblin moves 5 -> 4 (2nd move after 2 turns)
        g.handleCommand("A");
        assertEquals(4, gob.getX(), "Turn 3: Goblin moves 5 -> 4");

        // Turn 4: cooldown -> stays at 4
        g.handleCommand("D");
        assertEquals(4, gob.getX(), "Turn 4: Cooldown holds at 4");

        // Turn 5: Goblin moves 4 -> 3 (NOW ADJACENT to player at (2,1)!)
        // CRITICAL: NO move+strike AND NO move+windup on the same enemy turn!
        g.handleCommand("A");
        assertEquals(3, gob.getX(), "Turn 5: Goblin arrives adjacent at (3,1)");
        assertEquals(20, p.getHp(), "NO move+strike on same turn!");
        assertFalse(gob.isWindingUp(), "NO windup on same turn as moving adjacent");

        // Turn 6: Turn back EAST facing Goblin at (3,1) -> Goblin enters WINDUP (still 0 damage!)
        g.handleCommand("D");
        assertTrue(gob.isWindingUp(), "Turn 6: Adjacent Goblin winds up for 1 turn before striking");
        assertEquals(20, p.getHp(), "Windup turn deals 0 damage");

        // Turn 7: Player attacks (unarmed ATK 2 -> Gob 12 -> 10). Wound-up Goblin strikes ONCE (20 -> 15)!
        // Proves NO double counterattack (old inline counter removed; unified scheduler strikes once!).
        g.handleCommand("W");
        assertEquals(10, gob.getHp(), "Player struck first (12 -> 10)");
        assertEquals(15, p.getHp(), "Goblin struck EXACTLY ONCE for 5 damage (no double counter)");
        assertFalse(gob.isWindingUp(), "Windup reset after strike");

        // Turn 8: Player attacks again (10 -> 8) -> Goblin enters WINDUP (0 damage this turn!)
        g.handleCommand("W");
        assertEquals(8, gob.getHp(), "Goblin HP 10 -> 8");
        assertEquals(15, p.getHp(), "Goblin must wind up again before next strike (0 damage on Turn 8)");
        assertTrue(gob.isWindingUp(), "Goblin winding up again");

        // Step away while Goblin is winding up -> cancels windup and deals 0 damage!
        runCommands(g, "A", "A"); // 2 turns: on 1st A Goblin strikes (15->10); on 2nd A Goblin winds up again!
        assertEquals(10, p.getHp(), "1 strike during 180 turn");
        assertTrue(gob.isWindingUp(), "Wound up before player steps away");
        g.handleCommand("W"); // player moves WEST to (1,1), leaving adjacency!
        assertEquals(1, p.getX(), "Player stepped out of adjacency");
        assertEquals(10, p.getHp(), "Stepping away from windup avoids strike");
        assertFalse(gob.isWindingUp(), "Leaving adjacency cancels enemy windup");

        // Dead target NEVER strikes and NEVER grants rewards twice!
        // After stepping to (1,1), Goblin pursued to (2,1) (adjacent, not yet winding up).
        assertEquals(2, gob.getX(), "Goblin pursued to (2,1) after player stepped to (1,1)");
        while (p.getDirection() != Direction.EAST) p.turnRight();
        gob.takeDamage(gob.getHp() - 5); // leave at 5 HP
        p.addItem(new Weapon("Iron Sword", 'W', 5)); // ATK 7 once equipped
        runCommands(g, "I", "1", "0"); // equipping costs 1 world turn -> Goblin enters WINDUP!
        assertTrue(gob.isWindingUp(), "Goblin at (2,1) is wound up right before lethal strike");
        int hpBeforeKill = p.getHp();
        int expBeforeKill = p.getExp();
        int wpBeforeKill = p.getWishdomPoints();
        g.handleCommand("W"); // lethal 7 dmg vs 5 HP -> kills wound-up Goblin!
        assertFalse(gob.isAlive(), "Goblin killed by player action first");
        assertEquals(hpBeforeKill, p.getHp(), "Dead wound-up enemy NEVER strikes");
        assertEquals(expBeforeKill + 5, p.getExp(), "EXP granted once");
        assertEquals(wpBeforeKill, p.getWishdomPoints(), "Defeating an enemy does not grant WP");
        assertEquals(new Enemy.Reward(0, 0), gob.claimReward(), "Reward cannot be claimed twice");
        g.handleCommand("W"); // walk onto defeated enemy's tile
        assertEquals(2, p.getX(), "Walked onto cleared tile (2,1)");
        assertEquals(expBeforeKill + 5, p.getExp(), "Walking onto dead tile grants no extra EXP");
        assertEquals(wpBeforeKill, p.getWishdomPoints(), "Walking onto dead tile grants no WP");
    }

    // =========================================================================
    // 4. Guards (Goblin 4 Silver & Goblin 6 Iron) Stationary + Telegraph/Strike
    // =========================================================================

    private static void verifyGuardsStationaryAndTelegraph() {
        Game floor1 = TestFixtures.surgeFixture(202L);
        DungeonMap m = floor1.getMap();
        Enemy g4 = m.getEnemyById("goblin_4");
        Enemy g6 = m.getEnemyById("goblin_6");
        assertTrue(g4 != null && g4.isGuard() && g4.getX() == 24 && g4.getY() == 15,
                "Goblin 4 (Silver) is stationary Guard at (24,15)");
        assertTrue(g6 != null && g6.isGuard() && g6.getX() == 28 && g6.getY() == 9,
                "Goblin 6 (Iron) is stationary Guard at (28,9)");
        for (String id : new String[]{"goblin_1", "goblin_2", "goblin_3", "goblin_5"}) {
            Enemy pursuer = m.getEnemyById(id);
            assertTrue(pursuer != null && !pursuer.isGuard(), id + " is a Pursuer");
        }

        // Open room with a stationary Guard: player dances at dist 2..3 for 6 turns -> Guard NEVER moves!
        String[] guardRoom = {
                "#########",
                "#.......#",
                "#.......#",
                "#.......#",
                "#########"
        };
        Enemy guard = new Enemy("guard_1", 5, 2, "Goblin 4", 12, 5, 5, 1, GuardBehavior.INSTANCE);
        DungeonMap guardMap = DungeonMap.createScenarioMap(
                guardRoom, 7, 2, List.of(), List.of(guard), List.of());
        Game g = Game.createTestScenario(303L, guardMap, 2, 2, Direction.EAST,
                RewardConfig.DEFAULT, TestFixtures.SURGE, EnemyAiConfig.DEFAULT);
        Player p = g.getPlayer();

        // At dist 3 -> Guard alerts but NEVER translates!
        g.handleCommand("W"); // move to (3,2) dist 2
        assertTrue(guard.isAlerted(), "Guard alerts on LOS sight");
        assertEquals(5, guard.getX(), "Guard never moves X at dist 2");
        assertEquals(2, guard.getY(), "Guard never moves Y at dist 2");
        for (int i = 0; i < 6; i++) {
            g.handleCommand("A");
        }
        assertEquals(5, guard.getX(), "Guard stationary after 6 turns");
        assertEquals(2, guard.getY(), "Guard stationary Y after 6 turns");
        assertEquals(20, p.getHp(), "Guard does not strike non-adjacent player");

        // Step adjacent to (4,2) -> Guard winds up, still never moves, then strikes on next turn!
        while (p.getDirection() != Direction.EAST) g.handleCommand("D");
        g.handleCommand("W"); // step to (4,2) adjacent to Guard at (5,2)
        assertEquals(5, guard.getX(), "Guard stays at (5,2) when player adjacent");
        assertTrue(guard.isWindingUp(), "Guard telegraphs windup against adjacent threat");
        assertEquals(20, p.getHp(), "No instant strike before windup");
        g.handleCommand("A"); // 1 world turn adjacent -> Guard strikes!
        assertEquals(15, p.getHp(), "Guard strikes adjacent player after windup");
        assertEquals(5, guard.getX(), "Guard stays at post after striking");
        assertFalse(guardMap.tryMoveEnemy(guard, 4, 2, 1, 1), "Map rejects translating a Guard");
    }

    // =========================================================================
    // 5. Collision, Obstruction, No Stacking, Multi-Enemy, Stateless Isolation, Determinism
    // =========================================================================

    private static void verifyCollisionMultiEnemyAndDeterminism() {
        String[] chokeLayout = {
                "###########",
                "#.........#",
                "#####.#####",
                "#.........#",
                "###########"
        };
        // Two pursuers behind narrow choke + chest obstruction + direct map collision checks
        Enemy eA = new Enemy("g_a", 5, 1, "Goblin 1", 12, 5, 5, 1, PursuerBehavior.INSTANCE);
        Enemy eB = new Enemy("g_b", 6, 1, "Goblin 2", 12, 5, 5, 1, PursuerBehavior.INSTANCE);
        Chest blockerChest = new Chest("c_block", 4, 3, ChestType.STATUS);
        DungeonMap map1 = DungeonMap.createScenarioMap(
                chokeLayout, 9, 3, List.of(), List.of(eA, eB), List.of(blockerChest));

        // Map-owned collision invariants
        assertFalse(map1.tryMoveEnemy(eA, 6, 1, 5, 3), "Cannot stack onto another living enemy");
        assertFalse(map1.tryMoveEnemy(eA, 5, 0, 5, 3), "Cannot walk into wall");
        assertFalse(map1.tryMoveEnemy(eA, 5, 3, 5, 3), "Cannot teleport > 1 cell");
        assertFalse(map1.isTileWalkableForEnemy(4, 3, eA, 2, 3), "Cannot walk onto chest tile");
        assertFalse(map1.isTileWalkableForEnemy(5, 3, eA, 5, 3), "Cannot walk onto player tile");

        // Run identical multi-enemy scenario twice with fixed seed -> 100% deterministic!
        List<String> trace1 = runMultiEnemyTrace(909L);
        List<String> trace2 = runMultiEnemyTrace(909L);
        assertEquals(trace1, trace2, "Multi-enemy AI, movement, windup, and strikes are 100% deterministic");

        // Verify stateless strategy isolation: 2 Pursuers sharing PursuerBehavior.INSTANCE keep separate state
        String[] splitLayout = {
                "###############",
                "#......#......#",
                "#......#......#",
                "###############"
        };
        Enemy leftGob = new Enemy("left", 3, 1, "Goblin 1", 12, 5, 5, 1, PursuerBehavior.INSTANCE);
        Enemy rightGob = new Enemy("right", 11, 1, "Goblin 2", 12, 5, 5, 1, PursuerBehavior.INSTANCE);
        DungeonMap splitMap = DungeonMap.createScenarioMap(
                splitLayout, 13, 2, List.of(), List.of(leftGob, rightGob), List.of());
        Game sg = Game.createTestScenario(111L, splitMap, 5, 1, Direction.WEST,
                RewardConfig.DEFAULT, TestFixtures.SURGE, EnemyAiConfig.DEFAULT);
        sg.handleCommand("A"); // leftGob sees player at (5,1) and moves 3->4; rightGob behind wall stays IDLE!
        assertTrue(leftGob.isAlerted() && leftGob.getX() == 4, "Left pursuer alerted and moved");
        assertFalse(rightGob.isAlerted() || rightGob.hasLastSeen(), "Right pursuer kept completely isolated state");
        assertEquals(11, rightGob.getX(), "Right pursuer did not inherit left pursuer's target or timer");
    }

    private static List<String> runMultiEnemyTrace(long seed) {
        String[] roomLayout = {
                "###########",
                "#.........#",
                "#.........#",
                "#.........#",
                "###########"
        };
        Enemy g1 = new Enemy("m1", 5, 1, "Goblin 1", 12, 5, 5, 1, PursuerBehavior.INSTANCE);
        Enemy g2 = new Enemy("m2", 7, 2, "Goblin 2", 12, 5, 5, 1, PursuerBehavior.INSTANCE);
        Enemy g3 = new Enemy("m3", 5, 3, "Goblin 3", 12, 5, 5, 1, PursuerBehavior.INSTANCE);
        DungeonMap m = DungeonMap.createScenarioMap(
                roomLayout, 9, 2, List.of(), List.of(g1, g2, g3), List.of());
        Game g = Game.createTestScenario(seed, m, 5, 2, Direction.EAST,
                RewardConfig.DEFAULT, TestFixtures.SURGE, EnemyAiConfig.DEFAULT);
        List<String> trace = new ArrayList<>();
        String[] cmds = {"A", "D", "A", "D", "A"};
        for (String cmd : cmds) {
            g.handleCommand(cmd);
            // Verify zero stacking across all living enemies AND player every single turn!
            Player p = g.getPlayer();
            for (int i = 0; i < m.getEnemies().size(); i++) {
                Enemy a = m.getEnemies().get(i);
                if (!a.isAlive()) continue;
                assertFalse(a.getX() == p.getX() && a.getY() == p.getY(), "Enemy never enters player tile");
                for (int j = i + 1; j < m.getEnemies().size(); j++) {
                    Enemy b = m.getEnemies().get(j);
                    if (!b.isAlive()) continue;
                    assertFalse(a.getX() == b.getX() && a.getY() == b.getY(), "Enemies never stack on same tile");
                }
            }
            trace.add(g.getWorldTurn() + ":" + p.getHp() + ":" + g.getMode() + ":"
                    + g1.getX() + "," + g1.getY() + "," + g1.getIntent() + "|"
                    + g2.getX() + "," + g2.getY() + "," + g2.getIntent() + "|"
                    + g3.getX() + "," + g3.getY() + "," + g3.getIntent() + "|"
                    + g.getLastTurnEvents().size());
        }
        // On turn 1 (A): g1 (adjacent north) and g3 (adjacent south) both wind up; g2 moves (7,2)->(6,2)!
        // On turn 2 (D): g1 AND g3 BOTH strike player in same world turn (-10 HP total)!
        assertTrue(g.getPlayer().getHp() <= 10, "Multiple adjacent enemies both struck in unified enemy phase");
        return trace;
    }

    // =========================================================================
    // 6. Level-Up Committed Enemy Phase, Death Clears Rewards, Chest Deferral
    // =========================================================================

    private static void verifyLevelUpEnemyPhaseDeathAndChestDeferral() {
        // Test A: Paid attack kills Goblin A (triggers Level 2!) while wound-up Goblin B is adjacent.
        // Goblin B MUST still strike during the committed enemy phase BEFORE GameMode.REWARD opens!
        String[] arena = {
                "#######",
                "#.....#",
                "#.....#",
                "#.....#",
                "#######"
        };
        Enemy gobA = new Enemy("lv_a", 3, 1, "Goblin 1", 2, 5, 10, 1, GuardBehavior.INSTANCE);
        Enemy gobB = new Enemy("lv_b", 4, 2, "Goblin 2", 12, 5, 5, 1, GuardBehavior.INSTANCE);
        DungeonMap mapA = DungeonMap.createScenarioMap(
                arena, 5, 3, List.of(), List.of(gobA, gobB), List.of());
        Game gA = Game.createTestScenario(501L, mapA, 3, 2, Direction.NORTH,
                RewardConfig.DEFAULT, TestFixtures.SURGE, EnemyAiConfig.DEFAULT);

        // Turn 1 (turn D then A? No, just equip/turn so gobB is wound up while player faces NORTH at gobA):
        gA.getPlayer().addItem(new Weapon("Iron Sword", 'W', 5));
        runCommands(gA, "I", "1", "0"); // equipping sword takes 1 world turn -> both gobA & gobB enter WINDUP!
        assertTrue(gobB.isWindingUp(), "Goblin B is wound up before player's killing blow on Goblin A");
        assertEquals(20, gA.getPlayer().getHp(), "Player at 20 HP before killing blow");

        // Now player presses W facing NORTH: kills Goblin A (+10 EXP -> Level 2!),
        // committed enemy phase STILL runs -> Goblin B strikes (20 -> 15 HP), THEN REWARD opens!
        ActionOutcome killOutcome = ActionOutcome.execute(gA, "W");
        assertFalse(gobA.isAlive(), "Goblin A defeated");
        assertEquals(2, gA.getPlayer().getLevel(), "Player reached Level 2");
        assertEquals(15, gA.getPlayer().getHp(),
                "CRITICAL: Goblin B MUST strike during committed enemy phase before Level 2 REWARD opens!");
        assertEquals(5, killOutcome.totalEnemyDamageTaken, "Outcome recorded Goblin B's strike");
        assertEquals(GameMode.REWARD, gA.getMode(), "Level 2 REWARD opened AFTER enemy phase finished");
        assertTrue(gA.hasPendingRewards(), "Level 2 reward pending");

        // Confirming a Level-up reward consumes 0 world turns and runs 0 additional enemy actions!
        int turnBeforeLevelClaim = gA.getWorldTurn();
        runCommands(gA, "1", "2", "3", "1", "ENTER");
        assertEquals(turnBeforeLevelClaim, gA.getWorldTurn(), "Level-up reward claim adds 0 world turns");
        assertTrue(gA.getLastTurnEvents().isEmpty(), "Level-up reward claim triggers 0 extra enemy actions");
        assertEquals(GameMode.EXPLORE, gA.getMode(), "Returned to EXPLORE after level reward");

        // Test B: Same scenario, except player has 4 HP -> Goblin B's committed strike kills player!
        // Reward queue MUST be cleared and GameMode MUST become GAME_OVER (never REWARD)!
        Enemy gobA2 = new Enemy("lv_a2", 3, 1, "Goblin 1", 2, 5, 10, 1, GuardBehavior.INSTANCE);
        Enemy gobB2 = new Enemy("lv_b2", 4, 2, "Goblin 2", 12, 5, 5, 1, GuardBehavior.INSTANCE);
        DungeonMap mapB = DungeonMap.createScenarioMap(
                arena, 5, 3, List.of(), List.of(gobA2, gobB2), List.of());
        Game gB = Game.createTestScenario(502L, mapB, 3, 2, Direction.NORTH,
                RewardConfig.DEFAULT, TestFixtures.SURGE, EnemyAiConfig.DEFAULT);
        gB.getPlayer().addItem(new Weapon("Iron Sword", 'W', 5));
        runCommands(gB, "I", "1", "0"); // gobB2 enters WINDUP
        gB.getPlayer().takeDamage(16); // player at 4 HP
        assertEquals(4, gB.getPlayer().getHp(), "Player at 4 HP before lethal kill+enemy phase");

        gB.handleCommand("W"); // kills gobA2 (Level 2), then gobB2 strikes for 5 -> player HP 0!
        assertFalse(gobA2.isAlive(), "Goblin A2 killed");
        assertEquals(0, gB.getPlayer().getHp(), "Goblin B2 killed player during committed enemy phase");
        assertEquals(GameMode.GAME_OVER, gB.getMode(), "Death during committed enemy phase enters GAME_OVER");
        assertFalse(gB.hasPendingRewards(), "CRITICAL: Death in enemy phase clears queued level rewards!");
        assertEquals(0, gB.getPendingRewardCount(), "Pending reward count is 0 after death");

        // Test C: Chest-open pays 1 world turn, freezes during reveal/select, then finishes ONLY that
        // already-paid enemy phase ONCE upon claiming the chest card (never adding another turn!).
        Enemy chestGob = new Enemy("cg1", 3, 1, "Goblin 1", 12, 5, 5, 1, GuardBehavior.INSTANCE);
        Chest nearChest = new Chest("chest_test", 4, 2, ChestType.EQUIPMENT);
        DungeonMap mapC = DungeonMap.createScenarioMap(
                arena, 5, 3, List.of(), List.of(chestGob), List.of(nearChest));
        Game gC = Game.createTestScenario(503L, mapC, 3, 2, Direction.EAST,
                RewardConfig.DEFAULT, TestFixtures.SURGE, EnemyAiConfig.DEFAULT);
        // Prime chestGob into WINDUP via 1 turn before opening chest:
        gC.getPlayer().addItem(new Weapon("Iron Sword", 'W', 5));
        runCommands(gC, "I", "1", "0"); // worldTurn = 1, chestGob is now WINDING UP!
        assertTrue(chestGob.isWindingUp(), "Adjacent enemy is wound up before chest open");
        assertEquals(1, gC.getWorldTurn(), "worldTurn = 1 before opening chest");

        // Open chest with W: pays worldTurn 1 -> 2, enters REWARD, enemy MUST NOT strike yet!
        gC.handleCommand("W");
        assertEquals(2, gC.getWorldTurn(), "Opening chest pays 1 world turn (1 -> 2)");
        assertEquals(GameMode.REWARD, gC.getMode(), "Chest opened into REWARD");
        assertTrue(gC.isPendingDeferredChestEnemyPhase(), "Chest enemy phase deferred until choice claimed");
        assertEquals(20, gC.getPlayer().getHp(), "Enemy has NOT struck while chest cards are hidden");
        assertTrue(gC.getLastTurnEvents().isEmpty(), "No enemy events fired before chest choice");

        // Reveal 1, 2, 3 & Select 1 -> turn & enemy remain completely frozen!
        runCommands(gC, "1", "2", "3", "1");
        assertEquals(2, gC.getWorldTurn(), "Reveal/select freeze worldTurn at 2");
        assertEquals(20, gC.getPlayer().getHp(), "Reveal/select freeze enemy strikes");

        // Confirm chest choice -> claims item AND finishes the already-paid enemy phase ONCE!
        ActionOutcome claimOutcome = ActionOutcome.execute(gC, "CONFIRM");
        assertEquals(2, gC.getWorldTurn(), "CRITICAL: Chest claim does NOT add a second world turn (stays 2!)");
        assertFalse(gC.isPendingDeferredChestEnemyPhase(), "Deferred chest enemy phase consumed once");
        assertEquals(15, gC.getPlayer().getHp(), "Deferred enemy phase ran ONCE after chest claim (20 -> 15 HP)");
        assertEquals(1, claimOutcome.enemyEvents.size(), "Exactly 1 enemy action occurred after chest claim");
        assertEquals(EnemyTurnEvent.Kind.STRUCK_PLAYER, claimOutcome.enemyEvents.get(0).kind(),
                "Enemy struck once after chest reward resolved");
        assertEquals(GameMode.EXPLORE, gC.getMode(), "Returned to EXPLORE after chest claim & enemy phase");
    }

    // =========================================================================
    // 7. Native Swing UI Integration, Interpolation, Freeze Guards & PNG Exports
    // =========================================================================

    private static void verifySwingIntegrationAndExportPreviews(Path outDir) throws Exception {
        // 7A. Smooth fractional multi-enemy interpolation, zero duplicate sprites, Timer/Focus/Menu freeze
        String[] chaseHall = {
                "###########",
                "#.........#",
                "#.........#",
                "#.........#",
                "###########"
        };
        Enemy pursuer = new Enemy("vis_p1", 6, 2, "Goblin 1", 12, 5, 5, 1, PursuerBehavior.INSTANCE);
        DungeonMap chaseMap = DungeonMap.createScenarioMap(
                chaseHall, 9, 2, List.of(), List.of(pursuer), List.of());
        Game chaseGame = Game.createTestScenario(701L, chaseMap, 2, 2, Direction.EAST,
                RewardConfig.DEFAULT, TestFixtures.SURGE, EnemyAiConfig.DEFAULT);
        GamePanel chasePanel = new GamePanel(new GameController(chaseGame));
        GameController chaseCtrl = chasePanel.getController();
        GameAnimator chaseAnim = chaseCtrl.getAnimator();
        Presentation chasePres = chaseCtrl.getPresentation();

        // Idle Timer ticks, focus loss, and opening/closing menus must NEVER advance worldTurn!
        for (int i = 0; i < 30; i++) {
            chasePanel.advanceSimulation(0.05);
        }
        chaseCtrl.clearHeldKeys();
        tapKey(chasePanel, KeyEvent.VK_I);
        tapKey(chasePanel, KeyEvent.VK_ESCAPE);
        tapKey(chasePanel, KeyEvent.VK_M);
        tapKey(chasePanel, KeyEvent.VK_ESCAPE);
        tapKey(chasePanel, KeyEvent.VK_E);
        tapKey(chasePanel, KeyEvent.VK_ESCAPE);
        tapKey(chasePanel, KeyEvent.VK_F3);
        tapKey(chasePanel, KeyEvent.VK_ESCAPE);
        tapKey(chasePanel, KeyEvent.VK_ESCAPE); // Pause
        tapKey(chasePanel, KeyEvent.VK_ESCAPE);
        assertEquals(0, chaseGame.getWorldTurn(), "Timer ticks, focus loss, and menus consume 0 world turns");
        assertEquals(6, pursuer.getX(), "Pursuer did not move during idle ticks or menus");

        // Step forward (2,2 -> 3,2): dist 3 -> pursuer moves (6,2 -> 5,2)!
        // Verify animator plays MOVE_STEP (pursuer anchored at x=6.0) then ENEMY_STEP (smoothly glides 6.0 -> 5.0)!
        fireKeyPress(chasePanel, KeyEvent.VK_W);
        fireKeyRelease(chasePanel, KeyEvent.VK_W);
        assertEquals(GameAnimator.Phase.MOVE_STEP, chaseAnim.getPhase(), "Player MOVE_STEP plays first");
        Presentation.EnemyVisual preStepVis = chasePres.enemyVisuals.get("vis_p1");
        assertTrue(preStepVis != null && Math.abs(preStepVis.x - 6.0) < 0.01,
                "Moving enemy stays anchored at pre-turn tile (6.0) by stable ID during player step");

        // Advance into ENEMY_STEP and check smooth fractional interpolation!
        advanceUntilPhase(chasePanel, GameAnimator.Phase.ENEMY_STEP, 30);
        chasePanel.advanceSimulation(GameAnimator.ENEMY_STEP_DURATION * 0.5);
        Presentation.EnemyVisual midStepVis = chasePres.enemyVisuals.get("vis_p1");
        assertTrue(midStepVis != null && midStepVis.x < 5.95 && midStepVis.x > 5.05,
                "Enemy glides smoothly at fractional coordinate during ENEMY_STEP (x="
                        + (midStepVis != null ? midStepVis.x : -1) + ")");

        // Export 01-pursuer-chase-1440.png (mid-chase pursuer in corridor)
        writePreview(chasePanel, outDir.resolve("01-pursuer-chase-1440.png"), 1440, 900);

        // Busy animation lock suppresses extra keys without sneaking turns
        int turnWhileAnimating = chaseGame.getWorldTurn();
        fireKeyPress(chasePanel, KeyEvent.VK_W);
        fireKeyRelease(chasePanel, KeyEvent.VK_W);
        assertEquals(turnWhileAnimating, chaseGame.getWorldTurn(), "Animation lock blocks sneaking extra turns");

        chasePanel.completeAnimations();
        assertTrue(chasePres.enemyVisuals.isEmpty(), "Transient enemy visuals cleared cleanly after ENEMY_STEP");
        assertEquals(5, pursuer.getX(), "Core pursuer at (5,2)");

        // Step to (4,2) adjacent to pursuer at (5,2) -> pursuer enters WINDUP!
        tapKey(chasePanel, KeyEvent.VK_W);
        assertEquals(4, chaseGame.getPlayer().getX(), "Player adjacent to pursuer at (4,2)");
        assertTrue(pursuer.isWindingUp(), "Pursuer entered WINDUP telegraph");
        assertTrue(chaseCtrl.getFrontContextHint() != null
                && chaseCtrl.getFrontContextHint().title.contains("WINDING UP"),
                "Context hint displays WINDING UP warning");

        // Export 02-enemy-windup-telegraph at 1440x900 and 1024x720 (raised cleaver + ! WINDING UP badge!)
        BufferedImage windup1440 = writePreview(chasePanel, outDir.resolve("02-enemy-windup-telegraph-1440.png"), 1440, 900);
        writePreview(chasePanel, outDir.resolve("02-enemy-windup-telegraph-1024.png"), 1024, 720);
        assertTrue(countDistinctColors(windup1440) > 14, "Windup scene renders cleanly");

        // Verify Skill overlay disables Unlock button under threat ("Threat nearby") while VIEW stays free!
        chaseGame.getPlayer().gainExp(10); // Level 2 -> offers Surge (note: direct gainExp enters REWARD, claim it)
        chaseCtrl.completeAnimations();
        if (chaseCtrl.getOverlay() == OverlayMode.REWARD) {
            tapKey(chasePanel, KeyEvent.VK_1);
            tapKey(chasePanel, KeyEvent.VK_2);
            tapKey(chasePanel, KeyEvent.VK_3);
            tapKey(chasePanel, KeyEvent.VK_1);
            tapKey(chasePanel, KeyEvent.VK_ENTER);
        }
        chaseGame.getPlayer().addWishdomPoints(3);
        tapKey(chasePanel, KeyEvent.VK_E);
        chaseCtrl.selectSkill("surge");
        assertTrue(chaseGame.getPlayer().hasViewedSkill(SkillCatalog.SURGE), "Skill VIEW remains free under threat");
        List<OverlayRenderer.HitRegion> skillHits = collectOverlayHits(chaseCtrl, 1440, 900);
        boolean hasUnlockActionButton = false;
        for (OverlayRenderer.HitRegion hit : skillHits) {
            if (hit.bounds.getCenterX() > 720 && hit.bounds.y > 450 && hit.bounds.width > 180) {
                hasUnlockActionButton = true;
            }
        }
        assertFalse(hasUnlockActionButton, "Skill Unlock button disabled while under active threat");
        tapKey(chasePanel, KeyEvent.VK_ESCAPE);

        // 7B. Export 03-guard-stationary-post-1440.png (Floor 1 Goblin 4 [Guard] behind unlocked Silver Door!)
        Game guardPreviewGame = TestFixtures.surgeFixture(702L);
        guardPreviewGame.getPlayer().addItem(new Weapon("Iron Sword", 'W', 5));
        guardPreviewGame.getPlayer().equipWeapon((Weapon) guardPreviewGame.getPlayer().getInventory().get(0));
        guardPreviewGame.getMap().getDoorAt(23, 15).unlock();
        guardPreviewGame.getPlayer().setPosition(22, 15);
        while (guardPreviewGame.getPlayer().getDirection() != Direction.EAST) {
            guardPreviewGame.getPlayer().turnRight();
        }
        guardPreviewGame.getMap().updateDiscovery(22, 15, Direction.EAST);
        GamePanel guardPanel = new GamePanel(new GameController(guardPreviewGame));
        writePreview(guardPanel, outDir.resolve("03-guard-stationary-post-1440.png"), 1440, 900);

        // 7C. Multi-enemy Swing strike sequence + delayed overlay + export 04-multi-enemy-turn-1440.png
        String[] multiRoom = {
                "###########",
                "#.........#",
                "#.........#",
                "#.........#",
                "#.........#",
                "###########"
        };
        Enemy m1 = new Enemy("me_1", 5, 2, "Goblin 1", 12, 5, 5, 1, PursuerBehavior.INSTANCE);
        Enemy m2 = new Enemy("me_2", 6, 3, "Goblin 2", 12, 5, 5, 1, PursuerBehavior.INSTANCE);
        DungeonMap multiMap = DungeonMap.createScenarioMap(
                multiRoom, 9, 2, List.of(), List.of(m1, m2), List.of());
        Game multiGame = Game.createTestScenario(703L, multiMap, 3, 2, Direction.EAST,
                RewardConfig.DEFAULT, TestFixtures.SURGE, EnemyAiConfig.DEFAULT);
        GamePanel multiPanel = new GamePanel(new GameController(multiGame));
        // Step forward (3,2 -> 4,2): m1 (5,2) winds up adjacent, m2 (6,3) steps (6,3 -> 6,2 or 5,3)!
        fireKeyPress(multiPanel, KeyEvent.VK_W);
        fireKeyRelease(multiPanel, KeyEvent.VK_W);
        advanceUntilPhase(multiPanel, GameAnimator.Phase.ENEMY_STEP, 30);
        multiPanel.advanceSimulation(GameAnimator.ENEMY_STEP_DURATION * 0.5);
        writePreview(multiPanel, outDir.resolve("04-multi-enemy-turn-1440.png"), 1440, 900);
        multiPanel.completeAnimations();

        // 7D. Chest reward claim in Swing closes Reward overlay BEFORE playing post-chest enemy animation!
        String[] chestArena = {
                "#######",
                "#.....#",
                "#.....#",
                "#.....#",
                "#######"
        };
        Enemy cg = new Enemy("sw_cg", 3, 1, "Goblin 1", 12, 5, 5, 1, GuardBehavior.INSTANCE);
        Chest ch = new Chest("sw_ch", 4, 2, ChestType.STATUS);
        DungeonMap chMap = DungeonMap.createScenarioMap(
                chestArena, 5, 3, List.of(), List.of(cg), List.of(ch));
        Game chGame = Game.createTestScenario(704L, chMap, 3, 2, Direction.EAST,
                RewardConfig.DEFAULT, TestFixtures.SURGE, EnemyAiConfig.DEFAULT);
        GamePanel chPanel = new GamePanel(new GameController(chGame));
        GameController chCtrl = chPanel.getController();
        // Prime guard windup via equip turn
        chGame.getPlayer().addItem(new Weapon("Iron Sword", 'W', 5));
        tapKey(chPanel, KeyEvent.VK_I);
        tapKey(chPanel, KeyEvent.VK_ENTER);
        tapKey(chPanel, KeyEvent.VK_ESCAPE);
        assertTrue(cg.isWindingUp(), "Guard wound up before Swing chest open");

        tapKey(chPanel, KeyEvent.VK_W); // open chest -> burst finishes -> REWARD overlay opens
        assertEquals(OverlayMode.REWARD, chCtrl.getOverlay(), "Chest opened REWARD overlay");
        assertEquals(20, chGame.getPlayer().getHp(), "Guard waited during chest reward");
        tapKey(chPanel, KeyEvent.VK_1);
        tapKey(chPanel, KeyEvent.VK_2);
        tapKey(chPanel, KeyEvent.VK_3);
        tapKey(chPanel, KeyEvent.VK_1);

        // Confirm chest choice -> REWARD overlay closes IMMEDIATELY while Guard's strike animates!
        fireKeyPress(chPanel, KeyEvent.VK_ENTER);
        fireKeyRelease(chPanel, KeyEvent.VK_ENTER);
        assertEquals(OverlayMode.NONE, chCtrl.getOverlay(), "Reward overlay closed so post-chest enemy lunge plays visibly");
        assertEquals(GameAnimator.Phase.COMBAT_ENEMY_LUNGE, chCtrl.getAnimator().getPhase(),
                "Post-chest deferred enemy strike animates cleanly");
        chPanel.completeAnimations();
        assertEquals(GameAnimator.Phase.IDLE, chCtrl.getAnimator().getPhase(), "Post-chest animation finished");

        // 7E. Restart resets worldTurn, AI state, and enemy positions cleanly
        GamePanel resetPanel = new GamePanel(new GameController(TestFixtures.surgeFixture(705L)));
        tapKey(resetPanel, KeyEvent.VK_D);
        tapKey(resetPanel, KeyEvent.VK_A);
        assertEquals(2, resetPanel.getGame().getWorldTurn(), "Advanced 2 world turns before restart");
        resetPanel.getController().restartGame();
        assertEquals(0, resetPanel.getGame().getWorldTurn(), "Restart resets worldTurn to 0");
        assertEquals(7, resetPanel.getGame().getMap().getEnemyById("goblin_1").getX(), "Restart restores Goblin 1 spawn");
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private static void runCommands(Game g, String... cmds) {
        for (String c : cmds) {
            g.handleCommand(c);
        }
    }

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

    private static void advanceUntilPhase(GamePanel panel, GameAnimator.Phase target, int maxSteps) {
        GameAnimator anim = panel.getController().getAnimator();
        for (int i = 0; i < maxSteps && anim.getPhase() != target; i++) {
            panel.advanceSimulation(0.03);
        }
        assertEquals(target, anim.getPhase(), "Expected animator to reach phase " + target);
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

    private static BufferedImage writePreview(GamePanel panel, Path outFile, int w, int h) throws Exception {
        panel.setSize(w, h);
        panel.doLayout();
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        try {
            panel.printAll(g2);
        } finally {
            g2.dispose();
        }
        ImageIO.write(img, "png", outFile.toFile());
        assertTrue(Files.exists(outFile) && Files.size(outFile) > 512, "Exported preview PNG: " + outFile.getFileName());
        return img;
    }

    private static int countDistinctColors(BufferedImage img) {
        java.util.HashSet<Integer> colors = new java.util.HashSet<>();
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

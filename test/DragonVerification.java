package dungeon;

import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyTurnEvent;
import dungeon.game.Game;
import dungeon.game.GameMode;
import dungeon.game.Player;
import dungeon.game.PlayerTestAccess;
import dungeon.item.Bomb;
import dungeon.review.ReviewScenarios;
import dungeon.reward.RewardConfig;
import dungeon.reward.RewardRarity;
import dungeon.skill.SkillCatalog;
import dungeon.swing.ActionOutcome;
import dungeon.swing.GameAnimator;
import dungeon.swing.SwingMain;
import dungeon.swing.render.Presentation;
import dungeon.world.Direction;
import dungeon.world.DungeonMap;
import dungeon.world.ProceduralDungeonGenerator;
import dungeon.world.RunFloorFactory;

import java.util.function.BiPredicate;

public final class DragonVerification {
    private static int checks;

    public static void main(String[] args) {
        bossRotation();
        approachCadence();
        breathAndBurn();
        dodgeLockedTarget();
        counterAfterMissedBreath();
        backstepEvadesBreath();
        retreatOnDamage();
        retreatDirectionAndWalls();
        rootedHitCounts();
        pinningShotStopsRetreat();
        retreatBeforeQueuedBreath();
        fatalHazards();
        victoryAndReset();
        System.out.println("DragonVerification: " + checks + " checks passed.");
    }

    private static void bossRotation() {
        RunFloorFactory floors = new RunFloorFactory(new ProceduralDungeonGenerator());
        check(!floors.createFloor(42, 4, RewardConfig.DEFAULT).isBossArena(), "Floor 4 is an ordinary floor");
        check(!floors.createFloor(42, 6, RewardConfig.DEFAULT).isBossArena(), "Floor 6 is an ordinary floor");
        boolean startsWithDragon = false;
        boolean startsWithWarden = false;
        for (long seed = 0; seed < 16; seed++) {
            DungeonMap first = floors.createFloor(seed, 5, RewardConfig.DEFAULT);
            boolean dragonFirst = first.getDragon() != null;
            startsWithDragon |= dragonFirst;
            startsWithWarden |= !dragonFirst;
            assertBoss(first, 5, dragonFirst);
            assertBoss(floors.createFloor(seed, 10, RewardConfig.DEFAULT), 10, !dragonFirst);
            DungeonMap groveBoss = floors.createFloor(seed, 15, RewardConfig.DEFAULT);
            check(groveBoss.getTreantArena() != null && groveBoss.isStairsSealed(), "Floor 15 is Hollow Treant's arena");
            assertBoss(floors.createFloor(seed, 20, RewardConfig.DEFAULT), 20, !dragonFirst);
            assertBoss(floors.createFloor(seed, 5, RewardConfig.DEFAULT), 5, dragonFirst);
        }
        check(startsWithDragon && startsWithWarden, "Different seeds can choose either opening boss");
        check(ReviewScenarios.createScenario(ReviewScenarios.DRAGON_ARENA, 42L).getMap().getDragon() != null
                && ReviewScenarios.createScenario(ReviewScenarios.WARDEN_ARENA, 42L).getMap().getWarden() != null,
                "Explicit review scenarios keep their encounter with an overridden seed");
    }

    private static void assertBoss(DungeonMap map, int floor, boolean dragon) {
        check(map.getFloorNumber() == floor && map.isBossArena() && map.isStairsSealed(),
                "Floor " + floor + " is a sealed boss arena");
        Enemy chosen = dragon ? map.getDragon() : map.getWarden();
        check(chosen != null && map.getBoss() == chosen && map.getEnemies().size() == 1,
                "Floor " + floor + " contains the correct alternating boss");
        int base = dragon ? 50 : 48;
        int expected = base + base * (floor / 5 - 1) / 5;
        check(chosen.getHp() == expected, "Returning bosses gain 20% of base HP per five floors");
    }

    private static void approachCadence() {
        Game game = trial();
        DungeonMap map = game.getMap();
        Enemy dragon = map.getDragon();
        PlayerTestAccess.relocate(game.getPlayer(), 8, 11, Direction.NORTH);
        game.handleCommand("D");
        check(dragon.getX() == 8 && dragon.getY() == 5, "Dragon advances one tile when out of range");
        game.handleCommand("D");
        check(dragon.getY() == 5 && game.getLastTurnEvents().isEmpty(), "Dragon pauses after advancing");
        game.handleCommand("D");
        check(dragon.getY() == 6 && !map.isDragonWarning(8, 11), "Dragon advances again without attacking in the same turn");
        game.handleCommand("D");
        check(map.isDragonWarning(8, 11), "Dragon warns when the player is five tiles away");
    }

    private static void breathAndBurn() {
        Game game = trial();
        DungeonMap map = game.getMap();
        Player player = game.getPlayer();
        Enemy dragon = map.getDragon();
        int x = player.getX();
        int y = player.getY();
        int hp = player.getHp();
        int defense = player.getDefense();
        check(defense > 0 && defense < 8, "The trial's armor can partially mitigate breath");

        game.handleCommand("D");
        check(game.getLastTurnEvents().getFirst().kind() == EnemyTurnEvent.Kind.DRAGON_WARN,
                "Dragon signals one paid turn before dealing damage");
        check(player.getHp() == hp && player.getBurnTurns() == 0, "Warning does not deal damage or Burn");
        assertCross(map::isDragonWarning, x, y, "Warning");
        check(!map.isLava(x, y), "Warning does not create lava yet");
        game.handleCommand("M");
        game.handleCommand("M");
        check(game.getWorldTurn() == 1 && map.isDragonWarning(x, y), "Browsing the map does not advance the warning");

        int dragonY = dragon.getY();
        ActionOutcome breath = ActionOutcome.execute(game, "D");
        check(breath.enemyPhaseHadCombat && !breath.enemyPhaseHadMovement
                && breath.enemyEvents.getFirst().kind() == EnemyTurnEvent.Kind.DRAGON_BREATH,
                "Breath reports damage without moving the Dragon");
        check(breath.totalEnemyDamageTaken == 8 - defense && player.getHp() == hp - (8 - defense),
                "Armor mitigates the eight-point hit, with no immediate damage from Burn or fresh lava");
        check(dragon.getX() == x && dragon.getY() == dragonY, "Dragon stays in its original tile after breathing");
        check(player.getBurnTurns() == 5 && !map.isDragonWarning(x, y), "Breath applies five turns of Burn and clears the warning");
        assertCross(map::isLava, x, y, "Lava");
        assertBreathAnimation(game, breath);

        // Keep the live boss out of range while measuring status and terrain damage independently.
        dragon.setPosition(1, 1);
        hp = player.getHp();
        game.handleCommand("I");
        game.handleCommand("0");
        game.handleCommand("E");
        check(game.getWorldTurn() == 2 && player.getHp() == hp && player.getBurnTurns() == 5,
                "Reading Inventory and Skill costs no Burn turns");
        for (int i = 1; i <= 5; i++) {
            ActionOutcome tick = ActionOutcome.execute(game, "D");
            check(tick.burnDamageTaken == 1 && player.getHp() == hp - i && player.getBurnTurns() == 5 - i,
                    "Burn removes one HP through armor per paid turn, including turn " + i);
        }
        game.handleCommand("D");
        check(player.getHp() == hp - 5 && map.isLava(x, y), "Burn expires while old lava stays and standing on it adds no damage");

        PlayerTestAccess.relocate(player, x, y + 2, Direction.NORTH);
        ActionOutcome entry = ActionOutcome.execute(game, "W");
        check(entry.type == ActionOutcome.Type.MOVED && entry.lavaDamageTaken == 2
                && player.getY() == y + 1 && player.getHp() == hp - 7,
                "Entering a lava tile removes two HP through armor");
        game.handleCommand("D");
        check(player.getHp() == hp - 7, "Turning in place on lava does not deal entry damage again");
    }

    private static void dodgeLockedTarget() {
        Game game = trial();
        Player player = game.getPlayer();
        int hp = player.getHp();
        int x = player.getX();
        int y = player.getY();
        game.handleCommand("D");
        ActionOutcome dodge = ActionOutcome.execute(game, "W");
        EnemyTurnEvent breath = dodge.enemyEvents.getFirst();
        check(player.getX() == x + 1 && player.getHp() == hp && player.getBurnTurns() == 0,
                "Stepping off the marked center evades breath damage and Burn");
        check(breath.kind() == EnemyTurnEvent.Kind.DRAGON_BREATH && breath.targetX() == x && breath.targetY() == y
                && !breath.hitPlayer() && !breath.moved(), "Breath still fires from the same tile after a dodge");
        assertCross(game.getMap()::isLava, x, y, "Lava after a missed breath");
        assertBreathAnimation(game, dodge);
    }

    private static void counterAfterMissedBreath() {
        Game game = trial();
        DungeonMap map = game.getMap();
        Enemy dragon = map.getDragon();
        Player player = game.getPlayer();
        PlayerTestAccess.relocate(player, 8, 6, Direction.NORTH);
        game.handleCommand("D");
        game.handleCommand("W");
        check(map.getDragonArena().getStatus(dragon).startsWith("COUNTER WINDOW"), "A dodge opens the counter window");
        PlayerTestAccess.relocate(player, 8, 5, Direction.NORTH);
        ActionOutcome counter = ActionOutcome.execute(game, "W");
        check(counter.dragonDamageDealt > 0 && dragon.getY() == 4 && counter.enemyEvents.isEmpty(),
                "A counter damages the Dragon without retreating or starting another breath");
        ActionOutcome next = ActionOutcome.execute(game, "W");
        check(next.enemyEvents.stream().anyMatch(e -> e.kind() == EnemyTurnEvent.Kind.DRAGON_RETREAT),
                "The next hit retreats after the counter is used");
    }

    private static void backstepEvadesBreath() {
        Game game = trial();
        Player player = game.getPlayer();
        int x = player.getX();
        int y = player.getY();
        int hp = player.getHp();
        game.handleCommand("D");
        int before = game.getWorldTurn();
        ActionOutcome dodge = ActionOutcome.execute(game, "S");
        EnemyTurnEvent breath = dodge.enemyEvents.getFirst();
        check(player.getX() == x - 1 && player.getY() == y && player.getDirection() == Direction.EAST
                && game.getWorldTurn() == before + 1 && player.getHp() == hp && player.getBurnTurns() == 0
                && breath.kind() == EnemyTurnEvent.Kind.DRAGON_BREATH && !breath.hitPlayer(),
                "Backing out of the locked breath tile preserves facing and opens a counter");
        check(game.getMap().getDragonArena().getStatus(game.getMap().getDragon()).startsWith("COUNTER WINDOW"),
                "Backstep triggers the same counter window as other evasions");

        PlayerTestAccess.relocate(player, x + 2, y, Direction.EAST);
        game.handleCommand("S");
        check(player.getX() == x + 1 && player.getHp() == hp - 2,
                "Backing into already active lava still deals damage");
    }

    private static void assertBreathAnimation(Game game, ActionOutcome outcome) {
        Presentation presentation = new Presentation();
        GameAnimator animator = new GameAnimator(presentation);
        animator.startOutcome(outcome, game);
        for (int i = 0; i < 12 && presentation.dragonBreath == null; i++) animator.update(0.025, game);
        EnemyTurnEvent breath = outcome.enemyEvents.getFirst();
        check(animator.getPhase() == GameAnimator.Phase.DRAGON_BREATH && presentation.dragonBreath != null
                && presentation.dragonBreath.originX == breath.fromX() && presentation.dragonBreath.originY == breath.fromY()
                && presentation.dragonBreath.targetX == breath.targetX() && presentation.dragonBreath.targetY == breath.targetY(),
                "Breath animates from the Dragon's original tile to the locked tile, including a miss");
        animator.completeAnimations(game);
        check(presentation.dragonBreath == null && game.getPlayer().getHp() == outcome.afterHp
                && game.getWorldTurn() == outcome.afterWorldTurn, "Completing the projectile adds no damage or turn");
    }

    private static void retreatOnDamage() {
        Game game = trial();
        DungeonMap map = game.getMap();
        Player player = game.getPlayer();
        Enemy dragon = map.getDragon();
        dragon.setPosition(2, 6);
        PlayerTestAccess.relocate(player, 1, 6, Direction.EAST);

        ActionOutcome first = ActionOutcome.execute(game, "W");
        check(first.dragonDamageDealt > 0 && dragon.getX() == 4 && dragon.getY() == 6,
                "The first weapon hit makes Dragon retreat two tiles");
        assertRetreatAnimation(game, first, 2, 4, 6);

        ActionOutcome failedCast = ActionOutcome.execute(game, "CAST fire_bolt");
        check(failedCast.dragonDamageDealt == 0 && dragon.getX() == 4,
                "An attempted spell without damage does not trigger a retreat");
        player.acquireOrUpgradeSkillFromChest(SkillCatalog.FIRE_BOLT, RewardRarity.NORMAL,
                SkillCatalog.FIRE_BOLT.getAttackBonus());
        check(player.equipSkill(SkillCatalog.FIRE_BOLT, 0), "The trial can equip Fire Bolt");
        ActionOutcome second = ActionOutcome.execute(game, "CAST fire_bolt");
        check(second.dragonDamageDealt == SkillCatalog.FIRE_BOLT.getAttackBonus()
                && dragon.getX() == 6 && dragon.getY() == 6,
                "A damaging spell counts as the second hit and retreats two tiles");

        PlayerTestAccess.relocate(player, 5, 6, Direction.EAST);
        Bomb bomb = new Bomb();
        check(player.addItem(bomb), "The trial can carry a bomb");
        game.handleCommand("I");
        ActionOutcome third = ActionOutcome.execute(game, Integer.toString(player.getInventory().indexOf(bomb) + 1));
        check(third.dragonDamageDealt == bomb.getDamage() && dragon.getX() == 9 && dragon.getY() == 6,
                "A bomb is the third damaging hit and retreats three tiles");
        assertRetreatAnimation(game, third, 6, 9, 6);
        game.handleCommand("0");

        PlayerTestAccess.relocate(player, 8, 6, Direction.EAST);
        ActionOutcome fourth = ActionOutcome.execute(game, "W");
        check(fourth.dragonDamageDealt > 0 && dragon.getX() == 11 && dragon.getY() == 6,
                "The fourth hit starts the next cycle with a two-tile retreat");
    }

    private static void pinningShotStopsRetreat() {
        Game game = trial();
        Player player = game.getPlayer();
        Enemy dragon = game.getMap().getDragon();
        dragon.setPosition(4, 6);
        PlayerTestAccess.relocate(player, 1, 6, Direction.EAST);
        player.acquireOrUpgradeSkillFromChest(SkillCatalog.PINNING_SHOT, RewardRarity.NORMAL,
                SkillCatalog.PINNING_SHOT.getAttackBonus());
        check(player.equipSkill(SkillCatalog.PINNING_SHOT, 0), "The trial can equip Pinning Shot");

        ActionOutcome outcome = ActionOutcome.execute(game, "CAST pinning_shot");
        check(outcome.dragonDamageDealt == 4 && dragon.getX() == 4,
                "Pinning Shot deals damage and prevents immediate retreat");
        check(outcome.enemyEvents.stream().anyMatch(event -> event.kind() == EnemyTurnEvent.Kind.DRAGON_WARN),
                "The pinned Dragon can still prepare fire breath");
    }

    private static void assertRetreatAnimation(Game game, ActionOutcome outcome, int fromX, int toX, int y) {
        EnemyTurnEvent retreat = outcome.enemyEvents.getFirst();
        check(retreat.kind() == EnemyTurnEvent.Kind.DRAGON_RETREAT && retreat.moved() && !retreat.hitPlayer()
                        && retreat.fromX() == fromX && retreat.fromY() == y && retreat.toX() == toX && retreat.toY() == y,
                "The retreat event reports its starting and ending tiles as movement");

        Presentation presentation = new Presentation();
        GameAnimator animator = new GameAnimator(presentation);
        animator.startOutcome(outcome, game);
        for (int i = 0; i < 40 && animator.getPhase() != GameAnimator.Phase.ENEMY_STEP; i++) animator.update(0.025, game);
        check(animator.getPhase() == GameAnimator.Phase.ENEMY_STEP, "The damaging action animates Dragon's retreat");
        animator.update(0.025, game);
        Presentation.EnemyVisual dragon = presentation.enemyVisuals.get(retreat.enemyId());
        check(dragon != null && dragon.x > fromX && dragon.x < toX && dragon.y == y,
                "Dragon renders between the retreat tiles while in motion");
        animator.completeAnimations(game);
        check(game.getMap().getDragon().getX() == toX && game.getWorldTurn() == outcome.afterWorldTurn,
                "Completing the retreat animation preserves the authoritative tile and turn");
    }

    private static void retreatDirectionAndWalls() {
        Game game = trial();
        Enemy dragon = game.getMap().getDragon();
        PlayerTestAccess.relocate(game.getPlayer(), 8, 3, Direction.SOUTH);
        game.handleCommand("W");
        check(dragon.getX() == 8 && dragon.getY() == 6,
                "Dragon retreats south by two tiles when hit from directly north");

        game = trial();
        dragon = game.getMap().getDragon();
        dragon.setPosition(8, 11);
        PlayerTestAccess.relocate(game.getPlayer(), 8, 10, Direction.SOUTH);
        game.handleCommand("W");
        check(Math.abs(dragon.getX() - 8) == 2 && dragon.getY() == 11,
                "Dragon retreats sideways without crossing a wall when the direct route is blocked");
    }

    private static void rootedHitCounts() {
        Game game = trial();
        Enemy dragon = game.getMap().getDragon();
        dragon.setPosition(2, 6);
        dragon.rootUntil(game.getWorldTurn() + 1);
        PlayerTestAccess.relocate(game.getPlayer(), 1, 6, Direction.EAST);
        ActionOutcome rootedHit = ActionOutcome.execute(game, "W");
        check(rootedHit.dragonDamageDealt > 0 && dragon.getX() == 2 && dragon.getY() == 6,
                "A root prevents the Dragon from moving when hit");

        game.handleCommand("W");
        check(dragon.getX() == 4, "The second hit retreats two tiles after the root expires");
        PlayerTestAccess.relocate(game.getPlayer(), 3, 6, Direction.EAST);
        game.handleCommand("W");
        check(dragon.getX() == 7, "The actual hit taken while rooted still counts towards the third hit");
    }

    private static void retreatBeforeQueuedBreath() {
        Game game = trial();
        Player player = game.getPlayer();
        PlayerTestAccess.relocate(player, 8, 6, Direction.NORTH);
        game.handleCommand("D");
        check(game.getMap().isDragonWarning(8, 6), "Dragon has a locked breath before the attack");
        PlayerTestAccess.relocate(player, 8, 6, Direction.NORTH);
        ActionOutcome response = ActionOutcome.execute(game, "W");
        check(response.enemyEvents.size() == 2
                        && response.enemyEvents.getFirst().kind() == EnemyTurnEvent.Kind.DRAGON_RETREAT,
                "A hit retreat occurs before a previously queued breath");
        EnemyTurnEvent breath = response.enemyEvents.getLast();
        check(breath.kind() == EnemyTurnEvent.Kind.DRAGON_BREATH && breath.fromY() == 2 && !breath.moved()
                        && breath.targetX() == 8 && breath.targetY() == 6 && breath.hitPlayer(),
                "The previously queued breath fires at its original target from the new position and stays there");
    }

    private static void fatalHazards() {
        Game game = trial();
        game.handleCommand("D");
        game.handleCommand("W");
        Player player = game.getPlayer();
        player.takeDamage(player.getHp() - 2);
        PlayerTestAccess.relocate(player, 8, 11, Direction.NORTH);
        ActionOutcome fatalLava = ActionOutcome.execute(game, "W");
        check(fatalLava.lavaDamageTaken == 2 && fatalLava.afterY == 10, "Lava kills on entry at two HP");
        assertFatalOutcome(game, fatalLava);

        game = trial();
        game.handleCommand("D");
        game.handleCommand("D");
        player = game.getPlayer();
        player.takeDamage(player.getHp() - 1);
        game.handleCommand("I");
        ActionOutcome fatalBurn = ActionOutcome.execute(game, "1");
        check(fatalBurn.burnDamageTaken == 1 && fatalBurn.unequipped,
                "Burn kills at one HP on an inventory action that costs a turn");
        assertFatalOutcome(game, fatalBurn);
    }

    private static void assertFatalOutcome(Game game, ActionOutcome outcome) {
        check(outcome.playerDefeated && game.getMode() == GameMode.GAME_OVER && outcome.enemyEvents.isEmpty()
                && outcome.afterWorldTurn == outcome.beforeWorldTurn + 1,
                "A fatal hazard commits one turn and ends the game before any enemy action");
        GameAnimator animator = new GameAnimator(new Presentation());
        animator.startOutcome(outcome, game);
        animator.completeAnimations(game);
        check(animator.isEndOverlayReady(game), "A fatal hazard makes the defeat overlay available");
    }

    private static void victoryAndReset() {
        Game game = trial();
        DungeonMap map = game.getMap();
        Player player = game.getPlayer();
        Enemy dragon = map.getDragon();
        int stairsX = map.getStairsX();
        int stairsY = map.getStairsY();
        PlayerTestAccess.relocate(player, stairsX, stairsY + 1, Direction.NORTH);
        game.handleCommand("W");
        check(game.getWorldTurn() == 0 && map.isStairsSealed(), "Living Dragon seals the stairs without charging a turn");

        int x = map.getStartX();
        int y = map.getStartY();
        PlayerTestAccess.relocate(player, x, y, Direction.NORTH);
        game.handleCommand("D");
        game.handleCommand("W");
        check(map.isLava(x, y), "There is an active hazard before the final hit");

        int attackX = dragon.getX();
        int attackY = dragon.getY() + 1;
        PlayerTestAccess.relocate(player, attackX, attackY, Direction.NORTH);
        game.handleCommand("D");
        game.handleCommand("D");
        check(map.isDragonWarning(attackX, attackY), "Dragon has a second breath pending when struck");
        dragon.takeDamage(dragon.getHp() - 1);
        PlayerTestAccess.relocate(player, attackX, attackY, Direction.NORTH);
        ActionOutcome kill = ActionOutcome.execute(game, "W");
        check(kill.enemyDefeated && !map.isStairsSealed() && kill.enemyEvents.isEmpty(),
                "Defeating Dragon cancels the queued attack and releases the stairs");
        check(!map.isLava(x, y) && !map.isDragonWarning(attackX, attackY), "Defeating Dragon clears lava and its warning");
        while (game.getMode() == GameMode.REWARD) game.handleCommand("DISMISS");
        PlayerTestAccess.relocate(player, stairsX, stairsY + 1, Direction.NORTH);
        game.handleCommand("W");
        check(game.isWon(), "Dragon review arena has a complete victory path");

        game.reset();
        DungeonMap fresh = game.getMap();
        check(fresh != map && fresh.getDragon().getHp() == 50 && fresh.isStairsSealed()
                && !fresh.isLava(x, y) && !fresh.isDragonWarning(x, y) && game.getPlayer().getBurnTurns() == 0,
                "Restart restores a fresh Dragon encounter without hazards or Burn");
    }

    private static void assertCross(BiPredicate<Integer, Integer> contains, int x, int y, String name) {
        check(contains.test(x, y), name + " includes the targeted center");
        for (Direction direction : Direction.values()) {
            check(contains.test(x + direction.getDx(), y + direction.getDy()), name + " includes every cardinal tile");
        }
        check(!contains.test(x + 1, y + 1) && !contains.test(x, y + 2),
                name + " stops at the cardinal neighbors");
    }

    private static Game trial() {
        return SwingMain.createGameFromArgs(new String[]{"--scenario", ReviewScenarios.DRAGON_ARENA});
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}

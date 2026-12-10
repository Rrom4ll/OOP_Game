package dungeon.world;

import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyBehavior;
import dungeon.enemy.EnemyIntent;
import dungeon.enemy.EnemyPathfinder;
import dungeon.enemy.EnemyTurnContext;
import dungeon.enemy.EnemyTurnEvent;
import dungeon.game.Player;

import java.util.HashSet;
import java.util.Set;

/** Dragon encounter behavior and the terrain created by its fire breath. */
public final class DragonArena {
    static final String BOSS_ID = "dragon";
    private static final String TITLE = "DRAGON'S LAIR";
    private static final int FIRE_RANGE = 5;
    private static final int FIRE_ATTACK = 8;
    private static final int BURN_TURNS = 5;
    private static final int MISSED_BREATH_RECOVERY = 1;
    private static final int RETREAT_DISTANCE = 2;
    private static final int THIRD_HIT_RETREAT_DISTANCE = 3;

    private record Cell(int x, int y) {
        Cell step(Direction direction) {
            return new Cell(x + direction.getDx(), y + direction.getDy());
        }
    }

    private final Set<Cell> lava = new HashSet<>();
    private Set<Cell> warningArea = Set.of();
    private Cell fireTarget;
    private boolean restAfterStep;
    private int breathRecoveryTurns;
    private boolean tookCounterHit;
    private int hitsSinceLongRetreat;
    private int hitReactionTurn = -1;
    private int sceneRevision;

    static DungeonMap create(long layoutSeed, FloorPlan plan) {
        Enemy dragon = new Enemy(BOSS_ID, 8, 4, "Dragon", plan.scaleReturningBossHp(50), FIRE_ATTACK, 28, 2, Behavior.INSTANCE);
        DungeonMap map = DungeonMap.createBossArena(layoutSeed, TITLE, dragon);
        map.setDragonArena(plan, new DragonArena());
        return map;
    }

    boolean isLava(int x, int y) {
        return !lava.isEmpty() && lava.contains(new Cell(x, y));
    }

    boolean isWarningTile(int x, int y) {
        return !warningArea.isEmpty() && warningArea.contains(new Cell(x, y));
    }

    public int getSceneRevision() {
        return sceneRevision;
    }

    public String getStatus(Enemy boss) {
        if (!boss.isAlive()) return "STAIRS OPEN";
        if (fireTarget != null) return "FIRE BREATH IN 1";
        if (breathRecoveryTurns > 0) {
            return (tookCounterHit ? "RECOVERING  " : "COUNTER WINDOW  ") + breathRecoveryTurns;
        }
        if (restAfterStep) return "READYING TO MOVE";
        return "DEFEAT THE DRAGON";
    }

    public void onBossDefeated() {
        lava.clear();
        clearWarning();
        restAfterStep = false;
        breathRecoveryTurns = 0;
        tookCounterHit = false;
        sceneRevision++;
    }

    /** Reacts to a surviving hit before the enemy phase, using that phase's turn number. */
    public EnemyTurnEvent retreatAfterHit(DungeonMap map, Enemy boss, Player attacker, int worldTurn) {
        hitReactionTurn = worldTurn;
        int distance = RETREAT_DISTANCE;
        if (++hitsSinceLongRetreat == 3) {
            hitsSinceLongRetreat = 0;
            distance = THIRD_HIT_RETREAT_DISTANCE;
        }
        if (breathRecoveryTurns > 0 && !tookCounterHit) {
            tookCounterHit = true;
            return null;
        }
        if (boss.isRooted(worldTurn)) return null;

        Cell from = new Cell(boss.getX(), boss.getY());
        Direction direction = retreatDirection(map, boss, attacker, from);
        if (direction == null) return null;

        Cell at = from;
        for (int step = 0; step < distance; step++) {
            Cell next = at.step(direction);
            if (!map.tryMoveEnemy(boss, next.x, next.y, attacker.getX(), attacker.getY())) break;
            at = next;
        }
        return at.equals(from) ? null : event(boss, attacker, EnemyTurnEvent.Kind.DRAGON_RETREAT, from, 0, null);
    }

    private EnemyTurnEvent takeTurn(Enemy boss, EnemyTurnContext context) {
        if (fireTarget != null) return breathe(boss, context);
        if (breathRecoveryTurns > 0) {
            breathRecoveryTurns--;
            return null;
        }

        boolean wasResting = restAfterStep;
        restAfterStep = false;
        DungeonMap map = context.getMap();
        Player player = context.getPlayer();
        Cell from = new Cell(boss.getX(), boss.getY());
        if (context.distanceToPlayer(boss) <= FIRE_RANGE && context.hasLineOfSightToPlayer(boss)) {
            warn(boss, map, new Cell(player.getX(), player.getY()));
            return event(boss, player, EnemyTurnEvent.Kind.DRAGON_WARN, from, 0, fireTarget);
        }
        if (wasResting || hitReactionTurn == context.getWorldTurn() || boss.isRooted(context.getWorldTurn())) return null;

        Direction direction = EnemyPathfinder.findNextStep(map, boss, player.getX(), player.getY(),
                player.getX(), player.getY(), map.getWidth() + map.getHeight());
        if (direction == null) return null;
        Cell to = from.step(direction);
        if (!map.tryMoveEnemy(boss, to.x, to.y, player.getX(), player.getY())) return null;
        boss.setIntent(EnemyIntent.ALERT);
        restAfterStep = true;
        return event(boss, player, EnemyTurnEvent.Kind.MOVED, from, 0, null);
    }

    private void warn(Enemy boss, DungeonMap map, Cell target) {
        Set<Cell> area = new HashSet<>();
        area.add(target);
        for (Direction direction : Direction.values()) {
            Cell neighbor = target.step(direction);
            if (!map.isWall(neighbor.x, neighbor.y)) {
                area.add(neighbor);
            }
        }
        fireTarget = target;
        warningArea = area;
        sceneRevision++;
        boss.setIntent(EnemyIntent.WINDUP);
        boss.incrementWindup();
    }

    private EnemyTurnEvent breathe(Enemy boss, EnemyTurnContext context) {
        Player player = context.getPlayer();
        Cell from = new Cell(boss.getX(), boss.getY());
        Cell target = fireTarget;
        int damage = 0;
        if (target.x == player.getX() && target.y == player.getY()) {
            damage = player.receiveStrike(boss.getAttack());
            if (player.isAlive()) player.burn(BURN_TURNS);
        } else {
            breathRecoveryTurns = MISSED_BREATH_RECOVERY;
            tookCounterHit = false;
        }
        lava.addAll(warningArea);
        clearWarning();
        sceneRevision++;
        boss.resetWindup();
        boss.setIntent(EnemyIntent.ALERT);
        return event(boss, player, EnemyTurnEvent.Kind.DRAGON_BREATH, from, damage, target);
    }

    private void clearWarning() {
        fireTarget = null;
        warningArea = Set.of();
    }

    private Direction retreatDirection(DungeonMap map, Enemy boss, Player attacker, Cell from) {
        int awayX = from.x - attacker.getX();
        int awayY = from.y - attacker.getY();
        int bestProjection = -1;
        Direction bestDirection = null;
        for (Direction direction : Direction.values()) {
            int projection = awayX * direction.getDx() + awayY * direction.getDy();
            Cell neighbor = from.step(direction);
            if (projection > bestProjection
                    && map.isTileWalkableForEnemy(neighbor.x, neighbor.y, boss, attacker.getX(), attacker.getY())) {
                bestProjection = projection;
                bestDirection = direction;
            }
        }
        return bestDirection;
    }

    private static EnemyTurnEvent event(Enemy boss, Player player, EnemyTurnEvent.Kind kind,
                                        Cell from, int damage, Cell target) {
        return new EnemyTurnEvent(boss.getId(), boss.getName(), kind, from.x, from.y, boss.getX(), boss.getY(),
                damage, player.getHp(), !player.isAlive(), boss.getHp(), boss.getMaxHp(), boss.getIntent(), false,
                target == null ? -1 : target.x, target == null ? -1 : target.y);
    }

    private enum Behavior implements EnemyBehavior {
        INSTANCE;

        public String getRoleName() { return "Dragon"; }
        public boolean isStationary() { return false; }

        public EnemyTurnEvent takeTurn(Enemy enemy, EnemyTurnContext context) {
            return context.getMap().getDragonArena().takeTurn(enemy, context);
        }
    }
}

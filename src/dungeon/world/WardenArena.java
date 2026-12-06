package dungeon.world;

import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyBehavior;
import dungeon.enemy.EnemyIntent;
import dungeon.enemy.EnemyPathfinder;
import dungeon.enemy.EnemyTurnContext;
import dungeon.enemy.EnemyTurnEvent;
import dungeon.game.Player;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Floor 5 geometry and authoritative Warden encounter state. */
public final class WardenArena {
    public static final int FLOOR = 5;
    static final String TITLE = "WARDEN'S HALL";
    static final String BOSS_ID = "gate_warden";
    private static final int WIDTH = 17;
    private static final int HEIGHT = 13;
    private static final int WARNING_TURNS = 2;
    private static final int CHARGE_RANGE = 5;
    private static final int RETURN_RANGE = 3;
    private static final int ENRAGED_CHARGE_BONUS = 4;
    private static final int RECOVERY_TURNS = 4;

    private record Cell(int x, int y) {
        Cell step(Direction direction) {
            return new Cell(x + direction.getDx(), y + direction.getDy());
        }
    }

    private static final Set<Cell> PILLARS = Set.of(
            new Cell(5, 4), new Cell(11, 4), new Cell(5, 8), new Cell(11, 8));
    private final Set<Cell> pillars = new HashSet<>(PILLARS);
    private Direction chargeDirection;
    private Cell chargeStart;
    private Cell chargeEnd;
    private Cell chargeObstacle;
    private int warningTurns;
    private int recoveryTurns;
    private int sceneRevision;
    private boolean secondCharge;

    static DungeonMap create(long layoutSeed, FloorPlan plan) {
        boolean[][] walls = new boolean[HEIGHT][WIDTH];
        String[][] zones = new String[HEIGHT][WIDTH];
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                walls[y][x] = x == 0 || x == WIDTH - 1 || y == 0 || y == HEIGHT - 1;
                zones[y][x] = TITLE;
            }
        }
        Enemy warden = new Enemy(BOSS_ID, 8, 4, "Gate Warden", 48, 11, 28, 2, Behavior.INSTANCE);
        DungeonMap map = DungeonMap.createGenerated(WIDTH, HEIGHT, 8, 9, Direction.NORTH,
                8, 1, layoutSeed, null, TITLE, false, false, 1, 8,
                walls, zones, null, List.of(), List.of(warden), List.of());
        map.setWardenArena(plan, new WardenArena());
        return map;
    }

    public boolean hasPillar(int x, int y) {
        return pillars.contains(new Cell(x, y));
    }

    public int getPillarsRemaining() {
        return pillars.size();
    }

    public int getSceneRevision() {
        return sceneRevision;
    }

    public boolean isStairsSealed(DungeonMap map) {
        Enemy boss = map.getEnemyById(BOSS_ID);
        return boss != null && boss.isAlive();
    }

    public boolean isEnraged(Enemy boss) {
        return boss.getHp() * 3 <= boss.getMaxHp();
    }

    public boolean isWarningTile(int x, int y) {
        if (chargeDirection == null) return false;
        int dx = chargeDirection.getDx();
        int dy = chargeDirection.getDy();
        int distance = (x - chargeStart.x) * dx + (y - chargeStart.y) * dy;
        int end = (chargeEnd.x - chargeStart.x) * dx + (chargeEnd.y - chargeStart.y) * dy;
        return distance > 0 && distance <= end
                && (dx == 0 ? x == chargeStart.x : y == chargeStart.y);
    }

    public String getStatus(Enemy boss) {
        if (!boss.isAlive()) return "STAIRS OPEN";
        if (warningTurns > 0) return (secondCharge ? "SECOND CHARGE" : "CHARGE") + " IN " + warningTurns;
        if (recoveryTurns > 0) return "OPEN TO ATTACK  " + recoveryTurns;
        return isEnraged(boss) ? "ENRAGED" : "DEFEAT THE WARDEN";
    }

    public void onBossDefeated() {
        if (chargeDirection != null) clearWarning();
        recoveryTurns = 0;
    }

    private EnemyTurnEvent takeTurn(Enemy boss, EnemyTurnContext context) {
        DungeonMap map = context.getMap();
        Player player = context.getPlayer();
        if (warningTurns > 0) {
            if (--warningTurns == 0) return charge(boss, context);
            return null;
        }
        if (recoveryTurns > 0) {
            recoveryTurns--;
            return null;
        }

        int fromX = boss.getX();
        int fromY = boss.getY();
        Direction aim = aimAt(boss, player);
        if (aim != null && context.distanceToPlayer(boss) <= CHARGE_RANGE) {
            warn(boss, map, aim, false);
            return event(boss, player, EnemyTurnEvent.Kind.WARDEN_WARN, fromX, fromY, 0);
        }

        if (!boss.isRooted(context.getWorldTurn())) {
            Direction step = EnemyPathfinder.findNextStep(map, boss, player.getX(), player.getY(),
                    player.getX(), player.getY(), WIDTH + HEIGHT);
            if (step != null && map.tryMoveEnemy(boss, fromX + step.getDx(), fromY + step.getDy(),
                    player.getX(), player.getY())) {
                return event(boss, player, EnemyTurnEvent.Kind.MOVED, fromX, fromY, 0);
            }
        }
        return null;
    }

    private Direction aimAt(Enemy boss, Player player) {
        if (boss.getX() == player.getX()) return player.getY() < boss.getY() ? Direction.NORTH : Direction.SOUTH;
        if (boss.getY() == player.getY()) return player.getX() < boss.getX() ? Direction.WEST : Direction.EAST;
        return null;
    }

    private void warn(Enemy boss, DungeonMap map, Direction direction, boolean followUp) {
        chargeStart = new Cell(boss.getX(), boss.getY());
        chargeEnd = chargeStart;
        chargeObstacle = null;
        int range = followUp ? RETURN_RANGE : CHARGE_RANGE;
        for (int step = 0; step < range; step++) {
            Cell next = chargeEnd.step(direction);
            if (map.isWall(next.x, next.y)) {
                chargeObstacle = next;
                break;
            }
            chargeEnd = next;
        }
        chargeDirection = direction;
        secondCharge = followUp;
        warningTurns = WARNING_TURNS;
        sceneRevision++;
        boss.setIntent(EnemyIntent.WINDUP);
        boss.incrementWindup();
    }

    private EnemyTurnEvent charge(Enemy boss, EnemyTurnContext context) {
        Player player = context.getPlayer();
        Direction direction = chargeDirection;
        Cell start = chargeStart;
        Cell stop = chargeEnd;
        boolean hitObstacle = chargeObstacle != null;
        boolean brokePillar = hitObstacle && pillars.remove(chargeObstacle);
        boolean enraged = isEnraged(boss);
        int damage = isWarningTile(player.getX(), player.getY())
                ? player.receiveStrike(boss.getAttack() + (enraged ? ENRAGED_CHARGE_BONUS : 0)) : 0;
        if (stop.x == player.getX() && stop.y == player.getY()) {
            stop = stop.step(direction.turnLeft().turnLeft());
        }
        boss.setPosition(stop.x, stop.y);

        boolean followUp = enraged && !secondCharge && !brokePillar && player.isAlive();
        clearWarning();
        boss.resetWindup();
        if (followUp) {
            // Reverse the existing lane. The return pass has its own full warning.
            warn(boss, context.getMap(), direction.turnLeft().turnLeft(), true);
        } else {
            recoveryTurns = RECOVERY_TURNS;
            boss.setIntent(EnemyIntent.ALERT);
        }
        EnemyTurnEvent.Kind kind = EnemyTurnEvent.Kind.WARDEN_BRAKE;
        if (brokePillar) {
            kind = EnemyTurnEvent.Kind.WARDEN_PILLAR;
        } else if (hitObstacle) {
            kind = EnemyTurnEvent.Kind.WARDEN_CRASH;
        }
        return event(boss, player, kind, start.x, start.y, damage);
    }

    private void clearWarning() {
        chargeDirection = null;
        chargeStart = null;
        chargeEnd = null;
        chargeObstacle = null;
        warningTurns = 0;
        secondCharge = false;
        sceneRevision++;
    }

    private static EnemyTurnEvent event(Enemy boss, Player player, EnemyTurnEvent.Kind kind, int fromX, int fromY, int damage) {
        return new EnemyTurnEvent(boss.getId(), boss.getName(), kind, fromX, fromY, boss.getX(), boss.getY(),
                damage, player.getHp(), !player.isAlive(), boss.getHp(), boss.getMaxHp(), boss.getIntent(), false);
    }

    private enum Behavior implements EnemyBehavior {
        INSTANCE;

        public String getRoleName() { return "Warden"; }
        public boolean isStationary() { return false; }

        public EnemyTurnEvent takeTurn(Enemy enemy, EnemyTurnContext context) {
            return context.getMap().getWardenArena().takeTurn(enemy, context);
        }
    }
}

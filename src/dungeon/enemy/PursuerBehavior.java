package dungeon.enemy;

import dungeon.game.Player;
import dungeon.world.Direction;
import dungeon.world.DungeonMap;

/**
 * Stateless {@link EnemyBehavior} for pursuing enemies:
 * - Detects player only within sight/path detection range with unobstructed LOS.
 * - Remembers last-seen tile while the player remains within the enemy's home-zone leash
 *   measured from the enemy's ORIGINAL spawn position.
 * - Loses pursuit immediately if the player leaves the home zone: stops in place without
 *   returning home, healing, or resetting rewards.
 * - Moves at most 1 cardinal cell per {@code moveIntervalTurns} via validated 4-direction BFS.
 * - Winds up for at least {@code windupTurns} before striking; never moves and strikes on the same turn.
 */
public final class PursuerBehavior implements EnemyBehavior {
    public static final PursuerBehavior INSTANCE = new PursuerBehavior();

    private PursuerBehavior() {
    }

    @Override
    public String getRoleName() {
        return "Pursuer";
    }

    @Override
    public boolean isStationary() {
        return false;
    }

    @Override
    public EnemyTurnEvent takeTurn(Enemy enemy, EnemyTurnContext ctx) {
        if (enemy == null || !enemy.isAlive() || !ctx.getPlayer().isAlive()) {
            return null;
        }
        // Optional Elite enemies remain strictly dormant until voluntarily attacked by the player.
        if (enemy.isDormant()) {
            if (ctx.isProvoked(enemy)) {
                enemy.engage();
            } else {
                enemy.setIntent(EnemyIntent.IDLE);
                return null;
            }
        }
        EnemyAiConfig cfg = ctx.getConfig();
        Player player = ctx.getPlayer();
        DungeonMap map = ctx.getMap();

        boolean adjacent = ctx.isAdjacentToPlayer(enemy);
        boolean provoked = ctx.isProvoked(enemy);
        boolean playerInHome = ctx.isPlayerWithinHomeZone(enemy);

        // Player outside original home-zone leash: lose target and stop right where standing.
        if (!playerInHome) {
            if (adjacent && provoked) {
                // Provoked directly in melee at leash edge: defend in place without leaving home zone.
                if (enemy.getWindupProgress() >= cfg.getWindupTurns()) {
                    return ctx.resolveStrike(enemy, false);
                }
                enemy.incrementWindup();
                enemy.setAlerted(true);
                enemy.setIntent(EnemyIntent.WINDUP);
                return windupEvent(enemy, player, false);
            }
            if (enemy.isAlerted() || enemy.hasLastSeen() || enemy.isWindingUp()
                    || enemy.getIntent() != EnemyIntent.IDLE) {
                enemy.clearTrackingState();
                return new EnemyTurnEvent(
                        enemy.getId(),
                        enemy.getName(),
                        EnemyTurnEvent.Kind.LOST_TARGET,
                        enemy.getX(),
                        enemy.getY(),
                        enemy.getX(),
                        enemy.getY(),
                        0,
                        player.getHp(),
                        false,
                        enemy.getHp(),
                        enemy.getMaxHp(),
                        EnemyIntent.IDLE,
                        false
                );
            }
            return null;
        }

        boolean canSeeNow = ctx.isHunting(enemy) || ctx.canDetectPlayer(enemy);
        boolean wasAlerted = enemy.isAlerted();
        boolean newlyAlerted = false;
        if (canSeeNow || (adjacent && provoked)) {
            enemy.recordLastSeen(player.getX(), player.getY());
            if (!wasAlerted) {
                newlyAlerted = true;
            }
        }

        // Adjacent to player: wind up or strike (never moves onto player tile, never moves+strikes).
        if (adjacent) {
            if (enemy.getWindupProgress() >= cfg.getWindupTurns()) {
                return ctx.resolveStrike(enemy, newlyAlerted);
            }
            enemy.incrementWindup();
            enemy.setAlerted(true);
            enemy.setIntent(EnemyIntent.WINDUP);
            return windupEvent(enemy, player, newlyAlerted);
        }

        // Player is not adjacent -> cancel any previous windup.
        enemy.resetWindup();

        if (!enemy.hasLastSeen()) {
            enemy.setIntent(EnemyIntent.IDLE);
            return null;
        }

        // Reached last-seen position and still cannot see player -> stop right here.
        if (!canSeeNow && enemy.getX() == enemy.getLastSeenX() && enemy.getY() == enemy.getLastSeenY()) {
            enemy.clearTrackingState();
            return new EnemyTurnEvent(
                    enemy.getId(),
                    enemy.getName(),
                    EnemyTurnEvent.Kind.LOST_TARGET,
                    enemy.getX(),
                    enemy.getY(),
                    enemy.getX(),
                    enemy.getY(),
                    0,
                    player.getHp(),
                    false,
                    enemy.getHp(),
                    enemy.getMaxHp(),
                    EnemyIntent.IDLE,
                    false
            );
        }

        enemy.setIntent(EnemyIntent.ALERT);

        // Enforce slower movement cadence (at most 1 cell every moveIntervalTurns world turns).
        if (enemy.isRooted(ctx.getWorldTurn()) || !enemy.canMoveOnTurn(ctx.getWorldTurn(), cfg, ctx.isHunting(enemy))) {
            return newlyAlerted ? alertEvent(enemy, player) : null;
        }

        int goalX = canSeeNow ? player.getX() : enemy.getLastSeenX();
        int goalY = canSeeNow ? player.getY() : enemy.getLastSeenY();
        Direction step = EnemyPathfinder.findNextStep(
                map, enemy, goalX, goalY, player.getX(), player.getY(), ctx.chaseLeash(enemy));
        if (step == null) {
            if (!canSeeNow) {
                // Path to stale last-seen blocked -> stop where standing without omniscient rerouting.
                enemy.clearTrackingState();
                return new EnemyTurnEvent(
                        enemy.getId(),
                        enemy.getName(),
                        EnemyTurnEvent.Kind.LOST_TARGET,
                        enemy.getX(),
                        enemy.getY(),
                        enemy.getX(),
                        enemy.getY(),
                        0,
                        player.getHp(),
                        false,
                        enemy.getHp(),
                        enemy.getMaxHp(),
                        EnemyIntent.IDLE,
                        false
                );
            }
            return newlyAlerted ? alertEvent(enemy, player) : null;
        }

        int fromX = enemy.getX();
        int fromY = enemy.getY();
        int toX = fromX + step.getDx();
        int toY = fromY + step.getDy();
        if (map.tryMoveEnemy(enemy, toX, toY, player.getX(), player.getY(), ctx.isHunting(enemy))) {
            enemy.markMovedOnTurn(ctx.getWorldTurn());
            // Never wind up or strike on the same turn as moving.
            return new EnemyTurnEvent(
                    enemy.getId(),
                    enemy.getName(),
                    EnemyTurnEvent.Kind.MOVED,
                    fromX,
                    fromY,
                    toX,
                    toY,
                    0,
                    player.getHp(),
                    false,
                    enemy.getHp(),
                    enemy.getMaxHp(),
                    enemy.getIntent(),
                    newlyAlerted
            );
        }
        return newlyAlerted ? alertEvent(enemy, player) : null;
    }

    private static EnemyTurnEvent alertEvent(Enemy enemy, Player player) {
        return new EnemyTurnEvent(
                enemy.getId(),
                enemy.getName(),
                EnemyTurnEvent.Kind.ALERTED,
                enemy.getX(),
                enemy.getY(),
                enemy.getX(),
                enemy.getY(),
                0,
                player.getHp(),
                false,
                enemy.getHp(),
                enemy.getMaxHp(),
                enemy.getIntent(),
                true
        );
    }

    private static EnemyTurnEvent windupEvent(Enemy enemy, Player player, boolean newlyAlerted) {
        return new EnemyTurnEvent(
                enemy.getId(),
                enemy.getName(),
                EnemyTurnEvent.Kind.WINDUP,
                enemy.getX(),
                enemy.getY(),
                enemy.getX(),
                enemy.getY(),
                0,
                player.getHp(),
                false,
                enemy.getHp(),
                enemy.getMaxHp(),
                EnemyIntent.WINDUP,
                newlyAlerted
        );
    }
}

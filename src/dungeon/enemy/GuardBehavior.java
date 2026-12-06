package dungeon.enemy;

import dungeon.game.Player;

/**
 * Stateless {@link EnemyBehavior} for stationary guards (Silver Door Goblin 4, Iron Door Goblin 6).
 * Guards never translate from their assigned post, but still detect threats in LOS, telegraph
 * windup for at least {@code windupTurns}, and strike adjacent players.
 */
public final class GuardBehavior implements EnemyBehavior {
    public static final GuardBehavior INSTANCE = new GuardBehavior();

    private GuardBehavior() {
    }

    @Override
    public String getRoleName() {
        return "Guard";
    }

    @Override
    public boolean isStationary() {
        return true;
    }

    @Override
    public EnemyTurnEvent takeTurn(Enemy enemy, EnemyTurnContext ctx) {
        if (enemy == null || !enemy.isAlive() || !ctx.getPlayer().isAlive()) {
            return null;
        }
        EnemyAiConfig cfg = ctx.getConfig();
        Player player = ctx.getPlayer();

        if (ctx.isAdjacentToPlayer(enemy)) {
            boolean wasAlerted = enemy.isAlerted();
            enemy.setAlerted(true);
            if (enemy.getWindupProgress() >= cfg.getWindupTurns()) {
                return ctx.resolveStrike(enemy, !wasAlerted);
            }
            enemy.incrementWindup();
            enemy.setIntent(EnemyIntent.WINDUP);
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
                    !wasAlerted
            );
        }

        // Not adjacent -> cancel windup, remain stationed at post.
        enemy.resetWindup();
        if (ctx.canDetectPlayer(enemy)) {
            boolean wasAlerted = enemy.isAlerted();
            enemy.setAlerted(true);
            enemy.setIntent(EnemyIntent.ALERT);
            if (!wasAlerted) {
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
                        EnemyIntent.ALERT,
                        true
                );
            }
            return null;
        }

        if (enemy.isAlerted() || enemy.getIntent() != EnemyIntent.IDLE) {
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
}

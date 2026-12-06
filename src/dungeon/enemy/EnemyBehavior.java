package dungeon.enemy;

/**
 * Stateless OOP strategy defining how an {@link Enemy} resolves a single enemy-phase turn.
 * All mutable tracking state (last-seen coordinates, move timers, windup progress) lives on
 * each individual {@link Enemy} instance rather than inside strategy implementations.
 */
public interface EnemyBehavior {

    String getRoleName();

    boolean isStationary();

    /**
     * Resolves one authoritative enemy turn for {@code enemy}.
     * Returns an {@link EnemyTurnEvent} if a notable action/transition occurred, or {@code null}
     * if the enemy remained idle or waited quietly on cooldown.
     */
    EnemyTurnEvent takeTurn(Enemy enemy, EnemyTurnContext context);
}

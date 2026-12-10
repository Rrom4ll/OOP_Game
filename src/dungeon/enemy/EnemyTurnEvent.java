package dungeon.enemy;

/**
 * Immutable enemy action or reaction produced during an authoritative world turn.
 * Keyed by stable {@code enemyId} so presentation can interpolate multi-enemy movement and strikes
 * cleanly without coordinate-based duplication or log parsing.
 * The target coordinates capture the locked tile for Dragon attacks and are -1 for other events.
 */
public record EnemyTurnEvent(
        String enemyId,
        String enemyName,
        Kind kind,
        int fromX,
        int fromY,
        int toX,
        int toY,
        int damageToPlayer,
        int playerHpAfter,
        boolean playerDefeated,
        int enemyHp,
        int enemyMaxHp,
        EnemyIntent intentAfter,
        boolean newlyAlerted,
        int targetX,
        int targetY
) {
    public EnemyTurnEvent(String enemyId, String enemyName, Kind kind, int fromX, int fromY, int toX, int toY,
                          int damageToPlayer, int playerHpAfter, boolean playerDefeated, int enemyHp,
                          int enemyMaxHp, EnemyIntent intentAfter, boolean newlyAlerted) {
        this(enemyId, enemyName, kind, fromX, fromY, toX, toY, damageToPlayer, playerHpAfter, playerDefeated,
                enemyHp, enemyMaxHp, intentAfter, newlyAlerted, -1, -1);
    }

    public boolean moved() {
        return kind == Kind.MOVED || fromX != toX || fromY != toY;
    }

    public boolean hitPlayer() {
        return kind == Kind.STRUCK_PLAYER || damageToPlayer > 0;
    }

    public enum Kind {
        ALERTED,
        MOVED,
        WINDUP,
        STRUCK_PLAYER,
        LOST_TARGET,
        WARDEN_WARN,
        WARDEN_CRASH,
        WARDEN_BRAKE,
        WARDEN_PILLAR,
        DRAGON_WARN,
        DRAGON_RETREAT,
        DRAGON_BREATH,
        TREANT_WARN,
        TREANT_SWEEP,
        TREANT_SLAM
    }
}

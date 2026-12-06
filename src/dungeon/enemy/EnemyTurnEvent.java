package dungeon.enemy;

/**
 * Immutable event produced by a single enemy during one authoritative world turn's enemy phase.
 * Keyed by stable {@code enemyId} so presentation can interpolate multi-enemy movement and strikes
 * cleanly without coordinate-based duplication or log parsing.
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
        boolean newlyAlerted
) {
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
        WARDEN_PILLAR
    }
}

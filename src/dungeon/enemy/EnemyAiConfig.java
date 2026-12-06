package dungeon.enemy;

/**
 * Immutable provisional tuning configuration for Phase 4 enemy perception,
 * home-zone leashing, movement cadence, and attack windup timing.
 */
public final class EnemyAiConfig {
    public static final int DEFAULT_DETECTION_RANGE = 4;
    public static final int DEFAULT_LEASH_RADIUS = 6;
    public static final int DEFAULT_MOVE_INTERVAL_TURNS = 2;
    public static final int DEFAULT_WINDUP_TURNS = 1;

    public static final EnemyAiConfig DEFAULT = new EnemyAiConfig(
            DEFAULT_DETECTION_RANGE,
            DEFAULT_LEASH_RADIUS,
            DEFAULT_MOVE_INTERVAL_TURNS,
            DEFAULT_WINDUP_TURNS
    );

    private final int detectionRange;
    private final int leashRadius;
    private final int moveIntervalTurns;
    private final int windupTurns;

    public EnemyAiConfig(int detectionRange, int leashRadius, int moveIntervalTurns, int windupTurns) {
        if (detectionRange < 1) {
            throw new IllegalArgumentException("detectionRange must be >= 1");
        }
        if (leashRadius < 1) {
            throw new IllegalArgumentException("leashRadius must be >= 1");
        }
        if (moveIntervalTurns < 1) {
            throw new IllegalArgumentException("moveIntervalTurns must be >= 1");
        }
        if (windupTurns < 1) {
            throw new IllegalArgumentException("windupTurns must be >= 1");
        }
        this.detectionRange = detectionRange;
        this.leashRadius = leashRadius;
        this.moveIntervalTurns = moveIntervalTurns;
        this.windupTurns = windupTurns;
    }

    public int getDetectionRange() {
        return detectionRange;
    }

    public int getLeashRadius() {
        return leashRadius;
    }

    public int getMoveIntervalTurns() {
        return moveIntervalTurns;
    }

    public int getWindupTurns() {
        return windupTurns;
    }
}

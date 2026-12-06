package dungeon.enemy;

/**
 * Visible tactical intent state of an individual {@link Enemy}.
 */
public enum EnemyIntent {
    IDLE("Idle"),
    ALERT("Alert"),
    WINDUP("Winding Up");

    private final String label;

    EnemyIntent(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}

package dungeon.reward;

/**
 * Broad reward pool categories so level-up cards and future equipment/status/skill
 * chests reuse the exact same offer model and UI flow.
 */
public enum RewardCategory {
    STATUS("Status"),
    EQUIPMENT("Equipment"),
    SKILL("Skill");

    private final String label;

    RewardCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}

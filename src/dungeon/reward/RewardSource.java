package dungeon.reward;

/**
 * Origin of a reward offer. Phase 1 uses LEVEL_UP; chest sources are defined
 * here so later chest phases reuse the same RewardOffer and UI pipeline.
 */
public enum RewardSource {
    LEVEL_UP("Level Up", RewardCategory.STATUS),
    MASTERY("Class Mastery", RewardCategory.STATUS),
    STATUS_CHEST("Status Chest", RewardCategory.STATUS),
    EQUIPMENT_CHEST("Equipment Chest", RewardCategory.EQUIPMENT),
    SKILL_CHEST("Skill Chest", RewardCategory.SKILL);

    private final String label;
    private final RewardCategory category;

    RewardSource(String label, RewardCategory category) {
        this.label = label;
        this.category = category;
    }

    public String getLabel() {
        return label;
    }

    public RewardCategory getCategory() {
        return category;
    }
}

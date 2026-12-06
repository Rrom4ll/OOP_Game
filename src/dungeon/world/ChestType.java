package dungeon.world;

import dungeon.reward.RewardCategory;
import dungeon.reward.RewardSource;

/**
 * World chest categories.
 * Phase 2 rolls EQUIPMENT (red burst) and STATUS (green burst);
 * SKILL (blue burst) is declared here so Phase 3 plugs in cleanly.
 */
public enum ChestType {
    EQUIPMENT("Equipment Chest", RewardSource.EQUIPMENT_CHEST),
    STATUS("Status Chest", RewardSource.STATUS_CHEST),
    SKILL("Skill Chest", RewardSource.SKILL_CHEST);

    private final String label;
    private final RewardSource rewardSource;

    ChestType(String label, RewardSource rewardSource) {
        this.label = label;
        this.rewardSource = rewardSource;
    }

    public String getLabel() {
        return label;
    }

    public RewardSource getRewardSource() {
        return rewardSource;
    }

    public RewardCategory getRewardCategory() {
        return rewardSource.getCategory();
    }
}

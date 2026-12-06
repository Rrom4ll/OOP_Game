package dungeon.reward;

/**
 * Reward roll quality tier shared across level-ups, ordinary chests, and optional
 * risk/reward chests (Cursed Chests and Elite-Guarded Vault Chests).
 *
 * Uses the exact same 3-card offer flow, 3 chest categories (Equipment / Status / Skill),
 * and existing item/skill catalogs — never introduces Relics or a fourth reward pool.
 */
public enum RewardQualityTier {
    STANDARD("Standard"),
    IMPROVED("Improved");

    private final String label;

    RewardQualityTier(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isImproved() {
        return this == IMPROVED;
    }
}

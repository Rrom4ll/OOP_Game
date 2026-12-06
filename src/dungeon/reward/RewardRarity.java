package dungeon.reward;

/**
 * Reward rarity tiers shared across level-up and future chest offers.
 * Colors and visual effects belong strictly to the presentation layer
 * and must only be shown after a card is revealed.
 */
public enum RewardRarity {
    NORMAL("Normal", 9000),
    RARE("Rare", 900),
    EPIC("Epic", 90),
    LEGENDARY("Legendary", 10);

    private final String label;
    private final int defaultWeight;

    RewardRarity(String label, int defaultWeight) {
        this.label = label;
        this.defaultWeight = defaultWeight;
    }

    public String getLabel() {
        return label;
    }

    public int getDefaultWeight() {
        return defaultWeight;
    }

    public static RewardRarity roll(java.util.Map<RewardRarity, Integer> weights, int roll) {
        for (RewardRarity rarity : values()) {
            roll -= weights.getOrDefault(rarity, 0);
            if (roll < 0) return rarity;
        }
        throw new IllegalArgumentException("Rarity roll outside the supplied weights");
    }

    public boolean isLegendary() {
        return this == LEGENDARY;
    }
}

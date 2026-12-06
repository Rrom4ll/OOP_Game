package dungeon.world;

import java.util.Locale;

/**
 * Bounded dungeon size presets for procedural Floor 1 generation.
 *
 * NOTE: Dimensions, weights, and enemy/chest/potion bounds below are provisional
 * configurable Phase 5 defaults, NOT final user-locked balance numbers.
 */
public enum DungeonSizePreset {
    SMALL(
            "Small", 25, 19, 30,
            4, 6,   // total enemies (including 2 stationary Guards)
            3, 4,   // world chests
            3, 4,   // healing potions
            1, 2    // mana potions
    ),
    MEDIUM(
            "Medium", 35, 25, 45,
            6, 8,   // total enemies (including 2 stationary Guards)
            4, 5,   // world chests
            4, 5,   // healing potions
            2, 2    // mana potions
    ),
    LARGE(
            "Large", 45, 31, 25,
            8, 10,  // total enemies (including 2 stationary Guards)
            5, 6,   // world chests
            5, 6,   // healing potions
            2, 3    // mana potions
    );

    private final String label;
    private final int width;
    private final int height;
    private final int defaultWeight;
    private final int minEnemies;
    private final int maxEnemies;
    private final int minChests;
    private final int maxChests;
    private final int minHealingPotions;
    private final int maxHealingPotions;
    private final int minManaPotions;
    private final int maxManaPotions;

    DungeonSizePreset(
            String label,
            int width,
            int height,
            int defaultWeight,
            int minEnemies,
            int maxEnemies,
            int minChests,
            int maxChests,
            int minHealingPotions,
            int maxHealingPotions,
            int minManaPotions,
            int maxManaPotions) {
        this.label = label;
        this.width = width;
        this.height = height;
        this.defaultWeight = defaultWeight;
        this.minEnemies = minEnemies;
        this.maxEnemies = maxEnemies;
        this.minChests = minChests;
        this.maxChests = maxChests;
        this.minHealingPotions = minHealingPotions;
        this.maxHealingPotions = maxHealingPotions;
        this.minManaPotions = minManaPotions;
        this.maxManaPotions = maxManaPotions;
    }

    public String getLabel() {
        return label;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public int getDefaultWeight() {
        return defaultWeight;
    }

    public int getMinEnemies() {
        return minEnemies;
    }

    public int getMaxEnemies() {
        return maxEnemies;
    }

    public int getMinChests() {
        return minChests;
    }

    public int getMaxChests() {
        return maxChests;
    }

    public int getMinHealingPotions() {
        return minHealingPotions;
    }

    public int getMaxHealingPotions() {
        return maxHealingPotions;
    }

    public int getMinManaPotions() {
        return minManaPotions;
    }

    public int getMaxManaPotions() {
        return maxManaPotions;
    }

    public String getDimensionsLabel() {
        return width + "x" + height;
    }

    public static DungeonSizePreset parse(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Map size must not be blank (use small, medium, or large)");
        }
        String norm = value.trim().toLowerCase(Locale.ROOT);
        switch (norm) {
            case "small":
            case "s":
            case "25x19":
                return SMALL;
            case "medium":
            case "med":
            case "m":
            case "35x25":
                return MEDIUM;
            case "large":
            case "l":
            case "45x31":
                return LARGE;
            default:
                throw new IllegalArgumentException(
                        "Unsupported map size: " + value + " (use small/25x19, medium/35x25, or large/45x31)");
        }
    }
}

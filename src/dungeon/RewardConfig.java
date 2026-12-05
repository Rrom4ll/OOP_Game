package dungeon;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/**
 * Centralized reward and level-growth configuration.
 *
 * NOTE: All numeric defaults in {@link #DEFAULT} are provisional configurable
 * Phase 1 defaults, NOT final user-locked balance numbers.
 */
public final class RewardConfig {
    // Provisional automatic per-level growth defaults
    public static final int DEFAULT_AUTO_LEVEL_MAX_HP_BONUS = 1;
    public static final int DEFAULT_AUTO_LEVEL_MAX_MANA_BONUS = 1;
    public static final int DEFAULT_AUTO_LEVEL_WP_BONUS = 1;
    public static final int DEFAULT_AUTO_LEVEL_ATK_BONUS = 0;
    public static final int DEFAULT_AUTO_LEVEL_HP_REFILL = 0;
    public static final int DEFAULT_AUTO_LEVEL_MANA_REFILL = 0;

    // Provisional offer & progression cap defaults
    public static final int DEFAULT_OFFER_CARD_COUNT = 3;
    public static final int DEFAULT_MAX_EXP_BONUS_PERCENT = 200; // +200% over 100% base = 300% cap

    // Provisional rarity weights (Normal / Rare / Epic / Legendary = 65 / 25 / 8 / 2)
    public static final int DEFAULT_WEIGHT_NORMAL = RewardRarity.NORMAL.getDefaultWeight();
    public static final int DEFAULT_WEIGHT_RARE = RewardRarity.RARE.getDefaultWeight();
    public static final int DEFAULT_WEIGHT_EPIC = RewardRarity.EPIC.getDefaultWeight();
    public static final int DEFAULT_WEIGHT_LEGENDARY = RewardRarity.LEGENDARY.getDefaultWeight();

    // Provisional chest type weights for Phase 2 (Equipment 50 / Status 50 / Skill 0 until Phase 3)
    public static final int DEFAULT_CHEST_WEIGHT_EQUIPMENT = 50;
    public static final int DEFAULT_CHEST_WEIGHT_STATUS = 50;
    public static final int DEFAULT_CHEST_WEIGHT_SKILL = 0;

    public static final RewardConfig DEFAULT = new RewardConfig(
            DEFAULT_AUTO_LEVEL_MAX_HP_BONUS,
            DEFAULT_AUTO_LEVEL_MAX_MANA_BONUS,
            DEFAULT_AUTO_LEVEL_WP_BONUS,
            DEFAULT_AUTO_LEVEL_ATK_BONUS,
            DEFAULT_AUTO_LEVEL_HP_REFILL,
            DEFAULT_AUTO_LEVEL_MANA_REFILL,
            DEFAULT_OFFER_CARD_COUNT,
            DEFAULT_MAX_EXP_BONUS_PERCENT,
            defaultRarityWeights(),
            defaultChestTypeWeights()
    );

    private final int autoLevelMaxHpBonus;
    private final int autoLevelMaxManaBonus;
    private final int autoLevelWpBonus;
    private final int autoLevelAtkBonus;
    private final int autoLevelHpRefill;
    private final int autoLevelManaRefill;
    private final int offerCardCount;
    private final int maxExpBonusPercent;
    private final Map<RewardRarity, Integer> rarityWeights;
    private final int totalRarityWeight;
    private final Map<ChestType, Integer> chestTypeWeights;
    private final int totalChestTypeWeight;

    public RewardConfig(
            int autoLevelMaxHpBonus,
            int autoLevelMaxManaBonus,
            int autoLevelWpBonus,
            int autoLevelAtkBonus,
            int autoLevelHpRefill,
            int autoLevelManaRefill,
            int offerCardCount,
            int maxExpBonusPercent,
            Map<RewardRarity, Integer> rarityWeights) {
        this(
                autoLevelMaxHpBonus,
                autoLevelMaxManaBonus,
                autoLevelWpBonus,
                autoLevelAtkBonus,
                autoLevelHpRefill,
                autoLevelManaRefill,
                offerCardCount,
                maxExpBonusPercent,
                rarityWeights,
                defaultChestTypeWeights()
        );
    }

    public RewardConfig(
            int autoLevelMaxHpBonus,
            int autoLevelMaxManaBonus,
            int autoLevelWpBonus,
            int autoLevelAtkBonus,
            int autoLevelHpRefill,
            int autoLevelManaRefill,
            int offerCardCount,
            int maxExpBonusPercent,
            Map<RewardRarity, Integer> rarityWeights,
            Map<ChestType, Integer> chestTypeWeights) {
        if (offerCardCount < 1) {
            throw new IllegalArgumentException("offerCardCount must be >= 1");
        }
        if (maxExpBonusPercent < 0) {
            throw new IllegalArgumentException("maxExpBonusPercent must be >= 0");
        }
        this.autoLevelMaxHpBonus = Math.max(0, autoLevelMaxHpBonus);
        this.autoLevelMaxManaBonus = Math.max(0, autoLevelMaxManaBonus);
        this.autoLevelWpBonus = Math.max(0, autoLevelWpBonus);
        this.autoLevelAtkBonus = Math.max(0, autoLevelAtkBonus);
        this.autoLevelHpRefill = Math.max(0, autoLevelHpRefill);
        this.autoLevelManaRefill = Math.max(0, autoLevelManaRefill);
        this.offerCardCount = offerCardCount;
        this.maxExpBonusPercent = maxExpBonusPercent;

        EnumMap<RewardRarity, Integer> weights = new EnumMap<>(RewardRarity.class);
        int total = 0;
        for (RewardRarity rarity : RewardRarity.values()) {
            int w = rarityWeights != null && rarityWeights.containsKey(rarity)
                    ? Math.max(0, rarityWeights.get(rarity))
                    : rarity.getDefaultWeight();
            weights.put(rarity, w);
            total += w;
        }
        if (total <= 0) {
            throw new IllegalArgumentException("Total rarity weight must be positive.");
        }
        this.rarityWeights = Collections.unmodifiableMap(weights);
        this.totalRarityWeight = total;

        EnumMap<ChestType, Integer> cWeights = new EnumMap<>(ChestType.class);
        int cTotal = 0;
        Map<ChestType, Integer> defaults = defaultChestTypeWeights();
        for (ChestType type : ChestType.values()) {
            int w = chestTypeWeights != null && chestTypeWeights.containsKey(type)
                    ? Math.max(0, chestTypeWeights.get(type))
                    : defaults.getOrDefault(type, 0);
            cWeights.put(type, w);
            cTotal += w;
        }
        if (cTotal <= 0) {
            throw new IllegalArgumentException("Total chest type weight must be positive.");
        }
        this.chestTypeWeights = Collections.unmodifiableMap(cWeights);
        this.totalChestTypeWeight = cTotal;
    }

    public static Map<ChestType, Integer> defaultChestTypeWeights() {
        EnumMap<ChestType, Integer> map = new EnumMap<>(ChestType.class);
        map.put(ChestType.EQUIPMENT, DEFAULT_CHEST_WEIGHT_EQUIPMENT);
        map.put(ChestType.STATUS, DEFAULT_CHEST_WEIGHT_STATUS);
        map.put(ChestType.SKILL, DEFAULT_CHEST_WEIGHT_SKILL);
        return Collections.unmodifiableMap(map);
    }

    public static Map<RewardRarity, Integer> defaultRarityWeights() {
        EnumMap<RewardRarity, Integer> map = new EnumMap<>(RewardRarity.class);
        map.put(RewardRarity.NORMAL, DEFAULT_WEIGHT_NORMAL);
        map.put(RewardRarity.RARE, DEFAULT_WEIGHT_RARE);
        map.put(RewardRarity.EPIC, DEFAULT_WEIGHT_EPIC);
        map.put(RewardRarity.LEGENDARY, DEFAULT_WEIGHT_LEGENDARY);
        return Collections.unmodifiableMap(map);
    }

    public int getAutoLevelMaxHpBonus() {
        return autoLevelMaxHpBonus;
    }

    public int getAutoLevelMaxManaBonus() {
        return autoLevelMaxManaBonus;
    }

    public int getAutoLevelWpBonus() {
        return autoLevelWpBonus;
    }

    public int getAutoLevelAtkBonus() {
        return autoLevelAtkBonus;
    }

    public int getAutoLevelHpRefill() {
        return autoLevelHpRefill;
    }

    public int getAutoLevelManaRefill() {
        return autoLevelManaRefill;
    }

    public int getOfferCardCount() {
        return offerCardCount;
    }

    public int getMaxExpBonusPercent() {
        return maxExpBonusPercent;
    }

    public int getRarityWeight(RewardRarity rarity) {
        return rarity == null ? 0 : rarityWeights.getOrDefault(rarity, 0);
    }

    public Map<RewardRarity, Integer> getRarityWeights() {
        return rarityWeights;
    }

    public int getTotalRarityWeight() {
        return totalRarityWeight;
    }

    public RewardRarity rollRarity(Random rng) {
        if (rng == null) {
            throw new IllegalArgumentException("rng must not be null");
        }
        int roll = rng.nextInt(totalRarityWeight);
        int cumulative = 0;
        for (RewardRarity rarity : RewardRarity.values()) {
            cumulative += rarityWeights.getOrDefault(rarity, 0);
            if (roll < cumulative) {
                return rarity;
            }
        }
        return RewardRarity.NORMAL;
    }

    public int getChestTypeWeight(ChestType type) {
        return type == null ? 0 : chestTypeWeights.getOrDefault(type, 0);
    }

    public Map<ChestType, Integer> getChestTypeWeights() {
        return chestTypeWeights;
    }

    public ChestType rollChestType(Random rng) {
        if (rng == null) {
            throw new IllegalArgumentException("rng must not be null");
        }
        int roll = rng.nextInt(totalChestTypeWeight);
        int cumulative = 0;
        for (ChestType type : ChestType.values()) {
            cumulative += chestTypeWeights.getOrDefault(type, 0);
            if (roll < cumulative) {
                return type;
            }
        }
        return ChestType.STATUS;
    }
}

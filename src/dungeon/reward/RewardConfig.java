package dungeon.reward;

import dungeon.skill.Skill;
import dungeon.world.ChestType;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/**
 * Centralized reward, chest-weight, skill-bonus, and level-growth configuration.
 *
 * NOTE: All numeric defaults in {@link #DEFAULT} are provisional configurable
 * defaults, NOT final user-locked balance numbers.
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

    // L1 baseline in basis points (9000 / 900 / 90 / 10). Production uses LevelRarityPolicy.
    public static final int DEFAULT_WEIGHT_NORMAL = RewardRarity.NORMAL.getDefaultWeight();
    public static final int DEFAULT_WEIGHT_RARE = RewardRarity.RARE.getDefaultWeight();
    public static final int DEFAULT_WEIGHT_EPIC = RewardRarity.EPIC.getDefaultWeight();
    public static final int DEFAULT_WEIGHT_LEGENDARY = RewardRarity.LEGENDARY.getDefaultWeight();

    // Provisional chest type weights for Phase 3 (all 3 chest categories active: Equipment 34 / Status 33 / Skill 33)
    public static final int DEFAULT_CHEST_WEIGHT_EQUIPMENT = 34;
    public static final int DEFAULT_CHEST_WEIGHT_STATUS = 33;
    public static final int DEFAULT_CHEST_WEIGHT_SKILL = 33;

    // Provisional regular skill offers rolled per level-up
    public static final int DEFAULT_REGULAR_SKILL_OFFERS_PER_LEVEL = 1;

    // Provisional skill chest rarity base-power modifiers (Normal +0 / Rare +2 / Epic +4 / Legendary +6)
    public static final int DEFAULT_SKILL_BONUS_NORMAL = 0;
    public static final int DEFAULT_SKILL_BONUS_RARE = 2;
    public static final int DEFAULT_SKILL_BONUS_EPIC = 4;
    public static final int DEFAULT_SKILL_BONUS_LEGENDARY = 6;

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
            defaultChestTypeWeights(),
            DEFAULT_REGULAR_SKILL_OFFERS_PER_LEVEL,
            defaultSkillRarityBonuses()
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
    private final int regularSkillOffersPerLevel;
    private final Map<RewardRarity, Integer> skillRarityBonuses;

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
                chestTypeWeights,
                DEFAULT_REGULAR_SKILL_OFFERS_PER_LEVEL,
                defaultSkillRarityBonuses()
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
            Map<ChestType, Integer> chestTypeWeights,
            int regularSkillOffersPerLevel,
            Map<RewardRarity, Integer> skillRarityBonuses) {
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
        this.regularSkillOffersPerLevel = Math.max(0, regularSkillOffersPerLevel);

        EnumMap<RewardRarity, Integer> sBonuses = new EnumMap<>(RewardRarity.class);
        Map<RewardRarity, Integer> defaultSkillBonuses = defaultSkillRarityBonuses();
        for (RewardRarity rarity : RewardRarity.values()) {
            int bonus = skillRarityBonuses != null && skillRarityBonuses.containsKey(rarity)
                    ? Math.max(0, skillRarityBonuses.get(rarity))
                    : defaultSkillBonuses.getOrDefault(rarity, 0);
            sBonuses.put(rarity, bonus);
        }
        this.skillRarityBonuses = Collections.unmodifiableMap(sBonuses);
    }

    public static Map<RewardRarity, Integer> defaultSkillRarityBonuses() {
        EnumMap<RewardRarity, Integer> map = new EnumMap<>(RewardRarity.class);
        map.put(RewardRarity.NORMAL, DEFAULT_SKILL_BONUS_NORMAL);
        map.put(RewardRarity.RARE, DEFAULT_SKILL_BONUS_RARE);
        map.put(RewardRarity.EPIC, DEFAULT_SKILL_BONUS_EPIC);
        map.put(RewardRarity.LEGENDARY, DEFAULT_SKILL_BONUS_LEGENDARY);
        return Collections.unmodifiableMap(map);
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

    public int getRegularSkillOffersPerLevel() {
        return regularSkillOffersPerLevel;
    }

    public int getSkillRarityBonus(RewardRarity rarity) {
        RewardRarity r = rarity != null ? rarity : RewardRarity.NORMAL;
        return skillRarityBonuses.getOrDefault(r, 0);
    }

    public Map<RewardRarity, Integer> getSkillRarityBonuses() {
        return skillRarityBonuses;
    }

    public int getSkillPowerForRarity(Skill skill, RewardRarity rarity) {
        if (skill == null) {
            return 0;
        }
        return Math.max(1, skill.getAttackBonus() + getSkillRarityBonus(rarity));
    }
}

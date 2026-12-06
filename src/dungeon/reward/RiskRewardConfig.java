package dungeon.reward;

import dungeon.world.CurseCostType;
import dungeon.world.CurseSpec;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/**
 * Centralized immutable configuration for Phase 6 optional risk/reward encounters
 * (Elite Goblin variant, Cursed Chest costs, and Improved reward rarity guarantees).
 *
 * NOTE: All multipliers, costs, and rarity weights in {@link #DEFAULT} are provisional
 * configurable Phase 6 defaults, NOT final user-locked balance numbers.
 */
public final class RiskRewardConfig {
    // Provisional Elite Goblin multipliers (applied to existing Goblin base: 12 HP, 5 ATK, 5 EXP, 1 WP)
    public static final double DEFAULT_ELITE_HP_MULTIPLIER = 1.5;      // 12 -> 18 HP
    public static final double DEFAULT_ELITE_ATTACK_MULTIPLIER = 1.4;  // 5  -> 7 ATK
    public static final double DEFAULT_ELITE_EXP_MULTIPLIER = 2.0;     // 5  -> 10 EXP
    public static final double DEFAULT_ELITE_WP_MULTIPLIER = 2.0;      // 1  -> 2 WP

    // Provisional Cursed Chest upfront resource costs
    public static final int DEFAULT_CURSE_HP_COST = 4;
    public static final int DEFAULT_CURSE_MANA_COST = 4;
    public static final int DEFAULT_CURSE_HP_WEIGHT = 60;
    public static final int DEFAULT_CURSE_MANA_WEIGHT = 40;

    // L1 improved basis-point baseline. Production applies bounded LevelRarityPolicy boosts.
    public static final int DEFAULT_IMPROVED_WEIGHT_NORMAL = 8720;
    public static final int DEFAULT_IMPROVED_WEIGHT_RARE = 1125;
    public static final int DEFAULT_IMPROVED_WEIGHT_EPIC = 135;
    public static final int DEFAULT_IMPROVED_WEIGHT_LEGENDARY = 20;
    public static final RewardRarity DEFAULT_GUARANTEED_MIN_RARITY = RewardRarity.RARE;
    public static final int DEFAULT_MIN_GUARANTEED_CARDS = 0;

    // Provisional procedural placement defaults (1 optional Cursed Chest + 1 optional Elite Alcove per map)
    public static final boolean DEFAULT_ENABLE_CURSED_CHESTS = true;
    public static final boolean DEFAULT_ENABLE_ELITE_ROOMS = true;

    public static final RiskRewardConfig DEFAULT = new RiskRewardConfig(
            DEFAULT_ELITE_HP_MULTIPLIER,
            DEFAULT_ELITE_ATTACK_MULTIPLIER,
            DEFAULT_ELITE_EXP_MULTIPLIER,
            DEFAULT_ELITE_WP_MULTIPLIER,
            DEFAULT_CURSE_HP_COST,
            DEFAULT_CURSE_MANA_COST,
            DEFAULT_CURSE_HP_WEIGHT,
            DEFAULT_CURSE_MANA_WEIGHT,
            defaultImprovedRarityWeights(),
            DEFAULT_GUARANTEED_MIN_RARITY,
            DEFAULT_MIN_GUARANTEED_CARDS,
            DEFAULT_ENABLE_CURSED_CHESTS,
            DEFAULT_ENABLE_ELITE_ROOMS
    );

    private final double eliteHpMultiplier;
    private final double eliteAttackMultiplier;
    private final double eliteExpMultiplier;
    private final double eliteWpMultiplier;
    private final int curseHpCost;
    private final int curseManaCost;
    private final int curseHpWeight;
    private final int curseManaWeight;
    private final Map<RewardRarity, Integer> improvedRarityWeights;
    private final int totalImprovedRarityWeight;
    private final RewardRarity guaranteedMinRarity;
    private final int minGuaranteedCards;
    private final boolean enableCursedChests;
    private final boolean enableEliteRooms;

    public RiskRewardConfig(
            double eliteHpMultiplier,
            double eliteAttackMultiplier,
            double eliteExpMultiplier,
            double eliteWpMultiplier,
            int curseHpCost,
            int curseManaCost,
            int curseHpWeight,
            int curseManaWeight,
            Map<RewardRarity, Integer> improvedRarityWeights,
            RewardRarity guaranteedMinRarity,
            int minGuaranteedCards,
            boolean enableCursedChests,
            boolean enableEliteRooms) {
        if (eliteHpMultiplier < 1.0 || eliteAttackMultiplier < 1.0
                || eliteExpMultiplier < 1.0 || eliteWpMultiplier < 1.0) {
            throw new IllegalArgumentException("Elite multipliers must be >= 1.0");
        }
        if (curseHpCost <= 0 || curseManaCost <= 0) {
            throw new IllegalArgumentException("Curse costs must be > 0");
        }
        if (curseHpWeight < 0 || curseManaWeight < 0 || (curseHpWeight + curseManaWeight) <= 0) {
            throw new IllegalArgumentException("Curse cost weights must be non-negative with positive sum");
        }
        if (minGuaranteedCards < 0) {
            throw new IllegalArgumentException("minGuaranteedCards must be >= 0");
        }
        this.eliteHpMultiplier = eliteHpMultiplier;
        this.eliteAttackMultiplier = eliteAttackMultiplier;
        this.eliteExpMultiplier = eliteExpMultiplier;
        this.eliteWpMultiplier = eliteWpMultiplier;
        this.curseHpCost = curseHpCost;
        this.curseManaCost = curseManaCost;
        this.curseHpWeight = curseHpWeight;
        this.curseManaWeight = curseManaWeight;
        this.guaranteedMinRarity = guaranteedMinRarity != null ? guaranteedMinRarity : RewardRarity.RARE;
        this.minGuaranteedCards = minGuaranteedCards;
        this.enableCursedChests = enableCursedChests;
        this.enableEliteRooms = enableEliteRooms;

        EnumMap<RewardRarity, Integer> weights = new EnumMap<>(RewardRarity.class);
        Map<RewardRarity, Integer> defaults = defaultImprovedRarityWeights();
        int total = 0;
        for (RewardRarity r : RewardRarity.values()) {
            int w = improvedRarityWeights != null && improvedRarityWeights.containsKey(r)
                    ? Math.max(0, improvedRarityWeights.get(r))
                    : defaults.getOrDefault(r, 0);
            weights.put(r, w);
            total += w;
        }
        if (total <= 0) {
            throw new IllegalArgumentException("Total improved rarity weight must be positive");
        }
        if (this.minGuaranteedCards > 0) {
            int guaranteedTotal = 0;
            for (RewardRarity r : RewardRarity.values()) {
                if (r.ordinal() >= this.guaranteedMinRarity.ordinal()) {
                    guaranteedTotal += weights.getOrDefault(r, 0);
                }
            }
            if (guaranteedTotal <= 0) {
                throw new IllegalArgumentException(
                        "Improved rarity weights must assign positive weight to at least one rarity >= "
                                + this.guaranteedMinRarity);
            }
        }
        this.improvedRarityWeights = Collections.unmodifiableMap(weights);
        this.totalImprovedRarityWeight = total;
    }

    public static Map<RewardRarity, Integer> defaultImprovedRarityWeights() {
        EnumMap<RewardRarity, Integer> map = new EnumMap<>(RewardRarity.class);
        map.put(RewardRarity.NORMAL, DEFAULT_IMPROVED_WEIGHT_NORMAL);
        map.put(RewardRarity.RARE, DEFAULT_IMPROVED_WEIGHT_RARE);
        map.put(RewardRarity.EPIC, DEFAULT_IMPROVED_WEIGHT_EPIC);
        map.put(RewardRarity.LEGENDARY, DEFAULT_IMPROVED_WEIGHT_LEGENDARY);
        return Collections.unmodifiableMap(map);
    }

    public double getEliteHpMultiplier() {
        return eliteHpMultiplier;
    }

    public double getEliteAttackMultiplier() {
        return eliteAttackMultiplier;
    }

    public double getEliteExpMultiplier() {
        return eliteExpMultiplier;
    }

    public double getEliteWpMultiplier() {
        return eliteWpMultiplier;
    }

    public int computeEliteHp(int baseHp) {
        return Math.max(baseHp + 1, (int) Math.round(baseHp * eliteHpMultiplier));
    }

    public int computeEliteAttack(int baseAttack) {
        return Math.max(baseAttack + 1, (int) Math.round(baseAttack * eliteAttackMultiplier));
    }

    public int computeEliteExp(int baseExp) {
        return Math.max(baseExp + 1, (int) Math.round(baseExp * eliteExpMultiplier));
    }

    public int computeEliteWp(int baseWp) {
        return Math.max(baseWp + 1, (int) Math.round(baseWp * eliteWpMultiplier));
    }

    public int getCurseHpCost() {
        return curseHpCost;
    }

    public int getCurseManaCost() {
        return curseManaCost;
    }

    public int getCurseHpWeight() {
        return curseHpWeight;
    }

    public int getCurseManaWeight() {
        return curseManaWeight;
    }

    public Map<RewardRarity, Integer> getImprovedRarityWeights() {
        return improvedRarityWeights;
    }

    public int getImprovedRarityWeight(RewardRarity rarity) {
        return rarity == null ? 0 : improvedRarityWeights.getOrDefault(rarity, 0);
    }

    public RewardRarity getGuaranteedMinRarity() {
        return guaranteedMinRarity;
    }

    public int getMinGuaranteedCards() {
        return minGuaranteedCards;
    }

    public boolean isEnableCursedChests() {
        return enableCursedChests;
    }

    public boolean isEnableEliteRooms() {
        return enableEliteRooms;
    }

    public CurseSpec rollCurseSpec(Random rng) {
        if (rng == null) {
            throw new IllegalArgumentException("rng must not be null");
        }
        int total = curseHpWeight + curseManaWeight;
        int roll = rng.nextInt(total);
        if (roll < curseHpWeight) {
            return new CurseSpec(CurseCostType.HP, curseHpCost, RewardQualityTier.IMPROVED);
        }
        return new CurseSpec(CurseCostType.MANA, curseManaCost, RewardQualityTier.IMPROVED);
    }

    public RewardRarity rollImprovedRarity(Random rng) {
        if (rng == null) {
            throw new IllegalArgumentException("rng must not be null");
        }
        int roll = rng.nextInt(totalImprovedRarityWeight);
        int cumulative = 0;
        for (RewardRarity r : RewardRarity.values()) {
            cumulative += improvedRarityWeights.getOrDefault(r, 0);
            if (roll < cumulative) {
                return r;
            }
        }
        return RewardRarity.RARE;
    }

    /**
     * Rolls strictly from rarities at or above {@link #guaranteedMinRarity} using improved weights.
     */
    public RewardRarity rollGuaranteedRarity(Random rng) {
        if (rng == null) {
            throw new IllegalArgumentException("rng must not be null");
        }
        int eligibleTotal = 0;
        for (RewardRarity r : RewardRarity.values()) {
            if (r.ordinal() >= guaranteedMinRarity.ordinal()) {
                eligibleTotal += improvedRarityWeights.getOrDefault(r, 0);
            }
        }
        if (eligibleTotal <= 0) {
            return guaranteedMinRarity;
        }
        int roll = rng.nextInt(eligibleTotal);
        int cumulative = 0;
        for (RewardRarity r : RewardRarity.values()) {
            if (r.ordinal() >= guaranteedMinRarity.ordinal()) {
                cumulative += improvedRarityWeights.getOrDefault(r, 0);
                if (roll < cumulative) {
                    return r;
                }
            }
        }
        return guaranteedMinRarity;
    }
}

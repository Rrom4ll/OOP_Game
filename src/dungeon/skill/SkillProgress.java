package dungeon.skill;

import dungeon.reward.RewardRarity;

/**
 * Per-player learned skill state storing exact power in half-units (1.0 power = 2 halves)
 * so duplicate skill upgrades (+half of incoming card's base power, non-compounding)
 * preserve 0.5 increments accurately (e.g. 5 -> 7.5 -> 10, 10 -> 15 -> 20).
 *
 * Provisional rounding rule: exact half-units are retained across upgrades and
 * floored to an integer only when resolved into a combat PendingSkillEffect.
 */
public final class SkillProgress {
    private final Skill skill;
    private final int initialBaseHalves;
    private int currentPowerHalves;
    private int upgradeCount;
    private RewardRarity highestRarity;
    private final boolean learnedFromChest;

    public SkillProgress(Skill skill, int initialPowerHalves, RewardRarity acquiredRarity, boolean learnedFromChest) {
        if (skill == null || initialPowerHalves <= 0) {
            throw new IllegalArgumentException("Invalid SkillProgress");
        }
        this.skill = skill;
        this.initialBaseHalves = initialPowerHalves;
        this.currentPowerHalves = initialPowerHalves;
        this.upgradeCount = 0;
        this.highestRarity = acquiredRarity != null ? acquiredRarity : RewardRarity.NORMAL;
        this.learnedFromChest = learnedFromChest;
    }

    public Skill getSkill() {
        return skill;
    }

    public int getRank() {
        return 1 + upgradeCount;
    }

    public int getUpgradeCount() {
        return upgradeCount;
    }

    public int getInitialBaseHalves() {
        return initialBaseHalves;
    }

    /** Exact stored power in half-units (e.g. 10 = 5.0, 15 = 7.5, 20 = 10.0). */
    public int getCurrentPowerHalves() {
        return currentPowerHalves;
    }

    /** Exact power as a double for inspection/tests (e.g. 7.5). */
    public double getExactPower() {
        return currentPowerHalves / 2.0;
    }

    /** Floored integer combat power applied when creating a cast-time PendingSkillEffect. */
    public int getResolvedCombatPower() {
        return Math.max(1, currentPowerHalves / 2);
    }

    public String getFormattedPower() {
        return formatHalves(currentPowerHalves);
    }

    public RewardRarity getHighestRarity() {
        return highestRarity;
    }

    public boolean isLearnedFromChest() {
        return learnedFromChest;
    }

    /**
     * Adds HALF of the incoming card's original base power (including that card's rarity)
     * without compounding current upgraded power.
     * In half-units, half of integer {@code incomingCardBasePower} is exact {@code incomingCardBasePower}.
     */
    public int applyDuplicateHalfBase(int incomingCardBasePower, RewardRarity incomingRarity) {
        if (incomingCardBasePower <= 0) {
            return 0;
        }
        int deltaHalves = incomingCardBasePower;
        currentPowerHalves += deltaHalves;
        upgradeCount++;
        if (incomingRarity != null && incomingRarity.ordinal() > highestRarity.ordinal()) {
            highestRarity = incomingRarity;
        }
        return deltaHalves;
    }

    public static String formatHalves(int halves) {
        if (halves % 2 == 0) {
            return Integer.toString(halves / 2);
        }
        return (halves / 2) + ".5";
    }
}

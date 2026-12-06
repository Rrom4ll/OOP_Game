package dungeon.world;

import dungeon.game.Player;
import dungeon.reward.RewardConfig;
import dungeon.reward.RewardQualityTier;
import dungeon.reward.RewardRarity;
import dungeon.reward.RiskRewardConfig;

/**
 * Immutable upfront curse terms displayed BEFORE a player confirms opening a Cursed Chest.
 *
 * HP costs require strictly more HP than the cost (non-lethal, preventing death bypasses),
 * and Mana costs require at least the exact Mana amount. Never reveals the chest's hidden
 * Equipment / Status / Skill category or any card rarity before confirmation.
 */
public final class CurseSpec {
    private final CurseCostType costType;
    private final int costAmount;
    private final RewardQualityTier rewardQuality;

    public CurseSpec(CurseCostType costType, int costAmount) {
        this(costType, costAmount, RewardQualityTier.IMPROVED);
    }

    public CurseSpec(CurseCostType costType, int costAmount, RewardQualityTier rewardQuality) {
        if (costType == null) {
            throw new IllegalArgumentException("costType must not be null");
        }
        if (costAmount <= 0) {
            throw new IllegalArgumentException("costAmount must be > 0");
        }
        this.costType = costType;
        this.costAmount = costAmount;
        this.rewardQuality = rewardQuality != null ? rewardQuality : RewardQualityTier.IMPROVED;
    }

    public CurseCostType getCostType() {
        return costType;
    }

    public int getCostAmount() {
        return costAmount;
    }

    public RewardQualityTier getRewardQuality() {
        return rewardQuality;
    }

    /**
     * Returns true iff {@code player} is alive and can pay this curse without dying or underflowing.
     */
    public boolean canAfford(Player player) {
        if (player == null || !player.isAlive()) {
            return false;
        }
        if (costType == CurseCostType.HP) {
            return player.getHp() > costAmount;
        }
        return player.getMana() >= costAmount;
    }

    public String getCannotAffordReason(Player player) {
        if (player == null || !player.isAlive()) {
            return "Cannot accept curse while defeated.";
        }
        if (costType == CurseCostType.HP) {
            return "Not enough HP to survive this curse (requires > " + costAmount
                    + " HP; current: " + player.getHp() + "/" + player.getMaxHp() + ").";
        }
        return "Not enough Mana to break this curse (requires " + costAmount
                + " Mana; current: " + player.getMana() + "/" + player.getMaxMana() + ").";
    }

    public String formatCostLabel() {
        return "-" + costAmount + " " + costType.getLabel();
    }

    public String formatResourceTransition(Player player) {
        if (player == null) {
            return formatCostLabel();
        }
        if (costType == CurseCostType.HP) {
            int after = Math.max(0, player.getHp() - costAmount);
            return "HP: " + player.getHp() + "/" + player.getMaxHp() + " -> " + after + "/" + player.getMaxHp();
        }
        int after = Math.max(0, player.getMana() - costAmount);
        return "Mana: " + player.getMana() + "/" + player.getMaxMana() + " -> " + after + "/" + player.getMaxMana();
    }

    public String formatGuaranteeSummary() {
        return formatGuaranteeSummary(RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT);
    }

    /**
     * Derives the player-facing reward guarantee directly from the active {@link RewardConfig}
     * and {@link RiskRewardConfig} so displayed promises never contradict configured behavior.
     */
    public String formatGuaranteeSummary(RewardConfig rewardConfig, RiskRewardConfig riskConfig) {
        RewardConfig rCfg = rewardConfig != null ? rewardConfig : RewardConfig.DEFAULT;
        RiskRewardConfig risk = riskConfig != null ? riskConfig : RiskRewardConfig.DEFAULT;
        int cardCount = rCfg.getOfferCardCount();
        int minGuaranteed = Math.min(cardCount, risk.getMinGuaranteedCards());
        RewardRarity floor = risk.getGuaranteedMinRarity();
        String floorLabel = formatRarityFloor(floor);
        if (minGuaranteed <= 0) {
            return "Boosted rarity odds across " + cardCount + " cards (Equipment/Status/Skill chest)";
        }
        String countPhrase = minGuaranteed == 1
                ? ("Guaranteed at least 1 " + floorLabel + " card")
                : ("Guaranteed at least " + minGuaranteed + " " + floorLabel + " cards");
        return countPhrase + " & boosted rarity odds (" + cardCount + "-card Equipment/Status/Skill chest)";
    }

    public String formatGuaranteeHeadline(RewardConfig rewardConfig, RiskRewardConfig riskConfig) {
        return formatGuaranteeHeadlineStatic(rewardConfig, riskConfig);
    }

    public static String formatGuaranteeHeadlineStatic(RewardConfig rewardConfig, RiskRewardConfig riskConfig) {
        RewardConfig rCfg = rewardConfig != null ? rewardConfig : RewardConfig.DEFAULT;
        RiskRewardConfig risk = riskConfig != null ? riskConfig : RiskRewardConfig.DEFAULT;
        int minGuaranteed = Math.min(rCfg.getOfferCardCount(), risk.getMinGuaranteedCards());
        if (minGuaranteed <= 0) {
            return "BOOSTED RARITY ODDS";
        }
        String floorUpper = formatRarityFloor(risk.getGuaranteedMinRarity()).toUpperCase();
        return minGuaranteed == 1
                ? (floorUpper + " GUARANTEED")
                : (minGuaranteed + "x " + floorUpper + " GUARANTEED");
    }

    public String formatGuaranteeBody(RewardConfig rewardConfig, RiskRewardConfig riskConfig) {
        RewardConfig rCfg = rewardConfig != null ? rewardConfig : RewardConfig.DEFAULT;
        RiskRewardConfig risk = riskConfig != null ? riskConfig : RiskRewardConfig.DEFAULT;
        int cardCount = rCfg.getOfferCardCount();
        int minGuaranteed = Math.min(cardCount, risk.getMinGuaranteedCards());
        String floorLabel = formatRarityFloor(risk.getGuaranteedMinRarity());
        String cardWord = cardCount == 1 ? "1 card" : (cardCount + " cards");
        if (minGuaranteed <= 0) {
            return "Boosted higher-rarity odds across " + cardWord + ".";
        }
        String minPhrase = minGuaranteed == 1
                ? ("At least 1 " + floorLabel + " card")
                : ("At least " + minGuaranteed + " " + floorLabel + " cards");
        return minPhrase + " with boosted higher-rarity odds across " + cardWord + ".";
    }

    public String formatShortGuaranteeTag(RewardConfig rewardConfig, RiskRewardConfig riskConfig) {
        RewardConfig rCfg = rewardConfig != null ? rewardConfig : RewardConfig.DEFAULT;
        RiskRewardConfig risk = riskConfig != null ? riskConfig : RiskRewardConfig.DEFAULT;
        int minGuaranteed = Math.min(rCfg.getOfferCardCount(), risk.getMinGuaranteedCards());
        if (minGuaranteed <= 0) {
            return "Boosted odds";
        }
        String floorLabel = formatRarityFloor(risk.getGuaranteedMinRarity());
        return minGuaranteed == 1 ? floorLabel : (minGuaranteed + "x " + floorLabel);
    }

    private static String formatRarityFloor(RewardRarity floor) {
        RewardRarity r = floor != null ? floor : RewardRarity.RARE;
        return r == RewardRarity.LEGENDARY ? r.getLabel() : (r.getLabel() + "+");
    }
}

package dungeon.world;

import dungeon.game.Player;
import dungeon.reward.RewardConfig;
import dungeon.reward.RiskRewardConfig;

/**
 * Immutable active risk-confirmation prompt presented BEFORE committing to a Cursed Chest.
 *
 * Exposes exact resource cost, affordability, and improved rarity guarantee without ever
 * leaking the chest's hidden Equipment / Status / Skill category or card rarities.
 */
public final class RiskPrompt {
    private final Chest chest;
    private final CurseSpec curse;
    private final RewardConfig rewardConfig;
    private final RiskRewardConfig riskConfig;

    public RiskPrompt(Chest chest, CurseSpec curse) {
        this(chest, curse, RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT);
    }

    public RiskPrompt(Chest chest, CurseSpec curse, RewardConfig rewardConfig, RiskRewardConfig riskConfig) {
        if (chest == null) {
            throw new IllegalArgumentException("chest must not be null");
        }
        if (curse == null) {
            throw new IllegalArgumentException("curse must not be null");
        }
        this.chest = chest;
        this.curse = curse;
        this.rewardConfig = rewardConfig != null ? rewardConfig : RewardConfig.DEFAULT;
        this.riskConfig = riskConfig != null ? riskConfig : RiskRewardConfig.DEFAULT;
    }

    public Chest getChest() {
        return chest;
    }

    public CurseSpec getCurse() {
        return curse;
    }

    public String getTitle() {
        return "CURSED CHEST [RISK]";
    }

    public String getCostLine() {
        return "Cost: " + curse.formatCostLabel() + " (" + curse.getCostType().getSealName() + ")";
    }

    public String getGuaranteeLine() {
        return "Guarantee: " + curse.formatGuaranteeSummary(rewardConfig, riskConfig);
    }

    public String getGuaranteeHeadline() {
        return curse.formatGuaranteeHeadline(rewardConfig, riskConfig);
    }

    public String getGuaranteeBody() {
        return curse.formatGuaranteeBody(rewardConfig, riskConfig);
    }

    public String getShortGuaranteeTag() {
        return curse.formatShortGuaranteeTag(rewardConfig, riskConfig);
    }

    public String getCategoryPrivacyLine() {
        return "Chest category stays hidden until opened (Equipment / Status / Skill).";
    }

    public boolean canAfford(Player player) {
        return curse.canAfford(player);
    }

    public String getCannotAffordReason(Player player) {
        return curse.getCannotAffordReason(player);
    }

    public String getResourcePreview(Player player) {
        return curse.formatResourceTransition(player);
    }
}

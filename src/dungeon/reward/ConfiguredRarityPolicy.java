package dungeon.reward;

import java.util.Map;

/** Explicit fixed weights for scripted review scenarios and reproducible calibration tests. */
public final class ConfiguredRarityPolicy implements RarityPolicy {
    private final RewardConfig config;
    public ConfiguredRarityPolicy(RewardConfig config) { this.config = config; }
    @Override
    public Map<RewardRarity, Integer> weights(int level, RewardQualityTier quality, RiskRewardConfig risk) {
        return quality != null && quality.isImproved() ? risk.getImprovedRarityWeights() : config.getRarityWeights();
    }
}

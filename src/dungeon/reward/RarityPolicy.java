package dungeon.reward;

import java.util.Map;

/** Independent rarity distribution; content de-duplication must never change these weights. */
public interface RarityPolicy {
    Map<RewardRarity, Integer> weights(int playerLevel, RewardQualityTier quality, RiskRewardConfig risk);
}

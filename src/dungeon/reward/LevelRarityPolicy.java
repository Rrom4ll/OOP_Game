package dungeon.reward;

import java.util.EnumMap;
import java.util.Map;

/** Basis-point weights evaluated at offer creation, including the CURRENT level when a chest opens. */
public final class LevelRarityPolicy implements RarityPolicy {
    @Override
    public Map<RewardRarity, Integer> weights(int level, RewardQualityTier quality, RiskRewardConfig risk) {
        double x = Math.max(0, Math.min(1, (level - 1L) / 19.0));
        double rare = 9 + 11 * x;
        double epic = .9 + 6.1 * Math.pow(x, 1.5);
        double legendary = .1 + .9 * x * x;
        if (quality != null && quality.isImproved()) {
            rare *= 1.25;
            epic *= 1.5;
            legendary = Math.min(2, legendary * 2);
        }
        int r = (int) Math.round(rare * 100), e = (int) Math.round(epic * 100);
        int l = (int) Math.round(legendary * 100);
        EnumMap<RewardRarity, Integer> result = new EnumMap<>(RewardRarity.class);
        result.put(RewardRarity.NORMAL, 10000 - r - e - l);
        result.put(RewardRarity.RARE, r);
        result.put(RewardRarity.EPIC, e);
        result.put(RewardRarity.LEGENDARY, l);
        return Map.copyOf(result);
    }
}

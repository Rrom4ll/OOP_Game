package dungeon;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Generates stable reward offers from a seeded gameplay RNG and catalog pool.
 *
 * Strictly filters ineligible definitions (never falls back to re-adding
 * unusable pure heals when resources are full; returns {@code null} if no
 * eligible definition exists). Prefers distinct definitions within an offer
 * and safely reuses eligible definitions with bounded rarity variation when a
 * small pool (such as Phase 2's 2-item equipment pool) has fewer definitions
 * than the offer size.
 */
public final class RewardGenerator {
    private static final int MAX_DUPLICATE_PAIR_RETRIES = 4;

    private final RewardConfig config;
    private final SkillRegistry skillRegistry;

    public RewardGenerator() {
        this(RewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY);
    }

    public RewardGenerator(RewardConfig config) {
        this(config, SkillCatalog.DEFAULT_REGISTRY);
    }

    public RewardGenerator(RewardConfig config, SkillRegistry skillRegistry) {
        this.config = config != null ? config : RewardConfig.DEFAULT;
        this.skillRegistry = skillRegistry != null ? skillRegistry : SkillCatalog.DEFAULT_REGISTRY;
    }

    public RewardConfig getConfig() {
        return config;
    }

    public SkillRegistry getSkillRegistry() {
        return skillRegistry;
    }

    /**
     * Pure read-only check verifying that at least one reward definition in {@code source}'s
     * pool is currently eligible for {@code player} before committing an upfront curse cost.
     */
    public boolean hasEligibleDefinition(RewardSource source, Player player) {
        if (source == null || player == null || !player.isAlive()) {
            return false;
        }
        List<RewardDefinition> pool = source.getCategory() == RewardCategory.SKILL
                ? RewardCatalog.buildSkillPool(skillRegistry)
                : RewardCatalog.getDefinitions(source.getCategory());
        for (RewardDefinition def : pool) {
            if (def != null && def.isEligible(player, config)) {
                return true;
            }
        }
        return false;
    }

    public RewardOffer generateOffer(RewardSource source, int sourceLevel, Player player, Random rng) {
        return generateOffer(source, sourceLevel, player, rng, RewardQualityTier.STANDARD, RiskRewardConfig.DEFAULT);
    }

    public RewardOffer generateOffer(
            RewardSource source,
            int sourceLevel,
            Player player,
            Random rng,
            RewardQualityTier qualityTier,
            RiskRewardConfig riskConfig) {
        if (source == null || player == null || rng == null) {
            return null;
        }
        List<RewardDefinition> pool = source.getCategory() == RewardCategory.SKILL
                ? RewardCatalog.buildSkillPool(skillRegistry)
                : RewardCatalog.getDefinitions(source.getCategory());
        return generateFromPool(source, sourceLevel, pool, player, rng, qualityTier, riskConfig);
    }

    public RewardOffer generateFromPool(
            RewardSource source,
            int sourceLevel,
            List<RewardDefinition> pool,
            Player player,
            Random rng) {
        return generateFromPool(source, sourceLevel, pool, player, rng, RewardQualityTier.STANDARD, RiskRewardConfig.DEFAULT);
    }

    public RewardOffer generateFromPool(
            RewardSource source,
            int sourceLevel,
            List<RewardDefinition> pool,
            Player player,
            Random rng,
            RewardQualityTier qualityTier,
            RiskRewardConfig riskConfig) {
        if (source == null || pool == null || pool.isEmpty() || player == null || rng == null) {
            return null;
        }
        RewardQualityTier tier = qualityTier != null ? qualityTier : RewardQualityTier.STANDARD;
        RiskRewardConfig rCfg = riskConfig != null ? riskConfig : RiskRewardConfig.DEFAULT;
        boolean improved = tier.isImproved();

        List<RewardDefinition> eligible = new ArrayList<>();
        for (RewardDefinition def : pool) {
            if (def != null && def.isEligible(player, config)) {
                eligible.add(def);
            }
        }
        if (eligible.isEmpty()) {
            // Never offer unusable ineligible cards (e.g. pure heals at full HP/Mana).
            return null;
        }

        int count = config.getOfferCardCount();
        List<RewardDefinition> remainingDistinct = new ArrayList<>(eligible);
        List<RewardDefinition> pickedDefs = new ArrayList<>(count);
        List<RewardCard> rolledCards = new ArrayList<>(count);

        for (int i = 0; i < count; i++) {
            RewardDefinition picked;
            boolean reusedDefinition = false;
            if (!remainingDistinct.isEmpty()) {
                int idx = rng.nextInt(remainingDistinct.size());
                picked = remainingDistinct.remove(idx);
            } else {
                // Honest small pool (fewer eligible definitions than offer size): reuse safely without looping.
                picked = eligible.get(rng.nextInt(eligible.size()));
                reusedDefinition = true;
            }
            RewardRarity rarity = improved ? rCfg.rollImprovedRarity(rng) : config.rollRarity(rng);
            if (reusedDefinition) {
                for (int attempt = 0; attempt < MAX_DUPLICATE_PAIR_RETRIES
                        && containsPair(rolledCards, picked.getId(), rarity); attempt++) {
                    rarity = improved ? rCfg.rollImprovedRarity(rng) : config.rollRarity(rng);
                }
            }
            pickedDefs.add(picked);
            rolledCards.add(picked.createCard(rarity, config));
        }

        // Enforce guaranteed minimum rarity floor on IMPROVED risk/reward offers (using existing rarity tiers)
        if (improved && rCfg.getMinGuaranteedCards() > 0 && !rolledCards.isEmpty()) {
            int minOrd = rCfg.getGuaranteedMinRarity().ordinal();
            int qualified = 0;
            for (RewardCard c : rolledCards) {
                if (c.getRarity().ordinal() >= minOrd) {
                    qualified++;
                }
            }
            int needed = Math.min(rolledCards.size(), rCfg.getMinGuaranteedCards()) - qualified;
            for (int u = 0; u < needed; u++) {
                List<Integer> belowIndices = new ArrayList<>();
                for (int idx = 0; idx < rolledCards.size(); idx++) {
                    if (rolledCards.get(idx).getRarity().ordinal() < minOrd) {
                        belowIndices.add(idx);
                    }
                }
                if (belowIndices.isEmpty()) {
                    break;
                }
                int slot = belowIndices.get(rng.nextInt(belowIndices.size()));
                RewardDefinition def = pickedDefs.get(slot);
                RewardRarity upgraded = rCfg.rollGuaranteedRarity(rng);
                for (int attempt = 0; attempt < MAX_DUPLICATE_PAIR_RETRIES
                        && containsPairExcept(rolledCards, slot, def.getId(), upgraded); attempt++) {
                    upgraded = rCfg.rollGuaranteedRarity(rng);
                }
                rolledCards.set(slot, def.createCard(upgraded, config));
            }
        }

        String title;
        if (source == RewardSource.LEVEL_UP && sourceLevel > 0) {
            title = "LEVEL " + sourceLevel + " REWARD";
        } else {
            title = improved ? (source.getLabel().toUpperCase() + " [IMPROVED]") : source.getLabel().toUpperCase();
        }
        return new RewardOffer(source, sourceLevel, title, rolledCards, tier);
    }

    private static boolean containsPair(List<RewardCard> cards, String defId, RewardRarity rarity) {
        return containsPairExcept(cards, -1, defId, rarity);
    }

    private static boolean containsPairExcept(List<RewardCard> cards, int skipIndex, String defId, RewardRarity rarity) {
        for (int i = 0; i < cards.size(); i++) {
            if (i == skipIndex) {
                continue;
            }
            RewardCard existing = cards.get(i);
            if (existing.getDefinitionId().equals(defId) && existing.getRarity() == rarity) {
                return true;
            }
        }
        return false;
    }
}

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

    public RewardOffer generateOffer(RewardSource source, int sourceLevel, Player player, Random rng) {
        if (source == null || player == null || rng == null) {
            return null;
        }
        List<RewardDefinition> pool = source.getCategory() == RewardCategory.SKILL
                ? RewardCatalog.buildSkillPool(skillRegistry)
                : RewardCatalog.getDefinitions(source.getCategory());
        return generateFromPool(source, sourceLevel, pool, player, rng);
    }

    public RewardOffer generateFromPool(
            RewardSource source,
            int sourceLevel,
            List<RewardDefinition> pool,
            Player player,
            Random rng) {
        if (source == null || pool == null || pool.isEmpty() || player == null || rng == null) {
            return null;
        }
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
            RewardRarity rarity = config.rollRarity(rng);
            if (reusedDefinition) {
                for (int attempt = 0; attempt < MAX_DUPLICATE_PAIR_RETRIES
                        && containsPair(rolledCards, picked.getId(), rarity); attempt++) {
                    rarity = config.rollRarity(rng);
                }
            }
            rolledCards.add(picked.createCard(rarity, config));
        }

        String title;
        if (source == RewardSource.LEVEL_UP && sourceLevel > 0) {
            title = "LEVEL " + sourceLevel + " REWARD";
        } else {
            title = source.getLabel().toUpperCase();
        }
        return new RewardOffer(source, sourceLevel, title, rolledCards);
    }

    private static boolean containsPair(List<RewardCard> cards, String defId, RewardRarity rarity) {
        for (RewardCard existing : cards) {
            if (existing.getDefinitionId().equals(defId) && existing.getRarity() == rarity) {
                return true;
            }
        }
        return false;
    }
}

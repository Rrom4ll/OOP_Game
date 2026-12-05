package dungeon;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Generates stable reward offers from a seeded gameplay RNG and catalog pool.
 * Filters ineligible definitions (such as pure healing when already full),
 * prefers distinct definitions within an offer, and safely avoids infinite
 * loops if a pool has fewer eligible definitions than the offer size.
 */
public final class RewardGenerator {
    private final RewardConfig config;

    public RewardGenerator() {
        this(RewardConfig.DEFAULT);
    }

    public RewardGenerator(RewardConfig config) {
        this.config = config != null ? config : RewardConfig.DEFAULT;
    }

    public RewardConfig getConfig() {
        return config;
    }

    public RewardOffer generateOffer(RewardSource source, int sourceLevel, Player player, Random rng) {
        if (source == null || player == null || rng == null) {
            return null;
        }
        List<RewardDefinition> pool = RewardCatalog.getDefinitions(source.getCategory());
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
            // Defensive fallback so generation can never loop or fail on an exhausted filter.
            for (RewardDefinition def : pool) {
                if (def != null) {
                    eligible.add(def);
                }
            }
        }
        if (eligible.isEmpty()) {
            return null;
        }

        int count = config.getOfferCardCount();
        List<RewardDefinition> remainingDistinct = new ArrayList<>(eligible);
        List<RewardCard> rolledCards = new ArrayList<>(count);

        for (int i = 0; i < count; i++) {
            RewardDefinition picked;
            if (!remainingDistinct.isEmpty()) {
                int idx = rng.nextInt(remainingDistinct.size());
                picked = remainingDistinct.remove(idx);
            } else {
                // Fewer distinct eligible definitions than offer size: allow repeat without looping.
                picked = eligible.get(rng.nextInt(eligible.size()));
            }
            RewardRarity rarity = config.rollRarity(rng);
            rolledCards.add(picked.createCard(rarity, config));
        }

        String title = source == RewardSource.LEVEL_UP && sourceLevel > 0
                ? "LEVEL " + sourceLevel + " REWARD"
                : source.getLabel().toUpperCase() + " REWARD";
        return new RewardOffer(source, sourceLevel, title, rolledCards);
    }
}

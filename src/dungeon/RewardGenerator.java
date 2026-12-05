package dungeon;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Rolls rarity once per card. Prefer different content, never improve rarity to avoid duplicates. */
public final class RewardGenerator {
    private final RewardConfig config;
    private final SkillRegistry skillRegistry;
    private final RarityPolicy rarityPolicy;

    public RewardGenerator() { this(RewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY); }
    public RewardGenerator(RewardConfig config) { this(config, SkillCatalog.DEFAULT_REGISTRY); }
    public RewardGenerator(RewardConfig config, SkillRegistry registry) {
        this(config, registry, config == null || config == RewardConfig.DEFAULT
                ? new LevelRarityPolicy() : new ConfiguredRarityPolicy(config));
    }
    public RewardGenerator(RewardConfig config, SkillRegistry registry, RarityPolicy policy) {
        this.config = config != null ? config : RewardConfig.DEFAULT;
        this.skillRegistry = registry != null ? registry : SkillCatalog.DEFAULT_REGISTRY;
        this.rarityPolicy = policy != null ? policy : new LevelRarityPolicy();
    }
    public RewardConfig getConfig() { return config; }
    public SkillRegistry getSkillRegistry() { return skillRegistry; }
    public RarityPolicy getRarityPolicy() { return rarityPolicy; }

    private List<RewardDefinition> pool(RewardSource source) {
        return source.getCategory() == RewardCategory.SKILL
                ? RewardCatalog.buildSkillPool(skillRegistry) : RewardCatalog.getDefinitions(source.getCategory());
    }
    public boolean hasEligibleDefinition(RewardSource source, Player player) {
        if (source == null || player == null || !player.isAlive()) return false;
        for (RewardDefinition def : pool(source)) if (def.isEligible(player, config)) return true;
        return false;
    }
    public RewardOffer generateOffer(RewardSource source, int level, Player player, Random rng) {
        return generateOffer(source, level, player, rng, RewardQualityTier.STANDARD, RiskRewardConfig.DEFAULT);
    }
    public RewardOffer generateOffer(RewardSource source, int level, Player player, Random rng,
                                     RewardQualityTier quality, RiskRewardConfig risk) {
        return source == null ? null : generateFromPool(source, level, pool(source), player, rng, quality, risk);
    }
    public RewardOffer generateFromPool(RewardSource source, int level, List<RewardDefinition> pool,
                                        Player player, Random rng) {
        return generateFromPool(source, level, pool, player, rng, RewardQualityTier.STANDARD, RiskRewardConfig.DEFAULT);
    }
    public RewardOffer generateFromPool(RewardSource source, int level, List<RewardDefinition> pool,
                                        Player player, Random rng, RewardQualityTier quality, RiskRewardConfig risk) {
        if (source == null || pool == null || player == null || !player.isAlive() || rng == null) return null;
        RewardQualityTier tier = quality != null ? quality : RewardQualityTier.STANDARD;
        RiskRewardConfig rc = risk != null ? risk : RiskRewardConfig.DEFAULT;
        List<RewardDefinition> eligible = new ArrayList<>();
        for (RewardDefinition def : pool) if (def != null && def.isEligible(player, config)) eligible.add(def);
        if (eligible.isEmpty()) return null;
        // Chest hoarding is intentional: use player.getLevel() NOW, not the floor-entry level.
        Map<RewardRarity, Integer> weights = rarityPolicy.weights(player.getLevel(), tier, rc);
        int total = 0;
        for (RewardRarity rarity : RewardRarity.values()) {
            if (eligible.stream().anyMatch(d -> d.supportsRarity(rarity))) total += weights.getOrDefault(rarity, 0);
        }
        if (total <= 0) return null;
        Set<String> used = new HashSet<>();
        List<RewardCard> cards = new ArrayList<>();
        for (int slot = 0; slot < config.getOfferCardCount(); slot++) {
            int roll = rng.nextInt(total);
            RewardRarity rolled = null;
            for (RewardRarity rarity : RewardRarity.values()) {
                if (!eligible.stream().anyMatch(d -> d.supportsRarity(rarity))) continue;
                roll -= weights.getOrDefault(rarity, 0);
                if (roll < 0) { rolled = rarity; break; }
            }
            if (rolled == null) throw new IllegalStateException("Invalid rarity weights");
            List<RewardDefinition> choices = new ArrayList<>();
            for (RewardDefinition d : eligible) if (d.supportsRarity(rolled) && !used.contains(d.getId())) choices.add(d);
            if (choices.isEmpty()) for (RewardDefinition d : eligible) if (d.supportsRarity(rolled)) choices.add(d);
            int contentTotal = choices.stream().mapToInt(d -> Math.max(1, d.selectionWeight(player))).sum();
            int contentRoll = rng.nextInt(contentTotal);
            RewardDefinition picked = choices.get(choices.size() - 1);
            for (RewardDefinition d : choices) {
                contentRoll -= Math.max(1, d.selectionWeight(player));
                if (contentRoll < 0) { picked = d; break; }
            }
            used.add(picked.getId());
            cards.add(picked.createCardFor(player, rolled, config));
        }
        // Explicit custom guarantees remain available for scripted scenarios. Production default is zero.
        int required = tier.isImproved() ? Math.min(cards.size(), rc.getMinGuaranteedCards()) : 0;
        long qualified = cards.stream().filter(c -> c.getRarity().ordinal() >= rc.getGuaranteedMinRarity().ordinal()).count();
        for (int i = 0; i < cards.size() && qualified < required; i++) {
            if (cards.get(i).getRarity().ordinal() >= rc.getGuaranteedMinRarity().ordinal()) continue;
            RewardRarity guaranteed = rc.rollGuaranteedRarity(rng);
            RewardDefinition replacement = null;
            for (RewardDefinition d : eligible) if (d.supportsRarity(guaranteed)) {
                if (replacement == null || d.getId().equals(cards.get(i).getDefinitionId())) replacement = d;
                if (d.getId().equals(cards.get(i).getDefinitionId())) break;
            }
            if (replacement != null) { cards.set(i, replacement.createCardFor(player, guaranteed, config)); qualified++; }
        }
        String title = source == RewardSource.LEVEL_UP && level > 0 ? "LEVEL " + level + " REWARD"
                : source.getLabel().toUpperCase(java.util.Locale.ROOT) + (tier.isImproved() ? " [IMPROVED]" : "");
        return new RewardOffer(source, level, title, cards, tier);
    }
}

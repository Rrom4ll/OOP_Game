package dungeon.reward;

import dungeon.game.Player;
import dungeon.skill.SkillCatalog;
import dungeon.skill.SkillRegistry;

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
        return source == null ? null : roll(source, level, pool(source), player, rng, quality, risk, true);
    }
    public RewardOffer generateFromPool(RewardSource source, int level, List<RewardDefinition> pool,
                                        Player player, Random rng) {
        return generateFromPool(source, level, pool, player, rng, RewardQualityTier.STANDARD, RiskRewardConfig.DEFAULT);
    }
    public RewardOffer generateFromPool(RewardSource source, int level, List<RewardDefinition> pool,
                                        Player player, Random rng, RewardQualityTier quality, RiskRewardConfig risk) {
        return roll(source, level, pool, player, rng, quality, risk, false);
    }
    private RewardOffer roll(RewardSource source, int level, List<RewardDefinition> pool,
                             Player player, Random rng, RewardQualityTier quality, RiskRewardConfig risk,
                             boolean allowAccessories) {
        if (source == null || pool == null || player == null || !player.isAlive() || rng == null) return null;
        RewardQualityTier tier = quality != null ? quality : RewardQualityTier.STANDARD;
        RiskRewardConfig rc = risk != null ? risk : RiskRewardConfig.DEFAULT;
        List<RewardDefinition> eligible = new ArrayList<>();
        for (RewardDefinition def : pool) if (def != null && def.isEligible(player, config)) eligible.add(def);
        if (eligible.isEmpty()) return null;
        // Chest hoarding is intentional: use player.getLevel() NOW, not the floor-entry level.
        Map<RewardRarity, Integer> weights = rarityPolicy.weights(player.getLevel(), tier, rc);
        Map<RewardRarity, Integer> supported = new java.util.EnumMap<>(RewardRarity.class);
        for (RewardRarity rarity : RewardRarity.values()) {
            if (eligible.stream().anyMatch(d -> d.supportsRarity(rarity))) {
                supported.put(rarity, weights.getOrDefault(rarity, 0));
            }
        }
        int total = supported.values().stream().mapToInt(Integer::intValue).sum();
        if (total <= 0) return null;
        Set<String> used = new HashSet<>();
        List<RewardCard> cards = new ArrayList<>();
        for (int slot = 0; slot < config.getOfferCardCount(); slot++) {
            RewardRarity rolled = RewardRarity.roll(supported, rng.nextInt(total));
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
        // Roll after base rewards so the original rarity and improved guarantees survive.
        if (allowAccessories && source.getCategory() == RewardCategory.EQUIPMENT && cards.size() == 3
                && cards.stream().allMatch(EquipmentRewardCard.class::isInstance)
                && rng.nextInt(100) < (tier.isImproved() ? 75 : 50)) {
            int at = rng.nextInt(cards.size());
            var kinds = dungeon.item.EquipmentCatalog.accessories();
            cards.set(at, new EquipmentRewardCard(kinds.get(rng.nextInt(kinds.size())), cards.get(at).getRarity()));
        }
        String title = source == RewardSource.LEVEL_UP && level > 0 ? "LEVEL " + level + " REWARD"
                : source.getLabel().toUpperCase(java.util.Locale.ROOT) + (tier.isImproved() ? " [IMPROVED]" : "");
        return new RewardOffer(source, level, title, cards, tier);
    }
}

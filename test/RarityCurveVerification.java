package dungeon;

import dungeon.game.Player;
import dungeon.reward.LevelRarityPolicy;
import dungeon.reward.RewardCategory;
import dungeon.reward.RewardConfig;
import dungeon.reward.RewardDefinition;
import dungeon.reward.RewardGenerator;
import dungeon.reward.RewardQualityTier;
import dungeon.reward.RewardRarity;
import dungeon.reward.RewardSource;
import dungeon.reward.RiskRewardConfig;
import dungeon.reward.SkillRewardDefinition;
import dungeon.skill.SkillCatalog;
import dungeon.world.Direction;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Authored by Antigravity Claude, integrated by Codex. */
public final class RarityCurveVerification {
    private static final int TOTAL = 10_000;

    private RarityCurveVerification() {
    }

    public static void main(String[] args) throws Exception {
        verifyCurve();
        verifyNoDuplicateRarityBias();
        System.out.println("RarityCurveVerification OK: curve, clamping, improved tier, singleton-pool bias, determinism");
    }

    private static void verifyCurve() {
        LevelRarityPolicy policy = new LevelRarityPolicy();

        expect(policy.weights(1, RewardQualityTier.STANDARD, RiskRewardConfig.DEFAULT), 9000, 900, 90, 10, "L1 standard");
        expect(policy.weights(20, RewardQualityTier.STANDARD, RiskRewardConfig.DEFAULT), 7200, 2000, 700, 100, "L20 standard");
        expect(policy.weights(1, RewardQualityTier.IMPROVED, RiskRewardConfig.DEFAULT), 8720, 1125, 135, 20, "L1 improved");
        expect(policy.weights(20, RewardQualityTier.IMPROVED, RiskRewardConfig.DEFAULT), 6250, 2500, 1050, 200, "L20 improved");

        // Clamping of low inputs and cap at level 20.
        for (RewardQualityTier tier : new RewardQualityTier[] {RewardQualityTier.STANDARD, RewardQualityTier.IMPROVED}) {
            Map<RewardRarity, Integer> l1 = policy.weights(1, tier, RiskRewardConfig.DEFAULT);
            for (int low : new int[] {0, -1, -50, Integer.MIN_VALUE}) {
                check(l1.equals(policy.weights(low, tier, RiskRewardConfig.DEFAULT)), "level " + low + " must clamp to L1 for " + tier);
            }
            Map<RewardRarity, Integer> l20 = policy.weights(20, tier, RiskRewardConfig.DEFAULT);
            for (int high : new int[] {21, 50, 100, Integer.MAX_VALUE}) {
                check(l20.equals(policy.weights(high, tier, RiskRewardConfig.DEFAULT)), "level " + high + " must cap at L20 for " + tier);
            }
        }

        int prevRare = -1;
        int prevEpic = -1;
        int prevLegendary = -1;
        for (int level = 1; level <= 100; level++) {
            Map<RewardRarity, Integer> std = policy.weights(level, RewardQualityTier.STANDARD, RiskRewardConfig.DEFAULT);
            Map<RewardRarity, Integer> imp = policy.weights(level, RewardQualityTier.IMPROVED, RiskRewardConfig.DEFAULT);
            checkValid(std, "standard level " + level);
            checkValid(imp, "improved level " + level);

            int rare = std.get(RewardRarity.RARE);
            int epic = std.get(RewardRarity.EPIC);
            int legendary = std.get(RewardRarity.LEGENDARY);
            check(rare >= prevRare, "rare not monotonic at level " + level);
            check(epic >= prevEpic, "epic not monotonic at level " + level);
            check(legendary >= prevLegendary, "legendary not monotonic at level " + level);
            prevRare = rare;
            prevEpic = epic;
            prevLegendary = legendary;

            check(imp.get(RewardRarity.RARE) >= rare, "improved rare lower than standard at level " + level);
            check(imp.get(RewardRarity.EPIC) >= epic, "improved epic lower than standard at level " + level);
            check(imp.get(RewardRarity.LEGENDARY) >= legendary, "improved legendary lower than standard at level " + level);
            check(imp.get(RewardRarity.LEGENDARY) <= 200, "improved legendary exceeds 2% at level " + level);
            check(imp.get(RewardRarity.NORMAL) <= std.get(RewardRarity.NORMAL), "improved normal higher than standard at level " + level);
        }
    }

    private static void verifyNoDuplicateRarityBias() throws Exception {
        RewardSource skillSource = Arrays.stream(RewardSource.values())
                .filter(source -> source.getCategory() == RewardCategory.SKILL)
                .findFirst()
                .orElseThrow(() -> new AssertionError("No RewardSource with SKILL category"));

        RewardGenerator generator = new RewardGenerator(RewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY);
        Player player = new Player(1, 1, Direction.NORTH);
        List<RewardDefinition> pool = List.of(new SkillRewardDefinition(SkillCatalog.SURGE));
        Random random = new Random(123);

        final int offers = 30_000;
        long cards = 0;
        long normal = 0;
        long allNormal = 0;

        for (int i = 0; i < offers; i++) {
            var offer = generator.generateFromPool(skillSource, 0, pool, player, random);
            int count = offer.getCardCount();
            check(count > 0, "offer has no cards");
            for (int c = 0; c < count; c++) {
                check(offer.getRevealedCard(c) == null, "card exposed before reveal");
            }
            boolean everyNormal = true;
            for (int c = 0; c < count; c++) {
                check(offer.revealCard(c), "first reveal should succeed");
                RewardRarity rarity = offer.getRevealedCard(c).getRarity();
                cards++;
                if (rarity == RewardRarity.NORMAL) {
                    normal++;
                } else {
                    everyNormal = false;
                }
            }
            if (everyNormal) {
                allNormal++;
            }
        }

        double fractionNormal = (double) normal / cards;
        double fractionAllNormal = (double) allNormal / offers;
        check(Math.abs(fractionNormal - 0.90) <= 0.008, "normal fraction off: " + fractionNormal);
        check(Math.abs(fractionAllNormal - 0.729) <= 0.015, "all-normal fraction off: " + fractionAllNormal);

        // Determinism with identically seeded generators.
        String first = signature(skillSource, pool, 200);
        String second = signature(skillSource, pool, 200);
        check(first.equals(second), "seeded generation not deterministic");
    }

    private static String signature(RewardSource source, List<RewardDefinition> pool, int offers) throws Exception {
        RewardGenerator generator = new RewardGenerator(RewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY);
        Player player = new Player(1, 1, Direction.NORTH);
        Random random = new Random(123);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < offers; i++) {
            var offer = generator.generateFromPool(source, 0, pool, player, random);
            int count = offer.getCardCount();
            for (int c = 0; c < count; c++) {
                check(offer.revealCard(c), "reveal failed in signature");
                sb.append(offer.getRevealedCard(c).getRarity().name().charAt(0));
            }
            sb.append('|');
        }
        return sb.toString();
    }

    private static void expect(Map<RewardRarity, Integer> w, int normal, int rare, int epic, int legendary, String label) {
        checkValid(w, label);
        check(w.get(RewardRarity.NORMAL) == normal, label + " normal=" + w.get(RewardRarity.NORMAL));
        check(w.get(RewardRarity.RARE) == rare, label + " rare=" + w.get(RewardRarity.RARE));
        check(w.get(RewardRarity.EPIC) == epic, label + " epic=" + w.get(RewardRarity.EPIC));
        check(w.get(RewardRarity.LEGENDARY) == legendary, label + " legendary=" + w.get(RewardRarity.LEGENDARY));
    }

    private static void checkValid(Map<RewardRarity, Integer> w, String label) {
        int sum = 0;
        for (RewardRarity rarity : new RewardRarity[] {
                RewardRarity.NORMAL, RewardRarity.RARE, RewardRarity.EPIC, RewardRarity.LEGENDARY}) {
            Integer value = w.get(rarity);
            check(value != null, label + " missing " + rarity);
            check(value >= 0, label + " negative " + rarity);
            sum += value;
        }
        check(sum == TOTAL, label + " sum=" + sum);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}

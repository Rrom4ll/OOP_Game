package dungeon.world;

import dungeon.reward.RewardConfig;
import dungeon.reward.RewardGenerator;
import dungeon.reward.RewardQualityTier;
import dungeon.reward.RiskRewardConfig;
import dungeon.trade.FusionTable;
import dungeon.trade.Merchant;

/** Reuses the validated room/corridor generator, then applies independently validated depth rules. */
public final class RunFloorFactory implements DungeonMapFactory {
    private final DungeonMapFactory layoutFactory;
    public RunFloorFactory(DungeonMapFactory layoutFactory) {
        if (layoutFactory == null) throw new IllegalArgumentException("Missing layout factory");
        this.layoutFactory = layoutFactory;
    }
    @Override public DungeonMap createMap(long seed, RewardConfig config) { return createFloor(seed, 1, config); }
    public DungeonMap createFloor(long seed, int floor, RewardConfig config) {
        return createFloor(seed, floor, config, 1);
    }

    public DungeonMap createFloor(long seed, int floor, RewardConfig config, int playerLevel) {
        FloorPlan plan = FloorPlan.roll(seed, floor);
        long layoutSeed = layoutSeed(seed, floor);
        if (floor == TreantArena.FLOOR) {
            DungeonMap arena = TreantArena.create(layoutSeed, plan);
            FloorValidator.requireValid(arena, plan);
            return arena;
        }
        if (plan.isBossFloor()) return createBossFloor(layoutSeed, plan, isDragonFloor(seed, floor));
        DungeonMapFactory selected = layoutFactory;
        if (layoutFactory instanceof ProceduralDungeonGenerator generator
                && generator.getConfig().getForcedSizePreset() == null) {
            if (floor <= 2) selected = new CompactFloorGenerator(generator.getRiskConfig());
            else selected = new ProceduralDungeonGenerator(generator.getConfig().withForcedSizePreset(
                    floor < 5 ? DungeonSizePreset.SMALL : floor < 9 ? DungeonSizePreset.MEDIUM : DungeonSizePreset.LARGE),
                    generator.getAiConfig(), generator.getRiskConfig());
        }
        var lootWeights = new RewardGenerator(config).getRarityPolicy()
                .weights(playerLevel, RewardQualityTier.STANDARD, RiskRewardConfig.DEFAULT);
        DungeonMap map = selected.createMap(layoutSeed, config).forRunFloor(plan, lootWeights);
        FloorValidator.requireValid(map, plan);
        map.setMerchant(Merchant.roll(map, lootWeights));
        map.setFusionTable(FusionTable.roll(map));
        FloorValidator.requireValid(map, plan);
        return map;
    }

    public DungeonMap createWardenFloor(long seed, int floor, RewardConfig config) {
        return createBossFloor(layoutSeed(seed, floor), FloorPlan.roll(seed, floor), false);
    }

    public DungeonMap createDragonFloor(long seed, int floor, RewardConfig config) {
        return createBossFloor(layoutSeed(seed, floor), FloorPlan.roll(seed, floor), true);
    }

    private static DungeonMap createBossFloor(long layoutSeed, FloorPlan plan, boolean dragon) {
        if (!plan.isBossFloor()) throw new IllegalArgumentException("A boss requires a boss floor");
        DungeonMap arena = dragon ? DragonArena.create(layoutSeed, plan) : WardenArena.create(layoutSeed, plan);
        FloorValidator.requireValid(arena, plan);
        return arena;
    }

    private static boolean isDragonFloor(long seed, int floor) {
        boolean dragonFirst = (ProceduralDungeonGenerator.mix64(seed ^ 0x8D24D0806B5F31A3L) & 1L) != 0;
        boolean alternate = (floor / FloorPlan.BOSS_INTERVAL) % 2 == 0;
        return dragonFirst ^ alternate;
    }

    private static long layoutSeed(long seed, int floor) {
        return ProceduralDungeonGenerator.mix64(seed ^ (floor * 0x6D2B79F531BC8A47L));
    }
}

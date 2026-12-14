package dungeon.world;

import dungeon.item.Ammunition;
import dungeon.reward.RewardConfig;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;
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
            if (floor <= 2) selected = seed < SeedCode.LEGACY_SPACE
                    ? new CompactFloorGenerator(generator.getRiskConfig())
                    : (id, rewards) -> WardLayout.generate(id, rewards, generator.getRiskConfig());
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
        placeAmmo(map);
        FloorValidator.requireValid(map, plan);
        return map;
    }

    private static void placeAmmo(DungeonMap map) {
        Random rng = new Random(ProceduralDungeonGenerator.mix64(map.getSeed() ^ 0x61D8C720AFL));
        Random amounts = new Random(ProceduralDungeonGenerator.mix64(map.getSeed() ^ 0xF36D17391L));
        record Tile(int x, int y) {}
        var open = new ArrayList<Tile>();
        for (int y = 1; y < map.getHeight() - 1; y++) {
            for (int x = 1; x < map.getWidth() - 1; x++) {
                if (!map.isSolidForRay(x, y) && !map.isStationAt(x, y) && !map.isStairs(x, y)
                        && map.getChestAt(x, y) == null && map.getLivingEnemyAt(x, y) == null
                        && map.getFloorItemAt(x, y) == null && (x != map.getStartX() || y != map.getStartY())) {
                    open.add(new Tile(x, y));
                }
            }
        }
        Collections.shuffle(open, rng);
        int count = Math.min(open.size(), 2 + rng.nextInt(3));
        for (int i = 0; i < count; i++) {
            Tile tile = open.get(i);
            Ammunition.Effect effect = rng.nextInt(100) < 58 ? Ammunition.Effect.STANDARD
                    : Ammunition.Effect.values()[1 + rng.nextInt(Ammunition.Effect.values().length - 1)];
            Ammunition.Family family = switch (i) {
                case 0 -> Ammunition.Family.ROUND;
                case 1 -> rng.nextBoolean() ? Ammunition.Family.ARROW : Ammunition.Family.BOLT;
                default -> Ammunition.Family.values()[rng.nextInt(Ammunition.Family.values().length)];
            };
            map.placeAmmunition(new Ammunition(family, effect, 1 + amounts.nextInt(5)), tile.x(), tile.y());
        }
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

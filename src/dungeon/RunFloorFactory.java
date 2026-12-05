package dungeon;

/** Reuses the validated room/corridor generator, then applies independently validated depth rules. */
public final class RunFloorFactory implements DungeonMapFactory {
    private final DungeonMapFactory layoutFactory;
    public RunFloorFactory(DungeonMapFactory layoutFactory) {
        if (layoutFactory == null) throw new IllegalArgumentException("Missing layout factory");
        this.layoutFactory = layoutFactory;
    }
    @Override public DungeonMap createMap(long seed, RewardConfig config) { return createFloor(seed, 1, config); }
    public DungeonMap createFloor(long seed, int floor, RewardConfig config) {
        FloorPlan plan = FloorPlan.roll(seed, floor);
        long layoutSeed = ProceduralDungeonGenerator.mix64(seed ^ (floor * 0x6D2B79F531BC8A47L));
        DungeonMap map = layoutFactory.createMap(layoutSeed, config).forRunFloor(plan);
        FloorValidator.requireValid(map, plan);
        return map;
    }
}

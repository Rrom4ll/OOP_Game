package dungeon.world;

/** Immutable generation rules, independent of the player's build or level. */
public record FloorPlan(int number, int lockCount, int itemLevel) {
    public FloorPlan {
        if (number < 1 || lockCount < 0 || lockCount > Math.min(3, number - 1) || itemLevel < 1)
            throw new IllegalArgumentException("Invalid floor plan");
    }
    public static FloorPlan roll(long runSeed, int number) {
        java.util.Random rng = new java.util.Random(ProceduralDungeonGenerator.mix64(runSeed ^ (number * 0x43E79B12A86D5F01L)));
        int r = rng.nextInt(100);
        int count = number == 1 || number == WardenArena.FLOOR ? 0 : number == 2 ? (r < 10 ? 0 : 1)
                : number == 3 ? (r < 5 ? 0 : r < 15 ? 1 : 2)
                : (r < 2 ? 0 : r < 7 ? 1 : r < 20 ? 2 : 3);
        return new FloorPlan(number, count, 1 + (number - 1) / 2);
    }
    public int scaleHp(int base) { return (int) Math.min(1_000_000, Math.ceil(base * (1 + .12 * (number - 1L)))); }
    public int scaleAttack(int base) { return (int) Math.min(100_000, Math.ceil(base * (1 + .06 * (number - 1L)))); }
    public int scaleExp(int base) { return (int) Math.min(100_000, Math.ceil(base * (1 + .08 * (number - 1L)))); }
}

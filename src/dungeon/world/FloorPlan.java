package dungeon.world;

/** Immutable generation rules, independent of the player's build or level. */
public record FloorPlan(int number, int lockCount, int itemLevel) {
    public static final int BOSS_INTERVAL = 5;

    public FloorPlan {
        int maxLocks = isBossFloor(number) ? 0 : Math.min(3, number - 1);
        if (number < 1 || lockCount < 0 || lockCount > maxLocks || itemLevel < 1)
            throw new IllegalArgumentException("Invalid floor plan");
    }

    public static boolean isBossFloor(int number) {
        return number > 0 && number % BOSS_INTERVAL == 0;
    }

    public boolean isBossFloor() { return isBossFloor(number); }

    public static FloorPlan roll(long runSeed, int number) {
        java.util.Random rng = new java.util.Random(ProceduralDungeonGenerator.mix64(runSeed ^ (number * 0x43E79B12A86D5F01L)));
        int r = rng.nextInt(100);
        int count = number == 1 || isBossFloor(number) ? 0 : number == 2 ? (r < 10 ? 0 : 1)
                : number == 3 ? (r < 5 ? 0 : r < 15 ? 1 : 2)
                : (r < 2 ? 0 : r < 7 ? 1 : r < 20 ? 2 : 3);
        return new FloorPlan(number, count, 1 + (number - 1) / 2);
    }
    public int scaleReturningBossHp(int base) {
        long rematchSteps = Math.max(0, number / BOSS_INTERVAL - 1);
        return (int) Math.min(1_000_000, base + base * rematchSteps / 5);
    }

    public int scaleHp(int base) { return (int) Math.min(1_000_000, Math.ceil(base * (1 + .12 * (number - 1L)))); }
    public int scaleAttack(int base) { return (int) Math.min(100_000, Math.ceil(base * (1 + .06 * (number - 1L)))); }
    public int scaleExp(int base) { return (int) Math.min(100_000, Math.ceil(base * (1 + .08 * (number - 1L)))); }
}

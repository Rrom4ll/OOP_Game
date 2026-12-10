package dungeon.enemy;

import dungeon.world.DungeonBiome;

import java.util.List;
import java.util.Random;

public final class EnemyCatalog {
    public static final List<EnemyArchetype> ALL = List.of(
            new EnemyArchetype("goblin", "Goblin", 1, 12, 5, 5, PursuerBehavior.INSTANCE),
            new EnemyArchetype("archer", "Goblin Archer", 2, 9, 4, 6, RoleBehavior.ARCHER),
            new EnemyArchetype("brute", "Brute", 2, 18, 7, 8, RoleBehavior.BRUTE),
            new EnemyArchetype("venom", "Venom Crawler", 3, 10, 3, 6, RoleBehavior.VENOM),
            new EnemyArchetype("mage", "Ward Mage", 4, 11, 6, 8, RoleBehavior.MAGE));
    public static final EnemyArchetype BARK_SENTINEL = new EnemyArchetype("bark_sentinel", "Bark Sentinel",
            DungeonBiome.GROVE_FIRST_FLOOR, 20, 7, 9, RoleBehavior.BARK_SENTINEL);
    private static final List<EnemyArchetype> GROVE = List.of(
            new EnemyArchetype("bramble_hound", "Bramble Hound", DungeonBiome.GROVE_FIRST_FLOOR,
                    11, 5, 7, RoleBehavior.BRAMBLE_HOUND),
            BARK_SENTINEL,
            new EnemyArchetype("thornspitter", "Thornspitter", DungeonBiome.GROVE_FIRST_FLOOR,
                    10, 4, 8, RoleBehavior.THORNSPITTER));

    private EnemyCatalog() {}
    public static EnemyArchetype roll(int floor, Random rng) {
        List<EnemyArchetype> eligible = DungeonBiome.forFloor(floor) == DungeonBiome.ROOTBOUND_GROVE
                ? GROVE : ALL.stream().filter(e -> e.minimumFloor() <= floor).toList();
        return eligible.get(rng.nextInt(eligible.size()));
    }
}

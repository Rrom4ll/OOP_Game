package dungeon.world;

import java.util.Set;

/** Exposes the floor validator's reachability data to integration tests. */
public final class FloorTestAccess {
    private FloorTestAccess() {}

    public static boolean[][] reachable(DungeonMap map, Set<String> opened) {
        return FloorValidator.reachable(map, opened);
    }
}

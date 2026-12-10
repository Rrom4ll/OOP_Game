package dungeon.world;

import dungeon.enemy.EnemyPathfinder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;

/** Plants freestanding cover on open clearings while preserving every corridor and lock stage. */
final class GroveTerrain {
    private static final int MAX_TRUNKS = 5;
    private static final long ALCOVE_SALT = 0x195271EDCE3846AL;
    private static final long TRUNK_SALT = 0x54D79C13BAF0E28BL;
    private record Cell(int x, int y) {}

    private GroveTerrain() {}

    static Chest chooseRootboundChest(DungeonMap base) {
        Random random = new Random(ProceduralDungeonGenerator.mix64(base.getSeed() ^ ALCOVE_SALT));
        if (random.nextInt(100) >= 45) return null;
        return base.getEliteGuardedChests().stream().findFirst().orElse(null);
    }

    static boolean[][] plantTrunks(DungeonMap base) {
        int width = base.getWidth();
        int height = base.getHeight();
        var openCenters = new ArrayList<Cell>();
        for (int y = 1; y < height - 1; y++) {
            for (int x = 1; x < width - 1; x++) {
                if (canPlant(base, x, y)) openCenters.add(new Cell(x, y));
            }
        }
        Collections.shuffle(openCenters, new Random(ProceduralDungeonGenerator.mix64(base.getSeed() ^ TRUNK_SALT)));
        var planted = new ArrayList<Cell>(MAX_TRUNKS);
        boolean[][] trunks = new boolean[height][width];
        for (Cell cell : openCenters) {
            if (planted.stream().anyMatch(other -> EnemyPathfinder.manhattan(cell.x, cell.y, other.x, other.y) < 3)) continue;
            trunks[cell.y][cell.x] = true;
            planted.add(cell);
            if (planted.size() == MAX_TRUNKS) break;
        }
        return trunks;
    }

    private static boolean canPlant(DungeonMap base, int x, int y) {
        if (EnemyPathfinder.manhattan(x, y, base.getStartX(), base.getStartY()) < 3
                || base.isStairs(x, y) || base.getFloorItemAt(x, y) != null || base.getLivingEnemyAt(x, y) != null) {
            return false;
        }
        // The eight open cells around the trunk form a walkable ring even with every door locked.
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                int nx = x + dx, ny = y + dy;
                if (base.isWall(nx, ny) || base.getDoorAt(nx, ny) != null || base.getChestAt(nx, ny) != null) return false;
            }
        }
        return true;
    }
}

package dungeon.enemy;

import dungeon.world.Direction;
import dungeon.world.DungeonMap;

import java.util.ArrayDeque;

/**
 * Deterministic 4-direction BFS pathfinder and grid line-of-sight evaluator.
 * Respects walls, closed doors, chests, occupied enemy tiles, player tile, and home-zone leash.
 */
public final class EnemyPathfinder {
    private static final Direction[] CARDINAL_ORDER = {
            Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST
    };

    private EnemyPathfinder() {
    }

    public static int manhattan(int x0, int y0, int x1, int y1) {
        return Math.abs(x1 - x0) + Math.abs(y1 - y0);
    }

    /**
     * Exact grid DDA line-of-sight between tile centers {@code (x0+0.5, y0+0.5)} and
     * {@code (x1+0.5, y1+0.5)}. Walls and closed doors block sight; exact diagonal corner
     * grazes past a solid wall/door also block sight to prevent omniscient corner peeking.
     */
    public static boolean hasLineOfSight(DungeonMap map, int x0, int y0, int x1, int y1) {
        if (map == null || !map.inBounds(x0, y0) || !map.inBounds(x1, y1)) {
            return false;
        }
        if (x0 == x1 && y0 == y1) {
            return true;
        }
        if (manhattan(x0, y0, x1, y1) == 1) {
            return !map.isSolidForRay(x0, y0) && !map.isSolidForRay(x1, y1);
        }

        int dx = x1 - x0;
        int dy = y1 - y0;
        int stepX = Integer.compare(dx, 0);
        int stepY = Integer.compare(dy, 0);
        double tDeltaX = stepX == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dx);
        double tDeltaY = stepY == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dy);
        double tMaxX = stepX == 0 ? Double.POSITIVE_INFINITY : 0.5 * tDeltaX;
        double tMaxY = stepY == 0 ? Double.POSITIVE_INFINITY : 0.5 * tDeltaY;

        int cx = x0;
        int cy = y0;
        int maxSteps = Math.abs(dx) + Math.abs(dy) + 4;
        for (int step = 0; step < maxSteps; step++) {
            if (cx == x1 && cy == y1) {
                return true;
            }
            if (Math.abs(tMaxX - tMaxY) < 1e-9) {
                // Exact grid corner crossing: both orthogonal adjacent tiles must be transparent.
                if (map.isSolidForRay(cx + stepX, cy) || map.isSolidForRay(cx, cy + stepY)) {
                    return false;
                }
                cx += stepX;
                cy += stepY;
                tMaxX += tDeltaX;
                tMaxY += tDeltaY;
            } else if (tMaxX < tMaxY) {
                cx += stepX;
                tMaxX += tDeltaX;
            } else {
                cy += stepY;
                tMaxY += tDeltaY;
            }
            if (cx == x1 && cy == y1) {
                return true;
            }
            if (map.isSolidForRay(cx, cy)) {
                return false;
            }
        }
        return false;
    }

    /**
     * Finds the first 4-directional step on a shortest valid path from {@code mover} toward
     * {@code (targetX, targetY)} staying strictly within {@code leashRadius} of {@code mover}'s
     * original spawn {@code (homeX, homeY)} and avoiding walls, closed doors, chests, other enemies,
     * and the player's own tile.
     */
    public static Direction findNextStep(
            DungeonMap map,
            Enemy mover,
            int targetX,
            int targetY,
            int playerX,
            int playerY,
            int leashRadius) {
        if (map == null || mover == null || !mover.isAlive()) {
            return null;
        }
        int sx = mover.getX();
        int sy = mover.getY();
        if (sx == targetX && sy == targetY) {
            return null;
        }
        boolean targetIsPlayer = (targetX == playerX && targetY == playerY);
        if (targetIsPlayer && manhattan(sx, sy, playerX, playerY) == 1) {
            return null;
        }

        int width = map.getWidth();
        int height = map.getHeight();
        boolean[][] visited = new boolean[height][width];
        visited[sy][sx] = true;

        ArrayDeque<BfsNode> queue = new ArrayDeque<>();
        for (Direction dir : CARDINAL_ORDER) {
            int nx = sx + dir.getDx();
            int ny = sy + dir.getDy();
            if (!map.inBounds(nx, ny) || visited[ny][nx]) {
                continue;
            }
            if (manhattan(nx, ny, mover.getHomeX(), mover.getHomeY()) > leashRadius) {
                continue;
            }
            if (!map.isTileWalkableForEnemy(nx, ny, mover, playerX, playerY)) {
                continue;
            }
            if (nx == targetX && ny == targetY) {
                return dir;
            }
            visited[ny][nx] = true;
            queue.addLast(new BfsNode(nx, ny, dir));
        }

        while (!queue.isEmpty()) {
            BfsNode node = queue.pollFirst();
            for (Direction dir : CARDINAL_ORDER) {
                int nx = node.x + dir.getDx();
                int ny = node.y + dir.getDy();
                if (targetIsPlayer && nx == playerX && ny == playerY) {
                    return node.firstDir;
                }
                if (!map.inBounds(nx, ny) || visited[ny][nx]) {
                    continue;
                }
                if (manhattan(nx, ny, mover.getHomeX(), mover.getHomeY()) > leashRadius) {
                    continue;
                }
                if (!map.isTileWalkableForEnemy(nx, ny, mover, playerX, playerY)) {
                    continue;
                }
                if (nx == targetX && ny == targetY) {
                    return node.firstDir;
                }
                visited[ny][nx] = true;
                queue.addLast(new BfsNode(nx, ny, node.firstDir));
            }
        }
        return null;
    }

    private record BfsNode(int x, int y, Direction firstDir) {}
}

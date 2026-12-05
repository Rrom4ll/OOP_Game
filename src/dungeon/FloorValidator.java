package dungeon;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/** Checks the transformed floor: exact key prefix, stages, no bypasses and accessible descent. */
public final class FloorValidator {
    private static final String[] KEYS = {"copper", "silver", "iron"};
    private FloorValidator() {}
    public static void requireValid(DungeonMap map, FloorPlan plan) {
        if (map.getDoors().size() != plan.lockCount()) throw new IllegalStateException("Wrong lock count");
        int keys = 0;
        Set<String> keyTypes = new HashSet<>(), doorTypes = new HashSet<>();
        for (Door door : map.getDoors()) {
            int index = java.util.Arrays.asList(KEYS).indexOf(door.getRequiredKeyType());
            if (index < 0 || index >= plan.lockCount() || !doorTypes.add(door.getRequiredKeyType())) throw new IllegalStateException("Unexpected/duplicate lock");
        }
        for (int y = 0; y < map.getHeight(); y++) for (int x = 0; x < map.getWidth(); x++) {
            if (map.getFloorItemAt(x, y) instanceof KeyItem key) {
                int index = java.util.Arrays.asList(KEYS).indexOf(key.getKeyType());
                if (index < 0 || index >= plan.lockCount()) throw new IllegalStateException("Unexpected floor key");
                if (!keyTypes.add(key.getKeyType())) throw new IllegalStateException("Duplicate floor key");
                keys++;
            }
        }
        if (keys != plan.lockCount()) throw new IllegalStateException("Wrong key count");
        Set<String> opened = new HashSet<>();
        for (int stage = 0; stage <= plan.lockCount(); stage++) {
            boolean[][] reached = reachable(map, opened);
            for (int y = 0; y < map.getHeight(); y++) for (int x = 0; x < map.getWidth(); x++) {
                if (map.getFloorItemAt(x, y) instanceof KeyItem k && reached[y][x]
                        && java.util.Arrays.asList(KEYS).indexOf(k.getKeyType()) > stage) throw new IllegalStateException("Future key reachable early");
            }
            if (stage == plan.lockCount()) {
                if (!reached[map.getStairsY()][map.getStairsX()]) throw new IllegalStateException("Unreachable stairs");
                for(int y=0;y<map.getHeight();y++) for(int x=0;x<map.getWidth();x++)
                    if(map.getFloorItemAt(x,y)!=null && !reached[y][x]) throw new IllegalStateException("Unreachable item");
                for(Chest chest:map.getChests()) {
                    boolean accessible=false;
                    for(Direction d:Direction.values()) {
                        int x=chest.getX()+d.getDx(),y=chest.getY()+d.getDy();
                        if(map.inBounds(x,y) && reached[y][x]) accessible=true;
                    }
                    if(!accessible) throw new IllegalStateException("Unreachable chest");
                }
                return;
            }
            if (reached[map.getStairsY()][map.getStairsX()]) throw new IllegalStateException("Lock bypass");
            boolean found = false;
            for (int y = 0; y < map.getHeight(); y++) for (int x = 0; x < map.getWidth(); x++) {
                if (map.getFloorItemAt(x, y) instanceof KeyItem k && k.getKeyType().equals(KEYS[stage])) {
                    if (!reached[y][x]) throw new IllegalStateException("Key behind own lock");
                    found = true;
                }
            }
            if (!found || map.getDoorByKeyType(KEYS[stage]) == null) throw new IllegalStateException("Missing key/door pair");
            opened.add(KEYS[stage]);
        }
    }
    private static boolean[][] reachable(DungeonMap map, Set<String> opened) {
        boolean[][] seen = new boolean[map.getHeight()][map.getWidth()];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{map.getStartX(), map.getStartY()});
        seen[map.getStartY()][map.getStartX()] = true;
        while (!queue.isEmpty()) {
            int[] p = queue.removeFirst();
            for (Direction d : Direction.values()) {
                int x = p[0] + d.getDx(), y = p[1] + d.getDy();
                if (!map.inBounds(x, y) || seen[y][x] || map.isWall(x, y) || map.getChestAt(x, y) != null) continue;
                Door door = map.getDoorAt(x, y);
                if (door != null && !door.isOpen() && !opened.contains(door.getRequiredKeyType())) continue;
                seen[y][x] = true;
                queue.addLast(new int[]{x, y});
            }
        }
        return seen;
    }
}

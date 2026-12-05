package dungeon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class DungeonMap {
    public static final int WIDTH = 35;
    public static final int HEIGHT = 25;
    public static final int START_X = 3;
    public static final int START_Y = 21;
    public static final Direction START_DIRECTION = Direction.NORTH;
    public static final int STAIRS_X = 28;
    public static final int STAIRS_Y = 3;
    public static final int LOS_DISTANCE = 4;

    private static final String[] LAYOUT_ROWS = {
        "###################################",
        "##....#############################",
        "##.k..###################........##",
        "##....#######.........###...>....##",
        "###.#########.........###........##",
        "##.......####....#..g.###........##",
        "##.....g.####....#....###........##",
        "##...#.....K..........######.######",
        "##........###.!.......######M######",
        "##........###.........######g######",
        "##.##.###.###.###.###.###........##",
        "##.##.###.###.###.###.###........##",
        "##........###.........###........##",
        "##......A.###.........###...##...##",
        "##........###....#....###...##g..##",
        "##.W......###..........Lg........##",
        "##........###.........###........##",
        "##.##.###.###.###.###.###........##",
        "##........###.###.###.######.###.##",
        "##........###.........######.###.##",
        "##.....!..###.........###........##",
        "##.@......###.g.......###........##",
        "##.......####....l..!.###.!.#.m..##",
        "#############.........###........##",
        "###################################"
    };

    private final boolean[][] walls;
    private final boolean[][] discovered;
    private final Item[][] floorItems;
    private final ArrayList<Door> doors;
    private final ArrayList<Enemy> enemies;
    private final ArrayList<Chest> chests;
    private final int traversableCellCount;

    public DungeonMap() {
        this(new Random(0L), RewardConfig.DEFAULT);
    }

    public DungeonMap(Random chestRng, RewardConfig rewardConfig) {
        Random rng = chestRng != null ? chestRng : new Random(0L);
        RewardConfig cfg = rewardConfig != null ? rewardConfig : RewardConfig.DEFAULT;
        this.walls = new boolean[HEIGHT][WIDTH];
        this.discovered = new boolean[HEIGHT][WIDTH];
        this.floorItems = new Item[HEIGHT][WIDTH];
        this.doors = new ArrayList<>();
        this.enemies = new ArrayList<>();
        this.chests = new ArrayList<>();

        int openCells = 0;
        for (int y = 0; y < HEIGHT; y++) {
            String row = LAYOUT_ROWS[y];
            for (int x = 0; x < WIDTH; x++) {
                boolean isWall = row.charAt(x) == '#';
                walls[y][x] = isWall;
                if (!isWall) {
                    openCells++;
                }
            }
        }
        this.traversableCellCount = openCells;

        placeFloorItem(3, 15, new Weapon("Iron Sword", 'W', 5));
        placeFloorItem(8, 13, new Armor("Leather Armor", 'A', 2));

        placeFloorItem(7, 20, new Potion("Healing Potion", '!', 10));
        placeFloorItem(14, 8, new Potion("Healing Potion", '!', 10));
        placeFloorItem(20, 22, new Potion("Healing Potion", '!', 10));
        placeFloorItem(26, 22, new Potion("Healing Potion", '!', 10));

        placeFloorItem(2, 1, new ManaPotion("Small Mana Potion", '?', 4));
        placeFloorItem(32, 23, new ManaPotion("Mana Potion", '?', 8));

        placeFloorItem(3, 2, new KeyItem("Copper Key", 'k', "copper", "Copper Door"));
        placeFloorItem(17, 22, new KeyItem("Silver Key", 'l', "silver", "Silver Door"));
        placeFloorItem(30, 22, new KeyItem("Iron Key", 'm', "iron", "Iron Door"));

        doors.add(new Door(11, 7, "Copper Door", 'K', "copper"));
        doors.add(new Door(23, 15, "Silver Door", 'L', "silver"));
        doors.add(new Door(28, 8, "Iron Door", 'M', "iron"));

        enemies.add(new Enemy(7, 6, "Goblin 1", 12, 5, 5));
        enemies.add(new Enemy(20, 5, "Goblin 2", 12, 5, 5));
        enemies.add(new Enemy(14, 21, "Goblin 3", 12, 5, 5));
        enemies.add(new Enemy(24, 15, "Goblin 4", 12, 5, 5));
        enemies.add(new Enemy(30, 14, "Goblin 5", 12, 5, 5));
        enemies.add(new Enemy(28, 9, "Goblin 6", 12, 5, 5));

        // Reachable Floor 1 world chests (no overlap with player start, keys, doors, stairs, items, or monsters).
        placeChest("chest_entry_1", 5, 21, cfg.rollChestType(rng));
        placeChest("chest_armory_2", 8, 16, cfg.rollChestType(rng));
        placeChest("chest_cistern_3", 19, 12, cfg.rollChestType(rng));
        placeChest("chest_east_4", 31, 16, cfg.rollChestType(rng));
    }

    private void placeChest(String id, int x, int y, ChestType type) {
        if (!inBounds(x, y) || walls[y][x]) {
            throw new IllegalStateException("Cannot place chest in wall at (" + x + "," + y + ")");
        }
        if ((x == START_X && y == START_Y) || isStairs(x, y)) {
            throw new IllegalStateException("Cannot place chest on start/stairs at (" + x + "," + y + ")");
        }
        if (floorItems[y][x] != null || getDoorAt(x, y) != null || getLivingEnemyAt(x, y) != null || getChestAt(x, y) != null) {
            throw new IllegalStateException("Cannot overlap chest with existing object at (" + x + "," + y + ")");
        }
        chests.add(new Chest(id, x, y, type));
    }

    private void placeFloorItem(int x, int y, Item item) {
        if (!inBounds(x, y) || walls[y][x]) {
            throw new IllegalStateException("Cannot place item in wall at (" + x + "," + y + ")");
        }
        floorItems[y][x] = item;
    }

    public boolean inBounds(int x, int y) {
        return x >= 0 && x < WIDTH && y >= 0 && y < HEIGHT;
    }

    public boolean isWall(int x, int y) {
        if (!inBounds(x, y)) {
            return true;
        }
        return walls[y][x];
    }

    public boolean isSolidForRay(int x, int y) {
        if (isWall(x, y)) {
            return true;
        }
        Door door = getDoorAt(x, y);
        return door != null && !door.isOpen();
    }

    public boolean isStairs(int x, int y) {
        return x == STAIRS_X && y == STAIRS_Y;
    }

    public Door getDoorAt(int x, int y) {
        for (Door door : doors) {
            if (door.getX() == x && door.getY() == y) {
                return door;
            }
        }
        return null;
    }

    public List<Door> getDoors() {
        return Collections.unmodifiableList(doors);
    }

    public Enemy getLivingEnemyAt(int x, int y) {
        for (Enemy enemy : enemies) {
            if (enemy.isAlive() && enemy.getX() == x && enemy.getY() == y) {
                return enemy;
            }
        }
        return null;
    }

    public List<Enemy> getEnemies() {
        return Collections.unmodifiableList(enemies);
    }

    public Chest getChestAt(int x, int y) {
        for (Chest chest : chests) {
            if (chest.getX() == x && chest.getY() == y) {
                return chest;
            }
        }
        return null;
    }

    public List<Chest> getChests() {
        return Collections.unmodifiableList(chests);
    }

    public int countUnopenedChests() {
        int count = 0;
        for (Chest chest : chests) {
            if (chest.isUnopened()) {
                count++;
            }
        }
        return count;
    }

    public Item getFloorItemAt(int x, int y) {
        if (!inBounds(x, y)) {
            return null;
        }
        return floorItems[y][x];
    }

    public Item takeFloorItemAt(int x, int y) {
        if (!inBounds(x, y)) {
            return null;
        }
        Item item = floorItems[y][x];
        floorItems[y][x] = null;
        return item;
    }

    public int countRemainingFloorItems() {
        int count = 0;
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                if (floorItems[y][x] != null) {
                    count++;
                }
            }
        }
        return count;
    }

    public int getTraversableCellCount() {
        return traversableCellCount;
    }

    public boolean isDiscovered(int x, int y) {
        if (!inBounds(x, y)) {
            return false;
        }
        return discovered[y][x];
    }

    public int getDiscoveredCount() {
        int count = 0;
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                if (discovered[y][x]) {
                    count++;
                }
            }
        }
        return count;
    }

    /**
     * Discovery policy:
     * 1) Discover current tile (x, y).
     * 2) Discover immediate 4 cardinal neighbors (including walls and doors).
     * 3) Discover a short straight line of sight up to LOS_DISTANCE tiles ahead
     *    in the facing direction, stopping at and including the first wall or closed door.
     */
    public void updateDiscovery(int px, int py, Direction facing) {
        markDiscovered(px, py);
        for (Direction d : Direction.values()) {
            markDiscovered(px + d.getDx(), py + d.getDy());
        }
        int cx = px;
        int cy = py;
        for (int step = 1; step <= LOS_DISTANCE; step++) {
            cx += facing.getDx();
            cy += facing.getDy();
            if (!inBounds(cx, cy)) {
                break;
            }
            markDiscovered(cx, cy);
            if (isSolidForRay(cx, cy)) {
                break;
            }
        }
    }

    private void markDiscovered(int x, int y) {
        if (inBounds(x, y)) {
            discovered[y][x] = true;
        }
    }

    public String getZoneName(int x, int y) {
        if (x < 11) {
            return "ENTRY / ARMORY";
        }
        if (x < 23) {
            return "CISTERN / CRYPT";
        }
        if (y < 8) {
            return "DESCENT CHAMBER";
        }
        return "EAST WARD";
    }

    public String describeAhead(int x, int y) {
        if (isWall(x, y)) {
            return "Stone wall";
        }
        Enemy enemy = getLivingEnemyAt(x, y);
        if (enemy != null) {
            return enemy.getName();
        }
        Door door = getDoorAt(x, y);
        if (door != null) {
            return door.getName();
        }
        if (isStairs(x, y)) {
            return "Stairs to Floor 2";
        }
        Chest chest = getChestAt(x, y);
        if (chest != null) {
            return chest.getDisplayName();
        }
        Item item = getFloorItemAt(x, y);
        if (item != null) {
            return item.getName();
        }
        return "Open floor";
    }
}

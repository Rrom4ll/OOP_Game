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

    private final int width;
    private final int height;
    private final int stairsX;
    private final int stairsY;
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
        this.width = WIDTH;
        this.height = HEIGHT;
        this.stairsX = STAIRS_X;
        this.stairsY = STAIRS_Y;
        this.walls = new boolean[height][width];
        this.discovered = new boolean[height][width];
        this.floorItems = new Item[height][width];
        this.doors = new ArrayList<>();
        this.enemies = new ArrayList<>();
        this.chests = new ArrayList<>();

        int openCells = 0;
        for (int y = 0; y < height; y++) {
            String row = LAYOUT_ROWS[y];
            for (int x = 0; x < width; x++) {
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

        // Fixed Floor 1 enemy roster: Goblin 4 (Silver) and Goblin 6 (Iron) are stationary Guards;
        // other existing Goblins pursue within their home-zone leash.
        enemies.add(new Enemy("goblin_1", 7, 6, "Goblin 1", 12, 5, 5, 1, PursuerBehavior.INSTANCE));
        enemies.add(new Enemy("goblin_2", 20, 5, "Goblin 2", 12, 5, 5, 1, PursuerBehavior.INSTANCE));
        enemies.add(new Enemy("goblin_3", 14, 21, "Goblin 3", 12, 5, 5, 1, PursuerBehavior.INSTANCE));
        enemies.add(new Enemy("goblin_4", 24, 15, "Goblin 4", 12, 5, 5, 1, GuardBehavior.INSTANCE));
        enemies.add(new Enemy("goblin_5", 30, 14, "Goblin 5", 12, 5, 5, 1, PursuerBehavior.INSTANCE));
        enemies.add(new Enemy("goblin_6", 28, 9, "Goblin 6", 12, 5, 5, 1, GuardBehavior.INSTANCE));

        // Reachable Floor 1 world chests (no overlap with player start, keys, doors, stairs, items, or monsters).
        placeChest("chest_entry_1", 5, 21, cfg.rollChestType(rng));
        placeChest("chest_armory_2", 8, 16, cfg.rollChestType(rng));
        placeChest("chest_cistern_3", 19, 12, cfg.rollChestType(rng));
        placeChest("chest_east_4", 31, 16, cfg.rollChestType(rng));
    }

    private DungeonMap(String[] customLayout, int stairsX, int stairsY,
                       List<Door> customDoors, List<Enemy> customEnemies, List<Chest> customChests) {
        if (customLayout == null || customLayout.length == 0 || customLayout[0].isEmpty()) {
            throw new IllegalArgumentException("Custom layout cannot be empty");
        }
        this.height = customLayout.length;
        this.width = customLayout[0].length();
        this.stairsX = stairsX;
        this.stairsY = stairsY;
        this.walls = new boolean[height][width];
        this.discovered = new boolean[height][width];
        this.floorItems = new Item[height][width];
        this.doors = new ArrayList<>();
        this.enemies = new ArrayList<>();
        this.chests = new ArrayList<>();

        int openCells = 0;
        for (int y = 0; y < height; y++) {
            String row = customLayout[y];
            if (row.length() != width) {
                throw new IllegalArgumentException("Inconsistent layout width at row " + y);
            }
            for (int x = 0; x < width; x++) {
                boolean isWall = row.charAt(x) == '#';
                walls[y][x] = isWall;
                if (!isWall) {
                    openCells++;
                }
            }
        }
        this.traversableCellCount = openCells;
        if (customDoors != null) {
            this.doors.addAll(customDoors);
        }
        if (customEnemies != null) {
            this.enemies.addAll(customEnemies);
        }
        if (customChests != null) {
            this.chests.addAll(customChests);
        }
    }

    /**
     * Test-only isolated scenario factory for deterministic AI/turn/rendering verification
     * without adding any debug controls or altering production Floor 1 content.
     */
    public static DungeonMap createScenarioMap(String[] layoutRows, int stairsX, int stairsY,
                                               List<Door> doors, List<Enemy> enemies, List<Chest> chests) {
        return new DungeonMap(layoutRows, stairsX, stairsY, doors, enemies, chests);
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

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public int getStairsX() {
        return stairsX;
    }

    public int getStairsY() {
        return stairsY;
    }

    public boolean inBounds(int x, int y) {
        return x >= 0 && x < width && y >= 0 && y < height;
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
        return x == stairsX && y == stairsY;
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

    public Enemy getEnemyById(String id) {
        if (id == null) {
            return null;
        }
        for (Enemy enemy : enemies) {
            if (id.equals(enemy.getId())) {
                return enemy;
            }
        }
        return null;
    }

    public List<Enemy> getEnemies() {
        return Collections.unmodifiableList(enemies);
    }

    /**
     * Authoritative collision check owned by {@link DungeonMap}:
     * enemies cannot walk into walls, out-of-bounds, closed doors, chests,
     * the player's tile, or any tile occupied by another living enemy.
     */
    public boolean isTileWalkableForEnemy(int x, int y, Enemy mover, int playerX, int playerY) {
        if (!inBounds(x, y) || walls[y][x]) {
            return false;
        }
        Door door = getDoorAt(x, y);
        if (door != null && !door.isOpen()) {
            return false;
        }
        if (getChestAt(x, y) != null) {
            return false;
        }
        if (x == playerX && y == playerY) {
            return false;
        }
        Enemy occupant = getLivingEnemyAt(x, y);
        return occupant == null || occupant == mover;
    }

    /**
     * Validates a single 4-directional enemy step and commits the new position if legal.
     * Enforces map-owned collision so enemies can never stack, teleport, or enter blocked tiles.
     */
    public boolean tryMoveEnemy(Enemy enemy, int targetX, int targetY, int playerX, int playerY) {
        if (enemy == null || !enemy.isAlive() || enemy.isGuard()) {
            return false;
        }
        int stepDist = Math.abs(targetX - enemy.getX()) + Math.abs(targetY - enemy.getY());
        if (stepDist != 1) {
            return false;
        }
        if (!isTileWalkableForEnemy(targetX, targetY, enemy, playerX, playerY)) {
            return false;
        }
        enemy.setPosition(targetX, targetY);
        return true;
    }

    public boolean hasLivingEnemyAdjacentTo(int x, int y) {
        for (Enemy enemy : enemies) {
            if (enemy.isAlive() && EnemyPathfinder.manhattan(enemy.getX(), enemy.getY(), x, y) == 1) {
                return true;
            }
        }
        return false;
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
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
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
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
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
            if (enemy.isWindingUp()) {
                return enemy.getName() + " [WINDING UP!]";
            }
            return enemy.isGuard() ? enemy.getName() + " [Guard]" : enemy.getName();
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

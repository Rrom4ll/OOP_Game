package dungeon.world;

import dungeon.enemy.Enemy;
import dungeon.enemy.GuardBehavior;
import dungeon.enemy.PursuerBehavior;
import dungeon.item.Armor;
import dungeon.item.Item;
import dungeon.item.KeyItem;
import dungeon.item.ManaPotion;
import dungeon.item.Potion;
import dungeon.item.Weapon;
import dungeon.reward.RewardConfig;
import dungeon.reward.RewardRarity;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Explicit deterministic 35x25 Floor 1 geometry fixture retained ONLY for legacy geometry
 * regression tests and the ordinary win-route fixture. Uses the exact current gameplay rules
 * (rewards, chests, skills, unified enemy turns). Default production runs use
 * {@link ProceduralDungeonGenerator} instead.
 */
public final class FixedFloor1MapFactory implements DungeonMapFactory {
    public static final int FIXED_WIDTH = 35;
    public static final int FIXED_HEIGHT = 25;
    public static final int FIXED_START_X = 3;
    public static final int FIXED_START_Y = 21;
    public static final Direction FIXED_START_DIRECTION = Direction.NORTH;
    public static final int FIXED_STAIRS_X = 28;
    public static final int FIXED_STAIRS_Y = 3;

    public static final FixedFloor1MapFactory INSTANCE = new FixedFloor1MapFactory();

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

    private FixedFloor1MapFactory() {
    }

    @Override
    public DungeonMap createMap(long seed, RewardConfig rewardConfig) {
        RewardConfig cfg = rewardConfig != null ? rewardConfig : RewardConfig.DEFAULT;
        long value = seed ^ 0x5A17C8E57L;
        Random chestRng = new Random(seed < SeedCode.LEGACY_SPACE ? value : ProceduralDungeonGenerator.mix64(value));

        boolean[][] walls = new boolean[FIXED_HEIGHT][FIXED_WIDTH];
        String[][] zoneNames = new String[FIXED_HEIGHT][FIXED_WIDTH];
        for (int y = 0; y < FIXED_HEIGHT; y++) {
            String row = LAYOUT_ROWS[y];
            for (int x = 0; x < FIXED_WIDTH; x++) {
                walls[y][x] = row.charAt(x) == '#';
                zoneNames[y][x] = legacyZoneName(x, y);
            }
        }

        Item[][] floorItems = new Item[FIXED_HEIGHT][FIXED_WIDTH];
        floorItems[15][3] = new Weapon("Iron Sword", 'W', 5);
        floorItems[13][8] = new Armor("Leather Armor", 'A', 2);

        floorItems[20][7] = new Potion("Healing Potion", '!', 10);
        floorItems[8][14] = new Potion("Healing Potion", '!', 10);
        floorItems[22][20] = new Potion("Healing Potion", '!', 10);
        floorItems[22][26] = new Potion("Healing Potion", '!', 10);

        floorItems[1][2] = new ManaPotion(RewardRarity.NORMAL);
        floorItems[23][32] = new ManaPotion("Mana Potion", '?', 8);

        floorItems[2][3] = new KeyItem("Copper Key", 'k', "copper", "Copper Door");
        floorItems[22][17] = new KeyItem("Silver Key", 'l', "silver", "Silver Door");
        floorItems[22][30] = new KeyItem("Iron Key", 'm', "iron", "Iron Door");

        List<Door> doors = new ArrayList<>();
        doors.add(new Door(11, 7, "Copper Door", 'K', "copper"));
        doors.add(new Door(23, 15, "Silver Door", 'L', "silver"));
        doors.add(new Door(28, 8, "Iron Door", 'M', "iron"));

        List<Enemy> enemies = new ArrayList<>();
        enemies.add(new Enemy("goblin_1", 7, 6, "Goblin 1", 12, 5, 5, 1, PursuerBehavior.INSTANCE));
        enemies.add(new Enemy("goblin_2", 20, 5, "Goblin 2", 12, 5, 5, 1, PursuerBehavior.INSTANCE));
        enemies.add(new Enemy("goblin_3", 14, 21, "Goblin 3", 12, 5, 5, 1, PursuerBehavior.INSTANCE));
        enemies.add(new Enemy("goblin_4", 24, 15, "Goblin 4", 12, 5, 5, 1, GuardBehavior.INSTANCE));
        enemies.add(new Enemy("goblin_5", 30, 14, "Goblin 5", 12, 5, 5, 1, PursuerBehavior.INSTANCE));
        enemies.add(new Enemy("goblin_6", 28, 9, "Goblin 6", 12, 5, 5, 1, GuardBehavior.INSTANCE));

        List<Chest> chests = new ArrayList<>();
        chests.add(new Chest("chest_entry_1", 5, 21, cfg.rollChestType(chestRng)));
        chests.add(new Chest("chest_armory_2", 8, 16, cfg.rollChestType(chestRng)));
        chests.add(new Chest("chest_cistern_3", 19, 12, cfg.rollChestType(chestRng)));
        chests.add(new Chest("chest_east_4", 31, 16, cfg.rollChestType(chestRng)));

        return DungeonMap.createGenerated(
                FIXED_WIDTH,
                FIXED_HEIGHT,
                FIXED_START_X,
                FIXED_START_Y,
                FIXED_START_DIRECTION,
                FIXED_STAIRS_X,
                FIXED_STAIRS_Y,
                seed,
                DungeonSizePreset.MEDIUM,
                "Fixed 35x25",
                true,
                false,
                1,
                -1,
                walls,
                zoneNames,
                floorItems,
                doors,
                enemies,
                chests
        );
    }

    private static String legacyZoneName(int x, int y) {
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
}

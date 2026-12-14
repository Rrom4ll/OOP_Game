package dungeon.world;

import dungeon.enemy.Enemy;
import dungeon.enemy.PursuerBehavior;
import dungeon.item.Armor;
import dungeon.item.Item;
import dungeon.item.KeyItem;
import dungeon.item.ManaPotion;
import dungeon.item.Potion;
import dungeon.item.Weapon;
import dungeon.reward.RewardConfig;
import dungeon.reward.RewardRarity;
import dungeon.reward.RiskRewardConfig;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

/** Compact layout for new codes. Both wings must be playable with the gate still closed. */
final class WardLayout {
    private static final int WIDTH = 17, HEIGHT = 13;
    private record Cell(int x, int y) {
        int distance(Cell other) { return Math.abs(x - other.x) + Math.abs(y - other.y); }
    }

    private final Random layout;
    private final boolean horizontal;
    private final boolean reverse;
    private final int divider;
    private final Cell gate, start, stairs;
    private final Direction facing;
    private final boolean[][] walls = new boolean[HEIGHT][WIDTH];
    private final String[][] zones = new String[HEIGHT][WIDTH];
    private final List<Cell> free = new ArrayList<>();

    static DungeonMap generate(long seed, RewardConfig rewards, RiskRewardConfig risk) {
        Random layout = new Random(ProceduralDungeonGenerator.mix64(seed ^ 0x624791L));
        for (int attempt = 1; attempt <= 12; attempt++) {
            DungeonMap map = new WardLayout(layout).populate(seed, rewards, risk, attempt);
            if (map != null && connected(map)) return map;
        }
        // The original compact map has guaranteed clear routes even if all attempts fail.
        return new CompactFloorGenerator(risk).createMap(seed, rewards).withValidationMetrics(0, 12, true);
    }

    private WardLayout(Random layout) {
        this.layout = layout;
        horizontal = layout.nextBoolean();
        reverse = layout.nextBoolean();
        int depth = horizontal ? HEIGHT : WIDTH;
        int span = horizontal ? WIDTH : HEIGHT;
        divider = horizontal ? 6 : 7 + layout.nextInt(3);
        gate = at(divider, 3 + layout.nextInt(span - 6));
        boolean high = layout.nextBoolean();
        int a = 2 + layout.nextInt(2), b = 2 + layout.nextInt(2);
        start = at(reverse ? depth - 1 - a : a, high ? span - 3 : 2);
        stairs = at(reverse ? b : depth - 1 - b, high ? 2 : span - 3);
        facing = horizontal ? (high ? Direction.WEST : Direction.EAST)
                : (high ? Direction.NORTH : Direction.SOUTH);
        for (int d = 0; d < depth; d++) for (int t = 0; t < span; t++) {
            Cell p = at(d, t);
            walls[p.y][p.x] = d == 0 || d == depth - 1 || t == 0 || t == span - 1
                    || (d == divider && !p.equals(gate));
            zones[p.y][p.x] = entry(p) ? "ENTRY WARD" : "DESCENT CHAMBER";
        }
        // Short screens break up sight lines. Leave a lane at both ends of each screen.
        for (int side = 0; side < 2; side++) {
            int low = side == 0 ? 1 : divider + 1;
            int highEdge = side == 0 ? divider - 1 : depth - 2;
            int screens = 2 + layout.nextInt(3);
            for (int i = 0; i < screens; i++) {
                int d = layout.nextInt(low + 1, highEdge);
                int t = layout.nextInt(3, span - 3);
                boolean across = layout.nextBoolean();
                int length = 1 + layout.nextInt(4);
                for (int j = 0; j < length; j++) {
                    int u = d + (across ? j : 0), v = t + (across ? 0 : j);
                    if (u >= highEdge || v >= span - 2) break;
                    Cell p = at(u, v);
                    if (p.distance(start) > 3 && p.distance(stairs) > 1) walls[p.y][p.x] = true;
                }
            }
        }
        for (int y = 1; y < HEIGHT - 1; y++) for (int x = 1; x < WIDTH - 1; x++) {
            Cell p = new Cell(x,y);
            if (!walls[y][x] && !p.equals(start) && !p.equals(stairs) && !p.equals(gate)) free.add(p);
        }
    }

    private Cell at(int depth, int along) {
        return horizontal ? new Cell(along, depth) : new Cell(depth, along);
    }

    private boolean entry(Cell p) {
        int depth = horizontal ? p.y : p.x;
        return reverse ? depth > divider : depth < divider;
    }

    private Cell take(Predicate<Cell> accept) {
        for (int i = 0; i < free.size(); i++) if (accept.test(free.get(i))) return free.remove(i);
        return null;
    }

    private DungeonMap populate(long seed, RewardConfig rewards, RiskRewardConfig risk, int attempt) {
        Collections.shuffle(free, layout);
        Cell a = take(p -> entry(p) && p.distance(start) > 3 && p.distance(gate) > 1);
        Cell b = take(p -> !entry(p) && p.distance(stairs) > 1 && p.distance(gate) > 1);
        if (a == null || b == null) return null;
        Cell vault = risk.isEnableEliteRooms() ? take(p -> !entry(p) && p.distance(b) >= 4 && p.distance(gate) >= 4
                    && p.distance(stairs) > 1 && p.distance(start) >= 6) : null;
        Cell guard = vault == null ? null : take(p -> p.distance(vault) == 1);
        if (risk.isEnableEliteRooms() && guard == null) return null;
        Cell first = take(p -> entry(p) && p.distance(start) >= 6 && p.distance(start) <= 11);
        Cell second = take(p -> !entry(p) && p.distance(start) >= 6 && p.distance(b) <= 5);
        Cell key = take(p -> entry(p) && p.distance(start) >= 5);
        Cell weapon = take(p -> entry(p) && p.distance(start) <= 4);
        if (first == null || second == null || key == null || weapon == null) return null;
        Item[][] items = new Item[HEIGHT][WIDTH];
        items[key.y][key.x] = new KeyItem("Copper Key", 'k', "copper", "Copper Door");
        items[weapon.y][weapon.x] = new Weapon("Iron Sword", 'W', 5);
        for (Item item : List.of(new Potion("Healing Potion", '!', 10), new Potion("Healing Potion", '!', 10),
                new Armor("Leather Armor", 'A', 2), new ManaPotion(RewardRarity.NORMAL))) {
            Cell p = free.removeLast();
            items[p.y][p.x] = item;
        }
        var enemies = new ArrayList<Enemy>();
        enemies.add(new Enemy("compact_1",first.x,first.y,"Goblin",12,5,5,1,PursuerBehavior.INSTANCE));
        enemies.add(new Enemy("compact_2",second.x,second.y,"Goblin",12,5,5,1,PursuerBehavior.INSTANCE));
        var chests = new ArrayList<Chest>();
        Random types = new Random(ProceduralDungeonGenerator.mix64(seed ^ 0x753192L));
        // Randomize which wing carries the curse, without rerolling chest types on layout retries.
        Cell special = layout.nextBoolean() ? a : b, ordinary = special == a ? b : a;
        ChestType type = rewards.rollChestType(types);
        chests.add(risk.isEnableCursedChests()
                ? Chest.createCursed("compact_chest_0",special.x,special.y,type,risk.rollCurseSpec(layout))
                : new Chest("compact_chest_0",special.x,special.y,type));
        chests.add(new Chest("compact_chest_1",ordinary.x,ordinary.y,rewards.rollChestType(types)));
        if (guard != null) {
            enemies.add(Enemy.createEliteGoblin("compact_elite",guard.x,guard.y,"Elite Goblin",risk));
            chests.add(Chest.createEliteGuarded("compact_elite_chest",vault.x,vault.y,
                    rewards.rollChestType(types),"compact_elite"));
        }
        var door = new Door(gate.x,gate.y,"Copper Door",'K',"copper");
        return DungeonMap.createGenerated(WIDTH, HEIGHT, start.x, start.y, facing, stairs.x, stairs.y,
                seed, null, "Compact 17x13", false, false, attempt, 0, walls, zones, items, List.of(door), enemies, chests);
    }

    private static boolean connected(DungeonMap map) {
        boolean[][] reached = FloorValidator.reachable(map, Set.of("copper"));
        for (int y = 1; y < HEIGHT - 1; y++) for (int x = 1; x < WIDTH - 1; x++) {
            if (!reached[y][x] && !map.isWall(x,y) && map.getChestAt(x,y) == null) return false;
        }
        return true;
    }
}

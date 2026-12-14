package dungeon.world;

import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyArchetype;
import dungeon.enemy.EnemyCatalog;
import dungeon.enemy.EnemyPathfinder;
import dungeon.enemy.GuardBehavior;
import dungeon.enemy.PursuerBehavior;
import dungeon.enemy.RoleBehavior;
import dungeon.item.Antidote;
import dungeon.item.Armor;
import dungeon.item.Bomb;
import dungeon.item.EquipmentCatalog;
import dungeon.item.EquipmentSlot;
import dungeon.item.Item;
import dungeon.item.ItemDefinition;
import dungeon.item.KeyItem;
import dungeon.item.ManaPotion;
import dungeon.item.Potion;
import dungeon.item.Weapon;
import dungeon.reward.RewardConfig;
import dungeon.reward.RewardRarity;
import dungeon.trade.FusionTable;
import dungeon.trade.Merchant;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Per-run dungeon world grid holding instance-scoped dimensions, start anchor/facing,
 * stairs anchor, per-tile zone names, walls, discovery state, floor items, locked doors,
 * enemies (including dynamically anchored Silver/Iron Guards), and world chests.
 */
public class DungeonMap {
    public static final int LOS_DISTANCE = 4;

    private final int width;
    private final int height;
    private final int startX;
    private final int startY;
    private final Direction startDirection;
    private final int stairsX;
    private final int stairsY;
    private final long seed;
    private final DungeonSizePreset sizePreset;
    private final String sizeLabel;
    private final boolean fixedFixture;
    private final boolean fallbackUsed;
    private final int generationAttempts;
    private final int criticalPathLength;

    private final boolean[][] walls;
    private final String[][] zoneNames;
    private final boolean[][] discovered;
    private final Item[][] floorItems;
    private final ArrayList<Door> doors;
    private final ArrayList<Enemy> enemies;
    private final ArrayList<Chest> chests;
    private final int traversableCellCount;
    private Merchant merchant;
    private FusionTable fusionTable;
    private boolean[][] groveTrunks;
    private SporeCloud sporeCloud;

    public record SporeCloud(int x, int y, int damage, int lastTurn) {}

    public SporeCloud getSporeCloud() { return sporeCloud; }

    public void setSporeCloud(SporeCloud cloud) { this.sporeCloud = cloud; }

    public boolean isSporeCloud(int x, int y) {
        return sporeCloud != null && EnemyPathfinder.manhattan(x, y, sporeCloud.x(), sporeCloud.y()) <= 1
                && !isSolidForRay(x, y) && getChestAt(x, y) == null && !isStationAt(x, y);
    }
    private WardenArena wardenArena;
    private DragonArena dragonArena;
    private TreantArena treantArena;
    private int floorNumber = 1;
    private int itemLevel = 1;

    public int getFloorNumber() { return floorNumber; }
    public int getItemLevel() { return itemLevel; }
    public Merchant getMerchant() { return merchant; }

    public void setMerchant(Merchant merchant) { this.merchant = merchant; }

    public boolean isMerchantAt(int x, int y) {
        return merchant != null && merchant.getX() == x && merchant.getY() == y;
    }

    public FusionTable getFusionTable() { return fusionTable; }

    public void setFusionTable(FusionTable table) { fusionTable = table; }

    public boolean isFusionTableAt(int x, int y) {
        return fusionTable != null && fusionTable.x() == x && fusionTable.y() == y;
    }

    public boolean isStationAt(int x, int y) {
        return isMerchantAt(x, y) || isFusionTableAt(x, y);
    }

    public record StationTile(int x, int y) {}

    public StationTile pickStationTile(java.util.Random rng) {
        boolean[][] entryWard = FloorValidator.reachable(this, java.util.Set.of());
        List<StationTile> candidates = new ArrayList<>();
        for (int y = 1; y < height - 1; y++) {
            for (int x = 1; x < width - 1; x++) {
                if (!entryWard[y][x] || isStairs(x, y) || getFloorItemAt(x, y) != null
                        || getDoorAt(x, y) != null || getLivingEnemyAt(x, y) != null
                        || isStationAt(x, y)
                        || EnemyPathfinder.manhattan(x, y, startX, startY) < 3) continue;
                candidates.add(new StationTile(x, y));
            }
        }
        Collections.shuffle(candidates, rng);
        for (StationTile candidate : candidates) {
            if (FloorValidator.keepsRoutesOpen(this, candidate)) return candidate;
        }
        return null;
    }

    public WardenArena getWardenArena() { return wardenArena; }
    public DragonArena getDragonArena() { return dragonArena; }

    public TreantArena getTreantArena() { return treantArena; }

    public boolean isBossArena() { return wardenArena != null || dragonArena != null || treantArena != null; }

    public DungeonBiome getBiome() {
        return treantArena != null ? DungeonBiome.ROOTBOUND_GROVE : DungeonBiome.forFloor(floorNumber);
    }

    void setWardenArena(FloorPlan plan, WardenArena arena) {
        floorNumber = plan.number();
        itemLevel = plan.itemLevel();
        wardenArena = arena;
    }

    void setDragonArena(FloorPlan plan, DragonArena arena) {
        floorNumber = plan.number();
        itemLevel = plan.itemLevel();
        dragonArena = arena;
    }

    public boolean isPillar(int x, int y) {
        return wardenArena != null && wardenArena.hasPillar(x, y);
    }

    public boolean isTreantWarning(int x, int y) {
        return treantArena != null && isStairsSealed() && !isWall(x, y) && treantArena.isWarningTile(x, y);
    }

    public boolean isGroveTrunk(int x, int y) {
        return groveTrunks != null && inBounds(x, y) && groveTrunks[y][x];
    }

    public boolean isThornWarning(int x, int y) {
        for (Enemy enemy : enemies) {
            if (enemy.hasThornAim() && enemy.getAimedX() == x && enemy.getAimedY() == y) return true;
        }
        return false;
    }

    public boolean isChargeWarning(int x, int y) {
        return wardenArena != null && wardenArena.isWarningTile(x, y);
    }

    public boolean isDragonWarning(int x, int y) {
        Enemy dragon = getDragon();
        return dragon != null && dragon.isAlive() && dragonArena.isWarningTile(x, y);
    }

    public boolean isLava(int x, int y) {
        Enemy dragon = getDragon();
        return dragon != null && dragon.isAlive() && dragonArena.isLava(x, y);
    }

    public boolean isStairsSealed() {
        Enemy boss = getBoss();
        return boss != null && boss.isAlive();
    }

    public Enemy getWarden() {
        return wardenArena == null ? null : getEnemyById(WardenArena.BOSS_ID);
    }

    public Enemy getDragon() {
        return dragonArena == null ? null : getEnemyById(DragonArena.BOSS_ID);
    }

    public Enemy getBoss() {
        if (treantArena != null) return getEnemyById(TreantArena.BOSS_ID);
        return dragonArena == null ? getWarden() : getDragon();
    }

    /** Apply the retained lock prefix to a fresh, validated four-zone layout. */
    DungeonMap forRunFloor(FloorPlan plan, java.util.Map<RewardRarity, Integer> lootWeights) {
        String[] keyTypes = {"copper", "silver", "iron"};
        List<String> retained = List.of(keyTypes).subList(0, plan.lockCount());
        java.util.Random itemRng = new java.util.Random(ProceduralDungeonGenerator.mix64(seed ^ 0x396243B5L));
        java.util.Random spawnRng = new java.util.Random(ProceduralDungeonGenerator.mix64(seed ^ 0xAF423BD9L));
        java.util.Random rarityRng = new java.util.Random(ProceduralDungeonGenerator.mix64(seed ^ 0xF038217DL));
        int totalWeight = lootWeights.values().stream().mapToInt(Integer::intValue).sum();
        Item[][] items = new Item[height][width];
        boolean starterWeaponPlaced = false;
        boolean starterHealPlaced = false;
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            Item item = floorItems[y][x];
            if (item == null) continue;
            if (item instanceof KeyItem key) {
                if (retained.contains(key.getKeyType())) items[y][x] = item;
                continue;
            }

            boolean starterWeapon = plan.number() == 1 && item instanceof Weapon && !starterWeaponPlaced;
            boolean starterHeal = plan.number() == 1 && item instanceof Potion && !starterHealPlaced;
            if (!starterWeapon && !starterHeal && spawnRng.nextInt(100) >= 55) continue;
            starterWeaponPlaced |= starterWeapon;
            starterHealPlaced |= starterHeal;
            RewardRarity rarity = RewardRarity.roll(lootWeights, rarityRng.nextInt(totalWeight));
            items[y][x] = rollFloorItem(item, plan, rarity, itemRng);
        }
        List<Door> keptDoors = new ArrayList<>();
        for (Door d : doors) if (retained.contains(d.getRequiredKeyType()))
            keptDoors.add(new Door(d.getX(), d.getY(), d.getName(), d.getSymbol(), d.getRequiredKeyType()));
        boolean grove = DungeonBiome.forFloor(plan.number()) == DungeonBiome.ROOTBOUND_GROVE;
        Chest rootbound = grove ? GroveTerrain.chooseRootboundChest(this) : null;
        List<Enemy> scaledEnemies = new ArrayList<>();
        java.util.Random contentRng = new java.util.Random(ProceduralDungeonGenerator.mix64(seed ^ 0x126B31A2B5L));
        for (Enemy e : enemies) {
            String guardKey = e.getId().contains("silver") || e.getId().equals("goblin_4") ? "silver" : "iron";
            boolean keepGuard = e.isGuard() && retained.contains(guardKey);
            EnemyArchetype archetype = EnemyCatalog.roll(plan.number(), contentRng);
            boolean preserve = e.isElite() || keepGuard;
            if (rootbound != null && e.getId().equals(rootbound.getGuardingEnemyId())) {
                scaledEnemies.add(new Enemy(e.getId(), e.getHomeX(), e.getHomeY(), "Elder Thornspitter",
                        plan.scaleHp(15), plan.scaleAttack(5), plan.scaleExp(12), e.getWpReward(), RoleBehavior.THORNSPITTER, true));
                continue;
            }
            boolean groveGuardian = preserve && grove;
            String name = groveGuardian ? (e.isElite() ? "Elder Bark Sentinel" : "Bark Gatekeeper")
                    : preserve ? e.getName() : archetype.name();
            scaledEnemies.add(new Enemy(e.getId(), e.getHomeX(), e.getHomeY(), name,
                    plan.scaleHp(preserve ? e.getMaxHp() : archetype.hp()), plan.scaleAttack(preserve ? e.getAttack() : archetype.attack()),
                    plan.scaleExp(preserve ? e.getExpReward() : archetype.exp()), e.getWpReward(),
                    keepGuard ? GuardBehavior.INSTANCE : groveGuardian ? EnemyCatalog.BARK_SENTINEL.behavior()
                            : e.isElite() ? PursuerBehavior.INSTANCE : archetype.behavior(), e.isElite()));
        }
        List<Chest> freshChests = new ArrayList<>();
        for (Chest c : chests) freshChests.add(c == rootbound ? c.asRootboundSkillChest() : c.copyUnopened());
        boolean[][] trunks = grove ? GroveTerrain.plantTrunks(this) : null;
        boolean[][] layoutWalls = walls;
        if (trunks != null) {
            layoutWalls = new boolean[height][];
            for (int y = 0; y < height; y++) {
                layoutWalls[y] = walls[y].clone();
                for (int x = 0; x < width; x++) layoutWalls[y][x] |= trunks[y][x];
            }
        }
        DungeonMap result = new DungeonMap(width, height, startX, startY, startDirection, stairsX, stairsY,
                seed, sizePreset, sizeLabel, fixedFixture, fallbackUsed, generationAttempts, criticalPathLength,
                layoutWalls, zoneNames, items, keptDoors, scaledEnemies, freshChests);
        result.groveTrunks = trunks;
        result.floorNumber = plan.number();
        result.itemLevel = plan.itemLevel();
        return result;
    }

    private static Item rollFloorItem(Item prototype, FloorPlan plan, RewardRarity rarity, java.util.Random rng) {
        if (prototype instanceof Weapon || prototype instanceof Armor) {
            EquipmentSlot slot = prototype instanceof Weapon ? EquipmentSlot.WEAPON : EquipmentSlot.ARMOR;
            List<ItemDefinition> pool = EquipmentCatalog.getAll().stream()
                    .filter(d -> d.getSlot() == slot && (plan.number() > 1 || !d.isRanged())).toList();
            return pool.get(rng.nextInt(pool.size())).createItem(rarity, plan.itemLevel());
        }
        if (prototype instanceof ManaPotion) {
            return plan.number() >= 2 && rng.nextInt(4) == 0 ? new Bomb(rarity) : new ManaPotion(rarity);
        }
        if (prototype instanceof Potion) {
            return plan.number() >= 3 && rng.nextInt(4) == 0 ? new Antidote(rarity) : new Potion(rarity);
        }
        return prototype;
    }

    public static DungeonMap createRandom(long seed) {
        return createRandom(seed, DungeonGenerationConfig.DEFAULT, RewardConfig.DEFAULT);
    }

    public static DungeonMap createRandom(long seed, DungeonGenerationConfig genConfig, RewardConfig rewardConfig) {
        return new ProceduralDungeonGenerator(genConfig).createMap(seed, rewardConfig);
    }

    /**
     * Explicit deterministic 35x25 Floor 1 geometry fixture for legacy geometry regression tests
     * and the ordinary win-route. Gameplay rules remain current everywhere.
     */
    public static DungeonMap createFixedFloor1Fixture(long seed, RewardConfig rewardConfig) {
        return FixedFloor1MapFactory.INSTANCE.createMap(seed, rewardConfig);
    }

    static DungeonMap createBossArena(long seed, String title, Enemy boss) {
        return createBossArena(seed, title, boss, null, null);
    }

    static DungeonMap createBossArena(long seed, String title, Enemy boss, FloorPlan plan, TreantArena treant) {
        int width = 17;
        int height = 13;
        boolean[][] walls = new boolean[height][width];
        String[][] zones = new String[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                walls[y][x] = x == 0 || x == width - 1 || y == 0 || y == height - 1;
                zones[y][x] = title;
            }
        }
        boolean[][] trunks = treant != null ? new boolean[height][width] : null;
        if (trunks != null) {
            for (int y : new int[]{5, 8}) for (int x : new int[]{5, 11}) {
                walls[y][x] = true;
                trunks[y][x] = true;
            }
        }
        DungeonMap arena = createGenerated(width, height, 8, 9, Direction.NORTH, 8, 1, seed, null, title,
                false, false, 1, 8, walls, zones, null, List.of(), List.of(boss), List.of());
        if (treant != null) {
            arena.floorNumber = plan.number();
            arena.itemLevel = plan.itemLevel();
            arena.groveTrunks = trunks;
            arena.treantArena = treant;
        }
        return arena;
    }

    static DungeonMap createGenerated(
            int width,
            int height,
            int startX,
            int startY,
            Direction startDirection,
            int stairsX,
            int stairsY,
            long seed,
            DungeonSizePreset sizePreset,
            String sizeLabel,
            boolean fixedFixture,
            boolean fallbackUsed,
            int generationAttempts,
            int criticalPathLength,
            boolean[][] walls,
            String[][] zoneNames,
            Item[][] floorItems,
            List<Door> doors,
            List<Enemy> enemies,
            List<Chest> chests) {
        return new DungeonMap(
                width, height, startX, startY, startDirection, stairsX, stairsY,
                seed, sizePreset, sizeLabel, fixedFixture, fallbackUsed,
                generationAttempts, criticalPathLength,
                walls, zoneNames, floorItems, doors, enemies, chests
        );
    }

    /**
     * Test-only isolated scenario factory for deterministic AI/turn/rendering verification
     * without adding any debug controls or altering production content.
     */
    public static DungeonMap createScenarioMap(String[] layoutRows, int stairsX, int stairsY,
                                               List<Door> doors, List<Enemy> enemies, List<Chest> chests) {
        return createScenarioMap(layoutRows, 1, 1, Direction.NORTH, stairsX, stairsY, null, doors, enemies, chests);
    }

    public static DungeonMap createScenarioMap(String[] layoutRows,
                                               int startX, int startY, Direction startDirection,
                                               int stairsX, int stairsY,
                                               Item[][] floorItems,
                                               List<Door> doors, List<Enemy> enemies, List<Chest> chests) {
        if (layoutRows == null || layoutRows.length == 0 || layoutRows[0].isEmpty()) {
            throw new IllegalArgumentException("Custom layout cannot be empty");
        }
        int h = layoutRows.length;
        int w = layoutRows[0].length();
        boolean[][] walls = new boolean[h][w];
        String[][] zones = new String[h][w];
        for (int y = 0; y < h; y++) {
            String row = layoutRows[y];
            if (row.length() != w) {
                throw new IllegalArgumentException("Inconsistent layout width at row " + y);
            }
            for (int x = 0; x < w; x++) {
                walls[y][x] = row.charAt(x) == '#';
                zones[y][x] = "TEST CHAMBER";
            }
        }
        Item[][] itemsCopy = new Item[h][w];
        if (floorItems != null) {
            for (int y = 0; y < Math.min(h, floorItems.length); y++) {
                if (floorItems[y] != null) {
                    System.arraycopy(floorItems[y], 0, itemsCopy[y], 0, Math.min(w, floorItems[y].length));
                }
            }
        }
        return new DungeonMap(
                w, h, startX, startY,
                startDirection != null ? startDirection : Direction.NORTH,
                stairsX, stairsY,
                0L, null, "Scenario " + w + "x" + h,
                true, false, 1, -1,
                walls, zones, itemsCopy, doors, enemies, chests
        );
    }

    private DungeonMap(
            int width,
            int height,
            int startX,
            int startY,
            Direction startDirection,
            int stairsX,
            int stairsY,
            long seed,
            DungeonSizePreset sizePreset,
            String sizeLabel,
            boolean fixedFixture,
            boolean fallbackUsed,
            int generationAttempts,
            int criticalPathLength,
            boolean[][] walls,
            String[][] zoneNames,
            Item[][] floorItems,
            List<Door> doors,
            List<Enemy> enemies,
            List<Chest> chests) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Map dimensions must be positive");
        }
        this.width = width;
        this.height = height;
        this.startX = startX;
        this.startY = startY;
        this.startDirection = startDirection != null ? startDirection : Direction.NORTH;
        this.stairsX = stairsX;
        this.stairsY = stairsY;
        this.seed = seed;
        this.sizePreset = sizePreset;
        this.sizeLabel = sizeLabel != null ? sizeLabel : (width + "x" + height);
        this.fixedFixture = fixedFixture;
        this.fallbackUsed = fallbackUsed;
        this.generationAttempts = Math.max(0, generationAttempts);
        this.criticalPathLength = criticalPathLength;

        this.walls = new boolean[height][width];
        this.zoneNames = new String[height][width];
        this.discovered = new boolean[height][width];
        this.floorItems = new Item[height][width];
        this.doors = new ArrayList<>();
        this.enemies = new ArrayList<>();
        this.chests = new ArrayList<>();

        int openCells = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                boolean isWall = walls[y][x];
                this.walls[y][x] = isWall;
                if (!isWall) {
                    openCells++;
                }
                String label = (zoneNames != null && y < zoneNames.length && zoneNames[y] != null && x < zoneNames[y].length)
                        ? zoneNames[y][x]
                        : null;
                this.zoneNames[y][x] = (label != null && !label.isBlank()) ? label : "THE SUNKEN WARD";
                if (floorItems != null && y < floorItems.length && floorItems[y] != null && x < floorItems[y].length) {
                    this.floorItems[y][x] = floorItems[y][x];
                }
            }
        }
        this.traversableCellCount = openCells;
        if (doors != null) {
            this.doors.addAll(doors);
        }
        if (enemies != null) {
            this.enemies.addAll(enemies);
        }
        if (chests != null) {
            this.chests.addAll(chests);
        }
    }

    DungeonMap withValidationMetrics(int criticalPathLength, int attempts, boolean fallbackUsed) {
        return preserveDepth(new DungeonMap(
                width, height, startX, startY, startDirection, stairsX, stairsY,
                seed, sizePreset, sizeLabel, fixedFixture, fallbackUsed,
                attempts, criticalPathLength,
                walls, zoneNames, floorItems, doors, enemies, chests
        ));
    }

    private DungeonMap preserveDepth(DungeonMap copy) {
        copy.floorNumber = floorNumber;
        copy.itemLevel = itemLevel;
        copy.groveTrunks = groveTrunks;
        if (wardenArena != null) copy.wardenArena = new WardenArena();
        if (dragonArena != null) copy.dragonArena = new DragonArena();
        if (treantArena != null) copy.treantArena = new TreantArena();
        if (merchant != null) copy.merchant = merchant.copyFresh();
        copy.fusionTable = fusionTable;
        return copy;
    }

    /**
     * Reconstructs a completely independent fresh copy of this map with empty discovery,
     * locked doors, UNOPENED chests, fresh floor items, and full-HP enemies restored to their
     * immutable {@code (homeX, homeY)} anchors with fresh AI state.
     */
    public DungeonMap copyFresh() {
        List<Door> freshDoors = new ArrayList<>(doors.size());
        for (Door d : doors) {
            freshDoors.add(new Door(d.getX(), d.getY(), d.getName(), d.getSymbol(), d.getRequiredKeyType()));
        }
        List<Enemy> freshEnemies = new ArrayList<>(enemies.size());
        for (Enemy e : enemies) {
            freshEnemies.add(new Enemy(
                    e.getId(), e.getHomeX(), e.getHomeY(), e.getName(),
                    e.getMaxHp(), e.getAttack(), e.getExpReward(), e.getWpReward(),
                    e.getBehavior(), e.isElite()
            ));
        }
        List<Chest> freshChests = new ArrayList<>(chests.size());
        for (Chest c : chests) {
            freshChests.add(c.copyUnopened());
        }
        Item[][] freshItems = new Item[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                Item item = floorItems[y][x];
                freshItems[y][x] = item instanceof dungeon.item.RangedWeapon gun ? gun.copy() : item;
            }
        }
        return preserveDepth(new DungeonMap(
                width, height, startX, startY, startDirection, stairsX, stairsY,
                seed, sizePreset, sizeLabel, fixedFixture, fallbackUsed,
                generationAttempts, criticalPathLength,
                walls, zoneNames, freshItems, freshDoors, freshEnemies, freshChests
        ));
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public int getStartX() {
        return startX;
    }

    public int getStartY() {
        return startY;
    }

    public Direction getStartDirection() {
        return startDirection;
    }

    public int getStairsX() {
        return stairsX;
    }

    public int getStairsY() {
        return stairsY;
    }

    public long getSeed() {
        return seed;
    }

    public DungeonSizePreset getSizePreset() {
        return sizePreset;
    }

    public String getSizeLabel() {
        return sizeLabel;
    }

    public boolean isFixedFixture() {
        return fixedFixture;
    }

    public boolean isFallbackUsed() {
        return fallbackUsed;
    }

    public int getGenerationAttempts() {
        return generationAttempts;
    }

    public int getCriticalPathLength() {
        return criticalPathLength;
    }

    public boolean inBounds(int x, int y) {
        return x >= 0 && x < width && y >= 0 && y < height;
    }

    public boolean isWall(int x, int y) {
        if (!inBounds(x, y)) {
            return true;
        }
        return walls[y][x] || isPillar(x, y);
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

    public Door getDoorByKeyType(String keyType) {
        if (keyType == null) {
            return null;
        }
        String target = keyType.toLowerCase(Locale.ROOT);
        for (Door door : doors) {
            if (door.getRequiredKeyType() != null
                    && target.equals(door.getRequiredKeyType().toLowerCase(Locale.ROOT))) {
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

    public List<Enemy> getEliteEnemies() {
        List<Enemy> elites = new ArrayList<>();
        for (Enemy enemy : enemies) {
            if (enemy.isElite()) {
                elites.add(enemy);
            }
        }
        return Collections.unmodifiableList(elites);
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
        if (getChestAt(x, y) != null || isStationAt(x, y)) {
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
        return tryMoveEnemy(enemy, targetX, targetY, playerX, playerY, false);
    }

    public boolean tryMoveEnemy(Enemy enemy, int targetX, int targetY, int playerX, int playerY, boolean hunting) {
        if (enemy == null || !enemy.isAlive() || (enemy.isGuard() && !hunting)) {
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

    public void removeClaimedChest(Chest chest) { if(chest!=null && chest.isClaimed()) chests.remove(chest); }

    public List<Chest> getChests() {
        return Collections.unmodifiableList(chests);
    }

    public List<Chest> getCursedChests() {
        List<Chest> list = new ArrayList<>();
        for (Chest chest : chests) {
            if (chest.isCursed()) {
                list.add(chest);
            }
        }
        return Collections.unmodifiableList(list);
    }

    public List<Chest> getEliteGuardedChests() {
        List<Chest> list = new ArrayList<>();
        for (Chest chest : chests) {
            if (chest.isEliteGuarded()) {
                list.add(chest);
            }
        }
        return Collections.unmodifiableList(list);
    }

    /**
     * Returns true iff {@code chest} is an Elite-Guarded chest whose linked Elite enemy is still alive.
     */
    public boolean isChestGuardedByLivingElite(Chest chest) {
        if (chest == null || !chest.isEliteGuarded() || chest.getGuardingEnemyId() == null) {
            return false;
        }
        Enemy guard = getEnemyById(chest.getGuardingEnemyId());
        return guard != null && guard.isAlive();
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

    void placeAmmunition(dungeon.item.Ammunition ammo, int x, int y) {
        floorItems[y][x] = ammo;
    }

    public dungeon.item.Ammunition takeAmmunitionAt(int x, int y, int limit) {
        if (!(getFloorItemAt(x, y) instanceof dungeon.item.Ammunition ammo) || limit <= 0) return null;
        int count = Math.min(ammo.quantity(), limit);
        floorItems[y][x] = count == ammo.quantity() ? null
                : new dungeon.item.Ammunition(ammo.family(), ammo.effect(), ammo.quantity() - count);
        return count == ammo.quantity() ? ammo : new dungeon.item.Ammunition(ammo.family(), ammo.effect(), count);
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
        String zone = inBounds(x, y) ? zoneNames[y][x] : "THE SUNKEN WARD";
        if (getBiome() != DungeonBiome.ROOTBOUND_GROVE) return zone;
        if (zone.contains("ELITE ALCOVE")) {
            for (Chest chest : chests) if (chest.isRootboundGuarded() && zone.equals(zoneNames[chest.getY()][chest.getX()])) {
                return "ROOTBOUND ALCOVE";
            }
        }
        return switch (zone) {
            case "ENTRY WARD" -> "ROOTBOUND GROVE";
            case "COPPER WING" -> "THORN THICKET";
            case "SILVER WARD" -> "ANCIENT CANOPY";
            case "DESCENT CHAMBER" -> "HOLLOW ROOTS";
            default -> zone;
        };
    }

    public String describeAhead(int x, int y) {
        if (isGroveTrunk(x, y)) return "Tree trunk";
        if (isPillar(x, y)) return "Stone pillar - blocks one Warden charge";
        if (isWall(x, y)) {
            return getBiome() == DungeonBiome.ROOTBOUND_GROVE ? "Tangled roots" : "Stone wall";
        }
        Enemy enemy = getLivingEnemyAt(x, y);
        if (enemy != null) {
            if (enemy.isDormant()) {
                return enemy.getName() + " [ELITE - Attack to engage]";
            }
            if (enemy.isElite()) {
                return enemy.isWindingUp()
                        ? enemy.getName() + " [ELITE - WINDING UP!]"
                        : enemy.getName() + " [ELITE]";
            }
            if (enemy != getWarden() && enemy.isWindingUp()) {
                return enemy.getName() + " [WINDING UP!]";
            }
            return enemy.isGuard() ? enemy.getName() + " [Guard]" : enemy.getName();
        }
        Door door = getDoorAt(x, y);
        if (door != null) {
            return door.getName();
        }
        if (isStairs(x, y)) {
            return isStairsSealed() ? "Stairs sealed by the " + getBoss().getName() : "Stairs to Floor " + (floorNumber + 1);
        }
        Chest chest = getChestAt(x, y);
        if (chest != null) {
            if (chest.isUnopened() && isChestGuardedByLivingElite(chest)) {
                return "Elite Chest [GUARDED - RISK]";
            }
            return chest.getDisplayName();
        }
        if (isMerchantAt(x, y)) return "Wandering Merchant [T] Trade";
        if (isFusionTableAt(x, y)) return "Fusion Table [F] Fuse";
        Item item = getFloorItemAt(x, y);
        if (item != null) {
            return item.getLootLabel();
        }
        if (isDragonWarning(x, y)) return "Fire breath warning";
        if (isLava(x, y)) return "Lava - 2 damage on entry";
        return "Open floor";
    }
}

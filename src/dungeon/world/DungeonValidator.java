package dungeon.world;

import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyAiConfig;
import dungeon.enemy.EnemyPathfinder;
import dungeon.item.Armor;
import dungeon.item.Item;
import dungeon.item.KeyItem;
import dungeon.item.ManaPotion;
import dungeon.item.Potion;
import dungeon.item.Weapon;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Independent structural, graph-progression, safety, and resource invariant validator
 * for generated or fixed {@link DungeonMap} instances.
 *
 * All movement reachability checks treat walls, closed doors, AND solid world chests
 * as impassable (matching {@link Game} movement rules) so no chest or wall can silently
 * block progression.
 */
public final class DungeonValidator {
    private static final int[] DX = {0, 1, 0, -1};
    private static final int[] DY = {-1, 0, 1, 0};

    private DungeonValidator() {
    }

    public static DungeonValidationResult validate(DungeonMap map) {
        return validate(map, EnemyAiConfig.DEFAULT, DungeonGenerationConfig.DEFAULT);
    }

    public static DungeonValidationResult validate(DungeonMap map, EnemyAiConfig aiConfig) {
        return validate(map, aiConfig, DungeonGenerationConfig.DEFAULT);
    }

    public static DungeonValidationResult validate(
            DungeonMap map,
            EnemyAiConfig aiConfig,
            DungeonGenerationConfig genConfig) {
        List<String> violations = new ArrayList<>();
        if (map == null) {
            violations.add("DungeonMap is null");
            return new DungeonValidationResult(violations, 0, -1, 0, 0, 0, 0);
        }
        EnemyAiConfig ai = aiConfig != null ? aiConfig : EnemyAiConfig.DEFAULT;
        DungeonGenerationConfig cfg = genConfig != null ? genConfig : DungeonGenerationConfig.DEFAULT;

        int w = map.getWidth();
        int h = map.getHeight();
        if (w < 9 || h < 9) {
            violations.add("Map dimensions too small: " + w + "x" + h);
            return new DungeonValidationResult(violations, map.getTraversableCellCount(), -1,
                    map.getEnemies().size(), map.getChests().size(), 0, 0);
        }

        // 1. Solid outer border walls
        for (int x = 0; x < w; x++) {
            if (!map.isWall(x, 0)) {
                violations.add("Top border tile (" + x + ",0) is not a wall");
                break;
            }
            if (!map.isWall(x, h - 1)) {
                violations.add("Bottom border tile (" + x + "," + (h - 1) + ") is not a wall");
                break;
            }
        }
        for (int y = 0; y < h; y++) {
            if (!map.isWall(0, y)) {
                violations.add("Left border tile (0," + y + ") is not a wall");
                break;
            }
            if (!map.isWall(w - 1, y)) {
                violations.add("Right border tile (" + (w - 1) + "," + y + ") is not a wall");
                break;
            }
        }

        // 2. Start & stairs validity
        int sx = map.getStartX();
        int sy = map.getStartY();
        Direction startDir = map.getStartDirection();
        int gx = map.getStairsX();
        int gy = map.getStairsY();

        if (!map.inBounds(sx, sy) || map.isWall(sx, sy)) {
            violations.add("Start position (" + sx + "," + sy + ") is out of bounds or inside a wall");
        }
        if (startDir == null) {
            violations.add("Start direction is null");
        }
        if (!map.inBounds(gx, gy) || map.isWall(gx, gy)) {
            violations.add("Stairs position (" + gx + "," + gy + ") is out of bounds or inside a wall");
        }
        if (sx == gx && sy == gy) {
            violations.add("Start position overlaps stairs at (" + sx + "," + sy + ")");
        }

        // 3. Doors: exactly 1 copper, 1 silver, 1 iron, all initially closed
        Map<String, Door> doorsByType = new HashMap<>();
        Set<Long> occupied = new HashSet<>();
        occupied.add(pack(sx, sy));
        occupied.add(pack(gx, gy));

        for (Door d : map.getDoors()) {
            if (!map.inBounds(d.getX(), d.getY()) || map.isWall(d.getX(), d.getY())) {
                violations.add("Door '" + d.getName() + "' at (" + d.getX() + "," + d.getY() + ") is in wall/out-of-bounds");
            }
            if (d.isOpen()) {
                violations.add("Door '" + d.getName() + "' starts open instead of locked");
            }
            long key = pack(d.getX(), d.getY());
            if (!occupied.add(key)) {
                violations.add("Door '" + d.getName() + "' overlaps another object at (" + d.getX() + "," + d.getY() + ")");
            }
            String kt = d.getRequiredKeyType() == null ? "" : d.getRequiredKeyType().toLowerCase(Locale.ROOT);
            if (doorsByType.put(kt, d) != null) {
                violations.add("Duplicate door for key type '" + kt + "'");
            }
        }
        Door copperDoor = doorsByType.get("copper");
        Door silverDoor = doorsByType.get("silver");
        Door ironDoor = doorsByType.get("iron");
        if (map.getDoors().size() != 3 || copperDoor == null || silverDoor == null || ironDoor == null) {
            violations.add("Map must have exactly 3 locked doors (copper, silver, iron); found " + map.getDoors().size());
        }

        // 4. Floor items: keys, gear, potions, zero overlaps
        Map<String, int[]> keyCoords = new HashMap<>();
        List<int[]> weaponCoords = new ArrayList<>();
        List<int[]> armorCoords = new ArrayList<>();
        int healingPotions = 0;
        int manaPotions = 0;
        List<int[]> allItemCoords = new ArrayList<>();

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                Item item = map.getFloorItemAt(x, y);
                if (item == null) {
                    continue;
                }
                if (map.isWall(x, y)) {
                    violations.add("Floor item '" + item.getName() + "' placed inside wall at (" + x + "," + y + ")");
                }
                if (!occupied.add(pack(x, y))) {
                    violations.add("Floor item '" + item.getName() + "' overlaps another object at (" + x + "," + y + ")");
                }
                allItemCoords.add(new int[]{x, y});
                if (item instanceof KeyItem ki) {
                    String kt = ki.getKeyType() == null ? "" : ki.getKeyType().toLowerCase(Locale.ROOT);
                    if (keyCoords.put(kt, new int[]{x, y}) != null) {
                        violations.add("Duplicate key item for type '" + kt + "'");
                    }
                } else if (item instanceof Weapon) {
                    weaponCoords.add(new int[]{x, y});
                } else if (item instanceof Armor) {
                    armorCoords.add(new int[]{x, y});
                } else if (item instanceof ManaPotion) {
                    manaPotions++;
                } else if (item instanceof Potion) {
                    healingPotions++;
                }
            }
        }

        int[] copperKey = keyCoords.get("copper");
        int[] silverKey = keyCoords.get("silver");
        int[] ironKey = keyCoords.get("iron");
        if (keyCoords.size() != 3 || copperKey == null || silverKey == null || ironKey == null) {
            violations.add("Map must contain exactly 3 progression keys (copper, silver, iron); found " + keyCoords.size());
        }
        if (weaponCoords.isEmpty()) {
            violations.add("Map contains no floor Weapon (Iron Sword)");
        }
        if (armorCoords.isEmpty()) {
            violations.add("Map contains no floor Armor (Leather Armor)");
        }
        if (healingPotions < 2) {
            violations.add("Map has fewer than 2 Healing Potions (found " + healingPotions + ")");
        }

        // 5. Chests: unique IDs, UNOPENED, zero overlaps, risk-spec integrity
        Set<String> chestIds = new HashSet<>();
        boolean[][] chestGrid = new boolean[h][w];
        int ordinaryChests = 0;
        for (Chest c : map.getChests()) {
            if (!chestIds.add(c.getId())) {
                violations.add("Duplicate chest ID '" + c.getId() + "'");
            }
            if (!map.inBounds(c.getX(), c.getY()) || map.isWall(c.getX(), c.getY())) {
                violations.add("Chest '" + c.getId() + "' placed in wall/out-of-bounds at (" + c.getX() + "," + c.getY() + ")");
            } else {
                chestGrid[c.getY()][c.getX()] = true;
            }
            if (!occupied.add(pack(c.getX(), c.getY()))) {
                violations.add("Chest '" + c.getId() + "' overlaps another object at (" + c.getX() + "," + c.getY() + ")");
            }
            if (!c.isUnopened()) {
                violations.add("Chest '" + c.getId() + "' does not start UNOPENED");
            }
            if (c.getRevealedType() != null) {
                violations.add("Unopened chest '" + c.getId() + "' leaks revealedType before opening");
            }
            if (c.isCursed()) {
                if (c.getCurseSpec() == null || c.getCurseSpec().getCostAmount() <= 0) {
                    violations.add("Cursed chest '" + c.getId() + "' missing valid CurseSpec");
                }
                if (c.isCursePaid()) {
                    violations.add("Cursed chest '" + c.getId() + "' starts with curse already paid");
                }
                if (!c.getQualityTier().isImproved()) {
                    violations.add("Cursed chest '" + c.getId() + "' does not guarantee IMPROVED reward quality");
                }
            } else if (c.isEliteGuarded()) {
                Enemy guard = map.getEnemyById(c.getGuardingEnemyId());
                if (guard == null || !guard.isAlive() || !guard.isElite()) {
                    violations.add("Elite-guarded chest '" + c.getId() + "' missing living Elite enemy '" + c.getGuardingEnemyId() + "'");
                }
                if (!c.getQualityTier().isImproved()) {
                    violations.add("Elite-guarded chest '" + c.getId() + "' does not guarantee IMPROVED reward quality");
                }
            } else {
                ordinaryChests++;
            }
        }
        if (!map.isFixedFixture() && map.getChests().size() >= 3 && ordinaryChests < 1) {
            violations.add("Procedural map must retain at least 1 ordinary (non-risk) chest");
        }

        // 6. Enemies: unique IDs, valid spawns, home==pos, safe spawn buffer, dynamic Silver/Iron Guards
        Set<String> enemyIds = new HashSet<>();
        boolean hasSilverGuard = false;
        boolean hasIronGuard = false;
        int minSafeDist = Math.max(3, ai.getDetectionRange());
        for (Enemy e : map.getEnemies()) {
            if (!enemyIds.add(e.getId())) {
                violations.add("Duplicate enemy ID '" + e.getId() + "'");
            }
            if (!map.inBounds(e.getX(), e.getY()) || map.isWall(e.getX(), e.getY())) {
                violations.add("Enemy '" + e.getId() + "' placed in wall/out-of-bounds at (" + e.getX() + "," + e.getY() + ")");
            }
            if (e.getX() != e.getHomeX() || e.getY() != e.getHomeY()) {
                violations.add("Enemy '" + e.getId() + "' initial position does not match home anchor");
            }
            if (!e.isAlive()) {
                violations.add("Enemy '" + e.getId() + "' does not start alive");
            }
            if (!occupied.add(pack(e.getX(), e.getY()))) {
                violations.add("Enemy '" + e.getId() + "' overlaps another object at (" + e.getX() + "," + e.getY() + ")");
            }
            int distFromStart = EnemyPathfinder.manhattan(sx, sy, e.getX(), e.getY());
            if (distFromStart <= 2) {
                violations.add("Enemy '" + e.getId() + "' spawns dangerously close to player start (dist=" + distFromStart + ")");
            }
            if (distFromStart <= ai.getDetectionRange()
                    && EnemyPathfinder.hasLineOfSight(map, e.getX(), e.getY(), sx, sy)) {
                violations.add("Enemy '" + e.getId() + "' has immediate detection LOS to player start at dist=" + distFromStart);
            }
            if (e.isGuard()) {
                if (e.isElite()) {
                    violations.add("Optional Elite enemy '" + e.getId() + "' must not replace a mandatory stationary door Guard");
                }
                if (silverDoor != null && EnemyPathfinder.manhattan(e.getX(), e.getY(), silverDoor.getX(), silverDoor.getY()) == 1) {
                    hasSilverGuard = true;
                }
                if (ironDoor != null && EnemyPathfinder.manhattan(e.getX(), e.getY(), ironDoor.getX(), ironDoor.getY()) == 1) {
                    hasIronGuard = true;
                }
            } else if (!map.isFixedFixture() && distFromStart < Math.min(minSafeDist, cfg.getSafeSpawnEnemyDistance())) {
                violations.add("Pursuer '" + e.getId() + "' violates safe spawn distance (dist=" + distFromStart + ")");
            }
        }
        if (silverDoor != null && !hasSilverGuard) {
            violations.add("No stationary Guard anchored adjacent to Silver Door at (" + silverDoor.getX() + "," + silverDoor.getY() + ")");
        }
        if (ironDoor != null && !hasIronGuard) {
            violations.add("No stationary Guard anchored adjacent to Iron Door at (" + ironDoor.getX() + "," + ironDoor.getY() + ")");
        }

        // Verify start has at least one passable cardinal neighbor (player not boxed in)
        if (map.inBounds(sx, sy) && !map.isWall(sx, sy)) {
            boolean hasOpenNeighbor = false;
            for (int i = 0; i < 4; i++) {
                int nx = sx + DX[i];
                int ny = sy + DY[i];
                if (map.inBounds(nx, ny) && !map.isWall(nx, ny) && !chestGrid[ny][nx]) {
                    Door d = map.getDoorAt(nx, ny);
                    if (d == null) {
                        hasOpenNeighbor = true;
                        break;
                    }
                }
            }
            if (!hasOpenNeighbor) {
                violations.add("Player start (" + sx + "," + sy + ") has no immediately open cardinal neighbor");
            }
        }

        // 7. Staged closed/open door BFS reachability & anti-bypass checks
        int criticalPath = -1;
        if (map.inBounds(sx, sy) && !map.isWall(sx, sy)
                && copperDoor != null && silverDoor != null && ironDoor != null
                && copperKey != null && silverKey != null && ironKey != null
                && map.inBounds(gx, gy) && !map.isWall(gx, gy)) {

            // Stage 0: all 3 doors closed
            int[][] d0 = bfsDistances(map, chestGrid, sx, sy, Set.of());
            if (!isReachable(d0, copperKey[0], copperKey[1])) {
                violations.add("Stage 0: Copper Key at (" + copperKey[0] + "," + copperKey[1] + ") is unreachable before Copper Door");
            }
            if (!isAdjacentReachable(d0, copperDoor.getX(), copperDoor.getY())) {
                violations.add("Stage 0: Copper Door at (" + copperDoor.getX() + "," + copperDoor.getY() + ") cannot be approached from start");
            }
            boolean hasEarlyWeapon = false;
            for (int[] wc : weaponCoords) {
                if (isReachable(d0, wc[0], wc[1])) {
                    hasEarlyWeapon = true;
                    break;
                }
            }
            if (!hasEarlyWeapon) {
                violations.add("Stage 0: No early Weapon (Iron Sword) reachable before Copper Door");
            }
            if (isReachable(d0, silverKey[0], silverKey[1])) {
                violations.add("Bypass violation: Silver Key reachable with Copper Door still closed");
            }
            if (isAdjacentReachable(d0, silverDoor.getX(), silverDoor.getY())) {
                violations.add("Bypass violation: Silver Door reachable with Copper Door still closed");
            }
            if (isReachable(d0, ironKey[0], ironKey[1])) {
                violations.add("Bypass violation: Iron Key reachable with Copper Door still closed");
            }
            if (isAdjacentReachable(d0, ironDoor.getX(), ironDoor.getY())) {
                violations.add("Bypass violation: Iron Door reachable with Copper Door still closed");
            }
            if (isReachable(d0, gx, gy)) {
                violations.add("Bypass violation: Stairs reachable with all doors closed");
            }

            // Stage 1: only Copper Door open
            int[][] d1 = bfsDistances(map, chestGrid, sx, sy, Set.of("copper"));
            if (!isReachable(d1, silverKey[0], silverKey[1])) {
                violations.add("Stage 1: Silver Key at (" + silverKey[0] + "," + silverKey[1] + ") is unreachable after opening Copper Door");
            }
            if (!isAdjacentReachable(d1, silverDoor.getX(), silverDoor.getY())) {
                violations.add("Stage 1: Silver Door at (" + silverDoor.getX() + "," + silverDoor.getY() + ") cannot be approached after Copper Door");
            }
            if (isReachable(d1, ironKey[0], ironKey[1])) {
                violations.add("Bypass violation: Iron Key reachable with Silver Door still closed");
            }
            if (isAdjacentReachable(d1, ironDoor.getX(), ironDoor.getY())) {
                violations.add("Bypass violation: Iron Door reachable with Silver Door still closed");
            }
            if (isReachable(d1, gx, gy)) {
                violations.add("Bypass violation: Stairs reachable with Silver and Iron Doors still closed");
            }

            // Stage 2: Copper + Silver Doors open
            int[][] d2 = bfsDistances(map, chestGrid, sx, sy, Set.of("copper", "silver"));
            if (!isReachable(d2, ironKey[0], ironKey[1])) {
                violations.add("Stage 2: Iron Key at (" + ironKey[0] + "," + ironKey[1] + ") is unreachable after opening Silver Door");
            }
            if (!isAdjacentReachable(d2, ironDoor.getX(), ironDoor.getY())) {
                violations.add("Stage 2: Iron Door at (" + ironDoor.getX() + "," + ironDoor.getY() + ") cannot be approached after Silver Door");
            }
            if (isReachable(d2, gx, gy)) {
                violations.add("Bypass violation: Stairs reachable with Iron Door still closed");
            }

            // Stage 3: All 3 doors open
            Set<String> allOpen = Set.of("copper", "silver", "iron");
            int[][] d3 = bfsDistances(map, chestGrid, sx, sy, allOpen);
            if (!isReachable(d3, gx, gy)) {
                violations.add("Stage 3: Stairs at (" + gx + "," + gy + ") unreachable even with all 3 doors open");
            }

            // Every floor item, enemy, and chest must be reachable in Stage 3 (no isolated islands)
            for (int[] ic : allItemCoords) {
                if (!isReachable(d3, ic[0], ic[1])) {
                    violations.add("Floor item at (" + ic[0] + "," + ic[1] + ") is stranded in an unreachable area");
                }
            }
            for (Enemy e : map.getEnemies()) {
                if (!isReachable(d3, e.getX(), e.getY())) {
                    violations.add("Enemy '" + e.getId() + "' at (" + e.getX() + "," + e.getY() + ") is stranded in an unreachable area");
                }
            }
            for (Chest c : map.getChests()) {
                if (!isAdjacentReachable(d3, c.getX(), c.getY())) {
                    violations.add("Chest '" + c.getId() + "' at (" + c.getX() + "," + c.getY() + ") cannot be approached from any cardinal tile");
                }
            }

            // Compute full critical progression path length across all 7 legs
            int leg1 = distBetween(map, chestGrid, sx, sy, copperKey[0], copperKey[1], Set.of());
            int leg2 = distBetween(map, chestGrid, copperKey[0], copperKey[1], copperDoor.getX(), copperDoor.getY(), Set.of("copper"));
            int leg3 = distBetween(map, chestGrid, copperDoor.getX(), copperDoor.getY(), silverKey[0], silverKey[1], Set.of("copper"));
            int leg4 = distBetween(map, chestGrid, silverKey[0], silverKey[1], silverDoor.getX(), silverDoor.getY(), Set.of("copper", "silver"));
            int leg5 = distBetween(map, chestGrid, silverDoor.getX(), silverDoor.getY(), ironKey[0], ironKey[1], Set.of("copper", "silver"));
            int leg6 = distBetween(map, chestGrid, ironKey[0], ironKey[1], ironDoor.getX(), ironDoor.getY(), allOpen);
            int leg7 = distBetween(map, chestGrid, ironDoor.getX(), ironDoor.getY(), gx, gy, allOpen);
            if (leg1 >= 0 && leg2 >= 0 && leg3 >= 0 && leg4 >= 0 && leg5 >= 0 && leg6 >= 0 && leg7 >= 0) {
                criticalPath = leg1 + leg2 + leg3 + leg4 + leg5 + leg6 + leg7;
            } else {
                violations.add("Critical progression path has a disconnected leg");
            }

            // 7b. Risk Optionality Invariant: keys, doors, early weapon, and stairs must NEVER require
            //     stepping through an optional Elite Goblin or opening any Cursed/Elite Chest.
            List<Enemy> elites = map.getEliteEnemies();
            if (!elites.isEmpty()) {
                boolean[][] riskBlocked = new boolean[h][w];
                for (int y = 0; y < h; y++) {
                    System.arraycopy(chestGrid[y], 0, riskBlocked[y], 0, w);
                }
                for (Enemy elite : elites) {
                    if (map.inBounds(elite.getX(), elite.getY())) {
                        riskBlocked[elite.getY()][elite.getX()] = true;
                    }
                }
                int[][] rd0 = bfsDistances(map, riskBlocked, sx, sy, Set.of());
                if (!isReachable(rd0, copperKey[0], copperKey[1])) {
                    violations.add("Risk optionality violation: Copper Key requires passing through an optional Elite enemy");
                }
                if (!isAdjacentReachable(rd0, copperDoor.getX(), copperDoor.getY())) {
                    violations.add("Risk optionality violation: Copper Door approach requires passing through an optional Elite enemy");
                }
                boolean earlyWeaponOpt = false;
                for (int[] wc : weaponCoords) {
                    if (isReachable(rd0, wc[0], wc[1])) {
                        earlyWeaponOpt = true;
                        break;
                    }
                }
                if (!earlyWeaponOpt) {
                    violations.add("Risk optionality violation: Early Weapon requires passing through an optional Elite enemy");
                }
                int[][] rd1 = bfsDistances(map, riskBlocked, sx, sy, Set.of("copper"));
                if (!isReachable(rd1, silverKey[0], silverKey[1])) {
                    violations.add("Risk optionality violation: Silver Key requires passing through an optional Elite enemy");
                }
                if (!isAdjacentReachable(rd1, silverDoor.getX(), silverDoor.getY())) {
                    violations.add("Risk optionality violation: Silver Door approach requires passing through an optional Elite enemy");
                }
                int[][] rd2 = bfsDistances(map, riskBlocked, sx, sy, Set.of("copper", "silver"));
                if (!isReachable(rd2, ironKey[0], ironKey[1])) {
                    violations.add("Risk optionality violation: Iron Key requires passing through an optional Elite enemy");
                }
                if (!isAdjacentReachable(rd2, ironDoor.getX(), ironDoor.getY())) {
                    violations.add("Risk optionality violation: Iron Door approach requires passing through an optional Elite enemy");
                }
                int[][] rd3 = bfsDistances(map, riskBlocked, sx, sy, allOpen);
                if (!isReachable(rd3, gx, gy)) {
                    violations.add("Risk optionality violation: Stairs require passing through an optional Elite enemy");
                }
            }
        }

        // 8. Size-preset density caps for procedural maps
        DungeonSizePreset preset = map.getSizePreset();
        if (preset != null && !map.isFixedFixture()) {
            int ec = map.getEnemies().size();
            int cc = map.getChests().size();
            if (ec < preset.getMinEnemies() || ec > preset.getMaxEnemies()) {
                violations.add("Enemy count " + ec + " outside " + preset.getLabel()
                        + " bounds [" + preset.getMinEnemies() + "," + preset.getMaxEnemies() + "]");
            }
            if (cc < preset.getMinChests() || cc > preset.getMaxChests()) {
                violations.add("Chest count " + cc + " outside " + preset.getLabel()
                        + " bounds [" + preset.getMinChests() + "," + preset.getMaxChests() + "]");
            }
            if (healingPotions < preset.getMinHealingPotions() || healingPotions > preset.getMaxHealingPotions()) {
                violations.add("Healing Potion count " + healingPotions + " outside " + preset.getLabel()
                        + " bounds [" + preset.getMinHealingPotions() + "," + preset.getMaxHealingPotions() + "]");
            }
            if (manaPotions < preset.getMinManaPotions() || manaPotions > preset.getMaxManaPotions()) {
                violations.add("Mana Potion count " + manaPotions + " outside " + preset.getLabel()
                        + " bounds [" + preset.getMinManaPotions() + "," + preset.getMaxManaPotions() + "]");
            }
        }

        return new DungeonValidationResult(
                violations,
                map.getTraversableCellCount(),
                criticalPath,
                map.getEnemies().size(),
                map.getChests().size(),
                healingPotions,
                manaPotions
        );
    }

    static int[][] bfsDistances(DungeonMap map, boolean[][] chestGrid, int sx, int sy, Set<String> openKeyTypes) {
        int h = map.getHeight();
        int w = map.getWidth();
        int[][] dist = new int[h][w];
        for (int[] row : dist) {
            Arrays.fill(row, -1);
        }
        if (!map.inBounds(sx, sy) || map.isWall(sx, sy) || chestGrid[sy][sx]) {
            return dist;
        }
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        dist[sy][sx] = 0;
        queue.addLast(new int[]{sx, sy});

        while (!queue.isEmpty()) {
            int[] cur = queue.pollFirst();
            int cx = cur[0];
            int cy = cur[1];
            int nextD = dist[cy][cx] + 1;
            for (int i = 0; i < 4; i++) {
                int nx = cx + DX[i];
                int ny = cy + DY[i];
                if (!map.inBounds(nx, ny) || dist[ny][nx] >= 0) {
                    continue;
                }
                if (map.isWall(nx, ny) || chestGrid[ny][nx]) {
                    continue;
                }
                Door door = map.getDoorAt(nx, ny);
                if (door != null) {
                    String kt = door.getRequiredKeyType() == null ? "" : door.getRequiredKeyType().toLowerCase(Locale.ROOT);
                    if (!openKeyTypes.contains(kt)) {
                        continue;
                    }
                }
                dist[ny][nx] = nextD;
                queue.addLast(new int[]{nx, ny});
            }
        }
        return dist;
    }

    private static int distBetween(DungeonMap map, boolean[][] chestGrid,
                                   int sx, int sy, int tx, int ty, Set<String> openKeyTypes) {
        int[][] d = bfsDistances(map, chestGrid, sx, sy, openKeyTypes);
        return isReachable(d, tx, ty) ? d[ty][tx] : -1;
    }

    private static boolean isReachable(int[][] dist, int x, int y) {
        return y >= 0 && y < dist.length && x >= 0 && x < dist[0].length && dist[y][x] >= 0;
    }

    private static boolean isAdjacentReachable(int[][] dist, int x, int y) {
        for (int i = 0; i < 4; i++) {
            if (isReachable(dist, x + DX[i], y + DY[i])) {
                return true;
            }
        }
        return false;
    }

    private static long pack(int x, int y) {
        return (((long) x) << 32) | (y & 0xFFFFFFFFL);
    }
}

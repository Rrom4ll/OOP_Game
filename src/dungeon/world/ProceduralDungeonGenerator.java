package dungeon.world;

import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyAiConfig;
import dungeon.enemy.EnemyPathfinder;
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
import dungeon.reward.RiskRewardConfig;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Procedural Floor 1 dungeon generator producing genuine room-and-corridor layouts across
 * bounded size presets (25x19 Small, 35x25 Medium, 45x31 Large) with:
 * - Separate SplitMix64-derived topology, placement, and chest-type RNG streams
 * - Strict 4-zone progression gated by 3 single-tile locked doors (Copper -> Silver -> Iron -> Stairs)
 * - Dynamic Silver & Iron Guard anchors bound to the generated doorways
 * - Safe player spawn, guaranteed early Iron Sword + Leather Armor in Zone 0, scaled potions/chests/enemies
 * - Independent {@link DungeonValidator} verification with bounded retries and a validated playable fallback
 */
public final class ProceduralDungeonGenerator implements DungeonMapFactory {
    private static final long TOPOLOGY_STREAM_SALT = 0x1A2B3C4D5E6F7701L;
    private static final long PLACEMENT_STREAM_SALT = 0x2B3C4D5E6F778802L;
    private static final long CHEST_TYPE_STREAM_SALT = 0x3C4D5E6F77889903L;
    private static final long RISK_STREAM_SALT = 0x6F708192A3B4CC06L;

    private static final String[] ZONE_LABELS = {
            "ENTRY WARD",
            "COPPER WING",
            "SILVER WARD",
            "DESCENT CHAMBER"
    };

    private static final int[] DX = {0, 1, 0, -1};
    private static final int[] DY = {-1, 0, 1, 0};

    private final DungeonGenerationConfig config;
    private final EnemyAiConfig aiConfig;
    private final RiskRewardConfig riskConfig;

    public ProceduralDungeonGenerator() {
        this(DungeonGenerationConfig.DEFAULT, EnemyAiConfig.DEFAULT, RiskRewardConfig.DEFAULT);
    }

    public ProceduralDungeonGenerator(DungeonGenerationConfig config) {
        this(config, EnemyAiConfig.DEFAULT, RiskRewardConfig.DEFAULT);
    }

    public ProceduralDungeonGenerator(DungeonGenerationConfig config, EnemyAiConfig aiConfig) {
        this(config, aiConfig, RiskRewardConfig.DEFAULT);
    }

    public ProceduralDungeonGenerator(
            DungeonGenerationConfig config,
            EnemyAiConfig aiConfig,
            RiskRewardConfig riskConfig) {
        this.config = config != null ? config : DungeonGenerationConfig.DEFAULT;
        this.aiConfig = aiConfig != null ? aiConfig : EnemyAiConfig.DEFAULT;
        this.riskConfig = riskConfig != null ? riskConfig : RiskRewardConfig.DEFAULT;
    }

    public DungeonGenerationConfig getConfig() {
        return config;
    }

    public EnemyAiConfig getAiConfig() { return aiConfig; }

    public RiskRewardConfig getRiskConfig() {
        return riskConfig;
    }

    @Override
    public DungeonMap createMap(long seed, RewardConfig rewardConfig) {
        RewardConfig rCfg = rewardConfig != null ? rewardConfig : RewardConfig.DEFAULT;
        Random sizeRng = deriveRng(seed, TOPOLOGY_STREAM_SALT, 0);
        DungeonSizePreset chosenPreset = config.rollSizePreset(sizeRng);

        int maxRetries = config.getMaxRetries();
        for (int attempt = 0; attempt < maxRetries; attempt++) {
            Random topologyRng = deriveRng(seed, TOPOLOGY_STREAM_SALT, attempt + 1);
            Random placementRng = deriveRng(seed, PLACEMENT_STREAM_SALT, attempt + 1);
            Random chestTypeRng = deriveRng(seed, CHEST_TYPE_STREAM_SALT, 0);
            Random riskRng = deriveRng(seed, RISK_STREAM_SALT, attempt + 1);

            DungeonMap candidate = attemptGenerate(
                    seed, chosenPreset, topologyRng, placementRng, chestTypeRng, riskRng, rCfg, attempt + 1);
            if (candidate != null) {
                DungeonValidationResult result = DungeonValidator.validate(candidate, aiConfig, config);
                if (result.isValid()) {
                    return candidate.withValidationMetrics(result.getCriticalPathLength(), attempt + 1, false);
                }
            }
        }

        // Bounded retries exhausted: build deterministic validated playable fallback of the exact chosen size.
        Random fallbackChestRng = deriveRng(seed, CHEST_TYPE_STREAM_SALT, 0);
        Random fallbackRiskRng = deriveRng(seed, RISK_STREAM_SALT, 0);
        DungeonMap fallback = buildValidatedFallback(seed, chosenPreset, fallbackChestRng, fallbackRiskRng, rCfg, maxRetries);
        DungeonValidationResult fallbackResult = DungeonValidator.validate(fallback, aiConfig, config);
        if (!fallbackResult.isValid()) {
            throw new IllegalStateException("Validated fallback map failed invariants: " + fallbackResult.formatSummary());
        }
        return fallback.withValidationMetrics(fallbackResult.getCriticalPathLength(), maxRetries, true);
    }

    /** SplitMix64 mixing so sequential seeds (1, 2, 3...) produce decorrelated independent streams. */
    public static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    static Random deriveRng(long masterSeed, long streamSalt, int attempt) {
        long mixed = mix64(masterSeed ^ streamSalt ^ (attempt * 0x9E3779B97F4A7C15L));
        return new Random(mixed);
    }

    // =========================================================================
    // Core Procedural Attempt
    // =========================================================================

    private DungeonMap attemptGenerate(
            long seed,
            DungeonSizePreset preset,
            Random topoRng,
            Random placeRng,
            Random chestRng,
            Random riskRng,
            RewardConfig rewardConfig,
            int attemptNumber) {
        int w = preset.getWidth();
        int h = preset.getHeight();
        boolean[][] walls = new boolean[h][w];
        for (int y = 0; y < h; y++) {
            Arrays.fill(walls[y], true);
        }

        // 1. Choose randomized macro 4-zone partition
        ZoneBox[] zones = partitionZones(w, h, topoRng);
        if (zones == null) {
            return null;
        }

        // 2. Carve varied rooms, corridors, side alcoves, and optional pillars inside each zone
        @SuppressWarnings("unchecked")
        List<Room>[] zoneRooms = new List[4];
        for (int z = 0; z < 4; z++) {
            zoneRooms[z] = carveZoneTopology(walls, zones[z], z, preset, topoRng);
            if (zoneRooms[z].isEmpty()) {
                return null;
            }
        }

        // 3. Pick 3 framed choke-point doors strictly on shared divider walls (Z0-Z1, Z1-Z2, Z2-Z3)
        DoorAnchor[] anchors = new DoorAnchor[3];
        for (int i = 0; i < 3; i++) {
            DoorAnchor prev = i > 0 ? anchors[i - 1] : null;
            DoorAnchor anchor = chooseDoorAnchor(zones[i], zones[i + 1], prev, topoRng);
            if (anchor == null) {
                return null;
            }
            anchors[i] = anchor;
            // Carve doorway + near/far vestibules and connect cleanly to each zone's carved floor
            walls[anchor.doorY][anchor.doorX] = false;
            walls[anchor.nearY][anchor.nearX] = false;
            walls[anchor.farY][anchor.farX] = false;
            connectPointToZone(walls, zones[i], anchor.nearX, anchor.nearY, topoRng);
            connectPointToZone(walls, zones[i + 1], anchor.farX, anchor.farY, topoRng);
        }

        // Assign per-tile zone labels
        String[][] zoneNames = new String[h][w];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                zoneNames[y][x] = resolveZoneLabel(zones, anchors, x, y);
            }
        }

        // Collect all carved floor tiles per zone (strictly inside each zone's bounding box)
        @SuppressWarnings("unchecked")
        List<int[]>[] zoneTiles = new List[4];
        for (int z = 0; z < 4; z++) {
            zoneTiles[z] = collectZoneFloorTiles(walls, zones[z]);
            if (zoneTiles[z].size() < 12) {
                return null;
            }
        }

        // 4. Create the 3 locked doors
        List<Door> doors = new ArrayList<>();
        doors.add(new Door(anchors[0].doorX, anchors[0].doorY, "Copper Door", 'K', "copper"));
        doors.add(new Door(anchors[1].doorX, anchors[1].doorY, "Silver Door", 'L', "silver"));
        doors.add(new Door(anchors[2].doorX, anchors[2].doorY, "Iron Door", 'M', "iron"));

        Set<Long> reserved = new HashSet<>();
        Set<Long> chestForbidden = new HashSet<>();
        for (DoorAnchor a : anchors) {
            reserved.add(pack(a.doorX, a.doorY));
            chestForbidden.add(pack(a.doorX, a.doorY));
            chestForbidden.add(pack(a.nearX, a.nearY));
            chestForbidden.add(pack(a.farX, a.farY));
        }

        // 5. Anchor Silver Guard (Z2 side of Silver Door) and Iron Guard (Z3 side of Iron Door)
        int silverGuardX = anchors[1].farX;
        int silverGuardY = anchors[1].farY;
        int ironGuardX = anchors[2].farX;
        int ironGuardY = anchors[2].farY;
        if (reserved.contains(pack(silverGuardX, silverGuardY)) || reserved.contains(pack(ironGuardX, ironGuardY))
                || (silverGuardX == ironGuardX && silverGuardY == ironGuardY)) {
            return null;
        }
        reserved.add(pack(silverGuardX, silverGuardY));
        reserved.add(pack(ironGuardX, ironGuardY));

        // 6. Pick safe Player Start in Zone 0 (far from Copper Door and clear of Guard coordinates)
        int[][] distFromCopperDoorZ0 = zoneBfs(walls, zones[0], anchors[0].nearX, anchors[0].nearY);
        int[] startPos = pickStartTile(walls, zones[0], zoneTiles[0], distFromCopperDoorZ0,
                silverGuardX, silverGuardY, ironGuardX, ironGuardY, reserved, topoRng);
        if (startPos == null) {
            return null;
        }
        int startX = startPos[0];
        int startY = startPos[1];
        Direction startDir = chooseBestFacingDirection(walls, startX, startY);
        if (startDir == null) {
            return null;
        }
        reserved.add(pack(startX, startY));
        chestForbidden.add(pack(startX, startY));

        // 7. Pick Stairs in Zone 3 (deepest tile from Iron Door, never overlapping Iron Guard)
        int[][] distFromIronDoorZ3 = zoneBfs(walls, zones[3], ironGuardX, ironGuardY);
        int[] stairsPos = pickFurthestTile(zoneTiles[3], distFromIronDoorZ3, reserved, topoRng);
        if (stairsPos == null) {
            return null;
        }
        int stairsX = stairsPos[0];
        int stairsY = stairsPos[1];
        reserved.add(pack(stairsX, stairsY));
        chestForbidden.add(pack(stairsX, stairsY));

        // 8. Place World Chests BEFORE floor items/enemies on strictly non-articulation room/alcove tiles!
        int traversable = countOpenCells(walls);
        int targetChests = computeScaledCount(
                preset.getMinChests(), preset.getMaxChests(), traversable, preset, placeRng);
        boolean[][] chestGrid = new boolean[h][w];
        List<Chest> chests = new ArrayList<>();
        int[] chestZoneTargets = distributeCountsAcrossZones(targetChests, new int[]{1, 1, 1, 0},
                new int[]{2, 2, 2, 1}, placeRng);
        int chestSeq = 1;
        for (int z = 0; z < 4; z++) {
            for (int c = 0; c < chestZoneTargets[z]; c++) {
                int[] pos = pickNonBlockingChestTile(walls, zones[z], zoneTiles[z], chestGrid, reserved, chestForbidden, placeRng);
                if (pos != null) {
                    chestGrid[pos[1]][pos[0]] = true;
                    reserved.add(pack(pos[0], pos[1]));
                    chests.add(new Chest("chest_" + z + "_" + chestSeq, pos[0], pos[1], rewardConfig.rollChestType(chestRng)));
                    chestSeq++;
                }
            }
        }
        // Top up to minimum if any zone couldn't fit an extra chest
        int chestFillPass = 0;
        while (chests.size() < preset.getMinChests() && chestFillPass < 12) {
            int z = chestFillPass % 4;
            int[] pos = pickNonBlockingChestTile(walls, zones[z], zoneTiles[z], chestGrid, reserved, chestForbidden, placeRng);
            if (pos != null) {
                chestGrid[pos[1]][pos[0]] = true;
                reserved.add(pack(pos[0], pos[1]));
                chests.add(new Chest("chest_" + z + "_" + chestSeq, pos[0], pos[1], rewardConfig.rollChestType(chestRng)));
                chestSeq++;
            }
            chestFillPass++;
        }
        if (chests.size() < preset.getMinChests()) {
            return null;
        }

        // Recompute Zone 0 BFS from Start respecting placed chests!
        int[][] distFromStartZ0 = zoneBfsAvoidingChests(walls, chestGrid, zones[0], startX, startY);
        int[][] distFromCopperFarZ1 = zoneBfsAvoidingChests(walls, chestGrid, zones[1], anchors[0].farX, anchors[0].farY);
        int[][] distFromSilverFarZ2 = zoneBfsAvoidingChests(walls, chestGrid, zones[2], anchors[1].farX, anchors[1].farY);

        Item[][] floorItems = new Item[h][w];

        // 9. Place Progression Keys strictly in their pre-door zones: Copper (Z0), Silver (Z1), Iron (Z2)
        int[] copperKeyPos = pickTileWithMinDistance(zoneTiles[0], distFromStartZ0, 4, reserved, placeRng);
        if (copperKeyPos == null) {
            copperKeyPos = pickTileWithMinDistance(zoneTiles[0], distFromStartZ0, 2, reserved, placeRng);
        }
        int[] silverKeyPos = pickTileWithMinDistance(zoneTiles[1], distFromCopperFarZ1, 4, reserved, placeRng);
        if (silverKeyPos == null) {
            silverKeyPos = pickTileWithMinDistance(zoneTiles[1], distFromCopperFarZ1, 1, reserved, placeRng);
        }
        int[] ironKeyPos = pickTileWithMinDistance(zoneTiles[2], distFromSilverFarZ2, 4, reserved, placeRng);
        if (ironKeyPos == null) {
            ironKeyPos = pickTileWithMinDistance(zoneTiles[2], distFromSilverFarZ2, 1, reserved, placeRng);
        }
        if (copperKeyPos == null || silverKeyPos == null || ironKeyPos == null) {
            return null;
        }
        placeItem(floorItems, reserved, copperKeyPos, new KeyItem("Copper Key", 'k', "copper", "Copper Door"));
        placeItem(floorItems, reserved, silverKeyPos, new KeyItem("Silver Key", 'l', "silver", "Silver Door"));
        placeItem(floorItems, reserved, ironKeyPos, new KeyItem("Iron Key", 'm', "iron", "Iron Door"));

        // 10. Guaranteed Early Gear Opportunity in Zone 0 (Iron Sword near start + Leather Armor in Zone 0)
        int[] swordPos = pickTileInDistanceRange(zoneTiles[0], distFromStartZ0, 2, 7, reserved, placeRng);
        if (swordPos == null) {
            swordPos = pickTileWithMinDistance(zoneTiles[0], distFromStartZ0, 1, reserved, placeRng);
        }
        int[] armorPos = pickTileInDistanceRange(zoneTiles[0], distFromStartZ0, 3, 12, reserved, placeRng);
        if (armorPos == null) {
            armorPos = pickTileWithMinDistance(zoneTiles[0], distFromStartZ0, 1, reserved, placeRng);
        }
        if (swordPos == null || armorPos == null) {
            return null;
        }
        placeItem(floorItems, reserved, swordPos, new Weapon("Iron Sword", 'W', 5));
        placeItem(floorItems, reserved, armorPos, new Armor("Leather Armor", 'A', 2));

        // 11. Place Healing Potions & Mana Potions scaled by preset/area
        int targetHpPotions = computeScaledCount(
                preset.getMinHealingPotions(), preset.getMaxHealingPotions(), traversable, preset, placeRng);
        int[] hpZoneTargets = distributeCountsAcrossZones(targetHpPotions, new int[]{1, 1, 1, 0},
                new int[]{2, 2, 2, 1}, placeRng);
        for (int z = 0; z < 4; z++) {
            for (int k = 0; k < hpZoneTargets[z]; k++) {
                int[] pos = pickFreeZoneTile(zoneTiles[z], reserved, placeRng);
                if (pos != null) {
                    placeItem(floorItems, reserved, pos, new Potion("Healing Potion", '!', 10));
                }
            }
        }

        int targetManaPotions = computeScaledCount(
                preset.getMinManaPotions(), preset.getMaxManaPotions(), traversable, preset, placeRng);
        for (int m = 0; m < targetManaPotions; m++) {
            int z = (m == 0) ? 0 : (m == 1 ? 2 : 1);
            int[] pos = pickFreeZoneTile(zoneTiles[z], reserved, placeRng);
            if (pos == null) {
                pos = pickFreeZoneTile(zoneTiles[(z + 1) % 3], reserved, placeRng);
            }
            if (pos != null) {
                placeItem(floorItems, reserved, pos, new ManaPotion(RewardRarity.NORMAL));
            }
        }

        // 12. Optional Risk/Reward Placement (independent riskRng stream, strictly off critical path)
        //     and Enemies: 2 dynamic Guards (Silver & Iron doors) + optional Elite Goblin + scaled Pursuers
        int targetEnemies = computeScaledCount(
                preset.getMinEnemies(), preset.getMaxEnemies(), traversable, preset, placeRng);
        int targetPursuers = Math.max(2, targetEnemies - 2);

        List<Enemy> enemies = new ArrayList<>();
        List<int[]> enemyPositions = new ArrayList<>();
        int enemyNum = 1;

        // Register guards in enemyPositions list first so pursuers and elites keep spacing from guards too
        enemyPositions.add(new int[]{silverGuardX, silverGuardY});
        enemyPositions.add(new int[]{ironGuardX, ironGuardY});

        int safeDist = Math.max(config.getSafeSpawnEnemyDistance(), aiConfig.getDetectionRange() + 1);

        Set<Long> criticalPathTiles = computeCriticalPathTiles(
                walls, chestGrid, doors, startX, startY,
                swordPos, armorPos, copperKeyPos, anchors[0],
                silverKeyPos, anchors[1], ironKeyPos, anchors[2],
                stairsX, stairsY);

        int eliteChestIndex = -1;
        boolean placedElite = false;
        if (riskConfig.isEnableEliteRooms() && chests.size() >= 2) {
            EliteAlcoveChoice eliteChoice = pickOptionalEliteAlcove(
                    walls, zones, chestGrid, chests, reserved, criticalPathTiles,
                    startX, startY, safeDist, anchors, copperKeyPos, silverKeyPos, ironKeyPos,
                    stairsX, stairsY, enemyPositions, riskRng);
            if (eliteChoice != null) {
                eliteChestIndex = eliteChoice.chestIndex();
                int ex = eliteChoice.eliteX();
                int ey = eliteChoice.eliteY();
                int ez = eliteChoice.zoneIndex();
                String eliteId = "goblin_elite_1";
                Chest baseChest = chests.get(eliteChestIndex);
                chests.set(eliteChestIndex, baseChest.withEliteGuard(eliteId));
                reserved.add(pack(ex, ey));
                enemyPositions.add(new int[]{ex, ey});
                enemies.add(Enemy.createEliteGoblin(eliteId, ex, ey, "Elite Goblin", riskConfig));
                placedElite = true;
                markRiskAlcoveZoneLabels(zoneNames, walls, zones[ez], criticalPathTiles,
                        ex, ey, baseChest.getX(), baseChest.getY(), ZONE_LABELS[ez] + " / ELITE ALCOVE [RISK]");
            }
        }

        if (riskConfig.isEnableCursedChests() && chests.size() >= 2) {
            List<Integer> cursedCandidates = new ArrayList<>();
            for (int i = 0; i < chests.size(); i++) {
                if (i != eliteChestIndex) {
                    cursedCandidates.add(i);
                }
            }
            // Preserve at least 1 ordinary (non-risk) chest on every map
            if (cursedCandidates.size() >= 2 || (eliteChestIndex < 0 && cursedCandidates.size() >= 2)) {
                int chosenIdx = cursedCandidates.get(riskRng.nextInt(cursedCandidates.size()));
                CurseSpec spec = riskConfig.rollCurseSpec(riskRng);
                chests.set(chosenIdx, chests.get(chosenIdx).withCurse(spec));
            }
        }

        int remainingPursuers = placedElite ? Math.max(1, targetPursuers - 1) : targetPursuers;

        // Place Pursuers across Z0, Z1, Z2 (and optionally Z3 on LARGE)
        int[] pursuerMinPerZone = placedElite ? new int[]{0, 0, 1, 0} : new int[]{0, 1, 1, 0};
        int[] pursuerMaxPerZone = preset == DungeonSizePreset.LARGE
                ? new int[]{2, 3, 3, 1}
                : (preset == DungeonSizePreset.MEDIUM ? new int[]{2, 2, 2, 0} : new int[]{1, 2, 2, 0});
        int[] pursuerTargets = distributeCountsAcrossZones(remainingPursuers, pursuerMinPerZone, pursuerMaxPerZone, placeRng);

        for (int z = 0; z < 4; z++) {
            for (int p = 0; p < pursuerTargets[z]; p++) {
                int[] pos = pickSafePursuerTile(
                        walls, zoneTiles[z], z, startX, startY, safeDist, reserved, enemyPositions, placeRng);
                if (pos != null) {
                    reserved.add(pack(pos[0], pos[1]));
                    enemyPositions.add(pos);
                    enemies.add(new Enemy("goblin_" + enemyNum, pos[0], pos[1],
                            "Goblin " + enemyNum, 12, 5, 5, 1, PursuerBehavior.INSTANCE));
                    enemyNum++;
                }
            }
        }

        // Top up pursuers in Zones 1 & 2 if Zone 0 was compact and couldn't hold a safe pursuer
        int topUpAttempts = 0;
        while (enemies.size() + 2 < preset.getMinEnemies() && topUpAttempts < 12) {
            int z = 1 + (topUpAttempts % 2);
            int[] pos = pickSafePursuerTile(
                    walls, zoneTiles[z], z, startX, startY, safeDist, reserved, enemyPositions, placeRng);
            if (pos != null) {
                reserved.add(pack(pos[0], pos[1]));
                enemyPositions.add(pos);
                enemies.add(new Enemy("goblin_" + enemyNum, pos[0], pos[1],
                        "Goblin " + enemyNum, 12, 5, 5, 1, PursuerBehavior.INSTANCE));
                enemyNum++;
            }
            topUpAttempts++;
        }

        // Add dynamic stationary Silver Door Guard & Iron Door Guard
        enemies.add(new Enemy("goblin_guard_silver", silverGuardX, silverGuardY,
                "Goblin " + enemyNum, 12, 5, 5, 1, GuardBehavior.INSTANCE));
        enemyNum++;
        enemies.add(new Enemy("goblin_guard_iron", ironGuardX, ironGuardY,
                "Goblin " + enemyNum, 12, 5, 5, 1, GuardBehavior.INSTANCE));

        return DungeonMap.createGenerated(
                w, h, startX, startY, startDir, stairsX, stairsY,
                seed, preset, preset.getLabel() + " " + preset.getDimensionsLabel(),
                false, false, attemptNumber, -1,
                walls, zoneNames, floorItems, doors, enemies, chests
        );
    }

    // =========================================================================
    // Macro 4-Zone Partitioning (3 distinct structural families x orientations)
    // =========================================================================

    private record ZoneBox(int x0, int y0, int x1, int y1) {
        int width() {
            return x1 - x0 + 1;
        }

        int height() {
            return y1 - y0 + 1;
        }

        boolean contains(int x, int y) {
            return x >= x0 && x <= x1 && y >= y0 && y <= y1;
        }
    }

    private record Room(int x0, int y0, int x1, int y1) {
        int centerX() {
            return (x0 + x1) / 2;
        }

        int centerY() {
            return (y0 + y1) / 2;
        }
    }

    private record DoorAnchor(int doorX, int doorY, int nearX, int nearY, int farX, int farY) {}

    private record EliteAlcoveChoice(int chestIndex, int eliteX, int eliteY, int zoneIndex) {}

    private Set<Long> computeCriticalPathTiles(
            boolean[][] walls,
            boolean[][] chestGrid,
            List<Door> doors,
            int startX, int startY,
            int[] swordPos, int[] armorPos,
            int[] copperKeyPos, DoorAnchor copperAnchor,
            int[] silverKeyPos, DoorAnchor silverAnchor,
            int[] ironKeyPos, DoorAnchor ironAnchor,
            int stairsX, int stairsY) {
        Set<Long> tiles = new HashSet<>();
        tiles.add(pack(startX, startY));
        tiles.add(pack(stairsX, stairsY));
        tiles.add(pack(swordPos[0], swordPos[1]));
        tiles.add(pack(armorPos[0], armorPos[1]));
        tiles.add(pack(copperKeyPos[0], copperKeyPos[1]));
        tiles.add(pack(silverKeyPos[0], silverKeyPos[1]));
        tiles.add(pack(ironKeyPos[0], ironKeyPos[1]));
        for (DoorAnchor a : new DoorAnchor[]{copperAnchor, silverAnchor, ironAnchor}) {
            tiles.add(pack(a.doorX, a.doorY));
            tiles.add(pack(a.nearX, a.nearY));
            tiles.add(pack(a.farX, a.farY));
        }

        addShortestPath(tiles, walls, chestGrid, doors, Set.of(), startX, startY, swordPos[0], swordPos[1]);
        addShortestPath(tiles, walls, chestGrid, doors, Set.of(), startX, startY, armorPos[0], armorPos[1]);
        addShortestPath(tiles, walls, chestGrid, doors, Set.of(), startX, startY, copperKeyPos[0], copperKeyPos[1]);
        addShortestPath(tiles, walls, chestGrid, doors, Set.of(), copperKeyPos[0], copperKeyPos[1], copperAnchor.nearX, copperAnchor.nearY);

        Set<String> s1 = Set.of("copper");
        addShortestPath(tiles, walls, chestGrid, doors, s1, copperAnchor.farX, copperAnchor.farY, silverKeyPos[0], silverKeyPos[1]);
        addShortestPath(tiles, walls, chestGrid, doors, s1, silverKeyPos[0], silverKeyPos[1], silverAnchor.nearX, silverAnchor.nearY);

        Set<String> s2 = Set.of("copper", "silver");
        addShortestPath(tiles, walls, chestGrid, doors, s2, silverAnchor.farX, silverAnchor.farY, ironKeyPos[0], ironKeyPos[1]);
        addShortestPath(tiles, walls, chestGrid, doors, s2, ironKeyPos[0], ironKeyPos[1], ironAnchor.nearX, ironAnchor.nearY);

        Set<String> s3 = Set.of("copper", "silver", "iron");
        addShortestPath(tiles, walls, chestGrid, doors, s3, ironAnchor.farX, ironAnchor.farY, stairsX, stairsY);
        return tiles;
    }

    private void addShortestPath(
            Set<Long> out,
            boolean[][] walls,
            boolean[][] chestGrid,
            List<Door> doors,
            Set<String> openDoors,
            int sx, int sy, int tx, int ty) {
        int h = walls.length;
        int w = walls[0].length;
        int[][] parentX = new int[h][w];
        int[][] parentY = new int[h][w];
        boolean[][] vis = new boolean[h][w];
        for (int y = 0; y < h; y++) {
            Arrays.fill(parentX[y], -1);
            Arrays.fill(parentY[y], -1);
        }
        ArrayDeque<int[]> q = new ArrayDeque<>();
        vis[sy][sx] = true;
        q.addLast(new int[]{sx, sy});
        boolean found = (sx == tx && sy == ty);
        while (!q.isEmpty() && !found) {
            int[] cur = q.pollFirst();
            for (int i = 0; i < 4; i++) {
                int nx = cur[0] + DX[i];
                int ny = cur[1] + DY[i];
                if (nx < 0 || nx >= w || ny < 0 || ny >= h || vis[ny][nx] || walls[ny][nx] || chestGrid[ny][nx]) {
                    continue;
                }
                if (isDoorBlocked(doors, openDoors, nx, ny)) {
                    continue;
                }
                vis[ny][nx] = true;
                parentX[ny][nx] = cur[0];
                parentY[ny][nx] = cur[1];
                if (nx == tx && ny == ty) {
                    found = true;
                    break;
                }
                q.addLast(new int[]{nx, ny});
            }
        }
        if (!found) {
            return;
        }
        int cx = tx;
        int cy = ty;
        while (cx >= 0 && cy >= 0) {
            out.add(pack(cx, cy));
            if (cx == sx && cy == sy) {
                break;
            }
            int px = parentX[cy][cx];
            int py = parentY[cy][cx];
            cx = px;
            cy = py;
        }
    }

    private static boolean isDoorBlocked(List<Door> doors, Set<String> openDoors, int x, int y) {
        for (Door d : doors) {
            if (d.getX() == x && d.getY() == y) {
                String kt = d.getRequiredKeyType() == null ? "" : d.getRequiredKeyType().toLowerCase();
                return !openDoors.contains(kt);
            }
        }
        return false;
    }

    private EliteAlcoveChoice pickOptionalEliteAlcove(
            boolean[][] walls,
            ZoneBox[] zones,
            boolean[][] chestGrid,
            List<Chest> chests,
            Set<Long> reserved,
            Set<Long> criticalPathTiles,
            int startX, int startY, int safeDist,
            DoorAnchor[] anchors,
            int[] copperKey, int[] silverKey, int[] ironKey,
            int stairsX, int stairsY,
            List<int[]> existingEnemies,
            Random riskRng) {
        List<EliteAlcoveChoice> preferred = new ArrayList<>();
        List<EliteAlcoveChoice> fallback = new ArrayList<>();

        for (int ci = 0; ci < chests.size(); ci++) {
            Chest c = chests.get(ci);
            int z = findZoneIndex(zones, c.getX(), c.getY());
            if (z < 0) {
                continue;
            }
            for (int d = 0; d < 4; d++) {
                int ex = c.getX() + DX[d];
                int ey = c.getY() + DY[d];
                if (!zones[z].contains(ex, ey) || walls[ey][ex] || chestGrid[ey][ex]) {
                    continue;
                }
                long key = pack(ex, ey);
                if (reserved.contains(key) || criticalPathTiles.contains(key)) {
                    continue;
                }
                int distStart = EnemyPathfinder.manhattan(startX, startY, ex, ey);
                if (distStart < safeDist || (z == 0 && distStart <= aiConfig.getDetectionRange() + 1)) {
                    continue;
                }
                if (EnemyPathfinder.manhattan(ex, ey, stairsX, stairsY) <= 1
                        || EnemyPathfinder.manhattan(ex, ey, copperKey[0], copperKey[1]) <= 1
                        || EnemyPathfinder.manhattan(ex, ey, silverKey[0], silverKey[1]) <= 1
                        || EnemyPathfinder.manhattan(ex, ey, ironKey[0], ironKey[1]) <= 1) {
                    continue;
                }
                boolean nearDoor = false;
                for (DoorAnchor a : anchors) {
                    if (EnemyPathfinder.manhattan(ex, ey, a.doorX, a.doorY) <= 2) {
                        nearDoor = true;
                        break;
                    }
                }
                if (nearDoor) {
                    continue;
                }
                boolean tooCloseToOther = false;
                for (int[] other : existingEnemies) {
                    if (EnemyPathfinder.manhattan(ex, ey, other[0], other[1]) < 2) {
                        tooCloseToOther = true;
                        break;
                    }
                }
                if (tooCloseToOther) {
                    continue;
                }
                // Crucial optionality guarantee: marking (ex, ey) impassable MUST keep the zone 100% connected
                chestGrid[ey][ex] = true;
                boolean staysConnected = isZoneConnectedAvoidingChests(walls, chestGrid, zones[z]);
                chestGrid[ey][ex] = false;
                if (!staysConnected) {
                    continue;
                }

                EliteAlcoveChoice choice = new EliteAlcoveChoice(ci, ex, ey, z);
                if (z == 1 || z == 2) {
                    preferred.add(choice);
                } else {
                    fallback.add(choice);
                }
            }
        }
        List<EliteAlcoveChoice> pool = !preferred.isEmpty() ? preferred : fallback;
        return pool.isEmpty() ? null : pool.get(riskRng.nextInt(pool.size()));
    }

    private static int findZoneIndex(ZoneBox[] zones, int x, int y) {
        for (int z = 0; z < zones.length; z++) {
            if (zones[z].contains(x, y)) {
                return z;
            }
        }
        return -1;
    }

    private static void markRiskAlcoveZoneLabels(
            String[][] zoneNames,
            boolean[][] walls,
            ZoneBox box,
            Set<Long> criticalPathTiles,
            int eliteX, int eliteY, int chestX, int chestY,
            String riskLabel) {
        zoneNames[eliteY][eliteX] = riskLabel;
        zoneNames[chestY][chestX] = riskLabel;
        for (int i = 0; i < 4; i++) {
            int nx = eliteX + DX[i];
            int ny = eliteY + DY[i];
            if (box.contains(nx, ny) && !walls[ny][nx] && !criticalPathTiles.contains(pack(nx, ny))) {
                zoneNames[ny][nx] = riskLabel;
            }
        }
    }

    private ZoneBox[] partitionZones(int w, int h, Random rng) {
        int family = rng.nextInt(3);
        if (family == 0) {
            return partitionStaggeredQuadrants(w, h, rng);
        } else if (family == 1) {
            return partitionThreeWings(w, h, rng);
        } else {
            return partitionHorizontalStaggered(w, h, rng);
        }
    }

    private ZoneBox[] partitionStaggeredQuadrants(int w, int h, Random rng) {
        int minColW = 6;
        int minRowH = 5;
        int vxMin = Math.max(1 + minColW, w / 2 - 2);
        int vxMax = Math.min(w - 2 - minColW, w / 2 + 2);
        if (vxMin > vxMax) {
            return null;
        }
        int vx = randRange(rng, vxMin, vxMax);

        int yMin = Math.max(1 + minRowH, h / 2 - 2);
        int yMax = Math.min(h - 2 - minRowH, h / 2 + 2);
        if (yMin > yMax) {
            return null;
        }
        int ly = randRange(rng, yMin, yMax);
        int ry = randRange(rng, yMin, yMax);

        ZoneBox nw = new ZoneBox(1, 1, vx - 1, ly - 1);
        ZoneBox ne = new ZoneBox(vx + 1, 1, w - 2, ry - 1);
        ZoneBox se = new ZoneBox(vx + 1, ry + 1, w - 2, h - 2);
        ZoneBox sw = new ZoneBox(1, ly + 1, vx - 1, h - 2);

        ZoneBox[] ring = {nw, ne, se, sw};
        int startIdx = rng.nextInt(4);
        boolean clockwise = rng.nextBoolean();
        ZoneBox[] ordered = new ZoneBox[4];
        for (int i = 0; i < 4; i++) {
            int idx = clockwise ? (startIdx + i) % 4 : (startIdx - i + 4) % 4;
            ordered[i] = ring[idx];
        }
        return ordered;
    }

    private ZoneBox[] partitionThreeWings(int w, int h, Random rng) {
        int interiorW = w - 2;
        int minBandW = 6;
        int availW = interiorW - 2; // 2 vertical divider walls
        if (availW < minBandW * 3) {
            return partitionStaggeredQuadrants(w, h, rng);
        }
        int baseW = availW / 3;
        int jitter = Math.min(2, baseW - minBandW);
        int wA = baseW + (jitter > 0 ? randRange(rng, -jitter, jitter) : 0);
        int wB = baseW + (jitter > 0 ? randRange(rng, -jitter, jitter) : 0);
        int wC = availW - wA - wB;
        if (wA < minBandW || wB < minBandW || wC < minBandW) {
            wA = baseW;
            wB = baseW;
            wC = availW - wA - wB;
        }
        int x1 = 1 + wA;
        int x2 = x1 + 1 + wB;

        int minRowH = 5;
        int yMin = Math.max(1 + minRowH, h / 2 - 2);
        int yMax = Math.min(h - 2 - minRowH, h / 2 + 2);
        int ys = randRange(rng, yMin, yMax);

        boolean leftToRight = rng.nextBoolean();
        boolean topDescent = rng.nextBoolean();
        if (leftToRight) {
            ZoneBox bandA = new ZoneBox(1, 1, x1 - 1, h - 2);
            ZoneBox bandB = new ZoneBox(x1 + 1, 1, x2 - 1, h - 2);
            ZoneBox topC = new ZoneBox(x2 + 1, 1, w - 2, ys - 1);
            ZoneBox botC = new ZoneBox(x2 + 1, ys + 1, w - 2, h - 2);
            return topDescent
                    ? new ZoneBox[]{bandA, bandB, botC, topC}
                    : new ZoneBox[]{bandA, bandB, topC, botC};
        } else {
            ZoneBox bandC = new ZoneBox(x2 + 1, 1, w - 2, h - 2);
            ZoneBox bandB = new ZoneBox(x1 + 1, 1, x2 - 1, h - 2);
            ZoneBox topA = new ZoneBox(1, 1, x1 - 1, ys - 1);
            ZoneBox botA = new ZoneBox(1, ys + 1, x1 - 1, h - 2);
            return topDescent
                    ? new ZoneBox[]{bandC, bandB, botA, topA}
                    : new ZoneBox[]{bandC, bandB, topA, botA};
        }
    }

    private ZoneBox[] partitionHorizontalStaggered(int w, int h, Random rng) {
        int minColW = 6;
        int minRowH = 5;
        int hyMin = Math.max(1 + minRowH, h / 2 - 2);
        int hyMax = Math.min(h - 2 - minRowH, h / 2 + 2);
        if (hyMin > hyMax) {
            return null;
        }
        int hy = randRange(rng, hyMin, hyMax);

        int xMin = Math.max(1 + minColW, w / 2 - 3);
        int xMax = Math.min(w - 2 - minColW, w / 2 + 3);
        if (xMin > xMax) {
            return null;
        }
        int tx = randRange(rng, xMin, xMax);
        int bx = randRange(rng, xMin, xMax);

        ZoneBox nw = new ZoneBox(1, 1, tx - 1, hy - 1);
        ZoneBox ne = new ZoneBox(tx + 1, 1, w - 2, hy - 1);
        ZoneBox se = new ZoneBox(bx + 1, hy + 1, w - 2, h - 2);
        ZoneBox sw = new ZoneBox(1, hy + 1, bx - 1, h - 2);

        ZoneBox[] ring = {nw, ne, se, sw};
        int startIdx = rng.nextInt(4);
        boolean clockwise = rng.nextBoolean();
        ZoneBox[] ordered = new ZoneBox[4];
        for (int i = 0; i < 4; i++) {
            int idx = clockwise ? (startIdx + i) % 4 : (startIdx - i + 4) % 4;
            ordered[i] = ring[idx];
        }
        return ordered;
    }

    // =========================================================================
    // Intra-Zone Rooms, Corridors, Side Alcoves, and Pillars
    // =========================================================================

    private List<Room> carveZoneTopology(boolean[][] walls, ZoneBox box, int zoneIdx,
                                         DungeonSizePreset preset, Random rng) {
        List<Room> rooms = new ArrayList<>();
        int area = box.width() * box.height();
        int targetRooms;
        if (zoneIdx == 3) {
            targetRooms = preset == DungeonSizePreset.LARGE ? randRange(rng, 2, 4)
                    : (preset == DungeonSizePreset.MEDIUM ? randRange(rng, 2, 3) : randRange(rng, 1, 2));
        } else {
            int base = Math.max(2, Math.min(6, area / 36 + 1));
            targetRooms = randRange(rng, base, Math.min(7, base + 2));
        }

        int maxRw = Math.min(7, Math.max(3, box.width() - 2));
        int maxRh = Math.min(6, Math.max(3, box.height() - 2));
        int minRw = Math.min(3, maxRw);
        int minRh = Math.min(3, maxRh);

        for (int attempt = 0; attempt < targetRooms * 14 && rooms.size() < targetRooms; attempt++) {
            int rw = randRange(rng, minRw, maxRw);
            int rh = randRange(rng, minRh, maxRh);
            if (rw > box.width() || rh > box.height()) {
                continue;
            }
            int rx0 = randRange(rng, box.x0, box.x1 - rw + 1);
            int ry0 = randRange(rng, box.y0, box.y1 - rh + 1);
            Room candidate = new Room(rx0, ry0, rx0 + rw - 1, ry0 + rh - 1);

            boolean overlaps = false;
            for (Room existing : rooms) {
                if (candidate.x0 <= existing.x1 + 1 && candidate.x1 >= existing.x0 - 1
                        && candidate.y0 <= existing.y1 + 1 && candidate.y1 >= existing.y0 - 1) {
                    overlaps = true;
                    break;
                }
            }
            if (!overlaps) {
                carveRect(walls, candidate.x0, candidate.y0, candidate.x1, candidate.y1);
                rooms.add(candidate);
            }
        }

        // Guarantee at least 1 primary chamber in tight boxes
        if (rooms.isEmpty()) {
            int rw = Math.min(box.width(), Math.max(3, box.width() - 2));
            int rh = Math.min(box.height(), Math.max(3, box.height() - 2));
            int rx0 = box.x0 + (box.width() - rw) / 2;
            int ry0 = box.y0 + (box.height() - rh) / 2;
            Room fallbackRoom = new Room(rx0, ry0, rx0 + rw - 1, ry0 + rh - 1);
            carveRect(walls, fallbackRoom.x0, fallbackRoom.y0, fallbackRoom.x1, fallbackRoom.y1);
            rooms.add(fallbackRoom);
        }

        // Connect rooms via spanning tree of L-corridors strictly inside zone box
        for (int i = 1; i < rooms.size(); i++) {
            Room a = rooms.get(i - 1);
            Room b = rooms.get(i);
            carveLCorridor(walls, box, a.centerX(), a.centerY(), b.centerX(), b.centerY(), rng.nextBoolean());
        }

        // Add 1-2 extra loop corridors on larger zones so exploration isn't strictly linear
        if (rooms.size() >= 3) {
            int extraLoops = preset == DungeonSizePreset.LARGE ? 2 : 1;
            for (int l = 0; l < extraLoops; l++) {
                Room a = rooms.get(rng.nextInt(rooms.size()));
                Room b = rooms.get(rng.nextInt(rooms.size()));
                if (a != b) {
                    carveLCorridor(walls, box, a.centerX(), a.centerY(), b.centerX(), b.centerY(), rng.nextBoolean());
                }
            }
        }

        // Carve 1-2 small side alcoves / recesses for exploration variety
        int alcoves = (preset == DungeonSizePreset.SMALL ? 1 : 2);
        for (int a = 0; a < alcoves; a++) {
            int ax = randRange(rng, box.x0, box.x1);
            int ay = randRange(rng, box.y0, box.y1);
            if (walls[ay][ax]) {
                Room anchor = rooms.get(rng.nextInt(rooms.size()));
                carveLCorridor(walls, box, anchor.centerX(), anchor.centerY(), ax, ay, rng.nextBoolean());
                // Carve 2x2 pocket if it fits inside box
                if (ax + 1 <= box.x1 && ay + 1 <= box.y1) {
                    carveRect(walls, ax, ay, ax + 1, ay + 1);
                }
            }
        }

        // Add occasional interior stone pillars in spacious rooms (>= 5x5) without disconnecting floor
        for (Room r : rooms) {
            if (r.x1 - r.x0 >= 4 && r.y1 - r.y0 >= 4 && rng.nextInt(100) < 55) {
                int px = randRange(rng, r.x0 + 1, r.x1 - 1);
                int py = randRange(rng, r.y0 + 1, r.y1 - 1);
                walls[py][px] = true;
                if (!isZoneFullyConnected(walls, box)) {
                    walls[py][px] = false;
                }
            }
        }

        return rooms;
    }

    private void carveRect(boolean[][] walls, int x0, int y0, int x1, int y1) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                walls[y][x] = false;
            }
        }
    }

    private void carveLCorridor(boolean[][] walls, ZoneBox box, int x0, int y0, int x1, int y1, boolean horizontalFirst) {
        int cx = clamp(x0, box.x0, box.x1);
        int cy = clamp(y0, box.y0, box.y1);
        int tx = clamp(x1, box.x0, box.x1);
        int ty = clamp(y1, box.y0, box.y1);
        walls[cy][cx] = false;
        if (horizontalFirst) {
            while (cx != tx) {
                cx += Integer.compare(tx, cx);
                walls[cy][cx] = false;
            }
            while (cy != ty) {
                cy += Integer.compare(ty, cy);
                walls[cy][cx] = false;
            }
        } else {
            while (cy != ty) {
                cy += Integer.compare(ty, cy);
                walls[cy][cx] = false;
            }
            while (cx != tx) {
                cx += Integer.compare(tx, cx);
                walls[cy][cx] = false;
            }
        }
    }

    private void connectPointToZone(boolean[][] walls, ZoneBox box, int px, int py, Random rng) {
        // Find nearest already-open tile inside box (other than (px, py) itself)
        int bestX = -1;
        int bestY = -1;
        int bestDist = Integer.MAX_VALUE;
        for (int y = box.y0; y <= box.y1; y++) {
            for (int x = box.x0; x <= box.x1; x++) {
                if (!walls[y][x] && (x != px || y != py)) {
                    int d = EnemyPathfinder.manhattan(px, py, x, y);
                    if (d < bestDist) {
                        bestDist = d;
                        bestX = x;
                        bestY = y;
                    }
                }
            }
        }
        if (bestX >= 0) {
            carveLCorridor(walls, box, px, py, bestX, bestY, rng.nextBoolean());
        }
    }

    private DoorAnchor chooseDoorAnchor(ZoneBox from, ZoneBox to, DoorAnchor previous, Random rng) {
        List<DoorAnchor> candidates = new ArrayList<>();

        // Vertical divider: from is immediately left or right of to (gap of 1 wall column)
        if (from.x1 + 2 == to.x0) {
            int doorX = from.x1 + 1;
            int yLo = Math.max(from.y0, to.y0);
            int yHi = Math.min(from.y1, to.y1);
            for (int y = yLo; y <= yHi; y++) {
                candidates.add(new DoorAnchor(doorX, y, doorX - 1, y, doorX + 1, y));
            }
        } else if (to.x1 + 2 == from.x0) {
            int doorX = to.x1 + 1;
            int yLo = Math.max(from.y0, to.y0);
            int yHi = Math.min(from.y1, to.y1);
            for (int y = yLo; y <= yHi; y++) {
                candidates.add(new DoorAnchor(doorX, y, doorX + 1, y, doorX - 1, y));
            }
        }

        // Horizontal divider: from is immediately above or below to (gap of 1 wall row)
        if (from.y1 + 2 == to.y0) {
            int doorY = from.y1 + 1;
            int xLo = Math.max(from.x0, to.x0);
            int xHi = Math.min(from.x1, to.x1);
            for (int x = xLo; x <= xHi; x++) {
                candidates.add(new DoorAnchor(x, doorY, x, doorY - 1, x, doorY + 1));
            }
        } else if (to.y1 + 2 == from.y0) {
            int doorY = to.y1 + 1;
            int xLo = Math.max(from.x0, to.x0);
            int xHi = Math.min(from.x1, to.x1);
            for (int x = xLo; x <= xHi; x++) {
                candidates.add(new DoorAnchor(x, doorY, x, doorY + 1, x, doorY - 1));
            }
        }

        if (candidates.isEmpty()) {
            return null;
        }

        // Filter out candidates whose near tile would collide with previous door's far tile (guard slot!)
        List<DoorAnchor> preferred = new ArrayList<>();
        for (DoorAnchor c : candidates) {
            if (previous == null) {
                preferred.add(c);
            } else if (!(c.nearX == previous.farX && c.nearY == previous.farY)
                    && EnemyPathfinder.manhattan(c.doorX, c.doorY, previous.doorX, previous.doorY) >= 4) {
                preferred.add(c);
            }
        }
        if (!preferred.isEmpty()) {
            return preferred.get(rng.nextInt(preferred.size()));
        }

        // Fallback: any candidate whose near tile doesn't overlap previous far tile
        List<DoorAnchor> nonOverlap = new ArrayList<>();
        for (DoorAnchor c : candidates) {
            if (previous == null || !(c.nearX == previous.farX && c.nearY == previous.farY)) {
                nonOverlap.add(c);
            }
        }
        return nonOverlap.isEmpty() ? null : nonOverlap.get(rng.nextInt(nonOverlap.size()));
    }

    // =========================================================================
    // Tile Selection, Non-Blocking Chests, and Density Scaling
    // =========================================================================

    private int[] pickStartTile(boolean[][] walls, ZoneBox z0, List<int[]> z0Tiles,
                                int[][] distFromCopperDoor,
                                int silverGuardX, int silverGuardY, int ironGuardX, int ironGuardY,
                                Set<Long> reserved, Random rng) {
        List<int[]> farCandidates = new ArrayList<>();
        List<int[]> fallbackCandidates = new ArrayList<>();
        for (int[] t : z0Tiles) {
            if (reserved.contains(pack(t[0], t[1]))) {
                continue;
            }
            if (EnemyPathfinder.manhattan(t[0], t[1], silverGuardX, silverGuardY) <= 3
                    || EnemyPathfinder.manhattan(t[0], t[1], ironGuardX, ironGuardY) <= 3) {
                continue;
            }
            if (chooseBestFacingDirection(walls, t[0], t[1]) == null) {
                continue;
            }
            int d = distFromCopperDoor[t[1]][t[0]];
            if (d < 0) {
                continue;
            }
            fallbackCandidates.add(t);
            if (d >= 4) {
                farCandidates.add(t);
            }
        }
        List<int[]> pool = !farCandidates.isEmpty() ? farCandidates : fallbackCandidates;
        return pool.isEmpty() ? null : pool.get(rng.nextInt(pool.size()));
    }

    private Direction chooseBestFacingDirection(boolean[][] walls, int sx, int sy) {
        Direction best = null;
        int bestRun = 0;
        for (Direction d : Direction.values()) {
            int run = 0;
            int cx = sx + d.getDx();
            int cy = sy + d.getDy();
            while (cy >= 0 && cy < walls.length && cx >= 0 && cx < walls[0].length && !walls[cy][cx] && run < 12) {
                run++;
                cx += d.getDx();
                cy += d.getDy();
            }
            if (run > bestRun) {
                bestRun = run;
                best = d;
            }
        }
        return bestRun > 0 ? best : null;
    }

    private int[] pickFurthestTile(List<int[]> tiles, int[][] dist, Set<Long> reserved, Random rng) {
        int maxD = -1;
        List<int[]> best = new ArrayList<>();
        for (int[] t : tiles) {
            if (reserved.contains(pack(t[0], t[1]))) {
                continue;
            }
            int d = dist[t[1]][t[0]];
            if (d > maxD) {
                maxD = d;
                best.clear();
                best.add(t);
            } else if (d == maxD && d >= 0) {
                best.add(t);
            }
        }
        return best.isEmpty() ? null : best.get(rng.nextInt(best.size()));
    }

    private int[] pickNonBlockingChestTile(
            boolean[][] walls,
            ZoneBox box,
            List<int[]> zoneTiles,
            boolean[][] chestGrid,
            Set<Long> reserved,
            Set<Long> chestForbidden,
            Random rng) {
        List<int[]> shuffled = new ArrayList<>(zoneTiles);
        Collections.shuffle(shuffled, rng);
        for (int[] t : shuffled) {
            int x = t[0];
            int y = t[1];
            long key = pack(x, y);
            if (reserved.contains(key) || chestForbidden.contains(key) || chestGrid[y][x]) {
                continue;
            }
            // Prefer alcove/room corners or edges with at least 1 open non-chest neighbor
            int openNeighbors = 0;
            for (int i = 0; i < 4; i++) {
                int nx = x + DX[i];
                int ny = y + DY[i];
                if (box.contains(nx, ny) && !walls[ny][nx] && !chestGrid[ny][nx]) {
                    openNeighbors++;
                }
            }
            if (openNeighbors == 0) {
                continue;
            }
            // Temporarily mark as chest and verify all remaining non-chest floor tiles in the zone stay 100% connected!
            chestGrid[y][x] = true;
            boolean staysConnected = isZoneConnectedAvoidingChests(walls, chestGrid, box);
            chestGrid[y][x] = false;
            if (staysConnected) {
                return t;
            }
        }
        return null;
    }

    private int[] pickTileWithMinDistance(List<int[]> tiles, int[][] dist, int minDist,
                                          Set<Long> reserved, Random rng) {
        List<int[]> good = new ArrayList<>();
        for (int[] t : tiles) {
            if (reserved.contains(pack(t[0], t[1]))) {
                continue;
            }
            if (dist[t[1]][t[0]] >= minDist) {
                good.add(t);
            }
        }
        return good.isEmpty() ? null : good.get(rng.nextInt(good.size()));
    }

    private int[] pickTileInDistanceRange(List<int[]> tiles, int[][] dist, int minDist, int maxDist,
                                          Set<Long> reserved, Random rng) {
        List<int[]> good = new ArrayList<>();
        for (int[] t : tiles) {
            if (reserved.contains(pack(t[0], t[1]))) {
                continue;
            }
            int d = dist[t[1]][t[0]];
            if (d >= minDist && d <= maxDist) {
                good.add(t);
            }
        }
        return good.isEmpty() ? null : good.get(rng.nextInt(good.size()));
    }

    private int[] pickFreeZoneTile(List<int[]> tiles, Set<Long> reserved, Random rng) {
        List<int[]> free = new ArrayList<>();
        for (int[] t : tiles) {
            if (!reserved.contains(pack(t[0], t[1]))) {
                free.add(t);
            }
        }
        return free.isEmpty() ? null : free.get(rng.nextInt(free.size()));
    }

    private int[] pickSafePursuerTile(
            boolean[][] walls,
            List<int[]> zoneTiles,
            int zoneIdx,
            int startX,
            int startY,
            int safeDist,
            Set<Long> reserved,
            List<int[]> existingEnemies,
            Random rng) {
        List<int[]> wellSpaced = new ArrayList<>();
        List<int[]> acceptable = new ArrayList<>();
        for (int[] t : zoneTiles) {
            if (reserved.contains(pack(t[0], t[1]))) {
                continue;
            }
            int distFromStart = EnemyPathfinder.manhattan(startX, startY, t[0], t[1]);
            if (distFromStart < safeDist) {
                continue;
            }
            // Never allow unobstructed turn-0 LOS detection in Zone 0
            if (zoneIdx == 0 && distFromStart <= aiConfig.getDetectionRange() + 1) {
                continue;
            }
            int minEnemyDist = Integer.MAX_VALUE;
            for (int[] other : existingEnemies) {
                minEnemyDist = Math.min(minEnemyDist, EnemyPathfinder.manhattan(t[0], t[1], other[0], other[1]));
            }
            if (minEnemyDist >= 3) {
                wellSpaced.add(t);
            } else if (minEnemyDist >= 2) {
                acceptable.add(t);
            }
        }
        List<int[]> pool = !wellSpaced.isEmpty() ? wellSpaced : acceptable;
        return pool.isEmpty() ? null : pool.get(rng.nextInt(pool.size()));
    }

    private static void placeItem(Item[][] grid, Set<Long> reserved, int[] pos, Item item) {
        grid[pos[1]][pos[0]] = item;
        reserved.add(pack(pos[0], pos[1]));
    }

    private static int computeScaledCount(int minCount, int maxCount, int traversable,
                                          DungeonSizePreset preset, Random rng) {
        if (minCount >= maxCount) {
            return minCount;
        }
        int totalInterior = (preset.getWidth() - 2) * (preset.getHeight() - 2);
        double ratio = totalInterior > 0 ? (double) traversable / totalInterior : 0.5;
        // Higher traversable ratio biases toward upper half of preset's cap, with seeded variance
        int span = maxCount - minCount;
        int scaled = minCount + (int) Math.round(Math.max(0.0, Math.min(1.0, (ratio - 0.30) / 0.35)) * span);
        int jitter = rng.nextInt(3) - 1; // -1, 0, +1
        return clamp(scaled + jitter, minCount, maxCount);
    }

    private static int[] distributeCountsAcrossZones(int total, int[] mins, int[] maxs, Random rng) {
        int[] counts = Arrays.copyOf(mins, 4);
        int used = 0;
        for (int c : counts) {
            used += c;
        }
        int remaining = Math.max(0, total - used);
        int guard = 0;
        while (remaining > 0 && guard < 64) {
            int z = rng.nextInt(4);
            if (counts[z] < maxs[z]) {
                counts[z]++;
                remaining--;
            }
            guard++;
        }
        return counts;
    }

    // =========================================================================
    // Zone Connectivity & BFS Utilities
    // =========================================================================

    private static boolean isZoneFullyConnected(boolean[][] walls, ZoneBox box) {
        boolean[][] noChests = new boolean[walls.length][walls[0].length];
        return isZoneConnectedAvoidingChests(walls, noChests, box);
    }

    private static boolean isZoneConnectedAvoidingChests(boolean[][] walls, boolean[][] chestGrid, ZoneBox box) {
        int startX = -1;
        int startY = -1;
        int openTotal = 0;
        for (int y = box.y0; y <= box.y1; y++) {
            for (int x = box.x0; x <= box.x1; x++) {
                if (!walls[y][x] && !chestGrid[y][x]) {
                    openTotal++;
                    if (startX < 0) {
                        startX = x;
                        startY = y;
                    }
                }
            }
        }
        if (openTotal == 0) {
            return false;
        }
        int[][] dist = zoneBfsAvoidingChests(walls, chestGrid, box, startX, startY);
        int reached = 0;
        for (int y = box.y0; y <= box.y1; y++) {
            for (int x = box.x0; x <= box.x1; x++) {
                if (!walls[y][x] && !chestGrid[y][x] && dist[y][x] >= 0) {
                    reached++;
                }
            }
        }
        return reached == openTotal;
    }

    private static int[][] zoneBfs(boolean[][] walls, ZoneBox box, int sx, int sy) {
        boolean[][] noChests = new boolean[walls.length][walls[0].length];
        return zoneBfsAvoidingChests(walls, noChests, box, sx, sy);
    }

    private static int[][] zoneBfsAvoidingChests(boolean[][] walls, boolean[][] chestGrid,
                                                 ZoneBox box, int sx, int sy) {
        int h = walls.length;
        int w = walls[0].length;
        int[][] dist = new int[h][w];
        for (int[] row : dist) {
            Arrays.fill(row, -1);
        }
        if (!box.contains(sx, sy) || walls[sy][sx] || chestGrid[sy][sx]) {
            return dist;
        }
        ArrayDeque<int[]> q = new ArrayDeque<>();
        dist[sy][sx] = 0;
        q.addLast(new int[]{sx, sy});
        while (!q.isEmpty()) {
            int[] cur = q.pollFirst();
            int nd = dist[cur[1]][cur[0]] + 1;
            for (int i = 0; i < 4; i++) {
                int nx = cur[0] + DX[i];
                int ny = cur[1] + DY[i];
                if (!box.contains(nx, ny) || dist[ny][nx] >= 0 || walls[ny][nx] || chestGrid[ny][nx]) {
                    continue;
                }
                dist[ny][nx] = nd;
                q.addLast(new int[]{nx, ny});
            }
        }
        return dist;
    }

    private static List<int[]> collectZoneFloorTiles(boolean[][] walls, ZoneBox box) {
        List<int[]> tiles = new ArrayList<>();
        for (int y = box.y0; y <= box.y1; y++) {
            for (int x = box.x0; x <= box.x1; x++) {
                if (!walls[y][x]) {
                    tiles.add(new int[]{x, y});
                }
            }
        }
        return tiles;
    }

    private static String resolveZoneLabel(ZoneBox[] zones, DoorAnchor[] anchors, int x, int y) {
        for (int z = 0; z < 4; z++) {
            if (zones[z].contains(x, y)) {
                return ZONE_LABELS[z];
            }
        }
        for (int i = 0; i < anchors.length; i++) {
            if (anchors[i].doorX == x && anchors[i].doorY == y) {
                return ZONE_LABELS[i + 1];
            }
        }
        return ZONE_LABELS[0];
    }

    private static int countOpenCells(boolean[][] walls) {
        int count = 0;
        for (boolean[] row : walls) {
            for (boolean w : row) {
                if (!w) {
                    count++;
                }
            }
        }
        return count;
    }

    // =========================================================================
    // Validated Playable Fallback (Supports Small 25x19, Medium 35x25, Large 45x31)
    // =========================================================================

    private DungeonMap buildValidatedFallback(
            long seed,
            DungeonSizePreset preset,
            Random chestRng,
            Random riskRng,
            RewardConfig rewardConfig,
            int attemptsUsed) {
        int w = preset.getWidth();
        int h = preset.getHeight();
        boolean[][] walls = new boolean[h][w];
        for (int y = 0; y < h; y++) {
            Arrays.fill(walls[y], true);
        }

        // Canonical 2x2 Quadrant fallback with guaranteed rooms, corridors, doors, guards, keys, gear, and potions
        int vx = w / 2;
        int hy = h / 2;
        ZoneBox z0 = new ZoneBox(1, hy + 1, vx - 1, h - 2);     // SW: Entry Ward
        ZoneBox z1 = new ZoneBox(1, 1, vx - 1, hy - 1);        // NW: Copper Wing
        ZoneBox z2 = new ZoneBox(vx + 1, 1, w - 2, hy - 1);    // NE: Silver Ward
        ZoneBox z3 = new ZoneBox(vx + 1, hy + 1, w - 2, h - 2);// SE: Descent Chamber
        ZoneBox[] zones = {z0, z1, z2, z3};

        // Carve generous interior halls with architectural wall recesses in each quadrant
        for (ZoneBox z : zones) {
            carveRect(walls, z.x0 + 1, z.y0 + 1, z.x1 - 1, z.y1 - 1);
            // Connect to divider boundaries at midpoints
            carveRect(walls, z.x0, z.y0 + 1, z.x1, z.y1 - 1);
            carveRect(walls, z.x0 + 1, z.y0, z.x1 - 1, z.y1);
        }

        // 3 framed single-tile doors
        int copperX = (z0.x0 + z0.x1) / 2;
        int copperY = hy;
        int silverX = vx;
        int silverY = (z1.y0 + z1.y1) / 2;
        int ironX = (z2.x0 + z2.x1) / 2;
        int ironY = hy;

        walls[copperY][copperX] = false;
        walls[silverY][silverX] = false;
        walls[ironY][ironX] = false;

        DoorAnchor[] anchors = {
                new DoorAnchor(copperX, copperY, copperX, copperY + 1, copperX, copperY - 1),
                new DoorAnchor(silverX, silverY, silverX - 1, silverY, silverX + 1, silverY),
                new DoorAnchor(ironX, ironY, ironX, ironY - 1, ironX, ironY + 1)
        };
        String[][] zoneNames = new String[h][w];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                zoneNames[y][x] = resolveZoneLabel(zones, anchors, x, y);
            }
        }

        int startX = z0.x0 + 1;
        int startY = z0.y1 - 1;
        Direction startDir = Direction.EAST;
        int stairsX = z3.x1 - 1;
        int stairsY = z3.y1 - 1;

        List<Door> doors = new ArrayList<>();
        doors.add(new Door(copperX, copperY, "Copper Door", 'K', "copper"));
        doors.add(new Door(silverX, silverY, "Silver Door", 'L', "silver"));
        doors.add(new Door(ironX, ironY, "Iron Door", 'M', "iron"));

        Item[][] floorItems = new Item[h][w];
        // Zone 0: Sword, Armor, Copper Key, Healing Potion, Mana Potion
        floorItems[startY][startX + 2] = new Weapon("Iron Sword", 'W', 5);
        floorItems[startY - 2][startX + 1] = new Armor("Leather Armor", 'A', 2);
        floorItems[z0.y0 + 1][z0.x1 - 1] = new KeyItem("Copper Key", 'k', "copper", "Copper Door");
        floorItems[startY - 1][startX + 3] = new Potion("Healing Potion", '!', 10);
        floorItems[z0.y1 - 1][z0.x1 - 2] = new ManaPotion(RewardRarity.NORMAL);

        // Zone 1: Silver Key, Healing Potion
        floorItems[z1.y0 + 1][z1.x0 + 1] = new KeyItem("Silver Key", 'l', "silver", "Silver Door");
        floorItems[z1.y1 - 1][z1.x0 + 1] = new Potion("Healing Potion", '!', 10);

        // Zone 2: Iron Key, Healing Potion, Mana Potion (if preset allows >= 2)
        floorItems[z2.y0 + 1][z2.x1 - 1] = new KeyItem("Iron Key", 'm', "iron", "Iron Door");
        floorItems[z2.y1 - 1][z2.x1 - 1] = new Potion("Healing Potion", '!', 10);
        if (preset.getMinManaPotions() >= 2) {
            floorItems[z2.y0 + 2][z2.x1 - 2] = new ManaPotion("Mana Potion", '?', 8);
        }

        // Extra healing potions for Medium / Large
        if (preset.getMinHealingPotions() >= 4) {
            floorItems[z1.y0 + 2][z1.x1 - 2] = new Potion("Healing Potion", '!', 10);
        }
        if (preset.getMinHealingPotions() >= 5) {
            floorItems[z3.y1 - 1][z3.x0 + 1] = new Potion("Healing Potion", '!', 10);
        }

        // Dynamic Guards anchored to Silver and Iron doors + optional Elite Goblin + scaled Pursuers
        List<Enemy> enemies = new ArrayList<>();
        int eNum = 1;
        enemies.add(new Enemy("goblin_" + eNum, z1.x0 + 2, z1.y0 + 2,
                "Goblin " + eNum, 12, 5, 5, 1, PursuerBehavior.INSTANCE));
        eNum++;
        int eliteX = z2.x0 + 1;
        int eliteY = z2.y1 - 2;
        boolean fallbackHasElite = riskConfig.isEnableEliteRooms();
        if (fallbackHasElite) {
            enemies.add(Enemy.createEliteGoblin("goblin_elite_1", eliteX, eliteY, "Elite Goblin", riskConfig));
            zoneNames[eliteY][eliteX] = "SILVER WARD / ELITE ALCOVE [RISK]";
            zoneNames[z2.y1 - 1][z2.x0 + 1] = "SILVER WARD / ELITE ALCOVE [RISK]";
        } else {
            enemies.add(new Enemy("goblin_" + eNum, z2.x1 - 2, z2.y0 + 1,
                    "Goblin " + eNum, 12, 5, 5, 1, PursuerBehavior.INSTANCE));
            eNum++;
        }
        if (preset.getMinEnemies() >= 6) {
            enemies.add(new Enemy("goblin_" + eNum, z0.x1 - 1, z0.y1 - 2,
                    "Goblin " + eNum, 12, 5, 5, 1, PursuerBehavior.INSTANCE));
            eNum++;
            enemies.add(new Enemy("goblin_" + eNum, z1.x1 - 2, z1.y1 - 2,
                    "Goblin " + eNum, 12, 5, 5, 1, PursuerBehavior.INSTANCE));
            eNum++;
        }
        if (preset.getMinEnemies() >= 8) {
            enemies.add(new Enemy("goblin_" + eNum, z2.x1 - 3, z2.y1 - 2,
                    "Goblin " + eNum, 12, 5, 5, 1, PursuerBehavior.INSTANCE));
            eNum++;
            enemies.add(new Enemy("goblin_" + eNum, z3.x1 - 2, z3.y0 + 2,
                    "Goblin " + eNum, 12, 5, 5, 1, PursuerBehavior.INSTANCE));
            eNum++;
        }
        enemies.add(new Enemy("goblin_guard_silver", silverX + 1, silverY,
                "Goblin " + eNum, 12, 5, 5, 1, GuardBehavior.INSTANCE));
        eNum++;
        enemies.add(new Enemy("goblin_guard_iron", ironX, ironY + 1,
                "Goblin " + eNum, 12, 5, 5, 1, GuardBehavior.INSTANCE));

        // Non-blocking world chests placed in open quadrant corners (1 ordinary + 1 optional cursed + 1 optional elite)
        List<Chest> chests = new ArrayList<>();
        chests.add(new Chest("chest_fb_1", z0.x0 + 1, z0.y0 + 1, rewardConfig.rollChestType(chestRng)));
        Chest fb2 = new Chest("chest_fb_2", z1.x1 - 1, z1.y0 + 1, rewardConfig.rollChestType(chestRng));
        chests.add(riskConfig.isEnableCursedChests() ? fb2.withCurse(riskConfig.rollCurseSpec(riskRng)) : fb2);
        Chest fb3 = new Chest("chest_fb_3", z2.x0 + 1, z2.y1 - 1, rewardConfig.rollChestType(chestRng));
        chests.add(fallbackHasElite ? fb3.withEliteGuard("goblin_elite_1") : fb3);
        if (preset.getMinChests() >= 4) {
            chests.add(new Chest("chest_fb_4", z3.x0 + 1, z3.y0 + 1, rewardConfig.rollChestType(chestRng)));
        }
        if (preset.getMinChests() >= 5) {
            chests.add(new Chest("chest_fb_5", z3.x1 - 1, z3.y0 + 1, rewardConfig.rollChestType(chestRng)));
        }

        return DungeonMap.createGenerated(
                w, h, startX, startY, startDir, stairsX, stairsY,
                seed, preset, preset.getLabel() + " " + preset.getDimensionsLabel(),
                false, true, attemptsUsed, -1,
                walls, zoneNames, floorItems, doors, enemies, chests
        );
    }

    private static int randRange(Random rng, int min, int max) {
        if (max <= min) {
            return min;
        }
        return min + rng.nextInt(max - min + 1);
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static long pack(int x, int y) {
        return (((long) x) << 32) | (y & 0xFFFFFFFFL);
    }
}

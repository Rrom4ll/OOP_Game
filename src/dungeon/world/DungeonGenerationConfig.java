package dungeon.world;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/**
 * Centralized immutable configuration for procedural dungeon layout and size generation.
 *
 * NOTE: All bounds, size preset weights, retry limits, and spawn buffer radii in {@link #DEFAULT}
 * are provisional Phase 5 defaults, NOT final user-locked balance numbers.
 */
public final class DungeonGenerationConfig {
    public static final int DEFAULT_MAX_RETRIES = 24;
    public static final int DEFAULT_SAFE_SPAWN_ENEMY_DISTANCE = 5;
    public static final int MIN_ALLOWED_WIDTH = 21;
    public static final int MAX_ALLOWED_WIDTH = 55;
    public static final int MIN_ALLOWED_HEIGHT = 17;
    public static final int MAX_ALLOWED_HEIGHT = 41;

    public static final DungeonGenerationConfig DEFAULT = new DungeonGenerationConfig(
            defaultSizeWeights(),
            null,
            DEFAULT_MAX_RETRIES,
            DEFAULT_SAFE_SPAWN_ENEMY_DISTANCE
    );

    private final Map<DungeonSizePreset, Integer> sizeWeights;
    private final int totalSizeWeight;
    private final DungeonSizePreset forcedSizePreset;
    private final int maxRetries;
    private final int safeSpawnEnemyDistance;

    public DungeonGenerationConfig(
            Map<DungeonSizePreset, Integer> sizeWeights,
            DungeonSizePreset forcedSizePreset,
            int maxRetries,
            int safeSpawnEnemyDistance) {
        if (maxRetries < 0) {
            throw new IllegalArgumentException("maxRetries must be >= 0");
        }
        if (safeSpawnEnemyDistance < 3) {
            throw new IllegalArgumentException("safeSpawnEnemyDistance must be >= 3");
        }
        EnumMap<DungeonSizePreset, Integer> weights = new EnumMap<>(DungeonSizePreset.class);
        int total = 0;
        for (DungeonSizePreset preset : DungeonSizePreset.values()) {
            int w = sizeWeights != null && sizeWeights.containsKey(preset)
                    ? Math.max(0, sizeWeights.get(preset))
                    : preset.getDefaultWeight();
            weights.put(preset, w);
            total += w;
        }
        if (forcedSizePreset == null && total <= 0) {
            throw new IllegalArgumentException("Total size preset weight must be positive when no forced preset is set.");
        }
        this.sizeWeights = Collections.unmodifiableMap(weights);
        this.totalSizeWeight = total;
        this.forcedSizePreset = forcedSizePreset;
        this.maxRetries = maxRetries;
        this.safeSpawnEnemyDistance = safeSpawnEnemyDistance;
    }

    public static Map<DungeonSizePreset, Integer> defaultSizeWeights() {
        EnumMap<DungeonSizePreset, Integer> weights = new EnumMap<>(DungeonSizePreset.class);
        for (DungeonSizePreset preset : DungeonSizePreset.values()) {
            weights.put(preset, preset.getDefaultWeight());
        }
        return Collections.unmodifiableMap(weights);
    }

    public static DungeonGenerationConfig forSizePreset(DungeonSizePreset preset) {
        if (preset == null) {
            return DEFAULT;
        }
        return new DungeonGenerationConfig(defaultSizeWeights(), preset, DEFAULT_MAX_RETRIES, DEFAULT_SAFE_SPAWN_ENEMY_DISTANCE);
    }

    public DungeonGenerationConfig withMaxRetries(int retries) {
        return new DungeonGenerationConfig(this.sizeWeights, this.forcedSizePreset, retries, this.safeSpawnEnemyDistance);
    }

    public DungeonGenerationConfig withForcedSizePreset(DungeonSizePreset preset) {
        return new DungeonGenerationConfig(this.sizeWeights, preset, this.maxRetries, this.safeSpawnEnemyDistance);
    }

    public Map<DungeonSizePreset, Integer> getSizeWeights() {
        return sizeWeights;
    }

    public int getSizeWeight(DungeonSizePreset preset) {
        return preset == null ? 0 : sizeWeights.getOrDefault(preset, 0);
    }

    public DungeonSizePreset getForcedSizePreset() {
        return forcedSizePreset;
    }

    public int getMaxRetries() {
        return maxRetries;
    }

    public int getSafeSpawnEnemyDistance() {
        return safeSpawnEnemyDistance;
    }

    public DungeonSizePreset rollSizePreset(Random rng) {
        if (forcedSizePreset != null) {
            return forcedSizePreset;
        }
        if (rng == null) {
            throw new IllegalArgumentException("rng must not be null");
        }
        int roll = rng.nextInt(totalSizeWeight);
        int cumulative = 0;
        for (DungeonSizePreset preset : DungeonSizePreset.values()) {
            cumulative += sizeWeights.getOrDefault(preset, 0);
            if (roll < cumulative) {
                return preset;
            }
        }
        return DungeonSizePreset.MEDIUM;
    }
}

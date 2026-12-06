package dungeon.world;

import dungeon.reward.RewardConfig;

/**
 * Factory interface for producing a fresh independent {@link DungeonMap} for a run.
 * Separates map construction strategy (procedural random generation, explicit fixed-map
 * regression fixture, or isolated test scenario snapshots) from {@link Game}.
 */
@FunctionalInterface
public interface DungeonMapFactory {
    DungeonMap createMap(long seed, RewardConfig rewardConfig);
}

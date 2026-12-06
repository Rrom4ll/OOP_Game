import dungeon.enemy.EnemyAiConfig;
import dungeon.game.Game;
import dungeon.reward.RewardConfig;
import dungeon.skill.SkillCatalog;
import dungeon.skill.SkillRegistry;
import dungeon.world.DungeonGenerationConfig;
import dungeon.world.DungeonMap;
import dungeon.world.ProceduralDungeonGenerator;

import java.util.List;

/** Focused Surge regressions use an explicit one-skill registry; production pools are tested separately. */
public final class TestFixtures {
    public static final SkillRegistry SURGE = new SkillRegistry(List.of(SkillCatalog.SURGE), List.of());
    public static Game surgeFixture() { return surgeFixture(1L); }
    public static Game surgeFixture(long seed) { return surgeFixture(seed, RewardConfig.DEFAULT); }
    public static Game surgeFixture(long seed, RewardConfig config) { return Game.createFixedMapFixture(seed, config, SURGE); }
    public static Game surgeFixture(long seed, RewardConfig config, SkillRegistry registry) { return Game.createFixedMapFixture(seed, config, registry); }
    public static Game surgeFixture(long seed, RewardConfig config, SkillRegistry registry, EnemyAiConfig ai) { return Game.createFixedMapFixture(seed, config, registry, ai); }
    public static Game layoutFixture(long seed, DungeonGenerationConfig config, boolean replay) {
        DungeonMap m = new ProceduralDungeonGenerator(config).createMap(seed,RewardConfig.DEFAULT);
        return Game.createTestScenario(seed,m,m.getStartX(),m.getStartY(),m.getStartDirection(),RewardConfig.DEFAULT,SURGE,EnemyAiConfig.DEFAULT);
    }
}

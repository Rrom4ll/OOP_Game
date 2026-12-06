package dungeon.enemy;

import dungeon.game.Player;
import dungeon.world.DungeonMap;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Authoritative deterministic enemy-phase scheduler.
 * Iterates living enemies in stable map order, guaranteeing:
 * - Dead enemies never act or strike.
 * - Each enemy acts and strikes at most once per world turn.
 * - Enemy phase halts cleanly if the player falls to 0 HP.
 */
public final class EnemyTurnScheduler {
    private final EnemyAiConfig config;

    public EnemyTurnScheduler() {
        this(EnemyAiConfig.DEFAULT);
    }

    public EnemyTurnScheduler(EnemyAiConfig config) {
        this.config = config != null ? config : EnemyAiConfig.DEFAULT;
    }

    public EnemyAiConfig getConfig() {
        return config;
    }

    public List<EnemyTurnEvent> runEnemyPhase(DungeonMap map, Player player, int worldTurn, Enemy provokedEnemy) {
        if (map == null || player == null || !player.isAlive()) {
            return Collections.emptyList();
        }
        EnemyTurnContext context = new EnemyTurnContext(map, player, config, worldTurn, provokedEnemy);
        List<EnemyTurnEvent> events = new ArrayList<>();
        for (Enemy enemy : map.getEnemies()) {
            if (!player.isAlive()) {
                break;
            }
            if (!enemy.isAlive()) {
                continue;
            }
            if (enemy.getLastActedWorldTurn() == worldTurn) {
                continue;
            }
            enemy.setLastActedWorldTurn(worldTurn);
            EnemyTurnEvent event = enemy.getBehavior().takeTurn(enemy, context);
            if (event != null) {
                events.add(event);
            }
        }
        return Collections.unmodifiableList(events);
    }
}

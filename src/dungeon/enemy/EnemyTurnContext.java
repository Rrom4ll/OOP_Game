package dungeon.enemy;

import dungeon.game.Player;
import dungeon.world.DungeonMap;

/**
 * Per-phase execution context supplied by {@link EnemyTurnScheduler} to {@link EnemyBehavior}.
 * Centralizes authoritative combat damage calculation, LOS/leash queries, and validated map movement.
 */
public final class EnemyTurnContext {
    private final DungeonMap map;
    private final Player player;
    private final EnemyAiConfig config;
    private final int worldTurn;
    private final Enemy provokedEnemy;
    private final boolean floorHunting;

    public EnemyTurnContext(DungeonMap map, Player player, EnemyAiConfig config, int worldTurn, Enemy provokedEnemy) {
        this(map, player, config, worldTurn, provokedEnemy, false);
    }

    public EnemyTurnContext(DungeonMap map, Player player, EnemyAiConfig config, int worldTurn,
                            Enemy provokedEnemy, boolean floorHunting) {
        this.map = map;
        this.floorHunting = floorHunting;
        this.player = player;
        this.config = config != null ? config : EnemyAiConfig.DEFAULT;
        this.worldTurn = worldTurn;
        this.provokedEnemy = provokedEnemy;
    }

    public DungeonMap getMap() {
        return map;
    }

    public Player getPlayer() {
        return player;
    }

    public EnemyAiConfig getConfig() {
        return config;
    }

    public int getWorldTurn() {
        return worldTurn;
    }

    public boolean isProvoked(Enemy enemy) {
        return enemy != null && enemy == provokedEnemy;
    }

    public boolean isHunting(Enemy enemy) {
        return floorHunting && enemy != map.getBoss();
    }

    public int chaseLeash(Enemy enemy) {
        return isHunting(enemy) ? map.getWidth() + map.getHeight() : config.getLeashRadius();
    }

    public int distanceToPlayer(Enemy enemy) {
        return EnemyPathfinder.manhattan(enemy.getX(), enemy.getY(), player.getX(), player.getY());
    }

    public boolean isAdjacentToPlayer(Enemy enemy) {
        return distanceToPlayer(enemy) == 1;
    }

    public boolean isPlayerWithinHomeZone(Enemy enemy) {
        return EnemyPathfinder.manhattan(player.getX(), player.getY(), enemy.getHomeX(), enemy.getHomeY())
                <= chaseLeash(enemy);
    }

    public boolean isTileWithinHomeZone(Enemy enemy, int x, int y) {
        return EnemyPathfinder.manhattan(x, y, enemy.getHomeX(), enemy.getHomeY())
                <= chaseLeash(enemy);
    }

    public boolean hasLineOfSightToPlayer(Enemy enemy) {
        return EnemyPathfinder.hasLineOfSight(map, enemy.getX(), enemy.getY(), player.getX(), player.getY());
    }

    public boolean canDetectPlayer(Enemy enemy) {
        if (!player.isAlive()) {
            return false;
        }
        int dist = distanceToPlayer(enemy);
        if (dist > config.getDetectionRange()) {
            return false;
        }
        return hasLineOfSightToPlayer(enemy);
    }

    /**
     * Authoritative single melee strike from {@code enemy} onto {@code player}.
     * Bark Sentinel strikes use reduced defense. Dead entities never act or take strikes.
     */
    public EnemyTurnEvent resolveStrike(Enemy enemy, boolean newlyAlerted) {
        if (!enemy.isAlive() || !player.isAlive() || !isAdjacentToPlayer(enemy)) {
            return null;
        }
        int actualDamage = enemy.getBehavior() == RoleBehavior.BARK_SENTINEL
                ? player.receiveHeavyStrike(enemy.getAttack()) : player.receiveStrike(enemy.getAttack());
        boolean defeated = !player.isAlive();
        enemy.resetWindup();
        enemy.setIntent(EnemyIntent.ALERT);
        return new EnemyTurnEvent(
                enemy.getId(),
                enemy.getName(),
                EnemyTurnEvent.Kind.STRUCK_PLAYER,
                enemy.getX(),
                enemy.getY(),
                enemy.getX(),
                enemy.getY(),
                actualDamage,
                player.getHp(),
                defeated,
                enemy.getHp(),
                enemy.getMaxHp(),
                enemy.getIntent(),
                newlyAlerted
        );
    }

    public EnemyTurnEvent resolveRangedStrike(Enemy e) {
        if (!e.isAlive() || !player.isAlive() || !isPlayerWithinHomeZone(e)
                || distanceToPlayer(e) > config.getDetectionRange() || !hasLineOfSightToPlayer(e)) return null;
        int damage = player.receiveStrike(e.getAttack());
        e.resetWindup(); e.setIntent(EnemyIntent.ALERT);
        return new EnemyTurnEvent(e.getId(), e.getName(), EnemyTurnEvent.Kind.STRUCK_PLAYER,
                e.getX(), e.getY(), e.getX(), e.getY(), damage, player.getHp(), !player.isAlive(),
                e.getHp(), e.getMaxHp(), e.getIntent(), false);
    }
}

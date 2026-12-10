package dungeon.world;

import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyBehavior;
import dungeon.enemy.EnemyIntent;
import dungeon.enemy.EnemyPathfinder;
import dungeon.enemy.EnemyTurnContext;
import dungeon.enemy.EnemyTurnEvent;
import dungeon.game.Player;

/** Stationary grove boss. Visible floor marks are also the authoritative impact tiles. */
public final class TreantArena {
    public static final int FLOOR = 15;
    static final String BOSS_ID = "hollow_treant";
    private static final int SWEEP_DAMAGE = 22;
    private static final int SLAM_BONUS = 5;
    private static final int ENRAGED_BONUS = 4;

    private enum Attack { SWEEP, SLAM }

    private Attack attack;
    private int targetX;
    private int targetY;
    private int warningTurns;
    private int recoveryTurns;
    private int counterTurns;
    private boolean sweepHitPlayer;
    private boolean horizontal = true;
    private boolean returnSweep;
    private boolean slamNext;
    private boolean exposed;

    static DungeonMap create(long seed, FloorPlan plan) {
        Enemy boss = new Enemy(BOSS_ID, 8, 5, "Hollow Treant", 100, SWEEP_DAMAGE, 48, 2, Behavior.INSTANCE);
        return DungeonMap.createBossArena(seed, "THE HOLLOW HEART", boss, plan, new TreantArena());
    }

    public boolean isWarningTile(int x, int y) {
        if (attack == null) return false;
        if (attack == Attack.SLAM) return EnemyPathfinder.manhattan(x, y, targetX, targetY) <= 1;
        return horizontal ? y == targetY : x == targetX;
    }

    public int getBarkProtection() {
        return exposed || counterTurns > 0 ? 0 : 8;
    }

    public int takeBarkProtectionForHit() {
        int protection = getBarkProtection();
        counterTurns = 0;
        return protection;
    }

    public boolean isBarkOpen() {
        return exposed;
    }

    public boolean isEnraged(Enemy boss) {
        return 3 * boss.getHp() <= boss.getMaxHp();
    }

    public String getStatus() {
        if (attack == Attack.SLAM) return "ROOT SLAM IN " + warningTurns;
        if (attack == Attack.SWEEP) return (returnSweep ? "SECOND SWEEP IN " : "ROOT SWEEP IN ") + warningTurns;
        if (exposed) return "BARK OPEN  " + recoveryTurns;
        return counterTurns > 0 ? "COUNTER HIT  " + counterTurns : null;
    }

    public void onBossDefeated() {
        attack = null;
        recoveryTurns = 0;
        counterTurns = 0;
        exposed = false;
    }

    private EnemyTurnEvent takeTurn(Enemy boss, EnemyTurnContext context) {
        Player player = context.getPlayer();
        if (counterTurns > 0) counterTurns--;
        if (attack != null) {
            if (--warningTurns > 0) return null;
            return impact(boss, player, context.getMap());
        }
        if (recoveryTurns > 0) {
            recoveryTurns--;
            if (recoveryTurns == 0) exposed = false;
            return null;
        }
        if (!slamNext) sweepHitPlayer = false;
        begin(boss, player, slamNext ? Attack.SLAM : Attack.SWEEP);
        return event(boss, player, EnemyTurnEvent.Kind.TREANT_WARN, 0);
    }

    private void begin(Enemy boss, Player player, Attack next) {
        attack = next;
        targetX = player.getX();
        targetY = player.getY();
        warningTurns = next == Attack.SLAM ? 3 : 2;
        boss.setIntent(EnemyIntent.WINDUP);
        boss.incrementWindup();
    }

    private EnemyTurnEvent impact(Enemy boss, Player player, DungeonMap map) {
        boolean slam = attack == Attack.SLAM;
        boolean enraged = isEnraged(boss);
        int attackPower = boss.getAttack() + (slam ? SLAM_BONUS : 0) + (enraged ? ENRAGED_BONUS : 0);
        int damage = 0;
        if (isWarningTile(player.getX(), player.getY())) {
            damage = slam ? player.receiveHeavyStrike(attackPower) : player.receiveStrike(attackPower);
            if (!slam) sweepHitPlayer = true;
        }
        EnemyTurnEvent result = event(boss, player, slam ? EnemyTurnEvent.Kind.TREANT_SLAM : EnemyTurnEvent.Kind.TREANT_SWEEP, damage);
        attack = null;
        boss.resetWindup();
        if (!slam && enraged && !returnSweep && player.isAlive()) {
            returnSweep = true;
            horizontal = !horizontal;
            begin(boss, player, Attack.SWEEP);
        } else {
            if (!slam) horizontal = !horizontal;
            returnSweep = false;
            slamNext = !slam;
            exposed = slam && hitsTrunk(map);
            if (!slam && !sweepHitPlayer) counterTurns = 2;
            recoveryTurns = exposed ? 4 : 1;
            boss.setIntent(EnemyIntent.ALERT);
        }
        return result;
    }

    private boolean hitsTrunk(DungeonMap map) {
        for (Direction direction : Direction.values()) {
            if (map.isGroveTrunk(targetX + direction.getDx(), targetY + direction.getDy())) return true;
        }
        return false;
    }

    private static EnemyTurnEvent event(Enemy boss, Player player, EnemyTurnEvent.Kind kind, int damage) {
        return new EnemyTurnEvent(boss.getId(), boss.getName(), kind, boss.getX(), boss.getY(), boss.getX(), boss.getY(),
                damage, player.getHp(), !player.isAlive(), boss.getHp(), boss.getMaxHp(), boss.getIntent(), false);
    }

    private enum Behavior implements EnemyBehavior {
        INSTANCE;
        public String getRoleName() { return "Treant"; }
        public boolean isStationary() { return false; }
        public EnemyTurnEvent takeTurn(Enemy boss, EnemyTurnContext context) {
            return context.getMap().getTreantArena().takeTurn(boss, context);
        }
    }
}

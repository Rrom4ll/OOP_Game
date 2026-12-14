package dungeon.enemy;

import dungeon.reward.RiskRewardConfig;

import java.util.Locale;

/**
 * Dungeon enemy with stable identity independent of current coordinates, immutable original spawn
 * home coordinates, pluggable stateless {@link EnemyBehavior}, and per-enemy AI tracking state.
 */
public class Enemy {
    private static final int NEVER_MOVED_TURN = -10000;

    private final String id;
    private final int homeX;
    private final int homeY;
    private int x;
    private int y;
    private final String name;
    private final int maxHp;
    private int hp;
    private final int attack;
    private final int expReward;
    private final int wpReward;
    private final EnemyBehavior behavior;
    private final boolean elite;
    private boolean rewardGranted;

    // Per-enemy mutable AI state (never shared inside strategy instances)
    private EnemyIntent intent;
    private boolean engaged;
    private boolean alerted;
    private boolean hasLastSeen;
    private int lastSeenX;
    private int lastSeenY;
    private int lastMoveWorldTurn;
    private int windupProgress;
    private int lastActedWorldTurn;
    private int rootThroughTurn = -1;
    private int aimedX = -1, aimedY = -1;
    void aimAt(int x, int y) { aimedX = x; aimedY = y; }
    public int getAimedX() { return aimedX; }
    public int getAimedY() { return aimedY; }
    private int ammoBurnThrough = -1;
    private int ammoPoisonThrough = -1;
    private int lastAmmoBurnApplied = -1;
    private int lastAmmoPoisonApplied = -1;

    public void applyAmmoBurn(int turn) {
        burn(turn, 2);
    }

    public void applyAmmoPoison(int turn) {
        poison(turn, 3);
    }

    // Refresh expiry without skipping damage already due this turn.
    public void burn(int turn, int duration) {
        if (ammoBurnThrough < turn) lastAmmoBurnApplied = turn;
        ammoBurnThrough = Math.max(ammoBurnThrough, turn + duration);
    }

    public void poison(int turn, int duration) {
        if (ammoPoisonThrough < turn) lastAmmoPoisonApplied = turn;
        ammoPoisonThrough = Math.max(ammoPoisonThrough, turn + duration);
    }

    public int burnLeft(int turn) { return Math.max(0, ammoBurnThrough - turn); }
    public int poisonLeft(int turn) { return Math.max(0, ammoPoisonThrough - turn); }
    public String statusSuffix(int turn) {
        int fire = burnLeft(turn), toxin = poisonLeft(turn);
        return (fire > 0 ? "  Burn " + fire : "") + (toxin > 0 ? "  Poison " + toxin : "")
                + (rootThroughTurn > turn ? "  Root " + (rootThroughTurn - turn) : "");
    }

    public void extinguish() { ammoBurnThrough = -1; }

    public int ammoStatusDamage(int turn) {
        int burn = turn > lastAmmoBurnApplied && turn <= ammoBurnThrough ? 1 : 0;
        int poison = turn > lastAmmoPoisonApplied && turn <= ammoPoisonThrough ? 1 : 0;
        return burn + poison;
    }

    public void rootUntil(int turn) { rootThroughTurn = Math.max(rootThroughTurn, turn); }
    public boolean isRooted(int turn) { return turn <= rootThroughTurn; }

    public Enemy(int x, int y, String name, int maxHp, int attack, int expReward) {
        this(defaultIdFor(name, x, y), x, y, name, maxHp, attack, expReward, 1, PursuerBehavior.INSTANCE);
    }

    public Enemy(int x, int y, String name, int maxHp, int attack, int expReward, int wpReward) {
        this(defaultIdFor(name, x, y), x, y, name, maxHp, attack, expReward, wpReward, PursuerBehavior.INSTANCE);
    }

    public Enemy(String id, int x, int y, String name, int maxHp, int attack, int expReward,
                 int wpReward, EnemyBehavior behavior) {
        this(id, x, y, name, maxHp, attack, expReward, wpReward, behavior, false);
    }

    public Enemy(String id, int x, int y, String name, int maxHp, int attack, int expReward,
                 int wpReward, EnemyBehavior behavior, boolean elite) {
        this.id = (id != null && !id.isBlank()) ? id : defaultIdFor(name, x, y);
        this.homeX = x;
        this.homeY = y;
        this.x = x;
        this.y = y;
        this.name = name;
        this.maxHp = maxHp;
        this.hp = maxHp;
        this.attack = attack;
        this.expReward = expReward;
        this.wpReward = Math.max(0, wpReward);
        this.behavior = behavior != null ? behavior : PursuerBehavior.INSTANCE;
        this.elite = elite;
        this.rewardGranted = false;
        resetAiState();
    }

    /**
     * Factory for an optional Elite variant of the existing Goblin species (12 HP, 5 ATK, 5 EXP, 1 WP)
     * scaled by configurable multipliers in {@link RiskRewardConfig}. Never introduces a new species.
     */
    public static Enemy createEliteGoblin(String id, int x, int y, String name, RiskRewardConfig config) {
        RiskRewardConfig cfg = config != null ? config : RiskRewardConfig.DEFAULT;
        String resolvedName = (name != null && !name.isBlank()) ? name : "Elite Goblin";
        return new Enemy(
                id,
                x,
                y,
                resolvedName,
                cfg.computeEliteHp(12),
                cfg.computeEliteAttack(5),
                cfg.computeEliteExp(5),
                cfg.computeEliteWp(1),
                PursuerBehavior.INSTANCE,
                true
        );
    }

    private static String defaultIdFor(String name, int x, int y) {
        String slug = (name == null ? "enemy" : name.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_"));
        if (slug.isEmpty()) {
            slug = "enemy";
        }
        return slug + "_" + x + "_" + y;
    }

    public String getId() {
        return id;
    }

    public int getHomeX() {
        return homeX;
    }

    public int getHomeY() {
        return homeY;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    /** Package-private: only {@link DungeonMap#tryMoveEnemy} may mutate enemy coordinates. */
    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public String getName() {
        return name;
    }

    public int getMaxHp() {
        return maxHp;
    }

    public int getHp() {
        return hp;
    }

    public int getAttack() {
        return attack;
    }

    public int getExpReward() {
        return expReward;
    }

    public int getWpReward() {
        return wpReward;
    }

    public EnemyBehavior getBehavior() {
        return behavior;
    }

    public String getRoleName() {
        return elite ? ("Elite " + behavior.getRoleName()) : behavior.getRoleName();
    }

    public boolean isElite() {
        return elite;
    }

    /**
     * Optional Elite enemies start dormant until the player voluntarily attacks them,
     * guaranteeing a visible opt-in risk choice before commitment without weakening
     * ordinary Goblin pursuit or stationary door Guards.
     */
    public boolean isDormant() {
        return isAlive() && elite && !engaged;
    }

    public boolean isEngaged() {
        return engaged;
    }

    public void engage() {
        this.engaged = true;
    }

    public boolean isGuard() {
        return behavior.isStationary();
    }

    public EnemyIntent getIntent() {
        return intent;
    }

    public boolean isWindingUp() {
        return isAlive() && intent == EnemyIntent.WINDUP && windupProgress > 0;
    }

    public boolean hasThornAim() {
        return behavior == RoleBehavior.THORNSPITTER && isWindingUp();
    }

    public int getBarkProtection() {
        return behavior == RoleBehavior.BARK_SENTINEL && !isWindingUp() ? 2 : 0;
    }

    public boolean isAlerted() {
        return isAlive() && alerted;
    }

    public boolean hasLastSeen() {
        return hasLastSeen;
    }

    public int getLastSeenX() {
        return lastSeenX;
    }

    public int getLastSeenY() {
        return lastSeenY;
    }

    public int getWindupProgress() {
        return windupProgress;
    }

    public int getLastMoveWorldTurn() {
        return lastMoveWorldTurn;
    }

    public int getLastActedWorldTurn() {
        return lastActedWorldTurn;
    }

    public boolean canMoveOnTurn(int currentWorldTurn, EnemyAiConfig config) {
        return canMoveOnTurn(currentWorldTurn, config, false);
    }

    boolean canMoveOnTurn(int currentWorldTurn, EnemyAiConfig config, boolean hunting) {
        if ((behavior.isStationary() && !hunting) || !isAlive()) {
            return false;
        }
        int interval = config != null ? config.getMoveIntervalTurns() : EnemyAiConfig.DEFAULT_MOVE_INTERVAL_TURNS;
        return (currentWorldTurn - lastMoveWorldTurn) >= interval;
    }

    public void setIntent(EnemyIntent intent) {
        this.intent = intent != null ? intent : EnemyIntent.IDLE;
    }

    void setAlerted(boolean alerted) {
        this.alerted = alerted;
    }

    void recordLastSeen(int px, int py) {
        this.alerted = true;
        this.hasLastSeen = true;
        this.lastSeenX = px;
        this.lastSeenY = py;
    }

    public void incrementWindup() {
        this.windupProgress++;
    }

    public void resetWindup() {
        this.windupProgress = 0;
        if (this.intent == EnemyIntent.WINDUP) {
            this.intent = this.alerted ? EnemyIntent.ALERT : EnemyIntent.IDLE;
        }
    }

    void markMovedOnTurn(int worldTurn) {
        this.lastMoveWorldTurn = worldTurn;
    }

    void setLastActedWorldTurn(int worldTurn) {
        this.lastActedWorldTurn = worldTurn;
    }

    /** Clears pursuit target and windup without healing HP, resetting reward, or moving home. */
    void clearTrackingState() {
        this.alerted = false;
        this.hasLastSeen = false;
        this.lastSeenX = -1;
        this.lastSeenY = -1;
        this.windupProgress = 0;
        this.intent = EnemyIntent.IDLE;
    }

    /** Clears all transient AI timers and tracking state (used on run start/reset). */
    public final void resetAiState() {
        this.intent = EnemyIntent.IDLE;
        this.engaged = !this.elite;
        this.alerted = false;
        this.hasLastSeen = false;
        this.lastSeenX = -1;
        this.lastSeenY = -1;
        this.lastMoveWorldTurn = NEVER_MOVED_TURN;
        this.windupProgress = 0;
        this.lastActedWorldTurn = -1;
    }

    public record Reward(int exp, int wp) {}

    /** Claims both resources atomically, at most once for each defeated enemy. */
    public Reward claimReward() {
        if (isAlive() || rewardGranted) {
            return new Reward(0, 0);
        }
        rewardGranted = true;
        return new Reward(expReward, wpReward);
    }

    public boolean isRewardGranted() {
        return rewardGranted;
    }

    public boolean isAlive() {
        return hp > 0;
    }

    public int takeDamage(int rawDamage) {
        if (!isAlive() || rawDamage <= 0) {
            return 0;
        }
        int actual = Math.min(rawDamage, hp);
        hp -= actual;
        if (hp <= 0) {
            hp = 0;
            clearTrackingState();
        }
        return actual;
    }

    public int claimExpReward() {
        return claimReward().exp();
    }
}

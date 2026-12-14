package dungeon.enemy;

import dungeon.game.Player;

/** Roles share the same leash, movement and one-action scheduler as ordinary pursuers. */
public enum RoleBehavior implements EnemyBehavior {
    ARCHER("Archer"), BRUTE("Brute"), VENOM("Venom Crawler"), MAGE("Mage"),
    BRAMBLE_HOUND("Bramble Hound"), BARK_SENTINEL("Bark Sentinel"), THORNSPITTER("Thornspitter");
    private final String role;
    RoleBehavior(String role) { this.role = role; }
    public String getRoleName() { return role; }
    public boolean isStationary() { return false; }
    public EnemyTurnEvent takeTurn(Enemy e, EnemyTurnContext ctx) {
        if (!e.isAlive() || !ctx.getPlayer().isAlive()) return null;
        if (this == BRUTE || this == BARK_SENTINEL || this == BRAMBLE_HOUND) {
            EnemyAiConfig c = ctx.getConfig();
            int cadence = this == BRAMBLE_HOUND ? 1 : c.getMoveIntervalTurns();
            int windup = this == BRAMBLE_HOUND ? c.getWindupTurns() : c.getWindupTurns() + 1;
            return PursuerBehavior.INSTANCE.takeTurn(e, new EnemyTurnContext(ctx.getMap(), ctx.getPlayer(),
                    new EnemyAiConfig(c.getDetectionRange(), c.getLeashRadius(), cadence, windup),
                    ctx.getWorldTurn(), ctx.isProvoked(e) ? e : null, ctx.isHunting(e)));
        }
        if (this == VENOM) {
            EnemyTurnEvent event = PursuerBehavior.INSTANCE.takeTurn(e, ctx);
            if (event != null && event.kind() == EnemyTurnEvent.Kind.STRUCK_PLAYER && ctx.getPlayer().isAlive()) ctx.getPlayer().poison(3);
            return event;
        }
        Player p = ctx.getPlayer();
        boolean locksTile = this == MAGE || this == THORNSPITTER;
        boolean aligned = locksTile || e.getX() == p.getX() || e.getY() == p.getY();
        boolean canFire = ctx.isPlayerWithinHomeZone(e) && ctx.canDetectPlayer(e) && aligned;
        if (this == ARCHER && e.getWindupProgress() > 0
                && !((e.getX() == e.getAimedX() && p.getX() == e.getAimedX())
                || (e.getY() == e.getAimedY() && p.getY() == e.getAimedY()))) {
            e.resetWindup();
        }
        int required = locksTile ? 2 : ctx.getConfig().getWindupTurns();
        // A locked shot can miss if the player moves before it resolves.
        if (locksTile && e.getWindupProgress() >= required && ctx.isPlayerWithinHomeZone(e)) {
            boolean hit = e.getAimedX() == p.getX() && e.getAimedY() == p.getY()
                    && ctx.hasLineOfSightToPlayer(e) && ctx.distanceToPlayer(e) <= ctx.getConfig().getDetectionRange();
            e.resetWindup(); e.setIntent(EnemyIntent.ALERT);
            if (!hit) return event(e, p, EnemyTurnEvent.Kind.ALERTED);
            EnemyTurnEvent strike = ctx.resolveRangedStrike(e);
            if (this == THORNSPITTER && strike != null && p.isAlive()) p.poison(2);
            return strike;
        }
        if (!canFire) {
            e.resetWindup();
            return PursuerBehavior.INSTANCE.takeTurn(e, ctx);
        }
        e.recordLastSeen(p.getX(), p.getY());
        e.setAlerted(true);
        if (e.getWindupProgress() >= required) return ctx.resolveRangedStrike(e);
        if (e.getWindupProgress() == 0) e.aimAt(p.getX(), p.getY());
        e.incrementWindup(); e.setIntent(EnemyIntent.WINDUP);
        return event(e, p, EnemyTurnEvent.Kind.WINDUP);
    }
    private EnemyTurnEvent event(Enemy e, Player p, EnemyTurnEvent.Kind kind) {
        return new EnemyTurnEvent(e.getId(), e.getName(), kind, e.getX(), e.getY(), e.getX(), e.getY(),
                0, p.getHp(), !p.isAlive(), e.getHp(), e.getMaxHp(), e.getIntent(), false);
    }
}

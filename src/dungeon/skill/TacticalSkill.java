package dungeon.skill;

/** Data definition; Game resolves targets and pays exactly one turn. */
public final class TacticalSkill extends Skill {
    public enum Effect { CLEAVE, BRACE, FROST_BIND, FIRE_BOLT, LIFE_DRAIN }
    private final Effect effect;
    private final int power, range, cooldown;
    public TacticalSkill(String id, String name, int level, int wp, int mana, int power,
                         int range, int cooldown, Effect effect, SkillPoolType pool, String description) {
        super(id, name, level, wp, mana, description, pool);
        if (power < 1 || range < 0 || cooldown < 0 || effect == null) throw new IllegalArgumentException("Invalid tactical skill");
        this.effect = effect; this.power = power; this.range = range; this.cooldown = cooldown;
    }
    public Effect getEffect() { return effect; }
    public int getRange() { return range; }
    public int getCooldown() { return cooldown; }
    public int getAttackBonus() { return power; }
    public PendingSkillEffect createEffect() { throw new UnsupportedOperationException("Resolved by Game"); }
    public PendingSkillEffect createEffect(int power) { return createEffect(); }
    @Override public String formatDescriptionForPowerHalves(int halves) {
        return getDescription() + " Power " + SkillProgress.formatHalves(halves) + ". Cooldown " + cooldown + " turns.";
    }
}

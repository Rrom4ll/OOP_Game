package dungeon.skill;

/** Data definition; Game resolves targets and pays exactly one turn. */
public final class TacticalSkill extends Skill {
    public enum Effect { CLEAVE, BRACE, FROST_BIND, FIRE_BOLT, LIFE_DRAIN, PINNING_SHOT, SHOCKWAVE, GRAPPLING_VINE, SPORE_CLOUD }
    private final Effect effect;
    private final int power, range, cooldown, chestFloor;
    public TacticalSkill(String id, String name, int level, int wp, int mana, int power,
                         int range, int cooldown, Effect effect, SkillPoolType pool, String description) {
        this(id, name, level, wp, mana, power, range, cooldown, effect, pool, description, 1);
    }
    public TacticalSkill(String id, String name, int level, int wp, int mana, int power,
                         int range, int cooldown, Effect effect, SkillPoolType pool, String description, int chestFloor) {
        super(id, name, level, wp, mana, description, pool);
        if (power < 1 || range < 0 || cooldown < 0 || effect == null || chestFloor < 1) {
            throw new IllegalArgumentException("Invalid tactical skill");
        }
        this.effect = effect;
        this.power = power;
        this.range = range;
        this.cooldown = cooldown;
        this.chestFloor = chestFloor;
    }

    public boolean dealsDamage() {
        return effect != Effect.BRACE && effect != Effect.FROST_BIND;
    }

    public int getChestFloor() { return chestFloor; }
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

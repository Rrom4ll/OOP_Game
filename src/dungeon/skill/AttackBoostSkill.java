package dungeon.skill;

/** Prepares an additive bonus for one actual attack. */
public final class AttackBoostSkill extends Skill {
    private final int attackBonus;

    public AttackBoostSkill(String id, String name, int requiredLevel, int wpCost, int manaCost,
                            String description, int attackBonus) {
        this(id, name, requiredLevel, wpCost, manaCost, description, attackBonus, SkillPoolType.REGULAR);
    }

    public AttackBoostSkill(String id, String name, int requiredLevel, int wpCost, int manaCost,
                            String description, int attackBonus, SkillPoolType poolType) {
        super(id, name, requiredLevel, wpCost, manaCost, description, poolType);
        if (attackBonus <= 0) throw new IllegalArgumentException("Attack bonus must be positive");
        this.attackBonus = attackBonus;
    }

    @Override
    public int getAttackBonus() { return attackBonus; }

    @Override
    public PendingSkillEffect createEffect() {
        return createEffect(attackBonus);
    }

    @Override
    public PendingSkillEffect createEffect(int resolvedAttackBonus) {
        int effective = Math.max(1, resolvedAttackBonus);
        return new PendingSkillEffect(this, effective);
    }
}

package dungeon;

/** Prepares an additive bonus for one actual attack. */
public final class AttackBoostSkill extends Skill {
    private final int attackBonus;

    public AttackBoostSkill(String id, String name, int requiredLevel, int wpCost, int manaCost,
                            String description, int attackBonus) {
        super(id, name, requiredLevel, wpCost, manaCost, description);
        if (attackBonus <= 0) throw new IllegalArgumentException("Attack bonus must be positive");
        this.attackBonus = attackBonus;
    }

    @Override
    public int getAttackBonus() { return attackBonus; }

    @Override
    public PendingSkillEffect createEffect() { return new PendingSkillEffect(this, attackBonus); }
}

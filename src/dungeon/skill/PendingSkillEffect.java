package dungeon.skill;

/** One immutable prepared effect. Player removes it when a valid attack consumes it. */
public final class PendingSkillEffect {
    private final Skill skill;
    private final int attackBonus;

    public PendingSkillEffect(Skill skill, int attackBonus) {
        if (skill == null || attackBonus <= 0) throw new IllegalArgumentException("Invalid pending effect");
        this.skill = skill;
        this.attackBonus = attackBonus;
    }

    public Skill getSkill() { return skill; }
    public int getAttackBonus() { return attackBonus; }
}

package dungeon.skill;

/**
 * Separates regular learnable skills (eligible for level-up offers + WP learning
 * AND Skill Chests) from chest-exclusive skills (ONLY eligible in Skill Chests).
 */
public enum SkillPoolType {
    REGULAR,
    CHEST_EXCLUSIVE,
    CLASS_ONLY
}

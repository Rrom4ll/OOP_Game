package dungeon;

import java.util.List;

/** Complete catalog; Player.getAvailableSkills filters this by the current level. */
public final class SkillCatalog {
    public static final Skill SURGE = new AttackBoostSkill("surge", "Surge", 2, 3, 5,
            "Adrenaline surged through the entire body, +5 ATK for the next attack.", 5);
    private static final List<Skill> ALL = List.of(SURGE);

    private SkillCatalog() {}

    public static List<Skill> getAll() { return ALL; }

    public static Skill findById(String id) {
        if (id == null) return null;
        for (Skill skill : ALL) {
            if (skill.getId().equalsIgnoreCase(id.trim())) return skill;
        }
        return null;
    }
}

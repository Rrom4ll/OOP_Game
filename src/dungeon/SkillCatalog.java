package dungeon;

import java.util.Collections;
import java.util.List;

/**
 * Production skill catalog separating the regular learnable pool from the
 * chest-exclusive pool. Phase 3 intentionally retains Surge as the ONLY
 * production skill; CHEST_EXCLUSIVE stays empty until future content is added.
 */
public final class SkillCatalog {
    public static final Skill SURGE = new AttackBoostSkill(
            "surge",
            "Surge",
            2,
            3,
            5,
            "Adrenaline surged through the entire body, +5 ATK for the next attack.",
            5,
            SkillPoolType.REGULAR
    );

    private static final List<Skill> REGULAR = List.of(SURGE);
    private static final List<Skill> CHEST_EXCLUSIVE = Collections.emptyList();
    public static final SkillRegistry DEFAULT_REGISTRY = new SkillRegistry(REGULAR, CHEST_EXCLUSIVE);

    private SkillCatalog() {}

    public static List<Skill> getRegularSkills() {
        return DEFAULT_REGISTRY.getRegularSkills();
    }

    public static List<Skill> getChestExclusiveSkills() {
        return DEFAULT_REGISTRY.getChestExclusiveSkills();
    }

    public static List<Skill> getAll() {
        return DEFAULT_REGISTRY.getAllSkills();
    }

    public static Skill findById(String id) {
        return DEFAULT_REGISTRY.findById(id);
    }
}

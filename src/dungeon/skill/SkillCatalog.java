package dungeon.skill;

import java.util.Collections;
import java.util.List;

/**
 * Production skill catalog separating the regular learnable pool from the
 * chest-exclusive pool. Four regular definitions and two chest-only effects
 * share the same per-player progress and reward pipeline.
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

    public static final TacticalSkill CLEAVE = new TacticalSkill("cleave", "Cleave", 2, 3, 4, 5, 1, 3,
            TacticalSkill.Effect.CLEAVE, SkillPoolType.REGULAR, "Strike the three cells across your front. Walls block the sweep.");
    public static final TacticalSkill BRACE = new TacticalSkill("brace", "Brace", 2, 2, 3, 4, 0, 3,
            TacticalSkill.Effect.BRACE, SkillPoolType.REGULAR, "Reduce the next enemy hit by your Power, minimum 1 damage.");
    public static final TacticalSkill FROST_BIND = new TacticalSkill("frost_bind", "Frost Bind", 3, 4, 5, 2, 3, 4,
            TacticalSkill.Effect.FROST_BIND, SkillPoolType.REGULAR, "Root a visible enemy ahead for Power turns. Adjacent attacks still work.");
    public static final TacticalSkill FIRE_BOLT = new TacticalSkill("fire_bolt", "Fire Bolt", 1, 0, 5, 7, 4, 3,
            TacticalSkill.Effect.FIRE_BOLT, SkillPoolType.CHEST_EXCLUSIVE, "Deal Power damage to the first visible enemy ahead.");
    public static final TacticalSkill LIFE_DRAIN = new TacticalSkill("life_drain", "Life Drain", 1, 0, 7, 5, 2, 4,
            TacticalSkill.Effect.LIFE_DRAIN, SkillPoolType.CHEST_EXCLUSIVE, "Deal Power damage and heal half the actual damage dealt (round down).");
    private static final List<Skill> REGULAR = List.of(SURGE, CLEAVE, BRACE, FROST_BIND);
    private static final List<Skill> CHEST_EXCLUSIVE = List.of(FIRE_BOLT, LIFE_DRAIN);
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

package dungeon.skill;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Immutable registry separating regular learnable skills from chest-exclusive skills,
 * while exposing their combined all-skills pool for Skill Chests.
 *
 * Production uses {@link SkillCatalog#DEFAULT_REGISTRY}. Tests and future content
 * packs can construct isolated instances via {@link #withAdditionalSkills(List, List)}
 * without mutating global shared catalogs.
 */
public final class SkillRegistry {
    private final List<Skill> regularSkills;
    private final List<Skill> chestExclusiveSkills;
    private final List<Skill> allSkills;

    public SkillRegistry(List<Skill> regularSkills, List<Skill> chestExclusiveSkills) {
        List<Skill> reg = new ArrayList<>();
        List<Skill> excl = new ArrayList<>();
        List<Skill> all = new ArrayList<>();
        Set<String> seenIds = new LinkedHashSet<>();

        if (regularSkills != null) {
            for (Skill s : regularSkills) {
                if (s == null) continue;
                if (s.getPoolType() != SkillPoolType.REGULAR) {
                    throw new IllegalArgumentException("Skill is not eligible for the regular pool: " + s.getId());
                }
                if (!seenIds.add(s.getId().toLowerCase())) {
                    throw new IllegalArgumentException("Duplicate skill id: " + s.getId());
                }
                reg.add(s);
                all.add(s);
            }
        }
        if (chestExclusiveSkills != null) {
            for (Skill s : chestExclusiveSkills) {
                if (s == null) continue;
                if (!s.isChestExclusive()) {
                    throw new IllegalArgumentException("Regular skill must not be placed in exclusive pool: " + s.getId());
                }
                if (!seenIds.add(s.getId().toLowerCase())) {
                    throw new IllegalArgumentException("Duplicate skill id: " + s.getId());
                }
                excl.add(s);
                all.add(s);
            }
        }
        this.regularSkills = Collections.unmodifiableList(reg);
        this.chestExclusiveSkills = Collections.unmodifiableList(excl);
        this.allSkills = Collections.unmodifiableList(all);
    }

    public List<Skill> getRegularSkills() {
        return regularSkills;
    }

    public List<Skill> getChestExclusiveSkills() {
        return chestExclusiveSkills;
    }

    public List<Skill> getAllSkills() {
        return allSkills;
    }

    public Skill findById(String id) {
        if (id == null) {
            return null;
        }
        String trimmed = id.trim();
        for (Skill skill : allSkills) {
            if (skill.getId().equalsIgnoreCase(trimmed)) {
                return skill;
            }
        }
        return null;
    }

    /**
     * Returns a new isolated SkillRegistry appending extra skills without mutating this registry.
     */
    public SkillRegistry withAdditionalSkills(List<Skill> extraRegular, List<Skill> extraExclusive) {
        List<Skill> reg = new ArrayList<>(this.regularSkills);
        if (extraRegular != null) {
            reg.addAll(extraRegular);
        }
        List<Skill> excl = new ArrayList<>(this.chestExclusiveSkills);
        if (extraExclusive != null) {
            excl.addAll(extraExclusive);
        }
        return new SkillRegistry(reg, excl);
    }
}

package dungeon.reward;

import dungeon.game.InventoryPolicy;
import dungeon.item.EquipmentCatalog;
import dungeon.item.ItemDefinition;
import dungeon.skill.Skill;
import dungeon.skill.SkillCatalog;
import dungeon.skill.SkillRegistry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Centralized reward definition catalog across all three active categories:
 * <ul>
 *   <li>{@link RewardCategory#STATUS}: seven stat/recovery definitions plus a capped slot card.</li>
 *   <li>{@link RewardCategory#EQUIPMENT}: built from {@link EquipmentCatalog}.</li>
 *   <li>{@link RewardCategory#SKILL}: the regular and chest-exclusive registry union.</li>
 * </ul>
 */
public final class RewardCatalog {
    // Provisional configurable status reward values (Normal / Rare / Epic / Legendary)
    public static final StatusRewardDefinition MAX_HP = new StatusRewardDefinition(
            "status_max_hp",
            "Max HP",
            "Raises Max HP for this run. Does not heal.",
            StatusStatType.MAX_HP,
            4, 6, 8, 12
    );
    public static final StatusRewardDefinition HEAL_HP = new StatusRewardDefinition(
            "status_heal_hp",
            "Heal HP",
            "Restores current HP up to Max HP.",
            StatusStatType.HEAL_HP,
            6, 10, 14, 20
    );
    public static final StatusRewardDefinition MAX_MANA = new StatusRewardDefinition(
            "status_max_mana",
            "Max Mana",
            "Raises Max Mana for this run. Does not refill.",
            StatusStatType.MAX_MANA,
            2, 3, 4, 6
    );
    public static final StatusRewardDefinition RESTORE_MANA = new StatusRewardDefinition(
            "status_restore_mana",
            "Restore Mana",
            "Restores current Mana up to Max Mana.",
            StatusStatType.RESTORE_MANA,
            3, 5, 7, 10
    );
    public static final StatusRewardDefinition BASE_ATK = new StatusRewardDefinition(
            "status_base_atk",
            "Base ATK",
            "Permanent ATK boost for this run.",
            StatusStatType.BASE_ATK,
            1, 2, 3, 5
    );
    public static final StatusRewardDefinition BASE_DEF = new StatusRewardDefinition(
            "status_base_def",
            "Base DEF",
            "Permanent DEF boost for this run.",
            StatusStatType.BASE_DEF,
            1, 2, 3, 4
    );
    public static final StatusRewardDefinition EXP_BONUS = new StatusRewardDefinition(
            "status_exp_bonus",
            "EXP Bonus",
            "Increases future EXP earned for this run.",
            StatusStatType.EXP_BONUS,
            10, 15, 20, 30
    );

    private static final List<RewardDefinition> STATUS_POOL = List.of(
            MAX_HP,
            HEAL_HP,
            MAX_MANA,
            RESTORE_MANA,
            BASE_ATK,
            BASE_DEF,
            EXP_BONUS,
            new SkillSlotRewardDefinition(),
            new CapacityRewardDefinition(InventoryPolicy.Category.WEAPON),
            new CapacityRewardDefinition(InventoryPolicy.Category.ARMOR),
            new CapacityRewardDefinition(InventoryPolicy.Category.CONSUMABLE),
            new CapacityRewardDefinition(null)
    );

    private static final List<RewardDefinition> EQUIPMENT_POOL = buildEquipmentPool();

    private static final List<RewardDefinition> SKILL_POOL = buildSkillPool(SkillCatalog.DEFAULT_REGISTRY);

    private RewardCatalog() {
    }

    private static List<RewardDefinition> buildEquipmentPool() {
        List<ItemDefinition> defs = EquipmentCatalog.getAll();
        List<RewardDefinition> list = new ArrayList<>(defs.size());
        for (ItemDefinition def : defs) {
            list.add(new EquipmentRewardDefinition(def));
        }
        return Collections.unmodifiableList(list);
    }

    public static List<RewardDefinition> buildSkillPool(SkillRegistry registry) {
        if (registry == null) {
            return Collections.emptyList();
        }
        List<Skill> skills = registry.getAllSkills();
        List<RewardDefinition> list = new ArrayList<>(skills.size());
        for (Skill skill : skills) {
            list.add(new SkillRewardDefinition(skill));
        }
        return Collections.unmodifiableList(list);
    }

    public static List<RewardDefinition> getStatusDefinitions() {
        return STATUS_POOL;
    }

    public static List<RewardDefinition> getEquipmentDefinitions() {
        return EQUIPMENT_POOL;
    }

    public static List<RewardDefinition> getSkillDefinitions() {
        return SKILL_POOL;
    }

    public static List<RewardDefinition> getDefinitions(RewardCategory category) {
        if (category == null) {
            return Collections.emptyList();
        }
        switch (category) {
            case STATUS:
                return STATUS_POOL;
            case EQUIPMENT:
                return EQUIPMENT_POOL;
            case SKILL:
                return SKILL_POOL;
            default:
                return Collections.emptyList();
        }
    }

    public static RewardDefinition findById(String id) {
        if (id == null) {
            return null;
        }
        String trimmed = id.trim();
        for (RewardDefinition def : STATUS_POOL) {
            if (def.getId().equalsIgnoreCase(trimmed)) {
                return def;
            }
        }
        for (RewardDefinition def : EQUIPMENT_POOL) {
            if (def.getId().equalsIgnoreCase(trimmed)) {
                return def;
            }
        }
        for (RewardDefinition def : SKILL_POOL) {
            if (def.getId().equalsIgnoreCase(trimmed)) {
                return def;
            }
        }
        return null;
    }
}

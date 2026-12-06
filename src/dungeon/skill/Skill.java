package dungeon.skill;

/** Immutable skill definition; learned/offered/upgraded progress belongs to each Player. */
public abstract class Skill {
    private final String id;
    private final String name;
    private final int requiredLevel;
    private final int wpCost;
    private final int manaCost;
    private final String description;
    private final SkillPoolType poolType;

    protected Skill(String id, String name, int requiredLevel, int wpCost, int manaCost, String description) {
        this(id, name, requiredLevel, wpCost, manaCost, description, SkillPoolType.REGULAR);
    }

    protected Skill(String id, String name, int requiredLevel, int wpCost, int manaCost,
                    String description, SkillPoolType poolType) {
        if (id == null || id.isBlank() || name == null || name.isBlank() || description == null
                || requiredLevel < 1 || wpCost < 0 || manaCost < 0 || poolType == null) {
            throw new IllegalArgumentException("Invalid skill definition");
        }
        this.id = id;
        this.name = name;
        this.requiredLevel = requiredLevel;
        this.wpCost = wpCost;
        this.manaCost = manaCost;
        this.description = description;
        this.poolType = poolType;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public int getRequiredLevel() { return requiredLevel; }
    public int getWpCost() { return wpCost; }
    public int getManaCost() { return manaCost; }
    public String getDescription() { return description; }
    public SkillPoolType getPoolType() { return poolType; }
    public boolean isChestExclusive() { return poolType == SkillPoolType.CHEST_EXCLUSIVE; }
    public String getPowerLabel() { return this instanceof TacticalSkill ? "Power" : "ATK"; }

    public abstract int getAttackBonus();
    public abstract PendingSkillEffect createEffect();
    public abstract PendingSkillEffect createEffect(int resolvedAttackBonus);

    /**
     * Formats the player-facing description with actual power in half-units so
     * upgraded/rarity-scaled skills never display stale base numbers.
     */
    public String formatDescriptionForPowerHalves(int powerHalves) {
        int baseHalves = getAttackBonus() * 2;
        if (powerHalves == baseHalves) {
            return description;
        }
        String formatted = SkillProgress.formatHalves(powerHalves);
        int combatPower = Math.max(1, powerHalves / 2);
        String powerClause = (powerHalves % 2 == 0)
                ? "+" + formatted + " ATK"
                : "+" + formatted + " ATK (+" + combatPower + " in combat)";
        String baseToken = "+" + getAttackBonus() + " ATK";
        if (description.contains(baseToken)) {
            return description.replace(baseToken, powerClause);
        }
        return description + " (Current effect: " + powerClause + ".)";
    }
}

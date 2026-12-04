package dungeon;

/** Immutable skill definition; learned/viewed state belongs to each Player. */
public abstract class Skill {
    private final String id;
    private final String name;
    private final int requiredLevel;
    private final int wpCost;
    private final int manaCost;
    private final String description;

    protected Skill(String id, String name, int requiredLevel, int wpCost, int manaCost, String description) {
        if (id == null || id.isBlank() || name == null || name.isBlank() || description == null
                || requiredLevel < 1 || wpCost < 0 || manaCost < 0) {
            throw new IllegalArgumentException("Invalid skill definition");
        }
        this.id = id;
        this.name = name;
        this.requiredLevel = requiredLevel;
        this.wpCost = wpCost;
        this.manaCost = manaCost;
        this.description = description;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public int getRequiredLevel() { return requiredLevel; }
    public int getWpCost() { return wpCost; }
    public int getManaCost() { return manaCost; }
    public String getDescription() { return description; }
    public abstract int getAttackBonus();
    public abstract PendingSkillEffect createEffect();
}

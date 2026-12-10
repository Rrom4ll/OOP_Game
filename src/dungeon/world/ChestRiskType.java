package dungeon.world;

/**
 * Risk modifier attached to a world {@link Chest}.
 *
 * Modifies an existing Equipment / Status / Skill chest without introducing a fourth
 * reward pool and without ever leaking unopened chest category or card rarity.
 */
public enum ChestRiskType {
    NONE("Standard"),
    CURSED("Cursed"),
    ELITE_GUARDED("Elite Guarded"),
    ROOTBOUND_GUARDED("Rootbound");

    private final String label;

    ChestRiskType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isRiskModified() {
        return this != NONE;
    }
}

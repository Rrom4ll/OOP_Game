package dungeon.world;

/**
 * Explicit upfront resource cost paid once when confirming a Cursed Chest.
 */
public enum CurseCostType {
    HP("HP", "Blood Seal"),
    MANA("Mana", "Arcane Seal");

    private final String label;
    private final String sealName;

    CurseCostType(String label, String sealName) {
        this.label = label;
        this.sealName = sealName;
    }

    public String getLabel() {
        return label;
    }

    public String getSealName() {
        return sealName;
    }
}

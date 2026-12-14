package dungeon.item;

/**
 * Equipment slot categories for extensible item definitions.
 */
public enum EquipmentSlot {
    WEAPON("Weapon"),
    ARMOR("Armor"),
    RING("Ring"),
    HANDS("Gloves"),
    FEET("Boots"),
    NECK("Amulet");

    private final String label;

    EquipmentSlot(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}

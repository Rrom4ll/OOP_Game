package dungeon.item;

public enum WeaponTrait {
    STANDARD(""), DAGGER("25% critical x2"), SPEAR("Reach 2"), HEAVY("One turn windup"), FOCUS("Mana cost -2");
    private final String label;
    WeaponTrait(String label) { this.label = label; }
    public String getLabel() { return label; }
}

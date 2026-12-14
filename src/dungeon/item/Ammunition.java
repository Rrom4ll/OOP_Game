package dungeon.item;

import dungeon.game.Player;

/** An ammunition type and quantity. The floor can hold several pieces in one pickup. */
public final class Ammunition extends Item {
    public enum Family {
        ROUND("Round", ':', "round"),
        DART("Dart", '^', "dart"),
        ARROW("Arrow", '^', "arrow"),
        BOLT("Bolt", '^', "bolt");

        private final String label;
        private final char symbol;
        private final String artId;

        Family(String label, char symbol, String artId) {
            this.label = label;
            this.symbol = symbol;
            this.artId = artId;
        }

        public String label() { return label; }
    }

    public enum Effect {
        STANDARD("Standard", "Hits the first enemy."),
        PIERCING("Piercing", "Hits two enemies in line and ignores 2 protection. The second takes reduced damage."),
        SCATTER("Scatter", "Spreads reduced damage across one center lane and two side lanes."),
        FIRE("Fire", "Deals 2 less direct damage and burns for 2 turns."),
        POISON("Poison", "Deals 2 less direct damage and poisons for 3 turns.");

        private final String label;
        private final String description;
        Effect(String label, String description) {
            this.label = label;
            this.description = description;
        }
        public String label() { return label; }
        public String description() { return description; }
    }

    private final Family family;
    private final Effect effect;
    private final int quantity;

    public Ammunition(Family family, Effect effect) {
        this(family, effect, 1);
    }

    public Ammunition(Family family, Effect effect, int quantity) {
        super(effect.label() + " " + family.label(), family.symbol, family.artId);
        this.family = family;
        this.effect = effect;
        if (quantity < 1) throw new IllegalArgumentException("Ammunition quantity must be positive");
        this.quantity = quantity;
    }

    public int quantity() { return quantity; }
    public boolean matches(Ammunition other) { return other.family == family && other.effect == effect; }
    public String quantityLabel() { return quantity + " × " + getName(); }

    public Family family() { return family; }
    public Effect effect() { return effect; }

    @Override
    public String getSummary() { return effect.description(); }

    @Override
    public String useFromInventory(Player player) {
        player.selectAmmunition(family, effect);
        return "Selected " + getName() + ".";
    }
}

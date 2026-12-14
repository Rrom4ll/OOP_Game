package dungeon.item;

import dungeon.reward.RewardRarity;

import java.util.ArrayDeque;
import java.util.List;

/** Per-item chamber and loaded rounds for the game's firearms. */
public abstract class Firearm extends RangedWeapon {
    public enum Model {
        REVOLVER("equip_revolver", "Revolver", "Revolver", "Cylinder", 5, 6),
        SNIPER_RIFLE("equip_sniper_rifle", "Sniper Rifle", "Rifle", "Chamber", 1, 10);

        private final String id;
        private final String title;
        private final String hudLabel;
        private final int capacity;
        private final int range;
        private final String chamberLabel;

        Model(String id, String title, String hudLabel, String chamberLabel, int capacity, int range) {
            this.id = id;
            this.title = title;
            this.hudLabel = hudLabel;
            this.capacity = capacity;
            this.range = range;
            this.chamberLabel = chamberLabel;
        }

        String id() { return id; }
        String title() { return title; }
        public String hudLabel() { return hudLabel; }
        public int capacity() { return capacity; }
        public int range() { return range; }
        public String chamberLabel() { return chamberLabel; }

        Firearm create(int damage, RewardRarity rarity, int itemLevel) {
            return switch (this) {
                case REVOLVER -> new Revolver(damage, rarity, itemLevel);
                case SNIPER_RIFLE -> new SniperRifle(damage, rarity, itemLevel);
            };
        }
    }

    private final Model model;
    private final ArrayDeque<Ammunition.Effect> loaded;
    private boolean open;

    protected Firearm(Model model, int shotDamage, RewardRarity rarity, int itemLevel) {
        super(model.id(), model.title(), shotDamage, model.range(), Ammunition.Family.ROUND, rarity, itemLevel);
        this.model = model;
        this.loaded = new ArrayDeque<>(model.capacity());
    }

    public Model model() { return model; }
    @Override
    public boolean requiresReload() { return true; }

    @Override
    public int loadedCount() { return loaded.size(); }
    public boolean isOpen() { return open; }
    @Override
    public List<Ammunition.Effect> loadedRounds() { return List.copyOf(loaded); }

    public void openChamber() { open = true; }
    public void closeChamber() { open = false; }

    public boolean load(Ammunition.Effect effect) {
        if (!open || loaded.size() >= model.capacity()) return false;
        loaded.addLast(effect);
        return true;
    }

    public Ammunition.Effect fire() {
        return open ? null : loaded.pollFirst();
    }

    @Override
    public Firearm copy() {
        Firearm copy = model.create(shotDamage(), getRarity(), getItemLevel());
        copy.loaded.addAll(loaded);
        copy.open = open;
        return copy;
    }

    @Override
    public String getSummary() {
        return super.getSummary() + " | " + loadedCount() + "/" + model.capacity() + " loaded";
    }
}

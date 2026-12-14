package dungeon.item;

import dungeon.reward.RewardRarity;

import java.util.List;
import java.util.Objects;

public final class ArcheryWeapon extends RangedWeapon {
    public enum Model {
        BOW("equip_short_bow", "Short Bow", 5, Ammunition.Family.ARROW),
        CROSSBOW("equip_crossbow", "Crossbow", 7, Ammunition.Family.BOLT);

        private final String id;
        private final String title;
        private final int range;
        private final Ammunition.Family family;

        Model(String id, String title, int range, Ammunition.Family family) {
            this.id = id;
            this.title = title;
            this.range = range;
            this.family = family;
        }

        String id() { return id; }
        String title() { return title; }
        public int range() { return range; }
    }

    private final Model model;
    private Ammunition.Effect bolt;

    ArcheryWeapon(Model model, int power, RewardRarity rarity, int itemLevel) {
        super(model.id, model.title, power, model.range, model.family, rarity, itemLevel);
        this.model = model;
    }

    @Override
    public boolean requiresReload() { return model == Model.CROSSBOW; }

    @Override
    public List<Ammunition.Effect> loadedRounds() {
        return bolt == null ? List.of() : List.of(bolt);
    }

    public boolean loadBolt(Ammunition.Effect effect) {
        if (!requiresReload() || bolt != null) return false;
        bolt = Objects.requireNonNull(effect);
        return true;
    }

    public Ammunition.Effect releaseBolt() {
        Ammunition.Effect effect = bolt;
        bolt = null;
        return effect;
    }

    @Override
    public ArcheryWeapon copy() {
        ArcheryWeapon copy = new ArcheryWeapon(model, shotDamage(), getRarity(), getItemLevel());
        copy.bolt = bolt;
        return copy;
    }

    @Override
    public String getSummary() {
        return super.getSummary() + (requiresReload() ? " | " + loadedCount() + "/1 loaded" : "");
    }
}

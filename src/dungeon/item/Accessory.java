package dungeon.item;

import dungeon.game.Player;
import dungeon.reward.RewardRarity;
import static dungeon.item.EquipmentSlot.*;

/** One permanent stat while worn, and one effect scaled by rarity only. */
public final class Accessory extends Item {
    public enum Kind {
        EMBER("Ember Signet", RING, 0, 1, 25, 5, "%d%% on hit to burn for 2 turns."),
        BRIAR("Briar Ring", RING, 1, 0, 3, 1, "Every 3rd hit poisons for %d turns."),
        BELL("Bell Ring", RING, 1, 0, 2, 1, "Hit your attacker next turn for +%d damage."),
        CINDER("Cinder Grips", HANDS, 1, 0, 3, 1, "Same foe next turn. Hit for +1 or consume Burn for +%d."),
        OATH("Oath Gauntlets", HANDS, 1, 0, 1, 1, "Block, then hit in melee next turn. Heal %d HP. 4-turn cooldown."),
        PRISM("Prism Wraps", HANDS, 0, 1, 2, 1, "Switch to a costlier spell next turn for +%d damage."),
        SLIP("Slipstep", FEET, 1, 0, 2, 1, "Dodge on impact to deal +%d damage next turn."),
        ANCHOR("Anchor Boots", FEET, 1, 0, 1, 1, "Stay put after a hit. Block %d on the next hit in 2 turns."),
        ROOT("Rootwalk", FEET, 0, 1, 1, 1, "Move twice in a row, then hit to root for %d turns. No bosses."),
        ASH("Ash Locket", NECK, 1, 0, 1, 1, "On kill, pass fire or poison to a neighbor, or deal %d damage."),
        ECHO("Echo Pendant", NECK, 0, 1, 2, 1, "Every 3rd spell hit restores %d Mana."),
        VOW("Last Vow", NECK, -2, 0, 2, 1, "Deal +%d damage at one third HP or less.");

        public final String title;
        public final EquipmentSlot slot;
        public final int hp, mana;
        final int base, step;
        private final String effect;

        Kind(String title, EquipmentSlot slot, int hp, int mana, int base, int step, String effect) {
            this.title = title;
            this.slot = slot;
            this.hp = hp;
            this.mana = mana;
            this.base = base;
            this.step = step;
            this.effect = effect;
        }

        public String id() { return "charm_" + name().toLowerCase(java.util.Locale.ROOT); }
        public ItemDefinition definition() { return new ItemDefinition(this); }
        public String stat() { return mana != 0 ? "+" + mana + " Mana" : (hp > 0 ? "+" : "") + hp + " HP"; }
        public String description(int power) { return String.format(java.util.Locale.ROOT, effect, power)
                .replace("for 1 turns", "for 1 turn"); }
    }

    private final Kind kind;
    public Accessory(Kind kind, RewardRarity rarity) {
        super(kind.title, '*', "accessory", rarity, kind.id());
        this.kind = kind;
    }
    public Kind kind() { return kind; }
    public int power() { return kind.base + kind.step * getRarity().ordinal(); }
    public String effect() { return kind.description(power()); }
    @Override public String getSummary() { return kind.slot.getLabel() + "  " + kind.stat(); }

    /** Preview the actual clamp when replacing this slot. A higher cap never refills it. */
    public record Change(int maxHp, int maxMana, String warning) {}
    public Change preview(Player player) {
        Accessory old = player.accessory(kind.slot);
        int hp = player.getMaxHp() - (old == null ? 0 : old.kind.hp) + (old == this ? 0 : kind.hp);
        int mana = player.getMaxMana() - (old == null ? 0 : old.kind.mana) + (old == this ? 0 : kind.mana);
        boolean loseHp = hp < player.getHp(), loseMana = mana < player.getMana();
        String warning = loseHp && loseMana ? "Drops to " + hp + " HP and " + mana + " Mana"
                : loseHp ? "Current HP drops to " + hp : loseMana ? "Current Mana drops to " + mana : "";
        return new Change(hp, mana, warning);
    }

    @Override public String useFromInventory(Player player) {
        if (!player.getInventory().contains(this)) return "Item unavailable.";
        boolean remove = player.isEquipped(this);
        player.wear(kind.slot, remove ? null : this);
        return (remove ? "Removed " : "Equipped ") + getName() + ".";
    }
}

package dungeon.item;

import dungeon.game.Player;
import dungeon.reward.RewardRarity;

public abstract class Item {
    private final String name;
    private final char symbol;
    private final String kind;
    private final RewardRarity rarity;
    private final String artId;

    protected Item(String name, char symbol, String kind) {
        this(name, symbol, kind, RewardRarity.NORMAL);
    }

    protected Item(String name, char symbol, String kind, RewardRarity rarity) {
        this(name, symbol, kind, rarity, kind);
    }

    protected Item(String name, char symbol, String kind, RewardRarity rarity, String artId) {
        this.name = name;
        this.symbol = symbol;
        this.kind = kind;
        this.rarity = rarity != null ? rarity : RewardRarity.NORMAL;
        this.artId = java.util.Objects.requireNonNull(artId);
    }

    /** Stable visual identity, independent of display name, rarity and numerical power. */
    public final String getArtId() { return artId; }

    public String getName() {
        return name;
    }

    public final String getLootLabel() {
        return rarity == RewardRarity.NORMAL ? name : "[" + rarity.getLabel() + "] " + name;
    }

    public char getSymbol() {
        return symbol;
    }

    public String getKind() {
        return kind;
    }

    public RewardRarity getRarity() {
        return rarity;
    }

    public abstract String getSummary();

    public abstract String useFromInventory(Player player);
}

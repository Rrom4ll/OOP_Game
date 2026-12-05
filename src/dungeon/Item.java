package dungeon;

public abstract class Item {
    private final String name;
    private final char symbol;
    private final String kind;
    private final RewardRarity rarity;

    protected Item(String name, char symbol, String kind) {
        this(name, symbol, kind, RewardRarity.NORMAL);
    }

    protected Item(String name, char symbol, String kind, RewardRarity rarity) {
        this.name = name;
        this.symbol = symbol;
        this.kind = kind;
        this.rarity = rarity != null ? rarity : RewardRarity.NORMAL;
    }

    public String getName() {
        return name;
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

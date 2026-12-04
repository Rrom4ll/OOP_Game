package dungeon;

public abstract class Item {
    private final String name;
    private final char symbol;
    private final String kind;

    protected Item(String name, char symbol, String kind) {
        this.name = name;
        this.symbol = symbol;
        this.kind = kind;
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

    public abstract String getSummary();

    public abstract String useFromInventory(Player player);
}

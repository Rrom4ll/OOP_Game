package dungeon.world;

import dungeon.item.KeyItem;

public class Door {
    private final int x;
    private final int y;
    private final String name;
    private final char symbol;
    private final String requiredKeyType;
    private boolean open;

    public Door(int x, int y, String name, char symbol, String requiredKeyType) {
        this.x = x;
        this.y = y;
        this.name = name;
        this.symbol = symbol;
        this.requiredKeyType = requiredKeyType;
        this.open = false;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public String getName() {
        return name;
    }

    public char getSymbol() {
        return symbol;
    }

    public String getRequiredKeyType() {
        return requiredKeyType;
    }

    public boolean isOpen() {
        return open;
    }

    public boolean matchesKey(KeyItem key) {
        return key != null && requiredKeyType.equalsIgnoreCase(key.getKeyType());
    }

    public void unlock() {
        this.open = true;
    }
}

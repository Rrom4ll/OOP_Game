package dungeon.world;

public enum Direction {
    NORTH(0, 0, -1, "NORTH", '^'),
    EAST(1, 1, 0, "EAST", '>'),
    SOUTH(2, 0, 1, "SOUTH", 'v'),
    WEST(3, -1, 0, "WEST", '<');

    private final int id;
    private final int dx;
    private final int dy;
    private final String label;
    private final char marker;

    Direction(int id, int dx, int dy, String label, char marker) {
        this.id = id;
        this.dx = dx;
        this.dy = dy;
        this.label = label;
        this.marker = marker;
    }

    public int getId() {
        return id;
    }

    public int getDx() {
        return dx;
    }

    public int getDy() {
        return dy;
    }

    public String getLabel() {
        return label;
    }

    public char getMarker() {
        return marker;
    }

    public Direction turnLeft() {
        return fromId((id + 3) % 4);
    }

    public Direction turnRight() {
        return fromId((id + 1) % 4);
    }

    public static Direction fromId(int id) {
        int normalized = ((id % 4) + 4) % 4;
        for (Direction d : values()) {
            if (d.id == normalized) {
                return d;
            }
        }
        return NORTH;
    }
}

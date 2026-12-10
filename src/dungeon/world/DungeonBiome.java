package dungeon.world;

public enum DungeonBiome {
    SUNKEN_WARD("The Sunken Ward"),
    ROOTBOUND_GROVE("Rootbound Grove");

    public static final int GROVE_FIRST_FLOOR = 11;

    private final String title;

    DungeonBiome(String title) {
        this.title = title;
    }

    public String getTitle() {
        return title;
    }

    public static DungeonBiome forFloor(int floor) {
        return floor >= GROVE_FIRST_FLOOR && !FloorPlan.isBossFloor(floor)
                ? ROOTBOUND_GROVE : SUNKEN_WARD;
    }
}

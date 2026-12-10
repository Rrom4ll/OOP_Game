package dungeon.game;

/** Each milestone adds a permanent rank to one of the class's two masteries. */
public enum Mastery {
    BULWARK("Bulwark", "Brace blocks 1 more damage per rank."),
    RIPOSTE("Riposte", "After Brace absorbs damage, your next basic hit gains 2 damage per rank."),
    KNIFEPLAY("Knifeplay", "After Step Back, a Dagger hit gains 10 percentage points of critical chance per rank."),
    SPEARWORK("Spearwork", "After Step Back, a Spear hit gains 2 more damage per rank."),
    OVERCHARGE("Overcharge", "Damaging spells gain 1 Power per rank."),
    CHANNELING("Channeling", "Damaging spells cost 1 less Mana per rank, minimum 1.");

    private final String title;
    private final String description;

    Mastery(String title, String description) {
        this.title = title;
        this.description = description;
    }

    public String title() { return title; }
    public String description() { return description; }
}

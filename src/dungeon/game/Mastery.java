package dungeon.game;

/** Each milestone adds a permanent rank to one of the class's two masteries. */
public enum Mastery {
    BULWARK("Bulwark", "Brace blocks 1 more damage per rank."),
    RIPOSTE("Riposte", "Each rank adds 2 damage to your Brace counter or Shield Bash."),
    KNIFEPLAY("Knifeplay", "After a backstep or sidestep, Dagger hits gain 10 percentage points of critical chance per rank."),
    SPEARWORK("Spearwork", "After a backstep or sidestep, Spear hits gain 2 more damage per rank."),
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

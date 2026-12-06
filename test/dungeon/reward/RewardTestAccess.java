package dungeon.reward;

import dungeon.game.Player;

/** Direct card application for tests that probe reward calculations. */
public final class RewardTestAccess {
    private RewardTestAccess() {}

    public static String apply(RewardCard card, Player player) {
        return card.apply(player);
    }
}

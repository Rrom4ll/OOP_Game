package dungeon.reward;

import dungeon.game.AdventurerClass;
import dungeon.game.Mastery;
import dungeon.game.Player;

/** A visible, deterministic choice that uses the reward queue without drawing from its RNG. */
public final class MasteryRewardCard extends RewardCard {
    private final Mastery mastery;
    private final int level;

    private MasteryRewardCard(Mastery mastery, int level) {
        super(mastery.name(), mastery.title(), mastery.description(), RewardCategory.STATUS, RewardRarity.NORMAL, 1);
        this.mastery = mastery;
        this.level = level;
    }

    public static RewardOffer offer(AdventurerClass adventurerClass, int level) {
        RewardOffer offer = new RewardOffer(RewardSource.MASTERY, level, "Class Mastery",
                adventurerClass.masteries().stream().map(mastery -> (RewardCard) new MasteryRewardCard(mastery, level)).toList());
        for (int i = 0; i < offer.getCardCount(); i++) {
            offer.revealCard(i);
        }
        return offer;
    }

    @Override
    public String getHeadlineDelta() {
        return "+1 Rank";
    }

    @Override
    public RewardPreview preview(Player player) {
        int rank = player.getMasteryRank(mastery);
        return new RewardPreview("Rank", Integer.toString(rank), Integer.toString(rank + 1), getHeadlineDelta());
    }

    @Override
    String apply(Player player) {
        player.addMasteryRank(mastery, level);
        return mastery.title() + " Rank " + player.getMasteryRank(mastery) + ".";
    }
}

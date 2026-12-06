package dungeon.reward;

import dungeon.game.Player;
import dungeon.item.Item;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Authoritative state of a single rolled reward offer (level-up or world chest).
 *
 * Cards are rolled ONCE at offer creation and never re-rolled. Reveal state is
 * tracked separately per card; cards are exposed publicly via {@link #getRevealedCard(int)}
 * only after they have been revealed. Selection requires all cards to be revealed,
 * and claiming requires explicit confirmation and can succeed at most once.
 */
public final class RewardOffer {
    private final RewardSource source;
    private final int sourceLevel;
    private final String title;
    private final RewardQualityTier qualityTier;
    private final List<RewardCard> cards;
    private final boolean[] revealed;
    private int selectedIndex = -1;
    private boolean claimed = false;
    private int claimedIndex = -1;
    private String claimSummary = "";

    public RewardOffer(RewardSource source, int sourceLevel, String title, List<RewardCard> cards) {
        this(source, sourceLevel, title, cards, RewardQualityTier.STANDARD);
    }

    public RewardOffer(
            RewardSource source,
            int sourceLevel,
            String title,
            List<RewardCard> cards,
            RewardQualityTier qualityTier) {
        if (source == null) {
            throw new IllegalArgumentException("source must not be null");
        }
        if (cards == null || cards.isEmpty()) {
            throw new IllegalArgumentException("RewardOffer requires at least one card");
        }
        this.source = source;
        this.sourceLevel = sourceLevel;
        this.title = (title == null || title.isEmpty()) ? source.getLabel().toUpperCase() + " REWARD" : title;
        this.qualityTier = qualityTier != null ? qualityTier : RewardQualityTier.STANDARD;
        this.cards = Collections.unmodifiableList(new ArrayList<>(cards));
        this.revealed = new boolean[this.cards.size()];
    }

    public RewardSource getSource() {
        return source;
    }

    public int getSourceLevel() {
        return sourceLevel;
    }

    public String getTitle() {
        return title;
    }

    public RewardQualityTier getQualityTier() {
        return qualityTier;
    }

    public boolean isImprovedQuality() {
        return qualityTier == RewardQualityTier.IMPROVED;
    }

    public int getCardCount() {
        return cards.size();
    }

    public boolean isValidIndex(int index) {
        return index >= 0 && index < cards.size();
    }

    public boolean isRevealed(int index) {
        return isValidIndex(index) && revealed[index];
    }

    public int getRevealedCount() {
        int count = 0;
        for (boolean r : revealed) {
            if (r) {
                count++;
            }
        }
        return count;
    }

    public boolean areAllRevealed() {
        for (boolean r : revealed) {
            if (!r) {
                return false;
            }
        }
        return true;
    }

    public int getSelectedIndex() {
        return selectedIndex;
    }

    public boolean isClaimed() {
        return claimed;
    }

    public int getClaimedIndex() {
        return claimedIndex;
    }

    public String getClaimSummary() {
        return claimSummary;
    }

    /**
     * Returns the card at {@code index} ONLY if it has already been revealed;
     * returns {@code null} while hidden so UI renderers cannot leak hidden rarity or stats.
     */
    public RewardCard getRevealedCard(int index) {
        if (!isRevealed(index)) {
            return null;
        }
        return cards.get(index);
    }

    public RewardCard getSelectedCard() {
        if (!areAllRevealed() || !isValidIndex(selectedIndex)) {
            return null;
        }
        return cards.get(selectedIndex);
    }

    /**
     * Reveals a single hidden card. Never selects and never auto-claims.
     */
    public boolean revealCard(int index) {
        if (claimed || !isValidIndex(index) || revealed[index]) {
            return false;
        }
        revealed[index] = true;
        return true;
    }

    /**
     * Selects a single card after all cards in the offer have been revealed.
     * Does not claim until explicit confirmation.
     */
    public boolean selectCard(int index) {
        if (claimed || !areAllRevealed() || !isValidIndex(index)) {
            return false;
        }
        selectedIndex = index;
        return true;
    }

    /**
     * Authoritatively applies the selected card to {@code player} at most once.
     * Package-private so only {@link Game} can claim rewards.
     */
    public RewardCard claimSelected(Player player) {
        if (claimed || !areAllRevealed() || !isValidIndex(selectedIndex) || player == null || !player.isAlive()) {
            return null;
        }
        RewardCard chosen = cards.get(selectedIndex);
        if(chosen instanceof EquipmentRewardCard gear && !player.canAddItem(gear.createItem())) return null;
        claimed = true;
        claimedIndex = selectedIndex;
        claimSummary = chosen.apply(player);
        return chosen;
    }
    public RewardCard replaceSelectedEquipment(Player player, Item outgoing) {
        if(claimed || !areAllRevealed() || !isValidIndex(selectedIndex) || player==null || !player.isAlive()
                || !(cards.get(selectedIndex) instanceof EquipmentRewardCard gear)) return null;
        Item incoming=gear.createItem();
        if(!player.replaceItem(outgoing,incoming)) return null;
        claimed=true;claimedIndex=selectedIndex;claimSummary=gear.receipt(incoming);
        return gear;
    }
    public void skip() { if(!claimed) { claimed=true;claimedIndex=-1;claimSummary="Skipped."; } }

}

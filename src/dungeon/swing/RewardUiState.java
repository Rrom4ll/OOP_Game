package dungeon.swing;

import dungeon.reward.RewardOffer;

import java.util.Arrays;

/**
 * View-only presentation state for the reward card overlay:
 * - tracks one-at-a-time flip animation progress (0.0 -> 0.5 back shrink, 0.5 -> 1.0 face expand)
 * - tracks post-reveal elapsed time per card for the Legendary red burst & glow
 * - never mutates core Game, Player, or RewardOffer state.
 */
public final class RewardUiState {
    public static final double FLIP_DURATION_SECONDS = 0.34;
    public static final double LEGENDARY_BURST_DURATION_SECONDS = 0.85;

    private RewardOffer trackedOffer;
    private int flippingCardIndex = -1;
    private double flipProgress = 0.0;
    private boolean[] faceVisible = new boolean[0];
    private double[] faceRevealAge = new double[0];
    private double pulseTime = 0.0;

    public void reset() {
        trackedOffer = null;
        flippingCardIndex = -1;
        flipProgress = 0.0;
        faceVisible = new boolean[0];
        faceRevealAge = new double[0];
        pulseTime = 0.0;
    }

    /**
     * Synchronizes view-only flip arrays when a new authoritative RewardOffer becomes active.
     */
    public void syncWithOffer(RewardOffer offer) {
        if (offer == null) {
            reset();
            return;
        }
        if (offer != trackedOffer) {
            trackedOffer = offer;
            flippingCardIndex = -1;
            flipProgress = 0.0;
            int count = offer.getCardCount();
            faceVisible = new boolean[count];
            faceRevealAge = new double[count];
            for (int i = 0; i < count; i++) {
                boolean alreadyRevealed = offer.isRevealed(i);
                faceVisible[i] = alreadyRevealed;
                faceRevealAge[i] = alreadyRevealed ? LEGENDARY_BURST_DURATION_SECONDS : 0.0;
            }
        } else {
            // Reconcile if core revealed a card outside the flip trigger (e.g. direct core command).
            for (int i = 0; i < faceVisible.length; i++) {
                if (offer.isRevealed(i) && !faceVisible[i] && flippingCardIndex != i) {
                    faceVisible[i] = true;
                    faceRevealAge[i] = 0.0;
                }
            }
        }
    }

    public boolean startFlip(RewardOffer offer, int index) {
        syncWithOffer(offer);
        if (offer == null || index < 0 || index >= faceVisible.length || flippingCardIndex != -1) {
            return false;
        }
        flippingCardIndex = index;
        flipProgress = 0.0;
        faceVisible[index] = false;
        faceRevealAge[index] = 0.0;
        return true;
    }

    public void update(double dtSeconds, RewardOffer offer) {
        syncWithOffer(offer);
        if (offer == null || dtSeconds <= 0.0) {
            return;
        }
        double dt = Math.min(dtSeconds, 0.25);
        pulseTime += dt;

        if (flippingCardIndex >= 0 && flippingCardIndex < faceVisible.length) {
            flipProgress = Math.min(1.0, flipProgress + dt / FLIP_DURATION_SECONDS);
            if (flipProgress >= 0.5 && !faceVisible[flippingCardIndex]) {
                faceVisible[flippingCardIndex] = true;
                faceRevealAge[flippingCardIndex] = 0.0;
            }
            if (flipProgress >= 1.0) {
                faceVisible[flippingCardIndex] = true;
                flippingCardIndex = -1;
                flipProgress = 1.0;
            }
        }

        for (int i = 0; i < faceVisible.length; i++) {
            if (faceVisible[i]) {
                faceRevealAge[i] += dt;
            }
        }
    }

    public void completeFlip(RewardOffer offer) {
        syncWithOffer(offer);
        if (offer == null) {
            return;
        }
        if (flippingCardIndex >= 0 && flippingCardIndex < faceVisible.length) {
            faceVisible[flippingCardIndex] = true;
            // Advance slightly past 0 so newly revealed Legendary burst is immediately visible if inspected.
            if (faceRevealAge[flippingCardIndex] <= 0.0) {
                faceRevealAge[flippingCardIndex] = 0.12;
            }
            flippingCardIndex = -1;
            flipProgress = 1.0;
        }
    }

    public boolean isFlipping() {
        return flippingCardIndex != -1;
    }

    public int getFlippingCardIndex() {
        return flippingCardIndex;
    }

    public double getFlipProgress() {
        return flipProgress;
    }

    public double getPulseTime() {
        return pulseTime;
    }

    /**
     * Returns true ONLY when core has revealed the card AND the visual flip has crossed
     * the midpoint so the face is actually turned toward the player.
     */
    public boolean isFaceVisible(RewardOffer offer, int index) {
        if (offer == null || !offer.isRevealed(index)) {
            return false;
        }
        if (offer != trackedOffer) {
            return true;
        }
        return index >= 0 && index < faceVisible.length && faceVisible[index];
    }

    public boolean areAllFacesVisible(RewardOffer offer) {
        if (offer == null || !offer.areAllRevealed() || isFlipping()) {
            return false;
        }
        for (int i = 0; i < offer.getCardCount(); i++) {
            if (!isFaceVisible(offer, i)) {
                return false;
            }
        }
        return true;
    }

    public double getFaceRevealAge(int index) {
        if (index < 0 || index >= faceRevealAge.length) {
            return 0.0;
        }
        return faceRevealAge[index];
    }

    /**
     * Horizontal flip scale factor in [0.06, 1.0] for rendering the card flip animation.
     */
    public double getHorizontalScale(int index) {
        if (flippingCardIndex != index) {
            return 1.0;
        }
        return Math.max(0.06, Math.abs(1.0 - 2.0 * flipProgress));
    }

    public double[] getFaceRevealAgesCopy() {
        return Arrays.copyOf(faceRevealAge, faceRevealAge.length);
    }
}

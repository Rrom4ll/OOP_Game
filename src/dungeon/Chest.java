package dungeon;

import java.util.Random;

/**
 * Real world chest entity with stable identity, position, and lifecycle state
 * ({@link State#UNOPENED} -> {@link State#OPENING} -> {@link State#CLAIMED}).
 *
 * Type is rolled once per run and hidden behind {@link #getRevealedType()} while
 * {@link State#UNOPENED}, ensuring closed chests never leak their type or rewards
 * through art, map, labels, context text, or glow.
 */
public final class Chest {
    public enum State {
        UNOPENED,
        OPENING,
        CLAIMED
    }

    private final String id;
    private final int x;
    private final int y;
    private final ChestType secretType;
    private State state;
    private RewardOffer rolledOffer;

    public Chest(String id, int x, int y, ChestType secretType) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Chest id must not be blank");
        }
        if (secretType == null) {
            throw new IllegalArgumentException("Chest secretType must not be null");
        }
        this.id = id;
        this.x = x;
        this.y = y;
        this.secretType = secretType;
        this.state = State.UNOPENED;
        this.rolledOffer = null;
    }

    public String getId() {
        return id;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public State getState() {
        return state;
    }

    public boolean isUnopened() {
        return state == State.UNOPENED;
    }

    public boolean isOpening() {
        return state == State.OPENING;
    }

    public boolean isClaimed() {
        return state == State.CLAIMED;
    }

    /**
     * Strictly neutral name while unopened; reveals chest type only after opened.
     */
    public String getDisplayName() {
        switch (state) {
            case UNOPENED:
                return "Treasure Chest";
            case OPENING:
                return secretType.getLabel();
            case CLAIMED:
            default:
                return "Empty Chest";
        }
    }

    /**
     * Returns {@code null} while {@link State#UNOPENED} so UI/map/context hints
     * cannot leak chest type before the chest is opened.
     */
    public ChestType getRevealedType() {
        return state == State.UNOPENED ? null : secretType;
    }

    public RewardOffer getRolledOffer() {
        return state == State.UNOPENED ? null : rolledOffer;
    }

    /**
     * Package-private authoritative open: transitions UNOPENED -> OPENING once
     * and rolls the stable 3-card reward offer once from seeded RNG.
     */
    RewardOffer open(Player player, RewardGenerator generator, Random rng) {
        if (state == State.CLAIMED || player == null || !player.isAlive() || generator == null || rng == null) {
            return null;
        }
        if (state == State.OPENING) {
            return rolledOffer;
        }
        RewardOffer offer = generator.generateOffer(secretType.getRewardSource(), 0, player, rng);
        if (offer == null) {
            return null;
        }
        this.rolledOffer = offer;
        this.state = State.OPENING;
        return offer;
    }

    /**
     * Package-private authoritative completion once one reward card has been claimed.
     */
    void markClaimed() {
        if (state == State.OPENING) {
            this.state = State.CLAIMED;
        }
    }

    /**
     * Package-private deep clone resetting the chest to a brand-new UNOPENED instance
     * with the same stable identity, coordinates, and hidden type (used on scenario reset).
     */
    Chest copyUnopened() {
        return new Chest(id, x, y, secretType);
    }
}

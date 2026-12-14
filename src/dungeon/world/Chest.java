package dungeon.world;

import dungeon.game.Player;
import dungeon.reward.RewardGenerator;
import dungeon.reward.RewardOffer;
import dungeon.reward.RewardQualityTier;
import dungeon.reward.RiskRewardConfig;

import java.util.Random;

/**
 * Real world chest entity with stable identity, position, and lifecycle state
 * ({@link State#UNOPENED} -> {@link State#OPENING} -> {@link State#CLAIMED}).
 *
 * Mystery chests hide their category until opened. Rootbound alcoves advertise the skill
 * category while keeping the cards and their rarity hidden.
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
    private final ChestRiskType riskType;
    private final CurseSpec curseSpec;
    private final String guardingEnemyId;
    private final RewardQualityTier qualityTier;
    private State state;
    private boolean cursePaid;
    private RewardOffer rolledOffer;

    public Chest(String id, int x, int y, ChestType secretType) {
        this(id, x, y, secretType, ChestRiskType.NONE, null, null, RewardQualityTier.STANDARD);
    }

    private Chest(
            String id,
            int x,
            int y,
            ChestType secretType,
            ChestRiskType riskType,
            CurseSpec curseSpec,
            String guardingEnemyId,
            RewardQualityTier qualityTier) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Chest id must not be blank");
        }
        if (secretType == null) {
            throw new IllegalArgumentException("Chest secretType must not be null");
        }
        ChestRiskType resolvedRisk = riskType != null ? riskType : ChestRiskType.NONE;
        if (resolvedRisk == ChestRiskType.CURSED && curseSpec == null) {
            throw new IllegalArgumentException("Cursed chest requires a non-null CurseSpec");
        }
        boolean guarded = resolvedRisk == ChestRiskType.ELITE_GUARDED || resolvedRisk == ChestRiskType.ROOTBOUND_GUARDED;
        if (guarded && (guardingEnemyId == null || guardingEnemyId.isBlank())) {
            throw new IllegalArgumentException("Elite-guarded chest requires a non-blank guardingEnemyId");
        }
        this.id = id;
        this.x = x;
        this.y = y;
        this.secretType = secretType;
        this.riskType = resolvedRisk;
        this.curseSpec = resolvedRisk == ChestRiskType.CURSED ? curseSpec : null;
        this.guardingEnemyId = guarded ? guardingEnemyId : null;
        this.qualityTier = qualityTier != null ? qualityTier : RewardQualityTier.STANDARD;
        this.state = State.UNOPENED;
        this.cursePaid = false;
        this.rolledOffer = null;
    }

    /**
     * Creates an optional Cursed Chest modifying an existing 3-category chest with an explicit
     * upfront resource cost and guaranteed improved reward quality. Never leaks unopened category.
     */
    public static Chest createCursed(String id, int x, int y, ChestType secretType, CurseSpec curseSpec) {
        if (curseSpec == null) {
            throw new IllegalArgumentException("curseSpec must not be null");
        }
        return new Chest(id, x, y, secretType, ChestRiskType.CURSED, curseSpec, null, curseSpec.getRewardQuality());
    }

    /**
     * Creates an optional Elite-Guarded Chest modifying an existing 3-category chest with
     * guaranteed improved reward quality, sealed until its linked Elite Goblin is defeated.
     */
    public static Chest createEliteGuarded(String id, int x, int y, ChestType secretType, String guardingEnemyId) {
        return new Chest(id, x, y, secretType, ChestRiskType.ELITE_GUARDED, null, guardingEnemyId, RewardQualityTier.IMPROVED);
    }

    Chest asRootboundSkillChest() {
        return new Chest(id, x, y, ChestType.SKILL, ChestRiskType.ROOTBOUND_GUARDED, null,
                guardingEnemyId, RewardQualityTier.IMPROVED);
    }

    /** Random accepts only 48 seed bits. Mix the entire new run ID before narrowing. */
    public Random offerRng(long runSeed, int floor) {
        long value = runSeed ^ ((long) getId().hashCode() * 0x9E3779B97F4A7C15L)
                ^ (floor * 0x43E79B12A86D5F01L);
        return new Random(runSeed < SeedCode.LEGACY_SPACE ? value : ProceduralDungeonGenerator.mix64(value));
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

    public ChestRiskType getRiskType() {
        return riskType;
    }

    public boolean isCursed() {
        return riskType == ChestRiskType.CURSED;
    }

    public boolean isEliteGuarded() {
        return riskType == ChestRiskType.ELITE_GUARDED || isRootboundGuarded();
    }

    public boolean isRootboundGuarded() {
        return riskType == ChestRiskType.ROOTBOUND_GUARDED;
    }

    public CurseSpec getCurseSpec() {
        return curseSpec;
    }

    public String getGuardingEnemyId() {
        return guardingEnemyId;
    }

    public RewardQualityTier getQualityTier() {
        return qualityTier;
    }

    public boolean isCursePaid() {
        return cursePaid;
    }

    /**
     * Displays the chest's risk or known alcove reward before it opens.
     */
    public String getDisplayName() {
        switch (state) {
            case UNOPENED:
                if (riskType == ChestRiskType.CURSED) {
                    return "Cursed Chest [RISK]";
                }
                if (isRootboundGuarded()) return "Rootbound Skill Chest";
                if (isEliteGuarded()) return "Elite Chest [RISK]";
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
     * Package-private read-only pre-flight check verifying this chest's hidden pool has at least
     * one eligible reward definition before deducting any upfront curse cost or world turn.
     */
    public boolean hasEligibleOffer(Player player, RewardGenerator generator) {
        if (state != State.UNOPENED || player == null || !player.isAlive() || generator == null) {
            return false;
        }
        return generator.hasEligibleDefinition(secretType.getRewardSource(), player);
    }

    /**
     * Package-private atomic payment guard ensuring a Cursed Chest's upfront cost can be
     * charged at most once.
     */
    public boolean markCursePaid() {
        if (!isCursed() || cursePaid || state != State.UNOPENED) {
            return false;
        }
        this.cursePaid = true;
        return true;
    }

    /**
     * Package-private authoritative open: transitions UNOPENED -> OPENING once
     * and rolls the stable 3-card reward offer once from seeded RNG.
     */
    RewardOffer open(Player player, RewardGenerator generator, Random rng) {
        return open(player, generator, rng, RiskRewardConfig.DEFAULT);
    }

    public RewardOffer open(Player player, RewardGenerator generator, Random rng, RiskRewardConfig riskConfig) {
        if (state == State.CLAIMED || player == null || !player.isAlive() || generator == null || rng == null) {
            return null;
        }
        if (state == State.OPENING) {
            return rolledOffer;
        }
        RewardOffer offer = generator.generateOffer(
                secretType.getRewardSource(), 0, player, rng, qualityTier, riskConfig);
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
    public void markClaimed() {
        if (state == State.OPENING) {
            this.state = State.CLAIMED;
        }
    }

    /**
     * Package-private deep clone resetting the chest to a brand-new UNOPENED instance
     * with the same stable identity, coordinates, risk modifier, and hidden type (used on scenario reset).
     */
    Chest copyUnopened() {
        return new Chest(id, x, y, secretType, riskType, curseSpec, guardingEnemyId, qualityTier);
    }

    /**
     * Package-private converter used by {@link ProceduralDungeonGenerator} to attach a risk modifier
     * to an already-placed chest without re-rolling its hidden category.
     */
    Chest withCurse(CurseSpec spec) {
        return createCursed(id, x, y, secretType, spec);
    }

    Chest withEliteGuard(String enemyId) {
        return createEliteGuarded(id, x, y, secretType, enemyId);
    }
}

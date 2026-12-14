package dungeon.game;

import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyAiConfig;
import dungeon.enemy.EnemyPathfinder;
import dungeon.enemy.EnemyTurnEvent;
import dungeon.enemy.EnemyTurnScheduler;
import dungeon.enemy.RoleBehavior;
import dungeon.item.Armor;
import dungeon.item.Ammunition;
import dungeon.item.Firearm;
import dungeon.item.ArcheryWeapon;
import dungeon.item.RangedWeapon;
import dungeon.item.Bomb;
import dungeon.item.Item;
import dungeon.item.KeyItem;
import dungeon.item.Weapon;
import dungeon.item.WeaponTrait;
import dungeon.reward.CapacityRewardDefinition;
import dungeon.reward.EquipmentRewardCard;
import dungeon.reward.RewardCard;
import dungeon.reward.RewardConfig;
import dungeon.reward.RewardGenerator;
import dungeon.reward.RewardOffer;
import dungeon.reward.RewardPreview;
import dungeon.reward.RewardSource;
import dungeon.reward.MasteryRewardCard;
import dungeon.reward.RiskRewardConfig;
import dungeon.skill.Skill;
import dungeon.skill.SkillCatalog;
import dungeon.skill.SkillPoolType;
import dungeon.skill.SkillRegistry;
import dungeon.skill.TacticalSkill;
import dungeon.trade.Merchant;
import dungeon.world.Chest;
import dungeon.world.ChestType;
import dungeon.world.CurseCostType;
import dungeon.world.CurseSpec;
import dungeon.world.Direction;
import dungeon.world.Door;
import dungeon.world.DungeonGenerationConfig;
import dungeon.world.DungeonMap;
import dungeon.world.DungeonMapFactory;
import dungeon.world.FixedFloor1MapFactory;
import dungeon.world.ProceduralDungeonGenerator;
import dungeon.world.RiskPrompt;
import dungeon.world.RunFloorFactory;
import dungeon.world.SeedCode;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Locale;
import java.util.Random;
import java.util.function.Consumer;

public class Game {
    private static final int MAX_LOG_ENTRIES = 8;

    private record PendingRewardRequest(RewardSource source, int sourceLevel, RewardOffer prebuiltOffer) {}

    private final boolean replaySeedOnReset;
    private final AdventurerClass adventurerClass;
    private final RewardConfig rewardConfig;
    private final RiskRewardConfig riskConfig;
    private final SkillRegistry skillRegistry;
    private final RewardGenerator rewardGenerator;
    private final EnemyAiConfig aiConfig;
    private final EnemyTurnScheduler enemyScheduler;
    private final DungeonMapFactory mapFactory;
    private final DungeonMap initialScenarioMap;
    private final DungeonMap pristineScenarioSnapshot;
    private final boolean overrideStartCoords;
    private final int overrideStartX;
    private final int overrideStartY;
    private final Direction overrideStartDirection;
    private final String scenarioId;
    private final String scenarioTitle;
    private final Consumer<Game> scenarioResetPreparer;
    private boolean consumedInitialScenarioMap;
    private long seed;
    private Random gameplayRng;
    private Random combatRng;
    private String heavyTargetId;
    private int lastFootworkTurn;
    private boolean gunAlarm;
    private ProjectileShot lastProjectileShot;

    public boolean isGunAlarmActive() { return gunAlarm; }

    public ProjectileShot getLastProjectileShot() { return lastProjectileShot; }

    private DungeonMap map;
    private int floorNumber = 1;
    private Player player;
    private GameMode mode;
    private boolean running;
    private int commandCount;
    private int worldTurn;
    private Random accessoryRng;
    private final List<String> gearEvents = new java.util.ArrayList<>(3);

    public List<String> gearEvents() { return List.copyOf(gearEvents); }
    private void gearEvent(String text) {
        gearEvents.add(text);
        addLog(text);
    }
    private boolean resolvingWorldTurn;
    private boolean pendingDeferredChestEnemyPhase;
    private InventoryDecision inventoryDecision;
    public InventoryDecision getInventoryDecision() { return inventoryDecision; }
    private List<EnemyTurnEvent> lastTurnEvents;
    private final List<EnemyTurnEvent> pendingEnemyReactions = new ArrayList<>();
    private int lastLavaDamage;
    private int lastBurnDamage;
    private final ArrayList<String> messageLog;
    private final ArrayList<String> unlockedDoorOrder;
    private final ArrayList<String> defeatedEnemyCoords;
    private final ArrayDeque<PendingRewardRequest> pendingRewardQueue;
    private RiskPrompt activeRiskPrompt;
    private RewardOffer activeRewardOffer;
    private Chest activeRewardChest;
    private RewardCard lastClaimedRewardCard;

    /**
     * Default production constructor: starts a fresh random dungeon layout & size run.
     * Calling {@link #reset()} starts a brand-new random seed and fresh map.
     */
    public Game() {
        this(nextDefaultSeed(), false, RewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY,
                EnemyAiConfig.DEFAULT, new ProceduralDungeonGenerator(DungeonGenerationConfig.DEFAULT, EnemyAiConfig.DEFAULT),
                null, false, 0, 0, Direction.NORTH);
    }

    /**
     * Explicit seeded procedural dungeon run. Replays the same seed on {@link #reset()}
     * for reproducible debugging and seeded verification scenarios.
     */
    public Game(long seed) {
        this(seed, true, RewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY,
                EnemyAiConfig.DEFAULT, new ProceduralDungeonGenerator(DungeonGenerationConfig.DEFAULT, EnemyAiConfig.DEFAULT),
                null, false, 0, 0, Direction.NORTH);
    }

    public Game(long seed, RewardConfig rewardConfig) {
        this(seed, true, rewardConfig, SkillCatalog.DEFAULT_REGISTRY,
                EnemyAiConfig.DEFAULT, new ProceduralDungeonGenerator(DungeonGenerationConfig.DEFAULT, EnemyAiConfig.DEFAULT),
                null, false, 0, 0, Direction.NORTH);
    }

    public Game(long seed, RewardConfig rewardConfig, SkillRegistry skillRegistry) {
        this(seed, true, rewardConfig, skillRegistry,
                EnemyAiConfig.DEFAULT, new ProceduralDungeonGenerator(DungeonGenerationConfig.DEFAULT, EnemyAiConfig.DEFAULT),
                null, false, 0, 0, Direction.NORTH);
    }

    public Game(long seed, RewardConfig rewardConfig, SkillRegistry skillRegistry, EnemyAiConfig aiConfig) {
        this(seed, true, rewardConfig, skillRegistry,
                aiConfig, new ProceduralDungeonGenerator(DungeonGenerationConfig.DEFAULT, aiConfig),
                null, false, 0, 0, Direction.NORTH);
    }

    public Game(long seed, DungeonGenerationConfig genConfig, boolean replaySeedOnReset) {
        this(seed, replaySeedOnReset, RewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY,
                EnemyAiConfig.DEFAULT, new ProceduralDungeonGenerator(genConfig, EnemyAiConfig.DEFAULT),
                null, false, 0, 0, Direction.NORTH);
    }

    /** Starts a fresh random run using the provided generation config (Restart generates a new random seed). */
    public static Game createRandomRun(DungeonGenerationConfig genConfig) {
        return new Game(nextDefaultSeed(), false, RewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY,
                EnemyAiConfig.DEFAULT, new ProceduralDungeonGenerator(genConfig, EnemyAiConfig.DEFAULT),
                null, false, 0, 0, Direction.NORTH);
    }

    public static Game createClassRun(AdventurerClass adventurerClass) {
        return createClassRun(nextDefaultSeed(), false, adventurerClass);
    }

    public static Game createClassRun(long seed, boolean replaySeedOnReset, AdventurerClass adventurerClass) {
        if (adventurerClass == null || !AdventurerClass.PLAYABLE.contains(adventurerClass)) {
            throw new IllegalArgumentException("Choose a playable class.");
        }
        return new Game(seed, replaySeedOnReset, RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT,
                SkillCatalog.DEFAULT_REGISTRY, EnemyAiConfig.DEFAULT,
                new ProceduralDungeonGenerator(DungeonGenerationConfig.DEFAULT, EnemyAiConfig.DEFAULT),
                null, false, 0, 0, Direction.NORTH, null, null, null, adventurerClass);
    }

    /** Starts a seeded procedural run with explicit reset-replay policy. */
    public static Game createSeededRun(long seed, DungeonGenerationConfig genConfig, boolean replaySeedOnReset) {
        return new Game(seed, replaySeedOnReset, RewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY,
                EnemyAiConfig.DEFAULT, new ProceduralDungeonGenerator(genConfig, EnemyAiConfig.DEFAULT),
                null, false, 0, 0, Direction.NORTH);
    }

    /**
     * Explicit deterministic 35x25 Floor 1 geometry fixture for legacy geometry tests and the
     * ordinary win-route. Uses current gameplay rules (NOT a legacy gameplay rules mode).
     */
    public static Game createFixedMapFixture() {
        return new Game(nextDefaultSeed(), false, RewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY,
                EnemyAiConfig.DEFAULT, FixedFloor1MapFactory.INSTANCE,
                null, false, 0, 0, Direction.NORTH);
    }

    public static Game createFixedMapFixture(long seed) {
        return createFixedMapFixture(seed, RewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY, EnemyAiConfig.DEFAULT);
    }

    public static Game createFixedMapFixture(long seed, RewardConfig rewardConfig) {
        return createFixedMapFixture(seed, rewardConfig, SkillCatalog.DEFAULT_REGISTRY, EnemyAiConfig.DEFAULT);
    }

    public static Game createFixedMapFixture(long seed, RewardConfig rewardConfig, SkillRegistry skillRegistry) {
        return createFixedMapFixture(seed, rewardConfig, skillRegistry, EnemyAiConfig.DEFAULT);
    }

    public static Game createFixedMapFixture(long seed, RewardConfig rewardConfig,
                                             SkillRegistry skillRegistry, EnemyAiConfig aiConfig) {
        return new Game(seed, true, rewardConfig, skillRegistry, aiConfig,
                FixedFloor1MapFactory.INSTANCE, null, false, 0, 0, Direction.NORTH);
    }

    /**
     * Test-only factory for running isolated deterministic map/AI scenarios without altering
     * production content or adding production debug controls. Captures a pristine snapshot of
     * {@code scenarioMap} so every subsequent {@link #reset()} reconstructs a brand-new independent map.
     */
    public static Game createTestScenario(long seed, DungeonMap scenarioMap,
                                          int startX, int startY, Direction startDirection,
                                          RewardConfig rewardConfig, SkillRegistry skillRegistry,
                                          EnemyAiConfig aiConfig) {
        return createTestScenario(seed, scenarioMap, startX, startY, startDirection,
                rewardConfig, RiskRewardConfig.DEFAULT, skillRegistry, aiConfig);
    }

    public static Game createTestScenario(long seed, DungeonMap scenarioMap,
                                          int startX, int startY, Direction startDirection,
                                          RewardConfig rewardConfig, RiskRewardConfig riskConfig,
                                          SkillRegistry skillRegistry, EnemyAiConfig aiConfig) {
        if (scenarioMap == null) {
            throw new IllegalArgumentException("scenarioMap cannot be null");
        }
        return new Game(seed, true, rewardConfig, riskConfig, skillRegistry, aiConfig,
                null, scenarioMap, true,
                startX, startY, startDirection != null ? startDirection : Direction.NORTH,
                null, null, null);
    }

    public static Game createClassScenario(String id, String title, long seed, DungeonMap map,
                                           AdventurerClass hero, Consumer<Game> prepare) {
        return new Game(seed, true, RewardConfig.DEFAULT, RiskRewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY,
                EnemyAiConfig.DEFAULT, null, map, false, map.getStartX(), map.getStartY(),
                map.getStartDirection(), id, title, prepare, hero);
    }

    public static Game createPlayableScenario(
            String scenarioId,
            String scenarioTitle,
            long seed,
            DungeonMapFactory mapFactory,
            DungeonMap scenarioMap,
            boolean overrideStartCoords,
            int startX,
            int startY,
            Direction startDirection,
            RewardConfig rewardConfig,
            RiskRewardConfig riskConfig,
            SkillRegistry skillRegistry,
            EnemyAiConfig aiConfig,
            Consumer<Game> scenarioResetPreparer) {
        if (mapFactory == null && scenarioMap == null) {
            throw new IllegalArgumentException("Playable scenario requires either mapFactory or scenarioMap");
        }
        return new Game(seed, true, rewardConfig, riskConfig, skillRegistry, aiConfig,
                mapFactory, scenarioMap, overrideStartCoords, startX, startY,
                startDirection != null ? startDirection : Direction.NORTH,
                scenarioId, scenarioTitle, scenarioResetPreparer);
    }

    private Game(long initialSeed, boolean replaySeedOnReset, RewardConfig rewardConfig,
                 SkillRegistry skillRegistry, EnemyAiConfig aiConfig,
                 DungeonMapFactory mapFactory, DungeonMap scenarioMap,
                 boolean overrideStartCoords, int startX, int startY, Direction startDirection) {
        this(initialSeed, replaySeedOnReset, rewardConfig, RiskRewardConfig.DEFAULT,
                skillRegistry, aiConfig, mapFactory, scenarioMap,
                overrideStartCoords, startX, startY, startDirection,
                null, null, null);
    }

    private Game(long initialSeed, boolean replaySeedOnReset, RewardConfig rewardConfig,
                 RiskRewardConfig riskConfig,
                 SkillRegistry skillRegistry, EnemyAiConfig aiConfig,
                 DungeonMapFactory mapFactory, DungeonMap scenarioMap,
                 boolean overrideStartCoords, int startX, int startY, Direction startDirection,
                 String scenarioId, String scenarioTitle, Consumer<Game> scenarioResetPreparer) {
        this(initialSeed, replaySeedOnReset, rewardConfig, riskConfig, skillRegistry, aiConfig, mapFactory, scenarioMap,
                overrideStartCoords, startX, startY, startDirection, scenarioId, scenarioTitle, scenarioResetPreparer,
                AdventurerClass.WANDERER);
    }

    private Game(long initialSeed, boolean replaySeedOnReset, RewardConfig rewardConfig, RiskRewardConfig riskConfig,
                 SkillRegistry skillRegistry, EnemyAiConfig aiConfig, DungeonMapFactory mapFactory,
                 DungeonMap scenarioMap, boolean overrideStartCoords, int startX, int startY, Direction startDirection,
                 String scenarioId, String scenarioTitle, Consumer<Game> scenarioResetPreparer,
                 AdventurerClass adventurerClass) {
        this.adventurerClass = adventurerClass;
        this.replaySeedOnReset = replaySeedOnReset;
        this.rewardConfig = rewardConfig != null ? rewardConfig : RewardConfig.DEFAULT;
        this.riskConfig = riskConfig != null ? riskConfig : RiskRewardConfig.DEFAULT;
        this.skillRegistry = skillRegistry != null ? skillRegistry : SkillCatalog.DEFAULT_REGISTRY;
        this.rewardGenerator = new RewardGenerator(this.rewardConfig, this.skillRegistry);
        this.aiConfig = aiConfig != null ? aiConfig : EnemyAiConfig.DEFAULT;
        this.enemyScheduler = new EnemyTurnScheduler(this.aiConfig);
        DungeonMapFactory layout = mapFactory != null ? mapFactory
                : new ProceduralDungeonGenerator(DungeonGenerationConfig.DEFAULT, this.aiConfig, this.riskConfig);
        this.mapFactory = layout instanceof ProceduralDungeonGenerator ? new RunFloorFactory(layout) : layout;
        this.initialScenarioMap = scenarioMap;
        this.pristineScenarioSnapshot = scenarioMap != null ? scenarioMap.copyFresh() : null;
        this.consumedInitialScenarioMap = false;
        this.overrideStartCoords = overrideStartCoords;
        this.overrideStartX = startX;
        this.overrideStartY = startY;
        this.overrideStartDirection = startDirection != null ? startDirection : Direction.NORTH;
        this.scenarioId = scenarioId;
        this.scenarioTitle = scenarioTitle;
        this.scenarioResetPreparer = scenarioResetPreparer;
        this.seed = initialSeed;
        this.messageLog = new ArrayList<>();
        this.unlockedDoorOrder = new ArrayList<>();
        this.defeatedEnemyCoords = new ArrayList<>();
        this.pendingRewardQueue = new ArrayDeque<>();
        resetInternal(initialSeed);
    }

    private static long nextDefaultSeed() {
        return SeedCode.randomSeed();
    }

    public boolean isReplaySeedOnReset() {
        return replaySeedOnReset;
    }

    public final void reset() {
        long runSeed = replaySeedOnReset ? this.seed : nextDefaultSeed();
        resetInternal(runSeed);
    }

    public void reset(long newSeed) {
        resetInternal(newSeed);
    }

    /** Always starts a fresh random run with a brand-new seed regardless of replaySeedOnReset. */
    public void restartFreshRandom() {
        resetInternal(nextDefaultSeed());
    }

    private void resetInternal(long runSeed) {
        runSeed = SeedCode.normalize(runSeed);
        this.seed = runSeed;
        this.floorNumber = 1;
        // Dedicated reward RNG stream isolated from topology/placement/cosmetic animation
        this.gameplayRng = new Random(ProceduralDungeonGenerator.mix64(runSeed ^ 0x4D5E6F778899AA04L));
        accessoryRng = new Random(ProceduralDungeonGenerator.mix64(runSeed ^ 0x135AC71D4E28L));
        this.combatRng = new Random(ProceduralDungeonGenerator.mix64(runSeed ^ 0x7BA8392C31AA19F4L));
        this.heavyTargetId = null;
        this.lastFootworkTurn = -1;
        gunAlarm = false;
        if (this.initialScenarioMap != null) {
            if (!this.consumedInitialScenarioMap) {
                this.consumedInitialScenarioMap = true;
                this.map = this.initialScenarioMap;
            } else {
                // Reconstruct a brand-new independent map (fresh doors, chests, floor items, HP, enemies, AI)
                this.map = this.pristineScenarioSnapshot.copyFresh();
            }
        } else {
            this.map = this.mapFactory.createMap(runSeed, this.rewardConfig);
        }
        this.floorNumber = map.getFloorNumber();
        int sx = overrideStartCoords ? overrideStartX : this.map.getStartX();
        int sy = overrideStartCoords ? overrideStartY : this.map.getStartY();
        Direction sDir = overrideStartCoords ? overrideStartDirection : this.map.getStartDirection();
        this.player = new Player(sx, sy, sDir,
                this.rewardConfig, this.skillRegistry,
                new Random(ProceduralDungeonGenerator.mix64(runSeed ^ 0x5E6F778899AABB05L)), adventurerClass);
        player.setFloorNumber(floorNumber);
        this.mode = GameMode.EXPLORE;
        this.running = true;
        this.commandCount = 0;
        this.worldTurn = 0;
        this.resolvingWorldTurn = false;
        this.pendingDeferredChestEnemyPhase = false;
        this.inventoryDecision=null;
        clearActionEvents();
        this.messageLog.clear();
        this.unlockedDoorOrder.clear();
        this.defeatedEnemyCoords.clear();
        this.pendingRewardQueue.clear();
        this.activeRiskPrompt = null;
        this.activeRewardOffer = null;
        this.activeRewardChest = null;
        this.lastClaimedRewardCard = null;
        this.map.updateDiscovery(player.getX(), player.getY(), player.getDirection());
        addLog("Entered Floor " + floorNumber + ": " + map.getBiome().getTitle() + " (Seed: " + getSeedCode() + ", " + map.getWidth() + "x" + map.getHeight()
                + "). Reach the stairs down at (" + map.getStairsX() + ", " + map.getStairsY() + ").");
        addLog("Use W (Forward/Attack/Open), S (Step Back), A/D (Turn), I (Inventory), M (Map), QUIT + Enter.");
        if (this.scenarioResetPreparer != null) {
            this.scenarioResetPreparer.accept(this);
        }
    }

    public String getScenarioId() {
        return scenarioId;
    }

    public String getScenarioTitle() {
        return scenarioTitle;
    }

    public boolean isReviewScenario() {
        return scenarioId != null && !scenarioId.isEmpty();
    }

    public long getSeed() {
        return seed;
    }
    public String getSeedCode() { return SeedCode.encode(seed); }

    public RewardConfig getRewardConfig() {
        return rewardConfig;
    }

    public RiskRewardConfig getRiskConfig() {
        return riskConfig;
    }

    public RiskPrompt getActiveRiskPrompt() {
        return activeRiskPrompt;
    }

    public boolean isRiskPromptActive() {
        return mode == GameMode.RISK_CONFIRM && activeRiskPrompt != null;
    }

    public SkillRegistry getSkillRegistry() {
        return skillRegistry;
    }

    public EnemyAiConfig getAiConfig() {
        return aiConfig;
    }

    public DungeonMap getMap() {
        return map;
    }

    public int getFloorNumber() { return floorNumber; }
    public boolean isEndlessRun() { return mapFactory instanceof RunFloorFactory && initialScenarioMap == null; }

    private void descend() {
        // Same Player and global turn/RNG: no healing, rerolling, or loss of run upgrades.
        DungeonMap next = ((RunFloorFactory) mapFactory).createFloor(seed, floorNumber + 1, rewardConfig, player.getLevel());
        floorNumber++;
        map = next;
        player.effects.newFloor();
        gunAlarm = false;
        inventoryDecision=null;
        heavyTargetId = null;
        player.setFloorNumber(floorNumber);
        player.clearFloorKeys();
        player.relocate(map.getStartX(), map.getStartY(), map.getStartDirection());
        unlockedDoorOrder.clear();
        defeatedEnemyCoords.clear();
        pendingDeferredChestEnemyPhase = false;
        lastTurnEvents = Collections.emptyList();
        activeRiskPrompt = null;
        activeRewardChest = null;
        map.updateDiscovery(player.getX(), player.getY(), player.getDirection());
        addLog("Entered Floor " + floorNumber + ": " + map.getBiome().getTitle() + ". No return to the previous floor.");
        if (map.isStairsSealed()) addLog("Defeat " + map.getBoss().getName() + " to unseal the stairs.");
    }

    public Player getPlayer() {
        return player;
    }

    public GameMode getMode() {
        return mode;
    }

    public boolean isRunning() {
        return running;
    }

    public boolean isWon() {
        return mode == GameMode.VICTORY;
    }

    public boolean isGameOver() {
        return mode == GameMode.GAME_OVER;
    }

    public int getCommandCount() {
        return commandCount;
    }

    /** Authoritative world-turn counter independent of commandCount and Swing Timer. */
    public int getWorldTurn() {
        return worldTurn;
    }

    public boolean isPendingDeferredChestEnemyPhase() {
        return pendingDeferredChestEnemyPhase;
    }

    /** Immutable list of enemy-phase events produced during the most recent handleCommand call. */
    public int getLastLavaDamage() { return lastLavaDamage; }
    public int getLastBurnDamage() { return lastBurnDamage; }

    public List<EnemyTurnEvent> getLastTurnEvents() {
        return lastTurnEvents;
    }

    /**
     * Returns true while an enemy is adjacent, winding up, or actively pursuing the player,
     * disabling WP skill learning to prevent free mid-combat upgrades (ordinary Skill viewing stays free).
     */
    public boolean isInClosePursuitOrAdjacentThreat() {
        if (player == null || !player.isAlive() || map == null) {
            return false;
        }
        int px = player.getX();
        int py = player.getY();
        for (Enemy enemy : map.getEnemies()) {
            if (!enemy.isAlive() || enemy.isDormant()) {
                continue;
            }
            if (EnemyPathfinder.manhattan(enemy.getX(), enemy.getY(), px, py) == 1) {
                return true;
            }
            if (enemy.isWindingUp()) {
                return true;
            }
            if (!enemy.isGuard() && enemy.isAlerted()) {
                return true;
            }
        }
        return false;
    }

    public boolean hasPendingRewards() {
        return activeRewardOffer != null || !pendingRewardQueue.isEmpty();
    }

    public int getPendingRewardCount() {
        return (activeRewardOffer != null ? 1 : 0) + pendingRewardQueue.size();
    }

    public RewardOffer getActiveRewardOffer() {
        return activeRewardOffer;
    }

    public Chest getActiveRewardChest() {
        return activeRewardChest;
    }

    public RewardCard getLastClaimedRewardCard() {
        return lastClaimedRewardCard;
    }

    public List<String> getMessageLog() {
        return Collections.unmodifiableList(messageLog);
    }

    public String getLastMessage() {
        if (messageLog.isEmpty()) {
            return "";
        }
        return messageLog.get(messageLog.size() - 1);
    }

    public List<String> getUnlockedDoorOrder() {
        return Collections.unmodifiableList(unlockedDoorOrder);
    }

    public List<String> getDefeatedEnemyCoords() {
        return Collections.unmodifiableList(defeatedEnemyCoords);
    }

    private void addLog(String message) {
        if (message == null || message.isEmpty()) {
            return;
        }
        messageLog.add(message);
        while (messageLog.size() > MAX_LOG_ENTRIES) {
            messageLog.remove(0);
        }
    }

    private void clearPendingRewards() {
        inventoryDecision=null;
        activeRiskPrompt = null;
        activeRewardOffer = null;
        activeRewardChest = null;
        pendingDeferredChestEnemyPhase = false;
        pendingRewardQueue.clear();
    }

    /**
     * Awards base EXP through the authoritative progression pipeline, applying the
     * player's EXP multiplier + fractional carry and enqueueing one mandatory
     * level-up reward offer per level gained.
     * When invoked during a paid world turn, activation of GameMode.REWARD is deferred
     * until after the committed enemy phase finishes (and cleared if the player dies).
     */
    public int grantExp(int baseAmount) {
        if (!player.isAlive() || mode == GameMode.GAME_OVER) {
            clearPendingRewards();
            if (!player.isAlive()) {
                mode = GameMode.GAME_OVER;
            }
            return 0;
        }
        if (baseAmount <= 0) {
            return 0;
        }
        int levelBefore = player.getLevel();
        int levelsGained = player.gainExp(baseAmount);
        if (levelsGained > 0 && player.isAlive() && mode != GameMode.GAME_OVER) {
            for (int lv = levelBefore + 1; lv <= player.getLevel(); lv++) {
                enqueueRewardRequest(RewardSource.LEVEL_UP, lv);
                if (adventurerClass.offersMasteryAt(lv)) enqueueRewardRequest(RewardSource.MASTERY, lv);
            }
        }
        return levelsGained;
    }

    void enqueueRewardRequest(RewardSource source, int sourceLevel) {
        if (source == null || !player.isAlive() || mode == GameMode.GAME_OVER) {
            return;
        }
        pendingRewardQueue.addLast(new PendingRewardRequest(source, sourceLevel, null));
        if (!resolvingWorldTurn) {
            activateNextRewardOfferIfNeeded();
        }
    }

    /**
     * Package-private helper for deterministic review scenario setup only.
     * Enqueues a real {@link RewardOffer} built from production {@link RewardCatalog}
     * definitions so card reveal secrecy, selection, confirmation, and queue order
     * execute through the authoritative {@link Game} engine.
     */
    public void enqueueScenarioRewardOffer(RewardOffer offer) {
        if (offer == null || !player.isAlive() || mode == GameMode.GAME_OVER) {
            return;
        }
        pendingRewardQueue.addLast(new PendingRewardRequest(offer.getSource(), offer.getSourceLevel(), offer));
        if (!resolvingWorldTurn) {
            activateNextRewardOfferIfNeeded();
        }
    }

    private void activateNextRewardOfferIfNeeded() {
        if (!player.isAlive() || mode == GameMode.GAME_OVER) {
            clearPendingRewards();
            mode = GameMode.GAME_OVER;
            return;
        }
        while (activeRewardOffer == null && !pendingRewardQueue.isEmpty()) {
            PendingRewardRequest next = pendingRewardQueue.pollFirst();
            RewardOffer generated = next.prebuiltOffer();
            if (generated == null) {
                generated = next.source() == RewardSource.MASTERY
                        ? MasteryRewardCard.offer(adventurerClass, next.sourceLevel())
                        : rewardGenerator.generateOffer(next.source(), next.sourceLevel(), player, gameplayRng);
            }
            if (generated != null) {
                activeRewardOffer = generated;
                mode = GameMode.REWARD;
            }
        }
    }

    /**
     * Commits 1 authoritative world turn and runs the enemy phase via {@link EnemyTurnScheduler}.
     * If the player falls during the enemy phase, pending rewards are cleared and GAME_OVER takes priority.
     * If the player survives and level-up rewards were queued, REWARD mode activates AFTER the enemy phase.
     */
    private void commitPaidWorldTurn(Enemy provokedEnemy) {
        commitPaidWorldTurn(provokedEnemy, Armor.Trait.STANDARD);
    }

    private void commitPaidWorldTurn(Enemy provokedEnemy, Armor.Trait armorTrigger) {
        if (!player.isAlive() || mode == GameMode.GAME_OVER || mode == GameMode.VICTORY) {
            return;
        }
        worldTurn++;
        player.prepareArmorGuard(armorTrigger);
        try {
            executeEnemyPhase(provokedEnemy);
        } finally {
            int absorbed = player.finishArmorGuard();
            if (absorbed > 0) addLog(player.getEquippedArmor().getName() + " blocked " + absorbed + " damage.");
        }
        finalizePostTurnMode();
    }

    private void executeEnemyPhase(Enemy provokedEnemy) {
        if (!player.isAlive() || mode == GameMode.GAME_OVER || mode == GameMode.VICTORY) {
            lastTurnEvents = Collections.emptyList();
            return;
        }
        player.effects.startPhase(worldTurn);
        tickDamageOverTime(false);
        if (map.getWardenArena() != null && !map.isStairsSealed()) {
            map.getWardenArena().onBossDefeated();
        }
        if (player.isAlive()) {
            applySporeCloud();
            applyAmmunitionStatuses();
            player.effects.spread(map, worldTurn, this::finishSkillKill, this::gearEvent);
        }
        List<EnemyTurnEvent> events = enemyScheduler.runEnemyPhase(map, player, worldTurn, provokedEnemy, gunAlarm);
        if (!pendingEnemyReactions.isEmpty()) {
            pendingEnemyReactions.addAll(events);
            events = List.copyOf(pendingEnemyReactions);
            pendingEnemyReactions.clear();
        }
        lastTurnEvents = events;
        for (EnemyTurnEvent ev : events) {
            player.effects.observe(ev, this::gearEvent);
            switch (ev.kind()) {
                case ALERTED:
                    addLog(ev.enemyName() + " spots you!");
                    break;
                case MOVED:
                    if (ev.newlyAlerted()) {
                        addLog(ev.enemyName() + " spots you and closes in!");
                    }
                    break;
                case WINDUP:
                    Enemy winding = map.getEnemyById(ev.enemyId());
                    String aim = winding != null && winding.hasThornAim()
                            ? " marks the tile for a thorn volley. Step off the mark!"
                            : winding != null && winding.getBehavior() == RoleBehavior.MAGE
                            ? " marks tile (" + winding.getAimedX() + ", " + winding.getAimedY() + ")! Move to dodge."
                            : winding != null && winding.getBehavior() == RoleBehavior.ARCHER ? " draws its bow!" : " winds up to strike!";
                    addLog(ev.enemyName() + aim);
                    break;
                case STRUCK_PLAYER:
                    addLog(ev.enemyName() + " strikes you for " + ev.damageToPlayer()
                            + " damage (Your HP: " + ev.playerHpAfter() + "/" + player.getMaxHp() + ").");
                    break;
                case WARDEN_WARN:
                    break;
                case WARDEN_CRASH, WARDEN_BRAKE, WARDEN_PILLAR:
                    if (ev.kind() == EnemyTurnEvent.Kind.WARDEN_PILLAR) addLog("The pillar shatters.");
                    if (ev.hitPlayer()) addLog("The Gate Warden hits you for " + ev.damageToPlayer() + " damage.");
                    else recordArcaneImpact(true);
                    break;
                case DRAGON_WARN:
                    addLog("The Dragon takes a breath. Move off the marked tile!");
                    break;
                case DRAGON_RETREAT:
                    int distance = EnemyPathfinder.manhattan(ev.fromX(), ev.fromY(), ev.toX(), ev.toY());
                    addLog("The Dragon retreats " + distance + (distance == 1 ? " tile." : " tiles."));
                    break;
                case DRAGON_BREATH:
                    if (ev.hitPlayer()) addLog("Dragon fire hits you for " + ev.damageToPlayer() + " damage and inflicts Burn.");
                    else {
                        addLog("You dodge the Dragon's fire. Counter while it recovers!");
                        recordArcaneImpact(true);
                    }
                    addLog("Lava covers the impact tile and its open neighbors.");
                    break;
                case TREANT_WARN:
                    addLog("Hollow Treant marks the ground. Step away from the roots!");
                    break;
                case TREANT_SWEEP, TREANT_SLAM:
                    if (ev.hitPlayer()) addLog("The roots hit you for " + ev.damageToPlayer() + " damage.");
                    else recordArcaneImpact(true);
                    if (ev.kind() == EnemyTurnEvent.Kind.TREANT_SLAM && map.getTreantArena().isBarkOpen()) {
                        addLog("The roots catch on a trunk. The Treant's bark opens!");
                    }
                    break;
                case LOST_TARGET:
                    addLog(ev.enemyName() + " loses track of you and stops.");
                    break;
            }
        }
    }

    private void tickDamageOverTime(boolean onStairs) {
        int poisonDamage = player.tickPoison();
        if (poisonDamage > 0) addLog("Poison deals " + poisonDamage + " damage"
                + (onStairs ? " on the stairs." : " (" + player.getPoisonTurns() + " turns left)."));
        // Tick before enemies act so newly applied Burn starts on the next paid turn.
        lastBurnDamage = player.tickBurn();
        if (lastBurnDamage > 0) addLog("Burn deals " + lastBurnDamage + " damage (" + player.getBurnTurns() + " turns left).");
    }

    private void finalizePostTurnMode() {
        if (!player.isAlive()) {
            clearPendingRewards();
            mode = GameMode.GAME_OVER;
            addLog("You have fallen in the Sunken Ward. Press R to restart or QUIT to exit.");
            return;
        }
        if (mode != GameMode.VICTORY && hasPendingRewards()) {
            activateNextRewardOfferIfNeeded();
        }
    }

    private void clearActionEvents() {
        lastProjectileShot = null;
        lastTurnEvents = Collections.emptyList();
        pendingEnemyReactions.clear();
        lastLavaDamage = 0;
        lastBurnDamage = 0;
    }

    public boolean handleCommand(String rawInput) {
        gearEvents.clear();
        clearActionEvents();
        if (rawInput == null) {
            running = false;
            return false;
        }
        if (!running) {
            return false;
        }
        commandCount++;
        String cleaned = rawInput;
        if (!cleaned.isEmpty() && cleaned.charAt(0) == '\uFEFF') {
            cleaned = cleaned.substring(1);
        }
        String cmd = cleaned.trim().toUpperCase(Locale.ROOT);
        if (cmd.isEmpty()) {
            return running;
        }
        if (!cmd.equals("W") && !cmd.equals("I") && !cmd.equals("M") && !cmd.startsWith("VIEW ") && !cmd.equals("0")) heavyTargetId = null;

        // Game Over always takes priority over exploration or pending rewards.
        if (!player.isAlive() && mode != GameMode.GAME_OVER) {
            clearPendingRewards();
            mode = GameMode.GAME_OVER;
        }
        if(inventoryDecision!=null && mode!=GameMode.GAME_OVER) { handleInventoryDecision(cmd); return running; }
        if (mode != GameMode.GAME_OVER && mode != GameMode.VICTORY && hasPendingRewards()) {
            activateNextRewardOfferIfNeeded();
            if (activeRewardOffer != null) {
                mode = GameMode.REWARD;
            }
        }

        switch (mode) {
            case VICTORY:
            case GAME_OVER:
                handleEndScreenCommand(cmd);
                break;
            case RISK_CONFIRM:
                handleRiskConfirmCommand(cmd);
                break;
            case REWARD:
                handleRewardCommand(cmd);
                break;
            case FUSION:
                handleFusionCommand(cmd);
                break;
            case TRADE:
                handleTradeCommand(cmd);
                break;
            case INVENTORY:
                handleInventoryCommand(cmd);
                break;
            case MAP:
                handleMapCommand(cmd);
                break;
            case EXPLORE:
            default:
                handleExploreCommand(cmd);
                break;
        }
        return running;
    }

    private void handleEndScreenCommand(String cmd) {
        if ("R".equals(cmd)) {
            reset();
            return;
        }
        if ("QUIT".equals(cmd)) {
            running = false;
            return;
        }
        addLog("Game ended. Press R to restart Floor 1 or QUIT to exit.");
    }

    private void handleRewardCommand(String cmd) {
        if ("QUIT".equals(cmd)) {
            running = false;
            return;
        }
        if (!player.isAlive()) {
            clearPendingRewards();
            mode = GameMode.GAME_OVER;
            addLog("You have fallen in the Sunken Ward. Press R to restart or QUIT to exit.");
            return;
        }
        activateNextRewardOfferIfNeeded();
        if (activeRewardOffer == null) {
            mode = GameMode.EXPLORE;
            return;
        }

        if(cmd.equals("DISMISS") || cmd.equals("ESC") || cmd.equals("ESCAPE")) { dismissActiveReward();return; }
        if ("CONFIRM".equals(cmd) || "ENTER".equals(cmd)) {
            confirmActiveReward();
            return;
        }
        if (cmd.startsWith("REVEAL ")) {
            Integer slot = parseCardSlot(cmd.substring("REVEAL ".length()).trim());
            if (slot != null) {
                revealActiveRewardCard(slot - 1);
            } else {
                addLog("Specify card 1-" + activeRewardOffer.getCardCount() + " to reveal.");
            }
            return;
        }
        if (cmd.startsWith("SELECT ")) {
            Integer slot = parseCardSlot(cmd.substring("SELECT ".length()).trim());
            if (slot != null) {
                selectActiveRewardCard(slot - 1);
            } else {
                addLog("Specify card 1-" + activeRewardOffer.getCardCount() + " to select.");
            }
            return;
        }

        Integer slot = parseCardSlot(cmd);
        if (slot != null) {
            int idx = slot - 1;
            if (!activeRewardOffer.isRevealed(idx)) {
                revealActiveRewardCard(idx);
            } else if (activeRewardOffer.areAllRevealed()) {
                selectActiveRewardCard(idx);
            } else {
                addLog("Card " + slot + " is already revealed. Reveal all remaining cards first.");
            }
            return;
        }

        addLog("Mandatory reward choice pending. Reveal cards (1-" + activeRewardOffer.getCardCount()
                + "), select one, then press Enter or CONFIRM.");
    }

    private Integer parseCardSlot(String token) {
        if (token == null || token.isEmpty() || activeRewardOffer == null) {
            return null;
        }
        try {
            int slot = Integer.parseInt(token);
            if (slot >= 1 && slot <= activeRewardOffer.getCardCount()) {
                return slot;
            }
        } catch (NumberFormatException ignored) {
            return null;
        }
        return null;
    }

    private void revealActiveRewardCard(int index) {
        if (activeRewardOffer == null || !activeRewardOffer.isValidIndex(index)) {
            return;
        }
        if (activeRewardOffer.isRevealed(index)) {
            addLog("Card " + (index + 1) + " is already revealed.");
            return;
        }
        if (activeRewardOffer.revealCard(index)) {
            RewardCard card = activeRewardOffer.getRevealedCard(index);
            RewardPreview preview = card.preview(player);
            String detail = CapacityRewardDefinition.isCapacityCard(card)
                    ? card.getDescriptionForPlayer(player)
                    : preview.statLabel() + ": " + preview.formatTransition();
            addLog("Revealed Card " + (index + 1) + ": [" + card.getRarity().getLabel() + "] "
                    + card.getTitle() + " " + card.getHeadlineDeltaForPlayer(player)
                    + " (" + detail + ")");
        }
    }

    private void selectActiveRewardCard(int index) {
        if (activeRewardOffer == null || !activeRewardOffer.isValidIndex(index)) {
            return;
        }
        if (!activeRewardOffer.areAllRevealed()) {
            addLog("Reveal all " + activeRewardOffer.getCardCount() + " cards before selecting a reward.");
            return;
        }
        if (activeRewardOffer.selectCard(index)) {
            RewardCard card = activeRewardOffer.getSelectedCard();
            addLog("Selected Card " + (index + 1) + ": [" + card.getRarity().getLabel() + "] "
                    + card.getTitle() + " " + card.getHeadlineDeltaForPlayer(player) + ". Confirm to claim.");
        }
    }

    private void confirmActiveReward() {
        if (!player.isAlive()) {
            clearPendingRewards();
            mode = GameMode.GAME_OVER;
            return;
        }
        if (activeRewardOffer == null) {
            mode = GameMode.EXPLORE;
            return;
        }
        if (!activeRewardOffer.areAllRevealed()) {
            addLog("Reveal all " + activeRewardOffer.getCardCount() + " cards before confirming.");
            return;
        }
        if (activeRewardOffer.getSelectedIndex() < 0) {
            addLog("Select a card (1-" + activeRewardOffer.getCardCount() + ") before confirming.");
            return;
        }
        if(activeRewardOffer.getSelectedCard() instanceof EquipmentRewardCard gear && !player.canAddItem(gear.createItem())) {
            inventoryDecision=InventoryDecision.reward(gear.createItem());
            addLog("Inventory full. Replace a spare or leave the reward for later.");
            return;
        }
        RewardCard claimed = activeRewardOffer.claimSelected(player);
        if (claimed == null) {
            addLog("Unable to claim selected reward.");
            return;
        }
        finishReward(claimed);
    }

    private void finishReward(RewardCard claimed) {
        lastClaimedRewardCard=claimed;
        String summary = activeRewardOffer.getClaimSummary();
        addLog(claimed instanceof MasteryRewardCard ? summary
                : "Claimed [" + claimed.getRarity().getLabel() + "] " + claimed.getTitle() + ": " + summary);

        boolean wasChestReward = (activeRewardChest != null);
        if (activeRewardChest != null) {
            activeRewardChest.markClaimed();
            map.removeClaimedChest(activeRewardChest);
            activeRewardChest = null;
        }
        activeRewardOffer = null;

        // Finish the chest-open's already-paid world turn ONCE (never increment worldTurn again).
        if(wasChestReward && !pendingDeferredChestEnemyPhase) {
            mode=GameMode.EXPLORE;
            commitPaidWorldTurn(null);
            if(!player.isAlive()) { clearPendingRewards();mode=GameMode.GAME_OVER;return; }
            if(mode==GameMode.GAME_OVER || mode==GameMode.VICTORY) return;
        }
        if (wasChestReward && pendingDeferredChestEnemyPhase) {
            pendingDeferredChestEnemyPhase = false;
            mode = GameMode.EXPLORE;
            executeEnemyPhase(null);
            if (!player.isAlive()) {
                clearPendingRewards();
                mode = GameMode.GAME_OVER;
                addLog("You have fallen in the Sunken Ward. Press R to restart or QUIT to exit.");
                return;
            }
        }

        activateNextRewardOfferIfNeeded();
        if (activeRewardOffer == null) {
            mode = player.isAlive() ? GameMode.EXPLORE : GameMode.GAME_OVER;
        } else {
            mode = GameMode.REWARD;
            addLog("Next reward ready: " + activeRewardOffer.getTitle()
                    + " (" + getPendingRewardCount() + " pending).");
        }
    }

    private void dismissActiveReward() {
        inventoryDecision=null;
        if(activeRewardOffer==null) return;
        if (activeRewardOffer.getSource() == RewardSource.MASTERY) {
            addLog("Choose a mastery to continue.");
            return;
        }
        boolean chest=activeRewardChest!=null;
        if(!chest) activeRewardOffer.skip();
        activeRewardOffer=null;activeRewardChest=null;mode=GameMode.EXPLORE;
        if(chest && pendingDeferredChestEnemyPhase) {
            pendingDeferredChestEnemyPhase=false;executeEnemyPhase(null);
            if(!player.isAlive()) { clearPendingRewards();mode=GameMode.GAME_OVER;return; }
        }
        addLog(chest?"Left the chest rewards for later.":"Skipped this level-up reward.");
        activateNextRewardOfferIfNeeded();
    }

    private void handleInventoryCommand(String cmd) {
        if ("QUIT".equals(cmd)) {
            running = false;
            return;
        }
        if(cmd.startsWith("DROP ")) {
            try {
                int index=Integer.parseInt(cmd.substring(5))-1;
                Item item=player.getInventory().get(index);
                if(item instanceof KeyItem || player.isEquipped(item)) {
                    addLog("Unequip first. Keys cannot be discarded.");return;
                }
                inventoryDecision = new InventoryDecision(InventoryDecision.Kind.DISCARD, item, -1, -1, false);
            } catch(IndexOutOfBoundsException | NumberFormatException e) { addLog("No such inventory item."); }
            return;
        }
        if ("0".equals(cmd)) {
            mode = GameMode.EXPLORE;
            addLog("Closed inventory.");
            return;
        }
        int selection;
        try {
            selection = Integer.parseInt(cmd);
        } catch (NumberFormatException e) {
            addLog("Invalid inventory command. Enter an item number, 0 to go back, or QUIT to exit.");
            return;
        }
        List<Item> items = player.getInventory();
        if (selection < 1 || selection > items.size()) {
            addLog("No item at slot " + selection + ". Enter 1-" + items.size() + " or 0 to return.");
            return;
        }
        Item chosen = items.get(selection - 1);
        if (chosen instanceof Bomb bomb) { useBomb(bomb); return; }
        Weapon beforeWeapon = player.getEquippedWeapon();
        Armor beforeArmor = player.getEquippedArmor();
        int beforeHp = player.getHp();
        int beforeMana = player.getMana();
        int beforeInvSize = items.size();

        String result = chosen.useFromInventory(player);
        addLog(result);

        boolean actionSucceeded = chosen instanceof dungeon.item.Accessory
                || (player.getEquippedWeapon() != beforeWeapon)
                || (player.getEquippedArmor() != beforeArmor)
                || (player.getHp() > beforeHp)
                || (player.getMana() > beforeMana)
                || (player.getInventory().size() < beforeInvSize);
        if (actionSucceeded) {
            commitPaidWorldTurn(null);
        }
    }

    private void takeCurrentFloorItem() {
        Item item=map.getFloorItemAt(player.getX(),player.getY());
        if(item==null) { addLog("No item here.");return; }
        if (item instanceof Ammunition) {
            if (pickupAmmunition(player.getX(), player.getY())) commitPaidWorldTurn(null);
            return;
        }
        if(!player.canAddItem(item)) {
            inventoryDecision=InventoryDecision.floor(item,player.getX(),player.getY(),false);
            addLog("Inventory full. Replace a spare or leave this item.");return;
        }
        player.addItem(item);map.takeFloorItemAt(player.getX(),player.getY());
        addLog("Picked up "+item.getLootLabel()+".");commitPaidWorldTurn(null);
    }

    private boolean pickupAmmunition(int x, int y) {
        Ammunition picked = map.takeAmmunitionAt(x, y, player.freeAmmunitionSlots());
        if (picked == null) {
            addLog("Ammunition pouch full.");
            return false;
        }
        player.addItem(picked);
        String remaining = map.getFloorItemAt(x, y) instanceof Ammunition rest
                ? " " + rest.quantity() + " left here." : "";
        addLog("Picked up " + picked.quantityLabel() + "." + remaining);
        return true;
    }

    private void handleInventoryDecision(String cmd) {
        InventoryDecision decision=inventoryDecision;
        if(cmd.equals("QUIT")) { running=false;return; }
        if(cmd.equals("BACK") || cmd.equals("CANCEL") || cmd.equals("0")) { inventoryDecision=null;return; }
        if(cmd.equals("DECLINE")) {
            inventoryDecision=null;
            if(decision.kind()==InventoryDecision.Kind.REWARD) dismissActiveReward();
            return;
        }
        if(decision.kind()==InventoryDecision.Kind.DISCARD) {
            if(!cmd.equals("CONFIRM")) return;
            Item item = decision.item();
            inventoryDecision = null;
            if (item instanceof KeyItem || !player.removeItem(item)) return;
            addLog("Discarded " + item.getName() + " permanently.");
            commitPaidWorldTurn(null);return;
        }
        if(!cmd.startsWith("REPLACE ")) return;
        try {
            Item outgoing=player.getInventory().get(Integer.parseInt(cmd.substring(8))-1);
            InventoryPolicy.Row row=InventoryPolicy.replacementRows(player,decision.item()).stream()
                    .filter(r -> r.item() == outgoing).findFirst().orElse(null);
            if(row==null) { addLog("Choose a spare from the same category.");return; }
            if(decision.kind()==InventoryDecision.Kind.REWARD) {
                RewardCard claimed=activeRewardOffer.replaceSelectedEquipment(player, outgoing);
                if(claimed!=null) { inventoryDecision=null;finishReward(claimed); }
            } else {
                if(map.getFloorItemAt(decision.x(),decision.y())!=decision.item()) { inventoryDecision=null;return; }
                if(player.replaceItem(outgoing, decision.item())) {
                    map.takeFloorItemAt(decision.x(),decision.y());inventoryDecision=null;
                    addLog("Replaced " + outgoing.getName() + " with " + decision.item().getName() + ".");
                    if(!decision.turnPaid()) commitPaidWorldTurn(null);
                }
            }
        } catch(IndexOutOfBoundsException | NumberFormatException e) { addLog("Choose a valid inventory item."); }
    }

    private void useBomb(Bomb bomb) {
        TacticalSkill targeting = new TacticalSkill("bomb_target", "Bomb", 1, 0, 0, bomb.getDamage(), 3, 0,
                TacticalSkill.Effect.FIRE_BOLT, SkillPoolType.CHEST_EXCLUSIVE, "");
        List<Enemy> targets = skillTargets(targeting);
        if (targets.isEmpty()) { addLog("No visible target ahead. Bomb kept."); return; }
        Enemy enemy = targets.get(0);
        resolvingWorldTurn = true;
        try {
            player.removeItem(bomb); enemy.engage();
            int dealt = damageEnemy(enemy, bomb.getDamage());
            addLog("Bomb hits " + enemy.getName() + " for " + dealt + ".");
            if (!enemy.isAlive()) {
                defeatedEnemyCoords.add(enemy.getX() + "," + enemy.getY());
                Enemy.Reward reward = claimDefeatReward(enemy);
                grantExp(reward.exp());
            }
            commitPaidWorldTurn(enemy.isAlive() ? enemy : null);
        } finally { resolvingWorldTurn = false; }
        finalizePostTurnMode();
    }

    private void handleMapCommand(String cmd) {
        if ("QUIT".equals(cmd)) {
            running = false;
            return;
        }
        if ("M".equals(cmd) || "0".equals(cmd)) {
            mode = GameMode.EXPLORE;
            addLog("Returned to dungeon view.");
            return;
        }
        addLog("Map view active. Press M or 0 to return, or QUIT to exit.");
    }

    public boolean isMerchantInReach() {
        int x = player.getX();
        int y = player.getY();
        return map.isMerchantAt(x, y)
                || map.isMerchantAt(x + player.getDirection().getDx(), y + player.getDirection().getDy());
    }

    private void openMerchant() {
        if (!isMerchantInReach()) {
            addLog("Face the wandering merchant to trade.");
        } else if (isInClosePursuitOrAdjacentThreat()) {
            addLog("Cannot trade while threatened.");
        } else {
            mode = GameMode.TRADE;
            addLog("Wandering Merchant. " + player.getGold() + " Gold.");
        }
    }

    private void handleTradeCommand(String cmd) {
        if ("QUIT".equals(cmd)) {
            running = false;
            return;
        }
        if ("T".equals(cmd) || "0".equals(cmd) || "ESCAPE".equals(cmd) || !isMerchantInReach()) {
            mode = GameMode.EXPLORE;
            addLog("Left the merchant.");
            return;
        }
        boolean buy = cmd.startsWith("BUY ");
        if (!buy && !cmd.startsWith("SELL ")) {
            addLog("Use BUY or SELL with an item number, or T to leave.");
            return;
        }
        try {
            int index = Integer.parseInt(cmd.substring(buy ? 4 : 5).trim()) - 1;
            Merchant merchant = map.getMerchant();
            addLog(buy ? merchant.buy(player, index) : merchant.sell(player, index));
        } catch (NumberFormatException ex) {
            addLog("Choose a valid item number.");
        }
    }

    public boolean isFusionTableInReach() {
        int x = player.getX();
        int y = player.getY();
        return map.isFusionTableAt(x, y)
                || map.isFusionTableAt(x + player.getDirection().getDx(), y + player.getDirection().getDy());
    }

    private void openFusionTable() {
        if (!isFusionTableInReach()) {
            addLog("Face the Fusion Table to use it.");
        } else if (isInClosePursuitOrAdjacentThreat()) {
            addLog("Cannot fuse while threatened.");
        } else {
            mode = GameMode.FUSION;
            addLog("Fusion Table. Combine two matching items to upgrade their rarity.");
        }
    }

    private void handleFusionCommand(String cmd) {
        if ("QUIT".equals(cmd)) {
            running = false;
            return;
        }
        if ("F".equals(cmd) || "0".equals(cmd) || "ESCAPE".equals(cmd) || !isFusionTableInReach()) {
            mode = GameMode.EXPLORE;
            addLog("Left the Fusion Table.");
            return;
        }
        String[] parts = cmd.split("\\s+");
        if (parts.length == 3 && "FUSE".equals(parts[0])) {
            List<Item> inventory = player.getInventory();
            try {
                Item first = inventory.get(Integer.parseInt(parts[1]) - 1);
                Item second = inventory.get(Integer.parseInt(parts[2]) - 1);
                Item result = player.fuseItems(first, second);
                if (result == null) {
                    addLog("Choose two of the same item and rarity below Legendary.");
                } else {
                    boolean equipped = player.isEquipped(result);
                    addLog("Fused into " + result.getLootLabel() + (equipped ? " and equipped it." : "."));
                }
                return;
            } catch (NumberFormatException | IndexOutOfBoundsException ignored) {
                // Fall through to usage guidance.
            }
        }
        addLog("Use FUSE with two inventory numbers, or F to leave.");
    }

    private Enemy.Reward claimDefeatReward(Enemy enemy) {
        if (enemy == map.getDragon()) map.getDragonArena().onBossDefeated();
        if (map.getTreantArena() != null && enemy == map.getBoss()) map.getTreantArena().onBossDefeated();
        if (!enemy.isRewardGranted()) {
            player.effects.defeated(enemy, worldTurn);
            int gold = map.getBoss() == enemy ? 15 : enemy.isElite() ? 10 : 4;
            player.addGold(gold);
            addLog("+" + gold + " Gold.");
        }
        return enemy.claimReward();
    }

    private int damageEnemy(Enemy enemy, int damage) {
        return directHit(enemy, damage, 0, null, 0, false);
    }

    private int directHit(Enemy enemy, int damage, int bypass, String spell, int cost, boolean melee) {
        int turn = worldTurn + 1;
        boolean primary = player.effects.firstHit(turn);
        int bonus = player.effects.direct(enemy, turn, spell, cost, melee, this::gearEvent);
        int dealt = damageEnemy(enemy, damage + bonus, turn, bypass);
        if (primary && dealt > 0) player.effects.afterHit(enemy, map, turn, accessoryRng, this::gearEvent);
        return dealt;
    }

    private int damageEnemy(Enemy enemy, int damage, int reactionTurn) {
        return damageEnemy(enemy, damage, reactionTurn, 0);
    }

    private int damageEnemy(Enemy enemy, int damage, int reactionTurn, int protectionBypass) {
        int protection = enemy.getBarkProtection();
        if (damage > 0 && map.getTreantArena() != null && enemy == map.getBoss()) {
            protection = map.getTreantArena().takeBarkProtectionForHit();
        }
        int protectedDamage = damage > 0 ? Math.max(1, damage - Math.max(0, protection - protectionBypass)) : damage;
        int dealt = enemy.takeDamage(protectedDamage);
        if (protectedDamage < damage) addLog(enemy.getName() + "'s bark absorbs " + (damage - protectedDamage) + " damage.");
        if (dealt > 0 && enemy.isAlive() && enemy == map.getDragon()) {
            EnemyTurnEvent retreat = map.getDragonArena().retreatAfterHit(map, enemy, player, reactionTurn);
            if (retreat != null) pendingEnemyReactions.add(retreat);
        }
        return dealt;
    }

    private void handleExploreCommand(String cmd) {
        if (!player.isAlive()) {
            clearPendingRewards();
            mode = GameMode.GAME_OVER;
            return;
        }
        if (cmd.startsWith("EQUIPSKILL ")) {
            String[] parts = cmd.split("\\s+");
            try {
                Skill skill = parts.length == 3 ? player.findSkillById(parts[1]) : null;
                int slot = parts.length == 3 ? Integer.parseInt(parts[2]) : 0;
                if (slot < 1 || slot > player.getSkillCapacity()) {
                    addLog("Choose an unlocked skill slot.");
                } else {
                    addLog(player.equipSkill(skill, slot - 1) ? "Assigned " + skill.getName() + " to [" + slot + "]."
                            : "Select a learned skill to assign.");
                }
            } catch (NumberFormatException ex) { addLog("Invalid skill slot."); }
            return;
        }
        for (String operation : new String[]{"LEARN", "CAST", "VIEW"}) {
            if (cmd.equals(operation) || cmd.startsWith(operation + " ")) {
                handleSkillCommand(operation, cmd.substring(operation.length()).trim());
                return;
            }
        }
        switch (cmd) {
            case "B", "N":
                Ammunition.Family family = player.getEquippedWeapon() instanceof RangedWeapon ranged
                        ? ranged.ammoFamily() : Ammunition.Family.ROUND;
                cycleAmmo(cmd.equals("B") ? family : Ammunition.Family.DART);
                break;
            case "R", "CLOSE_RELOAD":
                if ("R".equals(cmd) && player.getEquippedWeapon() instanceof ArcheryWeapon bow && bow.requiresReload()) {
                    reloadCrossbow(bow);
                } else {
                    reloadFirearm(cmd.equals("CLOSE_RELOAD"));
                }
                break;
            case "V":
                if (player.getEquippedWeapon() instanceof ArcheryWeapon bow) fireArcheryWeapon(bow);
                else fireGun();
                break;
            case "H":
                throwDart();
                break;
            case "F":
                openFusionTable();
                break;
            case "T":
                openMerchant();
                break;
            case "TAKE":
                takeCurrentFloorItem();
                break;
            case "W":
                if (getRangedTarget() != null) {
                    if (player.getEquippedWeapon() instanceof ArcheryWeapon bow) fireArcheryWeapon(bow);
                    else fireGun();
                } else {
                    resolveForward();
                }
                break;
            case "S":
                moveWithFootwork(player.getDirection().turnLeft().turnLeft(), 0);
                break;
            case "C":
                if (hasOpenFirearm()) reloadFirearm(true);
                else resolveClassTechnique(cmd);
                break;
            case "G", "Z":
                resolveClassTechnique(cmd);
                break;
            case "OPEN":
                resolveOpenChestAhead();
                break;
            case "A":
                player.turnLeft();
                map.updateDiscovery(player.getX(), player.getY(), player.getDirection());
                addLog("Turned left. Now facing " + player.getDirection().getLabel() + ".");
                checkFacingStairsHint();
                commitPaidWorldTurn(null);
                break;
            case "D":
                player.turnRight();
                map.updateDiscovery(player.getX(), player.getY(), player.getDirection());
                addLog("Turned right. Now facing " + player.getDirection().getLabel() + ".");
                checkFacingStairsHint();
                commitPaidWorldTurn(null);
                break;
            case "I":
                mode = GameMode.INVENTORY;
                addLog("Opened inventory. Select item number, 0 to return, or QUIT to exit.");
                break;
            case "E":
            case "SKILLS":
                if (player.getAvailableSkills().isEmpty()) addLog("No skills available at your level.");
                for (Skill skill : player.getAvailableSkills()) {
                    addLog(skill.getName() + (player.hasViewedSkill(skill) ? "" : " [NEW]")
                            + (player.hasLearnedSkill(skill) ? " - Use: " + skill.getManaCost() + " Mana. CAST "
                            : " - Unlock: " + skill.getWpCost() + " WP. LEARN ") + skill.getId());
                }
                break;
            case "M":
                map.updateDiscovery(player.getX(), player.getY(), player.getDirection());
                mode = GameMode.MAP;
                addLog("Viewing explored map. Press M or 0 to return, or QUIT to exit.");
                break;
            case "QUIT":
                running = false;
                break;
            default:
                addLog("Unknown command '" + cmd + "'. Use W, S, A, D, E, I, M, or QUIT.");
                break;
        }
    }

    private void handleSkillCommand(String operation, String skillId) {
        Skill skill = player.findSkillById(skillId);
        if (skill == null) {
            addLog("Unknown skill: " + skillId + ".");
            return;
        }
        if ("VIEW".equals(operation)) {
            if (!player.canSeeSkill(skill)) {
                addLog(skill.getName() + " is not available yet.");
                return;
            }
            player.markSkillViewed(skill);
            addLog(skill.getName() + ": " + player.getSkillDescription(skill));
        } else if ("LEARN".equals(operation)) {
            if (player.hasLearnedSkill(skill)) {
                addLog(skill.getName() + " is already unlocked.");
            } else if (skill.isChestExclusive() || !player.hasOfferedSkill(skill)) {
                addLog(skill.getName() + " is not available to learn with WP.");
            } else if (player.getLevel() < skill.getRequiredLevel()) {
                addLog(skill.getName() + " requires Level " + skill.getRequiredLevel() + ".");
            } else if (isInClosePursuitOrAdjacentThreat()) {
                addLog("Cannot learn " + skill.getName() + " while under close pursuit or adjacent threat.");
            } else if (player.getWishdomPoints() < skill.getWpCost()) {
                addLog("Not enough WP. " + skill.getName() + " requires " + skill.getWpCost() + " WP.");
            } else if (player.learnSkill(skill)) {
                // Learning costs WP only (0 world turns) and is guarded against mid-combat threat above.
                addLog("Unlocked " + skill.getName() + " (-" + skill.getWpCost() + " WP).");
            }
        } else if (!player.hasLearnedSkill(skill)) {
            addLog("Unlock " + skill.getName() + " before using it.");
        } else if (!player.isSkillEquipped(skill)) {
            addLog("Equip " + skill.getName() + " in Skills before using it.");
        } else if (skill instanceof TacticalSkill tactical) {
            castTacticalSkill(tactical);
        } else if (player.getPendingSkillEffect() != null) {
            addLog(player.getPendingSkillEffect().getSkill().getName()
                    + " is already in use for the next attack.");
        } else if (player.getMana() < player.getSkillManaCost(skill)) {
            addLog("Not enough Mana. " + skill.getName() + " requires " + player.getSkillManaCost(skill) + " Mana.");
        } else if (player.activateSkill(skill)) {
            addLog("Used " + skill.getName() + " (-" + player.getSkillManaCost(skill) + " Mana). ATK +"
                    + player.getPendingAttackBonus() + " for the next attack.");
            commitPaidWorldTurn(null);
        }
    }

    public List<Enemy> getSkillTargets(Skill skill) {
        return skill instanceof TacticalSkill tactical ? List.copyOf(skillTargets(tactical)) : List.of();
    }

    private record SkillTile(int x, int y) {}

    public boolean hasTacticalTarget(TacticalSkill skill) {
        return skill.getEffect() == TacticalSkill.Effect.SPORE_CLOUD ? findSporeTarget(skill) != null
                : !skillTargets(skill).isEmpty();
    }

    private SkillTile findSporeTarget(TacticalSkill skill) {
        Direction facing = player.getDirection();
        SkillTile target = null;
        for (int distance = 1; distance <= skill.getRange(); distance++) {
            int x = player.getX() + facing.getDx() * distance;
            int y = player.getY() + facing.getDy() * distance;
            if (map.isSolidForRay(x, y) || map.getChestAt(x, y) != null || map.isStationAt(x, y)) break;
            target = new SkillTile(x, y);
            if (map.getLivingEnemyAt(x, y) != null) break;
        }
        return target;
    }

    private boolean canPull(Enemy enemy, int distance, Direction facing) {
        return distance > 1 && enemy != map.getBoss() && !enemy.isElite() && !enemy.isGuard()
                && map.isTileWalkableForEnemy(enemy.getX() - facing.getDx(), enemy.getY() - facing.getDy(),
                        enemy, player.getX(), player.getY());
    }

    private List<Enemy> skillTargets(TacticalSkill skill) {
        if (skill.getEffect() == TacticalSkill.Effect.SPORE_CLOUD) return List.of();
        List<Enemy> targets = new ArrayList<>();
        if (skill.getEffect() == TacticalSkill.Effect.SHOCKWAVE) {
            for (Direction direction : Direction.values()) {
                int x = player.getX() + direction.getDx();
                int y = player.getY() + direction.getDy();
                Enemy enemy = map.getLivingEnemyAt(x, y);
                if (enemy != null) targets.add(enemy);
            }
            return targets;
        }
        Direction facing = player.getDirection();
        for (int distance = 1; distance <= skill.getRange(); distance++) {
            int x = player.getX() + facing.getDx() * distance;
            int y = player.getY() + facing.getDy() * distance;
            if (map.isSolidForRay(x, y) || map.getChestAt(x, y) != null || map.isStationAt(x, y)) break;
            if (skill.getEffect() == TacticalSkill.Effect.CLEAVE) {
                for (int side = -1; side <= 1; side++) {
                    int tx = x + facing.turnLeft().getDx() * side;
                    int ty = y + facing.turnLeft().getDy() * side;
                    Enemy enemy = map.getLivingEnemyAt(tx, ty);
                    if (enemy != null && EnemyPathfinder.hasLineOfSight(map, player.getX(), player.getY(), tx, ty)) targets.add(enemy);
                }
                break;
            }
            Enemy enemy = map.getLivingEnemyAt(x, y);
            if (enemy != null) {
                if (skill.getEffect() != TacticalSkill.Effect.GRAPPLING_VINE || canPull(enemy, distance, facing)) targets.add(enemy);
                break;
            }
        }
        return targets;
    }

    private void castTacticalSkill(TacticalSkill skill) {
        int cost = player.getSkillManaCost(skill);
        if (player.getSkillCooldown(skill, worldTurn) > 0) { addLog("Skill cooling down: " + player.getSkillCooldown(skill, worldTurn) + " turns."); return; }
        if (player.getMana() < cost) { addLog("Not enough Mana."); return; }
        boolean brace = skill.getEffect() == TacticalSkill.Effect.BRACE;
        boolean spores = skill.getEffect() == TacticalSkill.Effect.SPORE_CLOUD;
        SkillTile sporeTarget = spores ? findSporeTarget(skill) : null;
        List<Enemy> targets = skillTargets(skill);
        if (brace ? player.getBracePower() > 0 : (spores ? sporeTarget == null : targets.isEmpty())) {
            addLog(brace ? "Brace is already prepared." : "No valid target in range.");
            return;
        }
        resolvingWorldTurn = true;
        try {
            player.spendMana(cost);
            int power = player.getEffectiveSkillCombatPower(skill);
            player.setSkillCooldown(skill, worldTurn + skill.getCooldown() + 1);
            if (brace) { player.brace(power); addLog("Braced: next hit reduced by " + power + "."); }
            if (sporeTarget != null) {
                map.setSporeCloud(new DungeonMap.SporeCloud(sporeTarget.x(), sporeTarget.y(), power, worldTurn + 3));
                addLog("Spore Cloud spreads across the marked tiles for 3 turns.");
            }
            boolean spellHit = false;
            boolean spellKill = false;
            if (targets.size() > 1) {
                int frontX = player.getX() + player.getDirection().getDx();
                int frontY = player.getY() + player.getDirection().getDy();
                targets.sort(java.util.Comparator.comparingInt((Enemy e) ->
                        Math.abs(frontX-e.getX()) + Math.abs(frontY-e.getY())).thenComparing(Enemy::getId));
            }
            for (Enemy enemy : targets) {
                enemy.engage();
                if (skill.getEffect() == TacticalSkill.Effect.FROST_BIND) {
                    enemy.rootUntil(worldTurn + power);
                    addLog("Bound " + enemy.getName() + " for " + power + " turns. It can still attack in range.");
                } else {
                    if (skill.getEffect() == TacticalSkill.Effect.PINNING_SHOT) {
                        enemy.rootUntil(worldTurn + 2);
                    }
                    int dealt = directHit(enemy, power, 0, skill.getId(), cost, false);
                    spellHit |= dealt > 0;
                    spellKill |= !enemy.isAlive();
                    if (skill.getEffect() == TacticalSkill.Effect.LIFE_DRAIN) player.heal(dealt / 2);
                    addLog(skill.getName() + " hits " + enemy.getName() + " for " + dealt + ".");
                    if (!enemy.isAlive()) finishSkillKill(enemy);
                    else if (skill.getEffect() == TacticalSkill.Effect.GRAPPLING_VINE) pullEnemy(enemy);
                }
            }
            if (spellHit) recordArcaneImpact(spellKill);
            commitPaidWorldTurn(targets.isEmpty() ? null : targets.get(0));
        } finally { resolvingWorldTurn = false; }
        finalizePostTurnMode();
    }

    private void pullEnemy(Enemy enemy) {
        Direction facing = player.getDirection();
        int x = enemy.getX(), y = enemy.getY();
        if (map.tryMoveEnemy(enemy, x - facing.getDx(), y - facing.getDy(), player.getX(), player.getY())) {
            enemy.rootUntil(worldTurn + 1);
            pendingEnemyReactions.add(new EnemyTurnEvent(enemy.getId(), enemy.getName(), EnemyTurnEvent.Kind.MOVED,
                    x, y, enemy.getX(), enemy.getY(), 0, player.getHp(), false, enemy.getHp(), enemy.getMaxHp(),
                    enemy.getIntent(), false));
            addLog("The vine pulls " + enemy.getName() + " one tile closer.");
        }
    }

    private void applySporeCloud() {
        DungeonMap.SporeCloud cloud = map.getSporeCloud();
        if (cloud == null) return;
        boolean spellHit = false;
        boolean spellKill = false;
        for (Enemy enemy : map.getEnemies()) {
            if (!enemy.isAlive() || !map.isSporeCloud(enemy.getX(), enemy.getY())) continue;
            enemy.engage();
            int dealt = damageEnemy(enemy, cloud.damage(), worldTurn);
            spellHit |= dealt > 0;
            spellKill |= !enemy.isAlive();
            addLog("Spores hit " + enemy.getName() + " for " + dealt + ".");
            if (!enemy.isAlive()) finishSkillKill(enemy);
        }
        if (spellHit) recordArcaneImpact(spellKill);
        if (worldTurn >= cloud.lastTurn()) map.setSporeCloud(null);
    }

    private void finishSkillKill(Enemy enemy) {
        defeatedEnemyCoords.add(enemy.getX() + "," + enemy.getY());
        Enemy.Reward reward = claimDefeatReward(enemy);
        grantExp(reward.exp());
        addLog("Defeated " + enemy.getName() + " (+" + reward.exp() + " EXP).");
    }

    private void recordArcaneImpact(boolean fullCharge) {
        if (player.recordArcaneImpact(fullCharge)) addLog("Focus earned. Press G to Attune for Mana.");
    }

    private boolean canStepWithoutTurning(Direction direction) {
        int x = player.getX() + direction.getDx();
        int y = player.getY() + direction.getDy();
        return !map.isSolidForRay(x, y) && map.getChestAt(x, y) == null && !map.isStationAt(x, y)
                && map.getLivingEnemyAt(x, y) == null && !map.isStairs(x, y);
    }

    private void moveWithFootwork(Direction direction, int manaCost) {
        if (!canStepWithoutTurning(direction)) {
            addLog(manaCost == 0 ? "The way behind you is blocked." : "There is no room to sidestep.");
            return;
        }
        if (!player.spendMana(manaCost)) {
            addLog("Sidestep requires 2 Mana.");
            return;
        }
        heavyTargetId = null;
        lastFootworkTurn = worldTurn + 1;
        movePlayerTo(player.getX() + direction.getDx(), player.getY() + direction.getDy(),
                manaCost == 0 ? Armor.Trait.BACKSTEP_GUARD : Armor.Trait.STANDARD);
    }

    public boolean canUseClassTechnique(String command) {
        if (mode != GameMode.EXPLORE || !player.isAlive()) return false;
        return switch (adventurerClass) {
            case VANGUARD -> "G".equals(command) && player.hasBraceCounter() && enemyAheadForBash() != null;
            case ARCANIST -> "G".equals(command) && player.hasArcaneFocus() && player.getMana() < player.getMaxMana();
            case DUELIST -> player.getMana() >= 2 && ("Z".equals(command) && canStepWithoutTurning(player.getDirection().turnLeft())
                    || "C".equals(command) && !hasOpenFirearm() && canStepWithoutTurning(player.getDirection().turnRight()));
            case WANDERER -> false;
        };
    }

    private void resolveClassTechnique(String command) {
        if (adventurerClass == AdventurerClass.DUELIST && (command.equals("Z") || command.equals("C"))) {
            Direction facing = player.getDirection();
            moveWithFootwork(command.equals("Z") ? facing.turnLeft() : facing.turnRight(), 2);
            return;
        }
        if (!command.equals("G")) return;
        if (adventurerClass == AdventurerClass.VANGUARD) {
            Enemy target = enemyAheadForBash();
            if (target == null || !player.hasBraceCounter()) {
                addLog("Shield Bash needs a Brace block and an adjacent target ahead.");
                return;
            }
            shieldBash(target);
        } else if (adventurerClass == AdventurerClass.ARCANIST) {
            int restored = player.consumeArcaneFocus();
            if (restored == 0) {
                addLog("Attune needs unused Focus and missing Mana.");
                return;
            }
            addLog("Attuned: restored " + restored + " Mana.");
            commitPaidWorldTurn(null);
        }
    }

    private Enemy enemyAheadForBash() {
        Direction facing = player.getDirection();
        return map.getLivingEnemyAt(player.getX() + facing.getDx(), player.getY() + facing.getDy());
    }

    private void shieldBash(Enemy enemy) {
        heavyTargetId = null;
        resolvingWorldTurn = true;
        try {
            enemy.engage();
            enemy.rootUntil(worldTurn + 2);
            int dealt = directHit(enemy, 1 + player.consumeBraceCounterBonus(), 0, null, 0, true);
            addLog("Shield Bash hits " + enemy.getName() + " for " + dealt + " and roots movement.");
            if (!enemy.isAlive()) finishSkillKill(enemy);
            commitPaidWorldTurn(enemy.isAlive() ? enemy : null);
        } finally {
            resolvingWorldTurn = false;
        }
        finalizePostTurnMode();
    }

    private void cycleAmmo(Ammunition.Family family) {
        Ammunition.Effect selected = player.cycleAmmunition(family);
        addLog("Selected " + selected.label() + " " + family.label()
                + " (" + player.ammoCount(family, selected) + " spare).");
    }

    public boolean hasOpenFirearm() {
        return player.getEquippedWeapon() instanceof Firearm gun && gun.isOpen();
    }

    private void reloadFirearm(boolean close) {
        if (!(player.getEquippedWeapon() instanceof Firearm gun)) return;
        String chamber = gun.model().chamberLabel();
        boolean readyToClose = gun.isOpen()
                && (gun.loadedCount() == gun.model().capacity() || !player.hasAmmunition(Ammunition.Family.ROUND));
        if (close || readyToClose) {
            if (!gun.isOpen()) return;
            gun.closeChamber();
            addLog(chamber + " closed. " + gun.loadedCount() + "/" + gun.model().capacity() + " loaded.");
        } else if (!gun.isOpen()) {
            gun.openChamber();
            addLog(chamber + " open. R loads, C closes.");
        } else {
            loadFirearmRound(gun);
            return;
        }
        heavyTargetId = null;
        commitPaidWorldTurn(null, Armor.Trait.SET_GUARD);
    }

    private void loadFirearmRound(Firearm gun) {
        int capacity = gun.model().capacity();
        var family = Ammunition.Family.ROUND;
        if (player.ammoCount(family, player.selectedAmmunition(family)) == 0) player.cycleAmmunition(family);
        Ammunition round = player.takeSelectedAmmunition(family);
        if (round == null) {
            addLog("No rounds left.");
            return;
        }
        gun.load(round.effect());
        heavyTargetId = null;
        addLog("Loaded " + round.getName() + " (" + gun.loadedCount() + "/" + capacity + ").");
        commitPaidWorldTurn(null, Armor.Trait.SET_GUARD);
    }

    private void reloadCrossbow(ArcheryWeapon crossbow) {
        if (crossbow.loadedCount() > 0) {
            addLog("Crossbow is loaded.");
            return;
        }
        Ammunition bolt = player.takeSelectedAmmunition(Ammunition.Family.BOLT);
        if (bolt == null) {
            addLog("No selected bolts left. Press B to cycle bolt types.");
            return;
        }
        crossbow.loadBolt(bolt.effect());
        heavyTargetId = null;
        addLog("Loaded " + bolt.getName() + ".");
        commitPaidWorldTurn(null, Armor.Trait.SET_GUARD);
    }

    private void fireArcheryWeapon(ArcheryWeapon bow) {
        Ammunition.Effect effect;
        if (bow.requiresReload()) {
            effect = bow.releaseBolt();
            if (effect == null) {
                addLog("Crossbow empty. Press R to reload.");
                return;
            }
        } else {
            Ammunition arrow = player.takeSelectedAmmunition(Ammunition.Family.ARROW);
            if (arrow == null) {
                addLog("No selected arrows left. Press B to cycle arrow types.");
                return;
            }
            effect = arrow.effect();
        }
        resolveProjectile(bow.ammoFamily(), effect, bow.shotDamage(), bow.shotRange(), null);
    }

    private void fireGun() {
        if (!(player.getEquippedWeapon() instanceof Firearm gun)) return;
        if (gun.isOpen()) {
            addLog(gun.model().chamberLabel() + " open. Press C to close.");
            return;
        }
        Ammunition.Effect effect = gun.fire();
        if (effect == null) {
            addLog(gun.getName() + " empty. Press R to reload.");
            return;
        }
        if (!gunAlarm) addLog("The shot alerts the whole floor. Enemies are hunting you.");
        gunAlarm = true;
        resolveProjectile(Ammunition.Family.ROUND, effect, gun.shotDamage(), gun.shotRange(), gun.model());
    }

    private void throwDart() {
        Ammunition dart = player.takeSelectedAmmunition(Ammunition.Family.DART);
        if (dart == null) {
            addLog("No selected darts left. Press N to cycle dart types.");
            return;
        }
        resolveProjectile(Ammunition.Family.DART, dart.effect(), 4, 4, null);
    }

    public Enemy getRangedTarget() {
        if (!(player.getEquippedWeapon() instanceof RangedWeapon ranged)) return null;
        int x = player.getX(), y = player.getY();
        Direction facing = player.getDirection();
        var effect = ranged.loadedCount() == 0 ? player.selectedAmmunition(ranged.ammoFamily()) : ranged.loadedRounds().getFirst();
        var hits = new LinkedHashMap<Enemy, Integer>();
        traceProjectileLane(x, y, facing, ranged.shotRange(), 0, false, hits);
        if (hits.isEmpty() && effect == Ammunition.Effect.SCATTER
                && !blocksProjectile(x + facing.getDx(), y + facing.getDy())) {
            traceScatterLanes(x, y, facing, ranged.shotRange(), 0, hits, new ArrayList<>());
        }
        return hits.isEmpty() ? null : hits.firstEntry().getKey();
    }

    private void resolveProjectile(Ammunition.Family family, Ammunition.Effect effect, int power, int range,
                                   Firearm.Model firearm) {
        int x = player.getX(), y = player.getY();
        Direction facing = player.getDirection();
        List<ProjectileShot.Lane> lanes = new ArrayList<>();
        Map<Enemy, Integer> hits = new LinkedHashMap<>();
        int centerPower = switch (effect) {
            case SCATTER -> Math.max(1, power * 2 / 3);
            case FIRE, POISON -> Math.max(1, power - 2);
            default -> power;
        };
        lanes.add(traceProjectileLane(x, y, facing, range, centerPower, effect == Ammunition.Effect.PIERCING, hits));
        if (effect == Ammunition.Effect.SCATTER && !blocksProjectile(x + facing.getDx(), y + facing.getDy())) {
            traceScatterLanes(x, y, facing, range, Math.max(1, power / 3), hits, lanes);
        }

        heavyTargetId = null;
        resolvingWorldTurn = true;
        try {
            List<ProjectileShot.Impact> impacts = new ArrayList<>();
            addLog((family == Ammunition.Family.DART ? "Threw " : "Fired ") + effect.label() + " " + family.label() + ".");
            for (var hit : hits.entrySet()) {
                Enemy enemy = hit.getKey();
                int tx = enemy.getX(), ty = enemy.getY();
                enemy.engage();
                int protectionBypass = effect == Ammunition.Effect.PIERCING ? 2 : 0;
                int dealt = directHit(enemy, hit.getValue(), protectionBypass, null, 0, false);
                if (dealt > 0 && enemy.isAlive()) {
                    if (effect == Ammunition.Effect.FIRE) enemy.applyAmmoBurn(worldTurn + 1);
                    if (effect == Ammunition.Effect.POISON) enemy.applyAmmoPoison(worldTurn + 1);
                }
                impacts.add(new ProjectileShot.Impact(enemy.getName(), tx, ty, dealt, !enemy.isAlive()));
                addLog(enemy.getName() + " takes " + dealt + " damage.");
                if (!enemy.isAlive()) finishSkillKill(enemy);
            }
            lastProjectileShot = new ProjectileShot(family, effect, firearm, x, y, lanes, impacts);
            commitPaidWorldTurn(hits.isEmpty() ? null : hits.keySet().iterator().next());
        } finally {
            resolvingWorldTurn = false;
        }
        finalizePostTurnMode();
    }

    private void traceScatterLanes(int x, int y, Direction facing, int range, int power,
                                   Map<Enemy, Integer> hits, List<ProjectileShot.Lane> lanes) {
        for (Direction side : List.of(facing.turnLeft(), facing.turnRight())) {
            int sx = x + side.getDx(), sy = y + side.getDy();
            if (!blocksProjectile(sx, sy)) {
                lanes.add(traceProjectileLane(sx, sy, facing, range - 1, power, false, hits));
            }
        }
    }

    private ProjectileShot.Lane traceProjectileLane(int x, int y, Direction facing, int range, int power,
                                                     boolean piercing, Map<Enemy, Integer> hits) {
        int remainingTargets = piercing ? 2 : 1;
        for (int step = 0; step < range; step++) {
            int tx = x + facing.getDx(), ty = y + facing.getDy();
            if (blocksProjectile(tx, ty)) break;
            x = tx;
            y = ty;
            Enemy enemy = map.getLivingEnemyAt(x, y);
            if (enemy != null) {
                hits.putIfAbsent(enemy, power);
                if (--remainingTargets == 0) break;
                power = Math.max(1, power * 2 / 3);
            }
        }
        return new ProjectileShot.Lane(x, y);
    }

    private boolean blocksProjectile(int x, int y) {
        return map.isSolidForRay(x, y) || map.getChestAt(x, y) != null || map.isStationAt(x, y);
    }

    private void applyAmmunitionStatuses() {
        for (Enemy enemy : map.getEnemies()) {
            if (!enemy.isAlive()) continue;
            int tick = enemy.ammoStatusDamage(worldTurn);
            if (tick == 0) continue;
            int dealt = enemy.takeDamage(tick);
            addLog(enemy.getName() + " suffers " + dealt + " damage from Burn or Poison.");
            if (!enemy.isAlive()) finishSkillKill(enemy);
        }
    }

    private void resolveForward() {
        int nx = player.getX() + player.getDirection().getDx();
        int ny = player.getY() + player.getDirection().getDy();

        if (map.isStationAt(nx, ny)) {
            heavyTargetId = null;
            addLog(map.isMerchantAt(nx, ny) ? "Press T to trade." : "Press F to fuse items.");
            return;
        }

        // A living enemy takes priority over movement, even when the attack defeats it.
        Enemy enemy = map.getLivingEnemyAt(nx, ny);
        Weapon weapon = player.getEquippedWeapon();
        if (enemy == null && weapon != null && weapon.getRange() == 2
                && !map.isSolidForRay(nx, ny) && map.getChestAt(nx, ny) == null) {
            enemy = map.getLivingEnemyAt(nx + player.getDirection().getDx(), ny + player.getDirection().getDy());
        }
        if (enemy != null) {
            resolveCombat(enemy);
            return;
        }
        heavyTargetId = null;

        // 2. Wall or out-of-bounds: stay in original cell (failed command -> 0 world turns).
        if (!map.inBounds(nx, ny) || map.isWall(nx, ny)) {
            addLog(map.isGroveTrunk(nx, ny) ? "A tree trunk blocks your path."
                    : map.isPillar(nx, ny) ? "A stone pillar blocks your path." : "A stone wall blocks your path.");
            return;
        }

        // 3. Locked door: check matching key, consume one on success, open permanently, stay in original cell.
        Door door = map.getDoorAt(nx, ny);
        if (door != null && !door.isOpen()) {
            KeyItem matchingKey = player.findKey(door.getRequiredKeyType());
            if (matchingKey != null) {
                player.consumeKey(door.getRequiredKeyType());
                door.unlock();
                unlockedDoorOrder.add(door.getRequiredKeyType());
                map.updateDiscovery(player.getX(), player.getY(), player.getDirection());
                addLog("Used " + matchingKey.getName() + " to unlock " + door.getName() + ". Path ahead is open.");
                commitPaidWorldTurn(null);
            } else {
                addLog(door.getName() + " is locked. Requires " + capitalize(door.getRequiredKeyType()) + " Key.");
            }
            return;
        }

        // 4. World chest: open if unopened (revealing type & rolling 3-card offer once), never walk onto chest tile.
        Chest chest = map.getChestAt(nx, ny);
        if (chest != null) {
            interactChest(chest);
            return;
        }

        if (map.isStairs(nx, ny) && map.isStairsSealed()) {
            addLog("The stairs are sealed while " + map.getBoss().getName() + " lives.");
            return;
        }

        movePlayerTo(nx, ny, Armor.Trait.STANDARD);
    }

    private void movePlayerTo(int nx, int ny, Armor.Trait armorTrigger) {
        player.effects.moving(map, worldTurn + 1);
        player.setPosition(nx, ny);
        map.updateDiscovery(player.getX(), player.getY(), player.getDirection());
        if (map.isLava(nx, ny)) {
            lastLavaDamage = player.takeDamage(2);
            addLog("Lava deals " + lastLavaDamage + " damage.");
            if (!player.isAlive()) {
                worldTurn++;
                finalizePostTurnMode();
                return;
            }
        }

        // Automatically pick up floor item (never collect twice, never auto-equip).
        Item picked=map.getFloorItemAt(nx,ny);
        if (picked instanceof Ammunition) {
            pickupAmmunition(nx, ny);
        } else if(picked!=null && !player.canAddItem(picked)) {
            inventoryDecision=InventoryDecision.floor(picked,nx,ny,true);
            addLog("Inventory full. Replace a spare or leave this item.");
        } else if (picked != null) {
            map.takeFloorItemAt(nx,ny);
            player.addItem(picked);
            if (picked instanceof Weapon || picked instanceof Armor) {
                addLog("Picked up " + picked.getLootLabel() + " (" + picked.getSummary() + "). Open Inventory (I) to equip.");
            } else {
                addLog("Picked up " + picked.getLootLabel() + " (" + picked.getSummary() + ").");
            }
        }

        // Trigger stairs / victory (ends floor cleanly without enemy actions).
        if (map.isStairs(nx, ny)) {
            worldTurn++;
            tickDamageOverTime(true);
            if (!player.isAlive()) { finalizePostTurnMode(); return; }
            if (isEndlessRun()) descend();
            else {
                mode = GameMode.VICTORY;
                addLog(map.isBossArena() ? map.getBoss().getName() + " trial complete." : "Geometry fixture complete.");
            }
            return;
        }

        if (picked == null) {
            addLog("Moved to (" + nx + ", " + ny + ") facing " + player.getDirection().getLabel() + ".");
        }
        checkFacingStairsHint();
        commitPaidWorldTurn(null, armorTrigger);
    }

    private void resolveOpenChestAhead() {
        int nx = player.getX() + player.getDirection().getDx();
        int ny = player.getY() + player.getDirection().getDy();
        Chest chest = map.getChestAt(nx, ny);
        if (chest == null) {
            addLog("There is no chest directly ahead.");
            return;
        }
        interactChest(chest);
    }

    private void handleRiskConfirmCommand(String cmd) {
        if ("QUIT".equals(cmd)) {
            running = false;
            return;
        }
        if (!player.isAlive()) {
            clearPendingRewards();
            mode = GameMode.GAME_OVER;
            addLog("You have fallen in the Sunken Ward. Press R to restart or QUIT to exit.");
            return;
        }
        if (activeRiskPrompt == null || !activeRiskPrompt.getChest().isUnopened()) {
            activeRiskPrompt = null;
            mode = GameMode.EXPLORE;
            return;
        }
        if ("DECLINE".equals(cmd) || "NO".equals(cmd) || "N".equals(cmd)
                || "CANCEL".equals(cmd) || "0".equals(cmd) || "ESC".equals(cmd) || "ESCAPE".equals(cmd)) {
            activeRiskPrompt = null;
            mode = GameMode.EXPLORE;
            addLog("Declined Cursed Chest. No cost paid; chest remains optional.");
            return;
        }
        if ("CONFIRM".equals(cmd) || "YES".equals(cmd) || "Y".equals(cmd)
                || "ENTER".equals(cmd) || "ACCEPT".equals(cmd)) {
            confirmActiveRiskPrompt();
            return;
        }
        addLog("Cursed Chest confirmation pending. Enter CONFIRM (Y) to pay "
                + activeRiskPrompt.getCurse().formatCostLabel() + " & open, or DECLINE (N / 0) to step back.");
    }

    private void confirmActiveRiskPrompt() {
        if (!player.isAlive()) {
            clearPendingRewards();
            mode = GameMode.GAME_OVER;
            return;
        }
        if (activeRiskPrompt == null) {
            mode = GameMode.EXPLORE;
            return;
        }
        Chest chest = activeRiskPrompt.getChest();
        CurseSpec curse = activeRiskPrompt.getCurse();
        if (!chest.isUnopened() || chest.isCursePaid()) {
            activeRiskPrompt = null;
            mode = GameMode.EXPLORE;
            addLog("This Cursed Chest has already been resolved.");
            return;
        }
        if (!curse.canAfford(player)) {
            addLog(curse.getCannotAffordReason(player) + " Enter DECLINE to step back.");
            return;
        }
        // Pre-flight atomic eligibility check: NEVER charge HP/Mana, mark curse paid, or advance
        // worldTurn if the chest's hidden pool has no usable reward definitions (e.g. empty registry).
        if (!chest.hasEligibleOffer(player, rewardGenerator)) {
            activeRiskPrompt = null;
            mode = GameMode.EXPLORE;
            addLog("This Cursed Chest holds no usable rewards right now. No cost was charged.");
            return;
        }
        // Atomic once-only curse charge guard: impossible to double-charge or bypass death.
        if (!chest.markCursePaid()) {
            activeRiskPrompt = null;
            mode = GameMode.EXPLORE;
            return;
        }
        if (curse.getCostType() == CurseCostType.HP) {
            player.takeDamage(curse.getCostAmount());
        } else {
            player.spendMana(curse.getCostAmount());
        }
        activeRiskPrompt = null;
        if (!player.isAlive()) {
            clearPendingRewards();
            mode = GameMode.GAME_OVER;
            addLog("You have fallen in the Sunken Ward. Press R to restart or QUIT to exit.");
            return;
        }
        openChestIntoReward(chest, curse);
    }

    private void interactChest(Chest chest) {
        if (chest == null || !player.isAlive() || mode == GameMode.GAME_OVER) {
            return;
        }
        if (chest.isClaimed()) {
            addLog("This chest is already empty.");
            return;
        }
        if (chest.isOpening() && activeRewardChest == chest && activeRewardOffer != null) {
            mode = GameMode.REWARD;
            return;
        }
        if (map.isChestGuardedByLivingElite(chest)) {
            Enemy guard = map.getEnemyById(chest.getGuardingEnemyId());
            String guardName = guard != null ? guard.getName() : "Elite Goblin";
            addLog(chest.getDisplayName() + " is sealed while " + guardName
                    + " lives. Defeat it to unseal this optional improved reward.");
            return;
        }
        if (chest.isCursed() && !chest.isCursePaid()) {
            CurseSpec curse = chest.getCurseSpec();
            activeRiskPrompt = new RiskPrompt(chest, curse, rewardConfig, riskConfig);
            mode = GameMode.RISK_CONFIRM;
            addLog("CURSED CHEST [RISK]: Pay " + curse.formatCostLabel() + " ("
                    + curse.getCostType().getSealName() + "). "
                    + activeRiskPrompt.getGuaranteeLine() + " CONFIRM (Y) or DECLINE (N).");
            return;
        }
        openChestIntoReward(chest, null);
    }

    private void openChestIntoReward(Chest chest, CurseSpec paidCurse) {
        if(chest.isOpening() && chest.getRolledOffer()!=null) {
            activeRewardChest=chest;activeRewardOffer=chest.getRolledOffer();mode=GameMode.REWARD;
            pendingDeferredChestEnemyPhase=false;addLog("Returned to the same chest rewards.");return;
        }
        RewardOffer offer = chest.open(player, rewardGenerator, chest.offerRng(seed, floorNumber), riskConfig);
        if (offer == null) {
            addLog("The chest holds no usable rewards right now.");
            mode = GameMode.EXPLORE;
            return;
        }
        // Opening a chest pays 1 world turn; its enemy phase is deferred until the reward card is claimed.
        worldTurn++;
        pendingDeferredChestEnemyPhase = true;
        activeRewardChest = chest;
        activeRewardOffer = offer;
        mode = GameMode.REWARD;
        ChestType revealed = chest.getRevealedType();
        if (paidCurse != null) {
            addLog("Paid " + paidCurse.formatCostLabel() + " and opened Cursed " + revealed.getLabel()
                    + " [IMPROVED]! Reveal all " + offer.getCardCount() + " cards and choose 1.");
        } else if (chest.getQualityTier().isImproved()) {
            addLog("Opened " + revealed.getLabel() + " [IMPROVED]! Reveal all "
                    + offer.getCardCount() + " cards and choose 1.");
        } else {
            addLog("Opened " + revealed.getLabel() + "! Reveal all " + offer.getCardCount() + " cards and choose 1.");
        }
    }

    /**
     * Resolves player melee attack first, then runs the unified enemy-phase turn scheduler
     * so every enemy acts/strikes at most once per world turn and dead targets never strike.
     * Level-up rewards queued during the kill wait until the committed enemy phase completes.
     */
    private void resolveCombat(Enemy enemy) {
        if (!player.isAlive() || !enemy.isAlive()) {
            return;
        }
        Weapon weapon = player.getEquippedWeapon();
        if (weapon != null && weapon.getTrait() == WeaponTrait.HEAVY && !enemy.getId().equals(heavyTargetId)) {
            heavyTargetId = enemy.getId();
            addLog("Raise Heavy Axe. Repeat W to strike " + enemy.getName() + ".");
            commitPaidWorldTurn(null, Armor.Trait.SET_GUARD);
            return;
        }
        heavyTargetId = null;
        resolvingWorldTurn = true;
        try {
            if (enemy.isDormant()) {
                enemy.engage();
            }
            int skillBonus = player.consumePendingAttackBonus();
            int playerAtk = player.getAttack() + skillBonus;
            boolean stepCounter = adventurerClass == AdventurerClass.DUELIST && lastFootworkTurn == worldTurn;
            WeaponTrait trait = weapon == null ? WeaponTrait.STANDARD : weapon.getTrait();
            int criticalChance = 25 + (stepCounter ? 10 * player.getMasteryRank(Mastery.KNIFEPLAY) : 0);
            if (trait == WeaponTrait.DAGGER && combatRng.nextInt(100) < criticalChance) {
                playerAtk *= 2;
                addLog("Critical strike!");
            }
            int counterBonus = player.consumeBraceCounterBonus();
            if (stepCounter) {
                counterBonus += 2;
                if (trait == WeaponTrait.SPEAR) counterBonus += 2 * player.getMasteryRank(Mastery.SPEARWORK);
            }
            if (counterBonus > 0) addLog("Counterstrike: +" + counterBonus + " damage.");
            int actualDealt = directHit(enemy, playerAtk + counterBonus, 0, null, 0, true);
            // Recovery is tied to a real basic attack, never to UI/time/blocked commands.
            if (skillBonus == 0) {
                player.restoreMana(player.getBasicAttackManaRecovery());
            }

            if (!enemy.isAlive()) {
                defeatedEnemyCoords.add(enemy.getX() + "," + enemy.getY());
                Enemy.Reward reward = claimDefeatReward(enemy);
                int levelsGained = grantExp(reward.exp());
                int expGain = player.getLastEffectiveExpGained();
                addLog("You strike " + enemy.getName() + " for " + actualDealt + " damage and defeat it! (+"
                        + expGain + " EXP)");
                if (levelsGained > 0) {
                    addLog("LEVEL UP! Reached Level " + player.getLevel()
                            + " (Max HP: " + player.getMaxHp()
                            + ", Max Mana: " + player.getMaxMana()
                            + ", +" + (levelsGained * rewardConfig.getAutoLevelWpBonus()) + " WP"
                            + ", HP: " + player.getHp()
                            + "). Choose a status reward card!");
                }
                map.updateDiscovery(player.getX(), player.getY(), player.getDirection());
            } else {
                addLog("You strike " + enemy.getName() + " for " + actualDealt
                        + " damage (" + enemy.getName() + " HP: " + enemy.getHp() + "/" + enemy.getMaxHp() + ").");
            }

            worldTurn++;
            Enemy provoked = enemy.isAlive() ? enemy : null;
            executeEnemyPhase(provoked);
        } finally {
            resolvingWorldTurn = false;
        }
        finalizePostTurnMode();
    }

    private void checkFacingStairsHint() {
        int fx = player.getX() + player.getDirection().getDx();
        int fy = player.getY() + player.getDirection().getDy();
        if (map.isStairs(fx, fy)) {
            addLog(map.isStairsSealed() ? "Defeat " + map.getBoss().getName() + " to unseal these stairs."
                    : "Stairs down. You cannot return.");
        }
    }

    public boolean isFacingStairs() {
        int fx = player.getX() + player.getDirection().getDx();
        int fy = player.getY() + player.getDirection().getDy();
        return map.isStairs(fx, fy);
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    public String toStateJson() {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"seed\": ").append(seed).append(",\n");
        sb.append("  \"seedCode\": \"").append(getSeedCode()).append("\",\n");
        sb.append("  \"bagCapacity\": [").append(player.getInventoryCapacity(InventoryPolicy.Category.WEAPON)).append(",").append(player.getInventoryCapacity(InventoryPolicy.Category.ARMOR)).append(",").append(player.getInventoryCapacity(InventoryPolicy.Category.CONSUMABLE)).append("],\n");
        sb.append("  \"mapWidth\": ").append(map.getWidth()).append(",\n");
        sb.append("  \"mapHeight\": ").append(map.getHeight()).append(",\n");
        sb.append("  \"sizeLabel\": \"").append(escapeJson(map.getSizeLabel())).append("\",\n");
        sb.append("  \"fixedMap\": ").append(map.isFixedFixture()).append(",\n");
        sb.append("  \"fallbackUsed\": ").append(map.isFallbackUsed()).append(",\n");
        sb.append("  \"startPosition\": [").append(map.getStartX()).append(", ").append(map.getStartY()).append("],\n");
        sb.append("  \"stairsPosition\": [").append(map.getStairsX()).append(", ").append(map.getStairsY()).append("],\n");
        sb.append("  \"mode\": \"").append(mode.name()).append("\",\n");
        sb.append("  \"won\": ").append(isWon()).append(",\n");
        sb.append("  \"gameOver\": ").append(isGameOver()).append(",\n");
        sb.append("  \"running\": ").append(running).append(",\n");
        sb.append("  \"commands\": ").append(commandCount).append(",\n");
        sb.append("  \"worldTurn\": ").append(worldTurn).append(",\n");
        sb.append("  \"riskPromptActive\": ").append(isRiskPromptActive()).append(",\n");
        sb.append("  \"pendingRewards\": ").append(getPendingRewardCount()).append(",\n");
        sb.append("  \"position\": [").append(player.getX()).append(", ").append(player.getY()).append("],\n");
        sb.append("  \"direction\": ").append(player.getDirection().getId()).append(",\n");
        sb.append("  \"facing\": \"").append(player.getDirection().getLabel()).append("\",\n");
        sb.append("  \"level\": ").append(player.getLevel()).append(",\n");
        sb.append("  \"hp\": ").append(player.getHp()).append(",\n");
        sb.append("  \"maxHp\": ").append(player.getMaxHp()).append(",\n");
        sb.append("  \"burnTurns\": ").append(player.getBurnTurns()).append(",\n");
        sb.append("  \"mana\": ").append(player.getMana()).append(",\n");
        sb.append("  \"maxMana\": ").append(player.getMaxMana()).append(",\n");
        sb.append("  \"wishdomPoints\": ").append(player.getWishdomPoints()).append(",\n");
        sb.append("  \"pendingAttackBonus\": ").append(player.getPendingAttackBonus()).append(",\n");
        sb.append("  \"pendingSkill\": ");
        if (player.getPendingSkillEffect() == null) sb.append("null,\n");
        else sb.append('"').append(escapeJson(player.getPendingSkillEffect().getSkill().getId())).append("\",\n");
        sb.append("  \"learnedSkills\": [");
        List<Skill> learned = player.getLearnedSkills();
        for (int i = 0; i < learned.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append('"').append(escapeJson(learned.get(i).getId())).append('"');
        }
        sb.append("],\n");
        sb.append("  \"offeredSkills\": [");
        List<Skill> offered = player.getOfferedRegularSkills();
        for (int i = 0; i < offered.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append('"').append(escapeJson(offered.get(i).getId())).append('"');
        }
        sb.append("],\n");
        sb.append("  \"exp\": ").append(player.getExp()).append(",\n");
        sb.append("  \"expThreshold\": ").append(player.getExpThreshold()).append(",\n");
        sb.append("  \"expBonusPercent\": ").append(player.getExpBonusPercent()).append(",\n");
        sb.append("  \"expFractionHundredths\": ").append(player.getExpFractionHundredths()).append(",\n");
        sb.append("  \"baseAttack\": ").append(player.getBaseAttack()).append(",\n");
        sb.append("  \"attack\": ").append(player.getAttack()).append(",\n");
        sb.append("  \"baseDefense\": ").append(player.getBaseDefense()).append(",\n");
        sb.append("  \"defense\": ").append(player.getDefense()).append(",\n");
        sb.append("  \"equippedWeapon\": ");
        if (player.getEquippedWeapon() == null) {
            sb.append("null,\n");
        } else {
            sb.append("\"").append(escapeJson(player.getEquippedWeapon().getName())).append("\",\n");
        }
        sb.append("  \"equippedArmor\": ");
        if (player.getEquippedArmor() == null) {
            sb.append("null,\n");
        } else {
            sb.append("\"").append(escapeJson(player.getEquippedArmor().getName())).append("\",\n");
        }

        sb.append("  \"inventory\": [");
        List<Item> inv = player.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append("\"").append(escapeJson(inv.get(i).getName())).append("\"");
        }
        sb.append("],\n");

        sb.append("  \"doors\": [");
        for (int i = 0; i < unlockedDoorOrder.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append("\"").append(escapeJson(unlockedDoorOrder.get(i))).append("\"");
        }
        sb.append("],\n");

        sb.append("  \"enemiesDefeated\": [");
        for (int i = 0; i < defeatedEnemyCoords.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append("\"").append(escapeJson(defeatedEnemyCoords.get(i))).append("\"");
        }
        sb.append("],\n");

        sb.append("  \"enemiesRemaining\": [");
        boolean firstEnemy = true;
        for (Enemy e : map.getEnemies()) {
            if (e.isAlive()) {
                if (!firstEnemy) {
                    sb.append(", ");
                }
                firstEnemy = false;
                sb.append("{\"id\": \"").append(escapeJson(e.getId()))
                        .append("\", \"name\": \"").append(escapeJson(e.getName()))
                        .append("\", \"role\": \"").append(escapeJson(e.getRoleName()))
                        .append("\", \"elite\": ").append(e.isElite())
                        .append(", \"dormant\": ").append(e.isDormant())
                        .append(", \"intent\": \"").append(e.getIntent().name())
                        .append("\", \"windingUp\": ").append(e.isWindingUp())
                        .append(", \"x\": ").append(e.getX())
                        .append(", \"y\": ").append(e.getY())
                        .append(", \"homeX\": ").append(e.getHomeX())
                        .append(", \"homeY\": ").append(e.getHomeY())
                        .append(", \"hp\": ").append(e.getHp())
                        .append(", \"maxHp\": ").append(e.getMaxHp()).append("}");
            }
        }
        sb.append("],\n");

        sb.append("  \"floorItemsRemaining\": ").append(map.countRemainingFloorItems()).append(",\n");
        sb.append("  \"chests\": [");
        List<Chest> chests = map.getChests();
        for (int i = 0; i < chests.size(); i++) {
            Chest c = chests.get(i);
            if (i > 0) sb.append(", ");
            sb.append("{\"id\": \"").append(escapeJson(c.getId()))
                    .append("\", \"x\": ").append(c.getX())
                    .append(", \"y\": ").append(c.getY())
                    .append(", \"state\": \"").append(c.getState().name())
                    .append("\", \"riskType\": \"").append(c.getRiskType().name())
                    .append("\", \"qualityTier\": \"").append(c.getQualityTier().name())
                    .append("\", \"revealedType\": ");
            if (c.getRevealedType() == null) sb.append("null}");
            else sb.append("\"").append(c.getRevealedType().name()).append("\"}");
        }
        sb.append("],\n");
        sb.append("  \"discoveredCount\": ").append(map.getDiscoveredCount()).append(",\n");
        sb.append("  \"traversableCells\": ").append(map.getTraversableCellCount()).append(",\n");
        sb.append("  \"lastMessage\": \"").append(escapeJson(getLastMessage())).append("\"\n");
        sb.append("}");
        return sb.toString();
    }

    private static String escapeJson(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\':
                    sb.append("\\\\");
                    break;
                case '"':
                    sb.append("\\\"");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        sb.append(' ');
                    } else {
                        sb.append(c);
                    }
                    break;
            }
        }
        return sb.toString();
    }
}

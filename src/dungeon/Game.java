package dungeon;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;

public class Game {
    private static final int MAX_LOG_ENTRIES = 8;
    private static final AtomicLong SEED_SEQUENCE = new AtomicLong(1L);

    private record PendingRewardRequest(RewardSource source, int sourceLevel) {}

    private final boolean fixedSeed;
    private final RewardConfig rewardConfig;
    private final SkillRegistry skillRegistry;
    private final RewardGenerator rewardGenerator;
    private long seed;
    private Random gameplayRng;

    private DungeonMap map;
    private Player player;
    private GameMode mode;
    private boolean running;
    private int commandCount;
    private final ArrayList<String> messageLog;
    private final ArrayList<String> unlockedDoorOrder;
    private final ArrayList<String> defeatedEnemyCoords;
    private final ArrayDeque<PendingRewardRequest> pendingRewardQueue;
    private RewardOffer activeRewardOffer;
    private Chest activeRewardChest;
    private RewardCard lastClaimedRewardCard;

    public Game() {
        this(nextDefaultSeed(), false, RewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY);
    }

    public Game(long seed) {
        this(seed, true, RewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY);
    }

    public Game(long seed, RewardConfig rewardConfig) {
        this(seed, true, rewardConfig, SkillCatalog.DEFAULT_REGISTRY);
    }

    public Game(long seed, RewardConfig rewardConfig, SkillRegistry skillRegistry) {
        this(seed, true, rewardConfig, skillRegistry);
    }

    private Game(long initialSeed, boolean fixedSeed, RewardConfig rewardConfig, SkillRegistry skillRegistry) {
        this.fixedSeed = fixedSeed;
        this.rewardConfig = rewardConfig != null ? rewardConfig : RewardConfig.DEFAULT;
        this.skillRegistry = skillRegistry != null ? skillRegistry : SkillCatalog.DEFAULT_REGISTRY;
        this.rewardGenerator = new RewardGenerator(this.rewardConfig, this.skillRegistry);
        this.seed = initialSeed;
        this.messageLog = new ArrayList<>();
        this.unlockedDoorOrder = new ArrayList<>();
        this.defeatedEnemyCoords = new ArrayList<>();
        this.pendingRewardQueue = new ArrayDeque<>();
        resetInternal(initialSeed);
    }

    private static long nextDefaultSeed() {
        long seq = SEED_SEQUENCE.getAndIncrement();
        return System.nanoTime() ^ (seq * 0x9E3779B97F4A7C15L);
    }

    public final void reset() {
        long runSeed = fixedSeed ? this.seed : nextDefaultSeed();
        resetInternal(runSeed);
    }

    public void reset(long newSeed) {
        resetInternal(newSeed);
    }

    private void resetInternal(long runSeed) {
        this.seed = runSeed;
        this.gameplayRng = new Random(runSeed);
        this.map = new DungeonMap(new Random(runSeed ^ 0x5A17C8E57L), this.rewardConfig);
        this.player = new Player(DungeonMap.START_X, DungeonMap.START_Y, DungeonMap.START_DIRECTION,
                this.rewardConfig, this.skillRegistry, new Random(runSeed ^ 0x51110FFE2L));
        this.mode = GameMode.EXPLORE;
        this.running = true;
        this.commandCount = 0;
        this.messageLog.clear();
        this.unlockedDoorOrder.clear();
        this.defeatedEnemyCoords.clear();
        this.pendingRewardQueue.clear();
        this.activeRewardOffer = null;
        this.activeRewardChest = null;
        this.lastClaimedRewardCard = null;
        this.map.updateDiscovery(player.getX(), player.getY(), player.getDirection());
        addLog("Entered Floor 1: The Sunken Ward. Reach the stairs down at (28, 3).");
        addLog("Use W (Forward/Attack/Open), A/D (Turn), I (Inventory), M (Map), Q (Quit) + Enter.");
    }

    public long getSeed() {
        return seed;
    }

    public RewardConfig getRewardConfig() {
        return rewardConfig;
    }

    public SkillRegistry getSkillRegistry() {
        return skillRegistry;
    }

    public DungeonMap getMap() {
        return map;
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
        activeRewardOffer = null;
        activeRewardChest = null;
        pendingRewardQueue.clear();
    }

    /**
     * Awards base EXP through the authoritative progression pipeline, applying the
     * player's EXP multiplier + fractional carry and enqueueing one mandatory
     * level-up reward offer per level gained.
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
            }
        }
        return levelsGained;
    }

    void enqueueRewardRequest(RewardSource source, int sourceLevel) {
        if (source == null || !player.isAlive() || mode == GameMode.GAME_OVER) {
            return;
        }
        pendingRewardQueue.addLast(new PendingRewardRequest(source, sourceLevel));
        activateNextRewardOfferIfNeeded();
    }

    private void activateNextRewardOfferIfNeeded() {
        if (!player.isAlive() || mode == GameMode.GAME_OVER) {
            clearPendingRewards();
            mode = GameMode.GAME_OVER;
            return;
        }
        while (activeRewardOffer == null && !pendingRewardQueue.isEmpty()) {
            PendingRewardRequest next = pendingRewardQueue.pollFirst();
            RewardOffer generated = rewardGenerator.generateOffer(next.source(), next.sourceLevel(), player, gameplayRng);
            if (generated != null) {
                activeRewardOffer = generated;
                mode = GameMode.REWARD;
            }
        }
    }

    public boolean handleCommand(String rawInput) {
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

        // Game Over always takes priority over exploration or pending rewards.
        if (!player.isAlive() && mode != GameMode.GAME_OVER) {
            clearPendingRewards();
            mode = GameMode.GAME_OVER;
        }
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
            case REWARD:
                handleRewardCommand(cmd);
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
        if ("Q".equals(cmd)) {
            running = false;
            return;
        }
        addLog("Game ended. Press R to restart Floor 1 or Q to quit.");
    }

    private void handleRewardCommand(String cmd) {
        if ("Q".equals(cmd)) {
            running = false;
            return;
        }
        if (!player.isAlive()) {
            clearPendingRewards();
            mode = GameMode.GAME_OVER;
            addLog("You have fallen in the Sunken Ward. Press R to restart or Q to quit.");
            return;
        }
        activateNextRewardOfferIfNeeded();
        if (activeRewardOffer == null) {
            mode = GameMode.EXPLORE;
            return;
        }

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
            addLog("Revealed Card " + (index + 1) + ": [" + card.getRarity().getLabel() + "] "
                    + card.getTitle() + " " + card.getHeadlineDelta()
                    + " (" + preview.statLabel() + ": " + preview.formatTransition() + ").");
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
                    + card.getTitle() + " " + card.getHeadlineDelta() + ". Confirm to claim.");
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
        RewardCard claimed = activeRewardOffer.claimSelected(player);
        if (claimed == null) {
            addLog("Unable to claim selected reward.");
            return;
        }
        lastClaimedRewardCard = claimed;
        String summary = activeRewardOffer.getClaimSummary();
        addLog("Claimed [" + claimed.getRarity().getLabel() + "] " + claimed.getTitle() + ": " + summary);

        if (activeRewardChest != null) {
            activeRewardChest.markClaimed();
            activeRewardChest = null;
        }
        activeRewardOffer = null;
        activateNextRewardOfferIfNeeded();
        if (activeRewardOffer == null) {
            mode = player.isAlive() ? GameMode.EXPLORE : GameMode.GAME_OVER;
        } else {
            mode = GameMode.REWARD;
            addLog("Next reward ready: " + activeRewardOffer.getTitle()
                    + " (" + getPendingRewardCount() + " pending).");
        }
    }

    private void handleInventoryCommand(String cmd) {
        if ("Q".equals(cmd)) {
            running = false;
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
            addLog("Invalid inventory command. Enter an item number, 0 to go back, or Q to quit.");
            return;
        }
        List<Item> items = player.getInventory();
        if (selection < 1 || selection > items.size()) {
            addLog("No item at slot " + selection + ". Enter 1-" + items.size() + " or 0 to return.");
            return;
        }
        Item chosen = items.get(selection - 1);
        String result = chosen.useFromInventory(player);
        addLog(result);
    }

    private void handleMapCommand(String cmd) {
        if ("Q".equals(cmd)) {
            running = false;
            return;
        }
        if ("M".equals(cmd) || "0".equals(cmd)) {
            mode = GameMode.EXPLORE;
            addLog("Returned to dungeon view.");
            return;
        }
        addLog("Map view active. Press M or 0 to return, or Q to quit.");
    }

    private void handleExploreCommand(String cmd) {
        if (!player.isAlive()) {
            clearPendingRewards();
            mode = GameMode.GAME_OVER;
            return;
        }
        for (String operation : new String[]{"LEARN", "CAST", "VIEW"}) {
            if (cmd.equals(operation) || cmd.startsWith(operation + " ")) {
                handleSkillCommand(operation, cmd.substring(operation.length()).trim());
                return;
            }
        }
        switch (cmd) {
            case "W":
                resolveForward();
                break;
            case "OPEN":
                resolveOpenChestAhead();
                break;
            case "A":
                player.turnLeft();
                map.updateDiscovery(player.getX(), player.getY(), player.getDirection());
                addLog("Turned left. Now facing " + player.getDirection().getLabel() + ".");
                checkFacingStairsHint();
                break;
            case "D":
                player.turnRight();
                map.updateDiscovery(player.getX(), player.getY(), player.getDirection());
                addLog("Turned right. Now facing " + player.getDirection().getLabel() + ".");
                checkFacingStairsHint();
                break;
            case "I":
                mode = GameMode.INVENTORY;
                addLog("Opened inventory. Select item number, 0 to return, or Q to quit.");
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
                addLog("Viewing explored map. Press M or 0 to return, or Q to quit.");
                break;
            case "Q":
                running = false;
                break;
            default:
                addLog("Unknown command '" + cmd + "'. Use W, A, D, E, I, M, or Q.");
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
            } else if (player.getWishdomPoints() < skill.getWpCost()) {
                addLog("Not enough WP. " + skill.getName() + " requires " + skill.getWpCost() + " WP.");
            } else if (player.learnSkill(skill)) {
                addLog("Unlocked " + skill.getName() + " (-" + skill.getWpCost() + " WP).");
            }
        } else if (!player.hasLearnedSkill(skill)) {
            addLog("Unlock " + skill.getName() + " before using it.");
        } else if (player.getPendingSkillEffect() != null) {
            addLog(player.getPendingSkillEffect().getSkill().getName()
                    + " is already in use for the next attack.");
        } else if (player.getMana() < skill.getManaCost()) {
            addLog("Not enough Mana. " + skill.getName() + " requires " + skill.getManaCost() + " Mana.");
        } else if (player.activateSkill(skill)) {
            addLog("Used " + skill.getName() + " (-" + skill.getManaCost() + " Mana). ATK +"
                    + player.getPendingAttackBonus() + " for the next attack.");
        }
    }

    private void resolveForward() {
        int nx = player.getX() + player.getDirection().getDx();
        int ny = player.getY() + player.getDirection().getDy();

        // 1. Living adjacent enemy first: attack once, stop, stay in original cell even if killed.
        Enemy enemy = map.getLivingEnemyAt(nx, ny);
        if (enemy != null) {
            resolveCombat(enemy);
            return;
        }

        // 2. Wall or out-of-bounds: stay in original cell.
        if (!map.inBounds(nx, ny) || map.isWall(nx, ny)) {
            addLog("A stone wall blocks your path.");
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

        // 5. Move once into (nx, ny).
        player.setPosition(nx, ny);
        map.updateDiscovery(player.getX(), player.getY(), player.getDirection());

        // Automatically pick up floor item (never collect twice, never auto-equip).
        Item picked = map.takeFloorItemAt(nx, ny);
        if (picked != null) {
            player.addItem(picked);
            if (picked instanceof Weapon || picked instanceof Armor) {
                addLog("Picked up " + picked.getName() + " (" + picked.getSummary() + "). Open Inventory (I) to equip.");
            } else {
                addLog("Picked up " + picked.getName() + " (" + picked.getSummary() + ").");
            }
        }

        // Trigger stairs / victory.
        if (map.isStairs(nx, ny)) {
            mode = GameMode.VICTORY;
            addLog("You descend the stairs. Floor 1 complete!");
            return;
        }

        if (picked == null) {
            addLog("Moved to (" + nx + ", " + ny + ") facing " + player.getDirection().getLabel() + ".");
        }
        checkFacingStairsHint();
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
        long chestOfferSeed = seed ^ (((long) chest.getId().hashCode()) * 0x9E3779B97F4A7C15L);
        RewardOffer offer = chest.open(player, rewardGenerator, new Random(chestOfferSeed));
        if (offer == null) {
            addLog("The chest holds no usable rewards right now.");
            return;
        }
        activeRewardChest = chest;
        activeRewardOffer = offer;
        mode = GameMode.REWARD;
        ChestType revealed = chest.getRevealedType();
        addLog("Opened " + revealed.getLabel() + "! Reveal all " + offer.getCardCount() + " cards and choose 1.");
    }

    private void resolveCombat(Enemy enemy) {
        if (!player.isAlive() || !enemy.isAlive()) {
            return;
        }
        int skillBonus = player.consumePendingAttackBonus();
        int playerAtk = player.getAttack() + skillBonus;
        int actualDealt = enemy.takeDamage(playerAtk);
        // Recovery is tied to a real basic attack, never to UI/time/blocked commands.
        if (skillBonus == 0) player.restoreMana(2);

        if (!enemy.isAlive()) {
            defeatedEnemyCoords.add(enemy.getX() + "," + enemy.getY());
            Enemy.Reward reward = enemy.claimReward();
            player.addWishdomPoints(reward.wp());
            int levelsGained = grantExp(reward.exp());
            int expGain = player.getLastEffectiveExpGained();
            addLog("You strike " + enemy.getName() + " for " + actualDealt + " damage and defeat it! (+"
                    + expGain + " EXP, +" + reward.wp() + " WP)");
            if (levelsGained > 0) {
                addLog("LEVEL UP! Reached Level " + player.getLevel()
                        + " (Max HP: " + player.getMaxHp()
                        + ", Max Mana: " + player.getMaxMana()
                        + ", +" + (levelsGained * rewardConfig.getAutoLevelWpBonus()) + " WP"
                        + ", HP: " + player.getHp()
                        + "). Choose a status reward card!");
            }
            map.updateDiscovery(player.getX(), player.getY(), player.getDirection());
            return;
        }

        addLog("You strike " + enemy.getName() + " for " + actualDealt
                + " damage (" + enemy.getName() + " HP: " + enemy.getHp() + "/" + enemy.getMaxHp() + ").");

        int rawCounter = Math.max(1, enemy.getAttack() - player.getDefense());
        int actualLoss = player.takeDamage(rawCounter);
        addLog(enemy.getName() + " counterattacks for " + actualLoss
                + " damage (Your HP: " + player.getHp() + "/" + player.getMaxHp() + ").");

        if (!player.isAlive()) {
            clearPendingRewards();
            mode = GameMode.GAME_OVER;
            addLog("You have fallen in the Sunken Ward. Press R to restart or Q to quit.");
        }
    }

    private void checkFacingStairsHint() {
        int fx = player.getX() + player.getDirection().getDx();
        int fy = player.getY() + player.getDirection().getDy();
        if (map.isStairs(fx, fy)) {
            addLog("Stairs down. You cannot return.");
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
        sb.append("  \"mode\": \"").append(mode.name()).append("\",\n");
        sb.append("  \"won\": ").append(isWon()).append(",\n");
        sb.append("  \"gameOver\": ").append(isGameOver()).append(",\n");
        sb.append("  \"running\": ").append(running).append(",\n");
        sb.append("  \"commands\": ").append(commandCount).append(",\n");
        sb.append("  \"pendingRewards\": ").append(getPendingRewardCount()).append(",\n");
        sb.append("  \"position\": [").append(player.getX()).append(", ").append(player.getY()).append("],\n");
        sb.append("  \"direction\": ").append(player.getDirection().getId()).append(",\n");
        sb.append("  \"facing\": \"").append(player.getDirection().getLabel()).append("\",\n");
        sb.append("  \"level\": ").append(player.getLevel()).append(",\n");
        sb.append("  \"hp\": ").append(player.getHp()).append(",\n");
        sb.append("  \"maxHp\": ").append(player.getMaxHp()).append(",\n");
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
                sb.append("{\"name\": \"").append(escapeJson(e.getName()))
                        .append("\", \"x\": ").append(e.getX())
                        .append(", \"y\": ").append(e.getY())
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

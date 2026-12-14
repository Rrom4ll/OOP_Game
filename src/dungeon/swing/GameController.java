package dungeon.swing;

import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyTurnEvent;
import dungeon.enemy.RoleBehavior;
import dungeon.game.AdventurerClass;
import dungeon.game.Game;
import dungeon.game.GameMode;
import dungeon.game.Player;
import dungeon.item.Armor;
import dungeon.item.Accessory;
import dungeon.item.EquipmentSlot;
import dungeon.item.Ammunition;
import dungeon.item.ArcheryWeapon;
import dungeon.item.Firearm;
import dungeon.item.RangedWeapon;
import dungeon.item.Item;
import dungeon.item.KeyItem;
import dungeon.item.ManaPotion;
import dungeon.item.Potion;
import dungeon.item.Weapon;
import dungeon.reward.RewardOffer;
import dungeon.reward.RewardSource;
import dungeon.skill.Skill;
import dungeon.swing.audio.ActionSoundPolicy;
import dungeon.swing.audio.AudioSettings;
import dungeon.swing.audio.SoundManager;
import dungeon.swing.audio.SoundManager.Cue;
import dungeon.swing.render.Presentation;
import dungeon.swing.render.UiTheme;
import dungeon.world.Chest;
import dungeon.world.ChestType;
import dungeon.world.CurseSpec;
import dungeon.world.Direction;
import dungeon.world.Door;
import dungeon.world.DungeonMap;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.swing.Timer;

/**
 * Coordinates the core {@link Game} model, {@link GameAnimator}, {@link MessageFeed},
 * {@link OverlayMode}, and anti-repeat keyboard/mouse UI inputs.
 */
public final class GameController implements GameAnimator.BeatListener {

    public static final class ContextHint {
        public final String title;
        public final String actionText;
        public final Color accentColor;

        public ContextHint(String title, String actionText, Color accentColor) {
            this.title = title;
            this.actionText = actionText;
            this.accentColor = accentColor;
        }
    }

    public static final int PAUSE_OPTION_COUNT = 3;
    private static final int QUIT_SOUND_DELAY_MS = 140;

    private final Game game;
    private final Presentation presentation;
    private final GameAnimator animator;
    private final MessageFeed feed;
    private final SoundManager sound = new SoundManager();
    private final RewardUiState rewardUiState = new RewardUiState();
    private final Set<String> heldKeys = new HashSet<>();

    private OverlayMode overlay = OverlayMode.NONE;
    private DungeonMap introducedBossArena;
    private int selectedInventoryIndex = 0;
    private int inventoryChoiceIndex;
    private boolean merchantSelling;
    private int merchantSelection;
    private Item fusionFirst;
    private int fusionSelection;
    private String lastFusionFeedback = "";
    private String lastMerchantFeedback = "";
    private dungeon.game.InventoryDecision shownInventoryDecision;
    private int pauseSelectionIndex = 0;
    private int journalScrollFromBottom = 0;
    private String lastInventoryFeedback = "";
    private String selectedSkillId;
    private String lastSkillFeedback = "";
    private String lastRiskFeedback = "";

    private boolean quitRequested = false;
    private Runnable quitHandler;
    private ActionOutcome lastOutcome;

    public GameController() {
        this(new Game());
    }

    public GameController(Game game) {
        this.game = game;
        this.presentation = new Presentation();
        this.animator = new GameAnimator(this.presentation);
        this.feed = new MessageFeed();
        this.animator.setBeatListener(this);
        initializeSessionState();
    }

    private void initializeSessionState() {
        animator.syncImmediately(game);
        overlay = OverlayMode.NONE;
        introducedBossArena = null;
        selectedInventoryIndex = 0;
        pauseSelectionIndex = 0;
        journalScrollFromBottom = 0;
        lastInventoryFeedback = "";
        selectedSkillId = null;
        lastSkillFeedback = "";
        lastRiskFeedback = "";
        rewardUiState.reset();
        feed.clear();
        DungeonMap map = game.getMap();
        feed.recordJournalOnly(
                "Entered Floor " + game.getFloorNumber() + ": The Sunken Ward (Seed: " + game.getSeedCode()
                        + ", " + map.getWidth() + "x" + map.getHeight()
                        + "). Reach the stairs down at (" + map.getStairsX() + ", " + map.getStairsY() + ").",
                MessageFeed.Kind.INFO,
                0
        );
        syncMandatoryOverlaysIfReady();
    }

    public Game getGame() {
        return game;
    }

    public Presentation getPresentation() {
        return presentation;
    }

    public GameAnimator getAnimator() {
        return animator;
    }

    public MessageFeed getMessageFeed() {
        return feed;
    }

    private boolean usePersistentAudioSettings;

    void loadAudioSettings() {
        AudioSettings settings = AudioSettings.load();
        sound.setVolume(settings.volume());
        sound.setMuted(settings.muted());
        usePersistentAudioSettings = true;
    }

    private void saveAudioSettings() {
        if (usePersistentAudioSettings) new AudioSettings(sound.getVolume(), sound.isMuted()).save();
    }

    public void startAudio() {
        sound.start();
    }

    public SoundManager.BackgroundTrack getBackgroundTrack() {
        return sound.getBackgroundTrack();
    }

    public void closeAudio() {
        sound.close();
    }

    public boolean isSoundMuted() {
        return sound.isMuted();
    }

    public int getSoundVolume() {
        return sound.getVolume();
    }

    public void toggleSoundMuted() {
        sound.setMuted(!sound.isMuted());
        saveAudioSettings();
        sound.play(Cue.UI_CLICK);
    }

    public void adjustSoundVolume(int delta) {
        sound.setVolume((int) Math.clamp((long) sound.getVolume() + delta, 0L, 100L));
        saveAudioSettings();
        sound.play(Cue.UI_CLICK);
    }

    public RewardUiState getRewardUiState() {
        return rewardUiState;
    }

    public boolean isMandatoryRewardActive() {
        return overlay == OverlayMode.REWARD
                || game.getMode() == GameMode.REWARD
                || game.hasPendingRewards();
    }

    public boolean isMandatoryRiskPromptActive() {
        return overlay == OverlayMode.RISK_CONFIRM || game.isRiskPromptActive();
    }

    public String getLastRiskFeedback() {
        return lastRiskFeedback;
    }

    public OverlayMode getOverlay() {
        return overlay;
    }

    public int getSelectedInventoryIndex() {
        clampInventorySelection();
        return selectedInventoryIndex;
    }

    public int getPauseSelectionIndex() {
        return pauseSelectionIndex;
    }

    public int getJournalScrollFromBottom() {
        return journalScrollFromBottom;
    }

    public String getLastInventoryFeedback() {
        return lastInventoryFeedback;
    }

    public ActionOutcome getLastOutcome() {
        return lastOutcome;
    }

    public boolean isQuitRequested() {
        return quitRequested;
    }

    public int getHeldKeyCount() {
        return heldKeys.size();
    }

    public boolean isKeyHeld(String keyId) {
        return heldKeys.contains(keyId);
    }

    public void setQuitHandler(Runnable quitHandler) {
        this.quitHandler = quitHandler;
    }

    /**
     * Handles a logical key press with strict anti-repeat gating:
     * repeated key-down events for an already-held key are ignored until released.
     */
    public boolean onKeyPressed(String keyId) {
        if (keyId == null || keyId.isEmpty()) {
            return false;
        }
        if (!heldKeys.add(keyId)) {
            return false;
        }
        return dispatchKey(keyId);
    }

    public void onKeyReleased(String keyId) {
        if (keyId != null) {
            heldKeys.remove(keyId);
        }
    }

    public void clearHeldKeys() {
        heldKeys.clear();
    }

    /**
     * Dispatches a single non-repeating key action according to the active overlay and animation lock.
     */
    public boolean dispatchKey(String keyId) {
        if (quitRequested) return false;
        if ("Q".equals(keyId)) return false;

        // Never queue or accept gameplay actions while an animation sequence is in flight.
        if (animator.isInputLocked()) {
            return false;
        }

        syncMandatoryOverlaysIfReady();

        if (overlay == OverlayMode.BOSS_INTRO) {
            if ("ENTER".equals(keyId) || "ESCAPE".equals(keyId)) closeBossIntro();
            return true;
        }

        if (overlay == OverlayMode.RISK_CONFIRM) {
            return handleRiskConfirmKey(keyId);
        }

        if (overlay == OverlayMode.REWARD) {
            return handleRewardKey(keyId);
        }

        if (overlay == OverlayMode.CHARACTER) return handleCharacterKey(keyId);
        if (overlay == OverlayMode.TRADE) return handleMerchantKey(keyId);
        if (overlay == OverlayMode.FUSION) return handleFusionKey(keyId);
        if(overlay==OverlayMode.INVENTORY_CHOICE) return handleInventoryChoiceKey(keyId);

        if ("E".equals(keyId) && !isEndMode() && !isMandatoryRewardActive() && !isMandatoryRiskPromptActive()) {
            toggleOverlay(OverlayMode.SKILLS);
            return true;
        }

        switch (overlay) {
            case INVENTORY_CHOICE:
                return handleInventoryChoiceKey(keyId);
            case RISK_CONFIRM:
                return handleRiskConfirmKey(keyId);
            case REWARD:
                return handleRewardKey(keyId);
            case VICTORY:
            case GAME_OVER:
                if ("ESCAPE".equals(keyId)) {
                    openPause();
                    return true;
                }
                if ("R".equals(keyId)) {
                    restartGame();
                    return true;
                }
                return false;

            case INVENTORY:
                return handleInventoryKey(keyId);
            case SKILLS:
                if (keyId.matches("[1-4]")) {
                    equipSelectedSkill(Integer.parseInt(keyId) - 1);
                    return true;
                }
                if ("ESCAPE".equals(keyId) || "0".equals(keyId)) {
                    closeOverlay();
                    return true;
                }
                if ("UP".equals(keyId) || "DOWN".equals(keyId)) {
                    moveSkillSelection("UP".equals(keyId) ? -1 : 1);
                    return true;
                }
                if ("ENTER".equals(keyId) || "SPACE".equals(keyId)) {
                    activateSelectedSkill();
                    return true;
                }
                return false;

            case MAP:
                if ("M".equals(keyId) || "0".equals(keyId) || "ESCAPE".equals(keyId)) {
                    closeOverlay();
                    return true;
                }
                return false;

            case JOURNAL:
                return handleJournalKey(keyId);

            case PAUSE:
                return handlePauseKey(keyId);

            case NONE:
            default:
                return handleExploreKey(keyId);
        }
    }

    private boolean handleFusionKey(String key) {
        switch (key) {
            case "F", "ESCAPE", "0" -> closeOverlay();
            case "LEFT" -> clearFusionFirst();
            case "UP" -> selectFusionRow(fusionSelection - 1);
            case "DOWN" -> selectFusionRow(fusionSelection + 1);
            case "ENTER", "SPACE" -> confirmFusionSelection();
            default -> { return false; }
        }
        return true;
    }

    public List<Integer> getFusionItemIndices() {
        return dungeon.trade.FusionTable.candidates(game.getPlayer(), fusionFirst);
    }

    public Item getFusionFirst() { return fusionFirst; }
    public int getFusionSelection() { return fusionSelection; }
    public String getLastFusionFeedback() { return lastFusionFeedback; }

    public Item getFusionPreview() {
        Item second = getSelectedFusionPartner();
        return second == null ? null : dungeon.trade.FusionTable.preview(game.getPlayer(), fusionFirst, second);
    }

    public Item getSelectedFusionPartner() {
        List<Integer> rows = getFusionItemIndices();
        return fusionFirst == null || fusionSelection >= rows.size()
                ? null : game.getPlayer().getInventory().get(rows.get(fusionSelection));
    }

    public boolean hasFusionMatch(Item item) {
        return item != null && !dungeon.trade.FusionTable.candidates(game.getPlayer(), item).isEmpty();
    }

    public void openFusionFromInventory() {
        if (overlay != OverlayMode.INVENTORY || animator.isInputLocked()) return;
        List<Item> inventory = game.getPlayer().getInventory();
        Item item = selectedInventoryIndex < inventory.size() ? inventory.get(selectedInventoryIndex) : null;
        if (!hasFusionMatch(item)) {
            lastInventoryFeedback = "Choose an item that has a matching copy.";
        } else if (!game.isFusionTableInReach()) {
            lastInventoryFeedback = "Face a Fusion Table to combine this pair.";
        } else if (game.isInClosePursuitOrAdjacentThreat()) {
            lastInventoryFeedback = "Get to safety before fusing.";
        } else {
            closeOverlay();
            executeCoreAction("F");
            if (overlay == OverlayMode.FUSION) {
                fusionFirst = item;
                fusionSelection = 0;
            }
        }
    }

    public void selectFusionRow(int selection) {
        if (overlay == OverlayMode.FUSION) {
            fusionSelection = Math.max(0, Math.min(selection, getFusionItemIndices().size() - 1));
        }
    }

    public void clearFusionFirst() {
        if (overlay != OverlayMode.FUSION) return;
        fusionFirst = null;
        fusionSelection = 0;
        lastFusionFeedback = "";
    }

    public void confirmFusionSelection() {
        if (overlay != OverlayMode.FUSION || game.getMode() != GameMode.FUSION || animator.isInputLocked()) return;
        List<Integer> rows = getFusionItemIndices();
        if (fusionSelection >= rows.size()) return;
        Player player = game.getPlayer();
        int selected = rows.get(fusionSelection);
        if (fusionFirst == null) {
            fusionFirst = player.getInventory().get(selected);
            fusionSelection = 0;
            lastFusionFeedback = "";
        } else {
            Item first = fusionFirst;
            int firstIndex = player.getInventory().indexOf(first);
            ActionOutcome outcome = executeCoreAction("FUSE " + (firstIndex + 1) + " " + (selected + 1));
            if (!player.getInventory().contains(first)) clearFusionFirst();
            lastFusionFeedback = outcome.lastCoreMessage;
        }
        sound.play(Cue.UI_CLICK);
    }

    private boolean handleMerchantKey(String key) {
        switch (key) {
            case "T", "ESCAPE", "0" -> closeOverlay();
            case "LEFT" -> showMerchantTab(false);
            case "RIGHT" -> showMerchantTab(true);
            case "UP" -> selectMerchantRow(merchantSelection - 1);
            case "DOWN" -> selectMerchantRow(merchantSelection + 1);
            case "ENTER", "SPACE" -> tradeSelectedMerchantRow();
            default -> { return false; }
        }
        return true;
    }

    public boolean isMerchantSelling() { return merchantSelling; }
    public int getMerchantSelection() { return merchantSelection; }
    public String getLastMerchantFeedback() { return lastMerchantFeedback; }

    public List<Integer> getMerchantItemIndices() {
        var merchant = game.getMap().getMerchant();
        if (merchant == null) return List.of();
        List<Item> inventory = game.getPlayer().getInventory();
        if (!merchantSelling) {
            return java.util.stream.IntStream.range(0, merchant.getOffers().size()).boxed().toList();
        }
        return java.util.stream.IntStream.range(0, inventory.size())
                .filter(index -> dungeon.trade.Merchant.canSell(game.getPlayer(), inventory.get(index))).boxed().toList();
    }

    public void showMerchantTab(boolean sell) {
        if (overlay != OverlayMode.TRADE || merchantSelling == sell) return;
        merchantSelling = sell;
        merchantSelection = 0;
        lastMerchantFeedback = "";
        sound.play(Cue.UI_CLICK);
    }

    public void selectMerchantRow(int index) {
        if (overlay != OverlayMode.TRADE) return;
        merchantSelection = Math.max(0, Math.min(index, getMerchantItemIndices().size() - 1));
    }

    public void tradeSelectedMerchantRow() {
        if (overlay != OverlayMode.TRADE || game.getMode() != GameMode.TRADE || animator.isInputLocked()) return;
        List<Integer> indices = getMerchantItemIndices();
        if (merchantSelection >= indices.size()) return;
        int index = indices.get(merchantSelection);
        ActionOutcome outcome = executeCoreAction((merchantSelling ? "SELL " : "BUY ") + (index + 1));
        lastMerchantFeedback = outcome.lastCoreMessage;
        selectMerchantRow(merchantSelection);
        if (outcome.tradeAction == ActionOutcome.TradeAction.NONE) sound.play(Cue.UI_CLICK);
    }

    private boolean handleRiskConfirmKey(String keyId) {
        if ("ENTER".equals(keyId) || "SPACE".equals(keyId) || "Y".equals(keyId) || "1".equals(keyId)) {
            return confirmRiskPrompt();
        }
        if ("ESCAPE".equals(keyId) || "0".equals(keyId) || "N".equals(keyId) || "2".equals(keyId)) {
            return declineRiskPrompt();
        }
        return false;
    }

    /**
     * Explicit Cursed Chest confirmation (keyboard Enter/Y or Confirm button).
     * Pays the displayed cost ONCE via core Game and triggers the normal Red/Green/Blue chest burst.
     */
    public boolean confirmRiskPrompt() {
        if (overlay != OverlayMode.RISK_CONFIRM || animator.isInputLocked()) {
            return false;
        }
        ActionOutcome outcome = executeCoreAction("CONFIRM");
        if (outcome != null && outcome.type == ActionOutcome.Type.CHEST_OPENED) {
            lastRiskFeedback = "";
            return true;
        }
        if (outcome != null && outcome.lastCoreMessage != null) {
            lastRiskFeedback = outcome.lastCoreMessage;
        }
        return false;
    }

    /**
     * Explicit Cursed Chest decline (keyboard Esc/N/0 or Decline button).
     * Charges 0 HP/Mana, consumes 0 world turns, and leaves the chest optional.
     */
    public boolean declineRiskPrompt() {
        if (overlay != OverlayMode.RISK_CONFIRM || animator.isInputLocked()) {
            return false;
        }
        lastRiskFeedback = "";
        executeCoreAction("DECLINE");
        return true;
    }

    private boolean handleRewardKey(String keyId) {
        if ("ESCAPE".equals(keyId)) {
            if (isClassMasteryOpen()) openPause();
            else executeCoreAction("DISMISS");
            return true;
        }
        if ("R".equals(keyId)) return revealAllRewardCards();
        if ("1".equals(keyId) || "2".equals(keyId) || "3".equals(keyId)) {
            return interactRewardCard(keyId.charAt(0) - '1');
        }
        if ("LEFT".equals(keyId)) {
            return moveRewardSelection(-1);
        }
        if ("RIGHT".equals(keyId)) {
            return moveRewardSelection(1);
        }
        if ("ENTER".equals(keyId) || "SPACE".equals(keyId)) {
            return confirmRewardSelection();
        }
        // While the offer is open, gameplay keys stay blocked; Esc is handled explicitly above.
        return false;
    }

    /**
     * Shared keyboard & mouse handler for reward card slots (0-based index):
     * - Reveals one hidden card at a time with flip animation (never auto-selects or auto-claims).
     * - Once all cards are revealed and flipped, selects the clicked/pressed card.
     */
    public boolean interactRewardCard(int index) {
        if (overlay != OverlayMode.REWARD || animator.isInputLocked() || rewardUiState.isFlipping()) {
            return false;
        }
        RewardOffer offer = game.getActiveRewardOffer();
        if (offer == null || !offer.isValidIndex(index)) {
            syncMandatoryOverlaysIfReady();
            return false;
        }
        if (!offer.isRevealed(index)) {
            executeCoreAction("REVEAL " + (index + 1));
            if (offer.isRevealed(index)) {
                rewardUiState.startFlip(offer, index);
                return true;
            }
            return false;
        }
        if (offer.areAllRevealed() && rewardUiState.areAllFacesVisible(offer)) {
            executeCoreAction("SELECT " + (index + 1));
            return offer.getSelectedIndex() == index;
        }
        return false;
    }

    public boolean revealAllRewardCards() {
        if (overlay != OverlayMode.REWARD || animator.isInputLocked() || rewardUiState.isFlipping()) {
            return false;
        }
        RewardOffer offer = game.getActiveRewardOffer();
        if (offer == null || offer.areAllRevealed()) return false;
        for (int i = 0; i < offer.getCardCount(); i++) {
            if (!offer.isRevealed(i)) executeCoreAction("REVEAL " + (i + 1));
        }
        rewardUiState.syncWithOffer(offer);
        return offer.areAllRevealed();
    }

    public boolean moveRewardSelection(int delta) {
        if (overlay != OverlayMode.REWARD || animator.isInputLocked() || rewardUiState.isFlipping()) {
            return false;
        }
        RewardOffer offer = game.getActiveRewardOffer();
        if (offer == null || !offer.areAllRevealed() || !rewardUiState.areAllFacesVisible(offer)) {
            return false;
        }
        int count = offer.getCardCount();
        int current = offer.getSelectedIndex();
        int next = current < 0 ? (delta < 0 ? count - 1 : 0) : (current + delta + count) % count;
        executeCoreAction("SELECT " + (next + 1));
        return offer.getSelectedIndex() == next;
    }

    /**
     * Explicit reward confirmation (keyboard Enter/Space or clicking Confirm button).
     * Claims the selected card ONCE via core Game, then advances queue or closes overlay.
     */
    public boolean confirmRewardSelection() {
        if (overlay != OverlayMode.REWARD || animator.isInputLocked() || rewardUiState.isFlipping()) {
            return false;
        }
        RewardOffer offer = game.getActiveRewardOffer();
        if (offer == null || !offer.areAllRevealed() || !rewardUiState.areAllFacesVisible(offer)
                || offer.getSelectedIndex() < 0) {
            return false;
        }
        ActionOutcome outcome = executeCoreAction("CONFIRM");
        syncMandatoryOverlaysIfReady();
        return outcome != null && outcome.claimedRewardCard != null;
    }

    public boolean activateSkillSlot(int slot) {
        if(overlay!=OverlayMode.NONE || animator.isInputLocked()) return false;
        Skill skill = game.getPlayer().getEquippedSkill(slot);
        if (skill == null) return false;
        executeCoreAction("CAST " + skill.getId());
        return true;
    }

    private boolean handleExploreKey(String keyId) {
        if(keyId.matches("[1-4]")) return activateSkillSlot(Integer.parseInt(keyId)-1);
        switch (keyId) {
            case "F":
                executeCoreAction("F");
                return true;
            case "T":
                executeCoreAction("T");
                return true;
            case "ENTER":
                executeCoreAction("TAKE");
                return true;
            case "R":
                if (!(game.getPlayer().getEquippedWeapon() instanceof RangedWeapon weapon) || !weapon.requiresReload()) return false;
                executeCoreAction(keyId);
                return true;
            case "H", "B", "N":
                executeCoreAction(keyId);
                return true;
            case "W":
            case "S":
            case "A":
            case "D":
                executeCoreAction(keyId);
                return true;
            case "G":
                AdventurerClass role = game.getPlayer().getAdventurerClass();
                if (role != AdventurerClass.VANGUARD && role != AdventurerClass.ARCANIST) return false;
                executeCoreAction(keyId);
                return true;
            case "Z", "C":
                if (!("C".equals(keyId) && game.hasOpenFirearm())
                        && game.getPlayer().getAdventurerClass() != AdventurerClass.DUELIST) return false;
                executeCoreAction(keyId);
                return true;
            case "P":
                openCharacter();
                return true;
            case "I":
                openInventory();
                return true;
            case "M":
                openMap();
                return true;
            case "F3":
                openJournal();
                return true;
            case "ESCAPE":
                openPause();
                return true;
            default:
                return false;
        }
    }

    private boolean handleInventoryKey(String keyId) {
        if ("P".equals(keyId)) { openCharacter(); return true; }
        if ("F".equals(keyId)) {
            openFusionFromInventory();
            return true;
        }
        if("X".equals(keyId)) { discardSelectedInventoryItem();return true; }
        if ("I".equals(keyId)) {
            toggleOverlay(OverlayMode.INVENTORY);
            return true;
        }
        if ("0".equals(keyId) || "ESCAPE".equals(keyId)) {
            closeOverlay();
            return true;
        }
        if ("UP".equals(keyId)) {
            moveInventorySelection(-1);
            return true;
        }
        if ("DOWN".equals(keyId)) {
            moveInventorySelection(1);
            return true;
        }
        if ("ENTER".equals(keyId) || "SPACE".equals(keyId)) {
            useSelectedInventoryItem();
            return true;
        }
        return false;
    }

    private boolean handleJournalKey(String keyId) {
        if ("F3".equals(keyId) || "0".equals(keyId) || "ESCAPE".equals(keyId)) {
            closeOverlay();
            return true;
        }
        if ("UP".equals(keyId)) {
            scrollJournal(1);
            return true;
        }
        if ("DOWN".equals(keyId)) {
            scrollJournal(-1);
            return true;
        }
        if ("PAGE_UP".equals(keyId)) {
            scrollJournal(8);
            return true;
        }
        if ("PAGE_DOWN".equals(keyId)) {
            scrollJournal(-8);
            return true;
        }
        return false;
    }

    private boolean handlePauseKey(String keyId) {
        if ("M".equals(keyId)) {
            toggleSoundMuted();
            return true;
        }
        if ("LEFT".equals(keyId) || "RIGHT".equals(keyId)) {
            adjustSoundVolume("LEFT".equals(keyId) ? -10 : 10);
            return true;
        }
        if ("ESCAPE".equals(keyId)) {
            closeOverlay();
            return true;
        }
        if ("UP".equals(keyId)) {
            pauseSelectionIndex = (pauseSelectionIndex + PAUSE_OPTION_COUNT - 1) % PAUSE_OPTION_COUNT;
            sound.play(Cue.UI_CLICK);
            return true;
        }
        if ("DOWN".equals(keyId)) {
            pauseSelectionIndex = (pauseSelectionIndex + 1) % PAUSE_OPTION_COUNT;
            sound.play(Cue.UI_CLICK);
            return true;
        }
        if ("ENTER".equals(keyId) || "SPACE".equals(keyId)) {
            activatePauseOption(pauseSelectionIndex);
            return true;
        }
        return false;
    }

    public void activatePauseOption(int index) {
        if (overlay != OverlayMode.PAUSE) {
            return;
        }
        switch (index) {
            case 0:
                closeOverlay();
                break;
            case 1:
                restartGame();
                break;
            case 2:
                requestQuit();
                break;
            default:
                break;
        }
    }

    public void setPauseSelectionIndex(int index) {
        if (index >= 0 && index < PAUSE_OPTION_COUNT) {
            pauseSelectionIndex = index;
        }
    }

    // ---- HUD / Overlay navigation methods (shared by keyboard & mouse) ----

    private boolean canOpenOverlay() {
        return overlay != OverlayMode.BOSS_INTRO && !animator.isInputLocked()
                && !isMandatoryRewardActive() && !isMandatoryRiskPromptActive();
    }

    public void toggleOverlay(OverlayMode target) {
        if (!canOpenOverlay()) {
            return;
        }
        if (overlay == OverlayMode.VICTORY || overlay == OverlayMode.GAME_OVER) {
            return;
        }
        if (overlay == target) {
            closeOverlay(switch (target) {
                case SKILLS -> Cue.UI_SKILL;
                case INVENTORY -> Cue.UI_INVENTORY;
                default -> Cue.UI_CLICK;
            });
            return;
        }
        switch (target) {
            case SKILLS:
                openSkills();
                break;
            case CHARACTER:
                openCharacter();
                break;
            case INVENTORY:
                openInventory();
                break;
            case MAP:
                openMap();
                break;
            case JOURNAL:
                openJournal();
                break;
            case PAUSE:
                openPause();
                break;
            case NONE:
                closeOverlay();
                break;
            default:
                break;
        }
    }

    public void openSkills() {
        if(game.getInventoryDecision()!=null) return;
        if (!canOpenOverlay()) return;
        ensureCoreExploreBeforeSwitching();
        overlay = OverlayMode.SKILLS;
        selectedSkillId = null;
        lastSkillFeedback = "";
        sound.play(Cue.UI_SKILL);
    }

    public List<Skill> getSkillDisplayOrder() {
        Player player = game.getPlayer();
        List<Skill> skills = new ArrayList<>(player.getAvailableSkills());
        skills.sort((a, b) -> Boolean.compare(!player.hasLearnedSkill(a), !player.hasLearnedSkill(b)));
        return skills;
    }

    public Skill getSelectedSkill() {
        for (Skill skill : getSkillDisplayOrder()) {
            if (skill.getId().equals(selectedSkillId)) return skill;
        }
        return null;
    }

    public String getLastSkillFeedback() {
        return lastSkillFeedback;
    }

    public void selectSkill(String id) {
        if (overlay != OverlayMode.SKILLS || animator.isInputLocked()) return;
        for (Skill skill : getSkillDisplayOrder()) {
            if (skill.getId().equalsIgnoreCase(id)) {
                selectedSkillId = skill.getId();
                executeCoreAction("VIEW " + selectedSkillId);
                lastSkillFeedback = "";
                return;
            }
        }
    }

    public void moveSkillSelection(int delta) {
        if (overlay != OverlayMode.SKILLS || animator.isInputLocked()) return;
        List<Skill> skills = getSkillDisplayOrder();
        if (skills.isEmpty()) return;
        int current = skills.indexOf(getSelectedSkill());
        int next = current < 0 ? (delta < 0 ? skills.size() - 1 : 0)
                : Math.max(0, Math.min(skills.size() - 1, current + delta));
        selectSkill(skills.get(next).getId());
    }

    public void activateSelectedSkill() {
        if (overlay != OverlayMode.SKILLS || animator.isInputLocked()) return;
        Skill skill = getSelectedSkill();
        if (skill == null) return;
        Player player = game.getPlayer();
        if (player.hasLearnedSkill(skill) && !player.isSkillEquipped(skill) && player.getSkillCapacity() == 1) {
            equipSelectedSkill(0);
            return;
        }
        ActionOutcome outcome = executeCoreAction((player.hasLearnedSkill(skill) ? "CAST " : "LEARN ")
                + skill.getId());
        lastSkillFeedback = outcome.lastCoreMessage;
        if (outcome.worldTurnAdvanced && outcome.usedSkill instanceof dungeon.skill.TacticalSkill) overlay = OverlayMode.NONE;
    }

    public void equipSelectedSkill(int slot) {
        if (overlay != OverlayMode.SKILLS || animator.isInputLocked()) return;
        Skill skill = getSelectedSkill();
        if (skill == null || slot < 0) return;
        Player player = game.getPlayer();
        Skill before = player.getEquippedSkill(slot);
        ActionOutcome outcome = executeCoreAction("EQUIPSKILL " + skill.getId() + " " + (slot + 1));
        lastSkillFeedback = outcome.lastCoreMessage;
        sound.play(before == player.getEquippedSkill(slot) ? Cue.UI_CLICK : Cue.UI_EQUIP);
    }

    private EquipmentSlot characterSlot = EquipmentSlot.RING;
    private int gearIndex;

    public EquipmentSlot characterSlot() { return characterSlot; }
    public int gearIndex() { return gearIndex; }

    public void openCharacter() {
        if (!canOpenOverlay() || game.getInventoryDecision() != null || isEndMode()) return;
        boolean fromBag = overlay == OverlayMode.INVENTORY;
        if (!fromBag) openInventory();
        if (game.getMode() != GameMode.INVENTORY) return;
        overlay = OverlayMode.CHARACTER;
        var items = game.getPlayer().getInventory();
        EquipmentSlot slot = fromBag && selectedInventoryIndex < items.size() ? slotOf(items.get(selectedInventoryIndex)) : null;
        if (slot != null) selectSlot(slot);
        else selectSlot(items.stream().filter(Accessory.class::isInstance).map(GameController::slotOf)
                .findFirst().orElse(EquipmentSlot.WEAPON));
        if (selectedInventoryIndex < items.size() && slot != null)
            gearIndex = gearOptions().indexOf(items.get(selectedInventoryIndex));
    }

    private static EquipmentSlot slotOf(Item item) {
        if (item instanceof Accessory a) return a.kind().slot;
        if (item instanceof Armor) return EquipmentSlot.ARMOR;
        return item instanceof Weapon ? EquipmentSlot.WEAPON : null;
    }

    public List<Item> gearOptions() {
        return game.getPlayer().getInventory().stream().filter(it -> slotOf(it) == characterSlot).toList();
    }

    public void selectSlot(EquipmentSlot slot) {
        characterSlot = slot;
        gearIndex = Math.max(0, gearOptions().indexOf(game.getPlayer().equipped(slot)));
        lastInventoryFeedback = "";
    }

    public void selectGear(int row) {
        gearIndex = Math.max(0, Math.min(row, gearOptions().size() - 1));
        lastInventoryFeedback = "";
    }

    public void wearSelected() {
        List<Item> choices = gearOptions();
        if (overlay != OverlayMode.CHARACTER || gearIndex >= choices.size() || animator.isInputLocked()) return;
        useInventorySlot(game.getPlayer().getInventory().indexOf(choices.get(gearIndex)) + 1);
    }

    private boolean handleCharacterKey(String key) {
        var slots = EquipmentSlot.values();
        switch (key) {
            case "I" -> openInventory();
            case "P", "ESCAPE", "0" -> closeOverlay();
            case "UP", "DOWN" -> selectSlot(slots[Math.floorMod(characterSlot.ordinal()
                    + ("UP".equals(key) ? -1 : 1), slots.length)]);
            case "LEFT", "RIGHT" -> selectGear(Math.floorMod(gearIndex + ("LEFT".equals(key) ? -1 : 1),
                    Math.max(1, gearOptions().size())));
            case "ENTER", "SPACE" -> wearSelected();
            default -> { return false; }
        }
        return true;
    }

    public void openInventory() {
        if(game.getInventoryDecision()!=null) return;
        if (!canOpenOverlay()) {
            return;
        }
        if (overlay == OverlayMode.CHARACTER && game.getMode() == GameMode.INVENTORY) {
            var choices = gearOptions();
            if (gearIndex < choices.size()) selectedInventoryIndex = game.getPlayer().getInventory().indexOf(choices.get(gearIndex));
            clampInventorySelection();
            overlay = OverlayMode.INVENTORY;
            return;
        }
        ensureCoreExploreBeforeSwitching();
        executeCoreAction("I");
        if (game.getMode() == GameMode.INVENTORY) {
            overlay = OverlayMode.INVENTORY;
            lastInventoryFeedback = "";
            List<Integer> order = getInventoryDisplayOrder();
            selectedInventoryIndex = order.isEmpty() ? 0 : order.get(0);
            clampInventorySelection();
            sound.play(Cue.UI_INVENTORY);
        }
    }

    public void openMap() {
        if(game.getInventoryDecision()!=null) return;
        if (!canOpenOverlay()) {
            return;
        }
        ensureCoreExploreBeforeSwitching();
        executeCoreAction("M");
        if (game.getMode() == GameMode.MAP) {
            overlay = OverlayMode.MAP;
            sound.play(Cue.UI_CLICK);
        }
    }

    public void openJournal() {
        if(game.getInventoryDecision()!=null) return;
        if (!canOpenOverlay()) {
            return;
        }
        ensureCoreExploreBeforeSwitching();
        journalScrollFromBottom = 0;
        overlay = OverlayMode.JOURNAL;
        sound.play(Cue.UI_CLICK);
    }

    private boolean isClassMasteryOpen() {
        RewardOffer offer = game.getActiveRewardOffer();
        return overlay == OverlayMode.REWARD && offer != null && offer.getSource() == RewardSource.MASTERY;
    }

    public void openPause() {
        if(game.getInventoryDecision()!=null) return;
        if (!canOpenOverlay() && !(isClassMasteryOpen() && !animator.isInputLocked())) {
            return;
        }
        ensureCoreExploreBeforeSwitching();
        pauseSelectionIndex = 0;
        overlay = OverlayMode.PAUSE;
        sound.play(Cue.UI_CLICK);
    }

    public void closeOverlay() {
        closeOverlay(Cue.UI_CLICK);
    }

    public void closeBossIntro() {
        if (overlay != OverlayMode.BOSS_INTRO) return;
        overlay = OverlayMode.NONE;
        sound.play(Cue.UI_CLICK);
        syncMandatoryOverlaysIfReady();
    }

    private void closeOverlay(Cue cue) {
        if (overlay == OverlayMode.NONE || overlay == OverlayMode.VICTORY
                || overlay == OverlayMode.GAME_OVER || overlay == OverlayMode.REWARD
                || overlay == OverlayMode.RISK_CONFIRM || overlay == OverlayMode.BOSS_INTRO) {
            return;
        }
        if (game.getMode() == GameMode.INVENTORY || game.getMode() == GameMode.MAP || game.getMode() == GameMode.TRADE
                || game.getMode() == GameMode.FUSION) {
            executeCoreAction("0");
        }
        overlay = switch (game.getMode()) {
            case GAME_OVER -> OverlayMode.GAME_OVER;
            case VICTORY -> OverlayMode.VICTORY;
            case REWARD -> OverlayMode.REWARD;
            default -> OverlayMode.NONE;
        };
        sound.play(cue);
    }

    private void ensureCoreExploreBeforeSwitching() {
        if (game.getMode() == GameMode.INVENTORY || game.getMode() == GameMode.MAP || game.getMode() == GameMode.TRADE
                || game.getMode() == GameMode.FUSION) {
            ActionOutcome.execute(game, "0");
        }
    }

    private boolean isEndMode() {
        GameMode m = game.getMode();
        return m == GameMode.VICTORY || m == GameMode.GAME_OVER
                || overlay == OverlayMode.VICTORY || overlay == OverlayMode.GAME_OVER;
    }

    public void selectInventoryIndex(int index) {
        List<Item> inv = game.getPlayer().getInventory();
        if (inv.isEmpty()) {
            selectedInventoryIndex = 0;
            return;
        }
        selectedInventoryIndex = Math.max(0, Math.min(inv.size() - 1, index));
        sound.play(Cue.UI_CLICK);
    }

    /** Original inventory indices in the same category order used by the item list. */
    public List<Integer> getInventoryDisplayOrder() {
        List<Integer> order=new ArrayList<>();
        for(dungeon.game.InventoryPolicy.Row row:dungeon.game.InventoryPolicy.rows(game.getPlayer())) order.add(row.inventoryIndex());
        return order;
    }

    public void moveInventorySelection(int delta) {
        List<Integer> order = getInventoryDisplayOrder();
        if (order.isEmpty()) {
            selectedInventoryIndex = 0;
            return;
        }
        int current = Math.max(0, order.indexOf(getSelectedInventoryIndex()));
        selectInventoryIndex(order.get(Math.max(0, Math.min(order.size() - 1, current + delta))));
    }

    public void useSelectedInventoryItem() {
        if (overlay != OverlayMode.INVENTORY) {
            return;
        }
        List<Item> inv = game.getPlayer().getInventory();
        if (inv.isEmpty()) {
            return;
        }
        clampInventorySelection();
        useInventorySlot(selectedInventoryIndex + 1);
    }

    public void useInventorySlot(int oneBasedSlot) {
        if ((overlay != OverlayMode.INVENTORY && overlay != OverlayMode.CHARACTER) || animator.isInputLocked()) {
            return;
        }
        List<Item> inv = game.getPlayer().getInventory();
        if (oneBasedSlot < 1 || oneBasedSlot > inv.size()) {
            lastInventoryFeedback = inv.isEmpty()
                    ? "Inventory is empty."
                    : "No item in slot " + oneBasedSlot + ".";
            return;
        }
        selectedInventoryIndex = oneBasedSlot - 1;
        ActionOutcome outcome = executeCoreAction(String.valueOf(oneBasedSlot));
        clampInventorySelection();
        if (outcome != null && outcome.lastCoreMessage != null && !outcome.lastCoreMessage.isEmpty()) {
            lastInventoryFeedback = outcome.lastCoreMessage;
        }
    }

    private void clampInventorySelection() {
        List<Item> items = game.getPlayer().getInventory();
        selectedInventoryIndex = Math.max(0, Math.min(items.size() - 1, selectedInventoryIndex));
        if (!items.isEmpty() && items.get(selectedInventoryIndex) instanceof Ammunition ammo) {
            for (int i = 0; i < selectedInventoryIndex; i++) {
                if (items.get(i) instanceof Ammunition prior && ammo.matches(prior)) {
                    selectedInventoryIndex = i;
                    break;
                }
            }
        }
    }

    public void discardSelectedInventoryItem() {
        if(overlay!=OverlayMode.INVENTORY || animator.isInputLocked() || game.getPlayer().getInventory().isEmpty()) return;
        executeCoreAction("DROP "+(getSelectedInventoryIndex()+1));
    }
    public List<dungeon.game.InventoryPolicy.Row> getInventoryReplacementRows() {
        var decision=game.getInventoryDecision();
        return decision==null?List.of():dungeon.game.InventoryPolicy.replacementRows(game.getPlayer(),decision.item());
    }
    public int getInventoryChoiceIndex() { return inventoryChoiceIndex; }
    public void selectInventoryReplacement(int index) {
        inventoryChoiceIndex=Math.max(0,Math.min(Math.max(0,getInventoryReplacementRows().size()-1),index));
    }
    public void declineInventoryChoice() {
        if(!animator.isInputLocked()) executeCoreAction("DECLINE");
    }
    public void confirmInventoryChoice() {
        if(animator.isInputLocked()) return;
        var decision=game.getInventoryDecision();if(decision==null) return;
        if(decision.kind()==dungeon.game.InventoryDecision.Kind.DISCARD) executeCoreAction("CONFIRM");
        else {
            var rows=getInventoryReplacementRows();
            if(!rows.isEmpty()) executeCoreAction("REPLACE "+(rows.get(Math.min(inventoryChoiceIndex,rows.size()-1)).inventoryIndex()+1));
        }
        clampInventorySelection();
    }
    private boolean handleInventoryChoiceKey(String key) {
        if("ESCAPE".equals(key) || "N".equals(key)) { declineInventoryChoice();return true; }
        if("UP".equals(key) || "DOWN".equals(key)) {
            selectInventoryReplacement(inventoryChoiceIndex+(key.equals("UP")?-1:1));return true;
        }
        if("ENTER".equals(key) || "Y".equals(key)) { confirmInventoryChoice();return true; }
        return false;
    }

    public void scrollJournal(int deltaUp) {
        int maxScroll = Math.max(0, feed.getJournalEntries().size() - 1);
        journalScrollFromBottom = Math.max(0, Math.min(maxScroll, journalScrollFromBottom + deltaUp));
        sound.play(Cue.UI_CLICK);
    }

    public void restartGame() {
        if (animator.isInputLocked() || overlay == OverlayMode.BOSS_INTRO) {
            return;
        }
        if (game.getMode() == GameMode.VICTORY || game.getMode() == GameMode.GAME_OVER) {
            ActionOutcome outcome = ActionOutcome.execute(game, "R");
            lastOutcome = outcome;
        } else {
            game.reset();
            lastOutcome = null;
        }
        clearHeldKeys();
        initializeSessionState();
        sound.play(Cue.UI_CLICK);
    }

    public void requestQuit() {
        if (quitRequested) return;
        quitRequested = true;
        if (game.isRunning()) {
            ActionOutcome.execute(game, "QUIT");
        }
        if (quitHandler != null && sound.play(Cue.UI_CLICK)) {
            Timer timer = new Timer(QUIT_SOUND_DELAY_MS, event -> finishQuit());
            timer.setRepeats(false);
            timer.start();
        } else {
            finishQuit();
        }
    }

    private void finishQuit() {
        closeAudio();
        if (quitHandler != null) quitHandler.run();
    }

    /**
     * Executes a single core command via {@link ActionOutcome#execute(Game, String)},
     * triggers view animations, and posts typed notifications.
     */
    public ActionOutcome executeCoreAction(String cmd) {
        if (overlay == OverlayMode.BOSS_INTRO) return null;
        boolean wasHunting = game.isGunAlarmActive();
        ActionOutcome outcome = ActionOutcome.execute(game, cmd);
        lastOutcome = outcome;

        if (!outcome.stillRunning) {
            quitRequested = true;
            finishQuit();
            return outcome;
        }
        if (outcome.type == ActionOutcome.Type.RESET) {
            initializeSessionState();
            return outcome;
        }

        // A cast or item use occurs before the enemy phase, which can start immediately.
        playActionSound(outcome);
        animator.startOutcome(outcome, game);
        if(overlay==OverlayMode.INVENTORY_CHOICE && game.getInventoryDecision()==null) {
            overlay=game.getMode()==GameMode.INVENTORY?OverlayMode.INVENTORY:OverlayMode.NONE;
        }
        if (overlay == OverlayMode.REWARD && game.getMode() != GameMode.REWARD) {
            overlay = OverlayMode.NONE;
            rewardUiState.reset();
        }
        if (overlay == OverlayMode.RISK_CONFIRM && !game.isRiskPromptActive()) {
            overlay = OverlayMode.NONE;
            lastRiskFeedback = "";
        }
        if ((overlay == OverlayMode.INVENTORY || overlay == OverlayMode.CHARACTER || overlay == OverlayMode.SKILLS) && outcome.playerDefeated) {
            overlay = OverlayMode.NONE;
        }
        if (outcome.type == ActionOutcome.Type.RISK_PROMPT_OPENED) {
            lastRiskFeedback = "";
        }
        syncMandatoryOverlaysIfReady();
        recordOutcomeMessages(outcome, !wasHunting && game.isGunAlarmActive());
        var gearEvents = game.gearEvents();
        for (String event : gearEvents) {
            feed.recordJournalOnly(event, MessageFeed.Kind.EQUIP, game.getCommandCount());
        }
        if (!gearEvents.isEmpty() && !outcome.playerDefeated) {
            feed.addToastOnly(String.join("  /  ", gearEvents), MessageFeed.Kind.EQUIP, game.getCommandCount());
        }
        return outcome;
    }

    private void playActionSound(ActionOutcome outcome) {
        for (Cue cue : ActionSoundPolicy.cuesFor(outcome)) sound.play(cue);
    }

    private void recordOutcomeMessages(ActionOutcome o, boolean huntStarted) {
        int turn = game.getCommandCount();
        if (o.lavaDamageTaken > 0) {
            feed.post("Lava deals " + o.lavaDamageTaken + " damage.", MessageFeed.Kind.COMBAT_HURT, turn);
        }
        if (o.burnDamageTaken > 0) {
            feed.post("Burn deals " + o.burnDamageTaken + " damage.", MessageFeed.Kind.COMBAT_HURT, turn);
        }
        switch (o.type) {
            case FLOOR_DESCENDED:
                feed.post("Entered Floor " + game.getFloorNumber(), MessageFeed.Kind.KEY_GOLD, turn);
                break;
            case REWARD_ACTION:
                if (o.claimedRewardCard != null) {
                    String claimMsg = (o.enemyEvents.isEmpty() && o.lastCoreMessage != null && !o.lastCoreMessage.isEmpty())
                            ? o.lastCoreMessage
                            : "Claimed [" + o.claimedRewardCard.getRarity().getLabel() + "] "
                                    + o.claimedRewardCard.getTitle() + " (" + o.claimedRewardCard.getHeadlineDelta() + ").";
                    MessageFeed.Kind kind = o.hpHealed > 0 ? MessageFeed.Kind.HEAL : MessageFeed.Kind.KEY_GOLD;
                    feed.post(claimMsg, kind, turn);
                }
                break;
            case SKILL_ACTION:
                if ("G".equals(o.command) && o.manaRestored > 0) {
                    feed.post("Attuned: +" + o.manaRestored + " Mana", MessageFeed.Kind.HEAL, turn);
                } else if (!o.command.startsWith("VIEW ")) {
                    feed.post(o.lastCoreMessage, o.skillLearned || o.skillActivated
                            ? MessageFeed.Kind.EQUIP : MessageFeed.Kind.WARNING, turn);
                }
                break;
            case MOVED:
                if (o.pickedItem != null) {
                    MessageFeed.Kind kind = kindForItem(o.pickedItem);
                    String msg;
                    if (o.pickedItem instanceof Weapon || o.pickedItem instanceof Armor) {
                        msg = "Picked up " + o.pickedItem.getLootLabel() + " (" + o.pickedItem.getSummary()
                                + "). Press I to equip.";
                    } else if (o.pickedItem instanceof Ammunition ammo) {
                        msg = "Picked up " + ammo.quantityLabel() + ".";
                    } else {
                        msg = "Picked up " + o.pickedItem.getLootLabel() + " (" + o.pickedItem.getSummary() + ").";
                    }
                    feed.post(msg, kind, turn);
                }
                if (o.reachedStairs) {
                    feed.post("You descend the stairs. Floor 1 complete!", MessageFeed.Kind.VICTORY, turn);
                } else if (o.nowFacingStairs) {
                    feed.post(game.getMap().isStairsSealed() ? "Defeat " + game.getMap().getBoss().getName() + " to open the stairs."
                            : "Stairs down ahead. Press W to descend (no return).", MessageFeed.Kind.KEY_GOLD, turn);
                }
                break;

            case TURNED_LEFT:
            case TURNED_RIGHT:
                if (o.nowFacingStairs) {
                    feed.post(game.getMap().isStairsSealed() ? "Defeat " + game.getMap().getBoss().getName() + " to open the stairs."
                            : "Stairs down ahead. Press W to descend (no return).", MessageFeed.Kind.KEY_GOLD, turn);
                }
                break;

            case DOOR_UNLOCKED:
                feed.post(
                        "Unlocked " + o.doorName + " with " + ActionOutcome.capitalize(o.doorRequiredKeyType)
                                + " Key. Path ahead is open.",
                        MessageFeed.Kind.KEY_GOLD,
                        turn
                );
                break;

            case DOOR_LOCKED:
                feed.post(
                        o.doorName + " is locked. Requires " + ActionOutcome.capitalize(o.doorRequiredKeyType) + " Key.",
                        MessageFeed.Kind.WARNING,
                        turn
                );
                break;

            case CHEST_OPENED: {
                MessageFeed.Kind kind = o.openedChestType == ChestType.EQUIPMENT
                        ? MessageFeed.Kind.EQUIP
                        : (o.openedChestType == ChestType.STATUS ? MessageFeed.Kind.HEAL
                        : (o.openedChestType == ChestType.SKILL ? MessageFeed.Kind.EXP : MessageFeed.Kind.KEY_GOLD));
                feed.post(o.lastCoreMessage, kind, turn);
                break;
            }

            case RISK_DECLINED:
                if (o.lastCoreMessage != null && o.lastCoreMessage.contains("No cost was charged")) {
                    feed.post(o.lastCoreMessage, MessageFeed.Kind.WARNING, turn);
                } else {
                    feed.post("Declined Cursed Chest. No cost paid.", MessageFeed.Kind.INFO, turn);
                }
                break;

            case PROJECTILE:
                if (huntStarted) feed.post("Gunshot · Enemies are hunting", MessageFeed.Kind.WARNING, turn);
                var impacts = o.projectileShot.impacts();
                for (var hit : impacts) {
                    feed.recordJournalOnly(hit.name() + " takes " + hit.damage() + " "
                            + o.projectileShot.effect().label() + " damage", MessageFeed.Kind.COMBAT_HIT, turn);
                }
                if (impacts.size() > 1) {
                    int damage = impacts.stream().mapToInt(dungeon.game.ProjectileShot.Impact::damage).sum();
                    feed.addToastOnly(impacts.size() + " hits · " + damage + " damage", MessageFeed.Kind.COMBAT_HIT, turn);
                }
                break;

            case RELOAD:
                feed.recordJournalOnly(o.lastCoreMessage, MessageFeed.Kind.EQUIP, turn);
                break;

            case NOOP:
                if (o.lastCoreMessage != null && (o.lastCoreMessage.contains("Elite Chest is sealed")
                        || ("W".equals(o.command) && game.getPlayer().getEquippedWeapon() instanceof RangedWeapon)
                        || java.util.Set.of("H", "R", "B", "N").contains(o.command))) {
                    feed.post(o.lastCoreMessage, MessageFeed.Kind.WARNING, turn);
                }
                break;

            case BUMPED_WALL:
                feed.addToastOnly("A stone wall blocks your path.", MessageFeed.Kind.INFO, turn);
                break;

            case COMBAT:
                String attackVerb = o.usedSkill != null && o.skillActivated ? o.usedSkill.getName() + " hits "
                        : "G".equals(o.command) ? "Shield Bash hits " : o.armedStrike ? "You slash " : "You strike ";
                if (!o.enemyDefeated) {
                    String report = attackVerb + o.enemyName + " for " + o.enemyDamageDealt
                            + " damage (" + o.enemyAfterHp + "/" + o.enemyMaxHp + " HP).";
                    // The spell animation already shows its name and damage on the target.
                    if (o.usedSkill != null && o.skillActivated) feed.recordJournalOnly(report, MessageFeed.Kind.COMBAT_HIT, turn);
                    else feed.post(report, MessageFeed.Kind.COMBAT_HIT, turn);
                } else {
                    // Defeat toast + EXP + level-up fire on the enemy death beat so timing matches visuals.
                    feed.recordJournalOnly(
                            attackVerb + o.enemyName + " for " + o.enemyDamageDealt + " damage!",
                            MessageFeed.Kind.COMBAT_HIT,
                            turn
                    );
                }
                break;

            case INVENTORY_ACTION:
                if (o.usedItem != null) {
                    if (o.usedItem instanceof ManaPotion) {
                        feed.post(o.lastCoreMessage, o.manaRestored > 0
                                ? MessageFeed.Kind.INFO : MessageFeed.Kind.WARNING, turn);
                    } else if (o.hpHealed > 0) {
                        feed.post(
                                "Used " + o.usedItem.getName() + ". Restored +" + o.hpHealed
                                        + " HP (" + o.afterHp + "/" + o.afterMaxHp + ").",
                                MessageFeed.Kind.HEAL,
                                turn
                        );
                    } else if (o.potionSkippedFullHp) {
                        feed.post(
                                "HP is already full (" + o.afterHp + "/" + o.afterMaxHp
                                        + "). " + o.usedItem.getName() + " was not consumed.",
                                MessageFeed.Kind.WARNING,
                                turn
                        );
                    } else if (o.usedItem instanceof Accessory a) {
                        feed.post((o.unequipped ? "Removed " : "Equipped ") + a.getName(), MessageFeed.Kind.EQUIP, turn);
                    } else if (o.weaponChanged) {
                        String stats = o.usedItem instanceof ArcheryWeapon weapon
                                ? weapon.shotDamage() + " damage, range " + weapon.shotRange()
                                : "Total ATK " + o.afterAttack;
                        feed.post(
                                (o.unequipped ? "Unequipped " : "Equipped ") + o.usedItem.getName()
                                        + " (" + stats + ").",
                                MessageFeed.Kind.EQUIP,
                                turn
                        );
                    } else if (o.armorChanged) {
                        feed.post(
                                (o.unequipped ? "Unequipped " : "Equipped ") + o.usedItem.getName()
                                        + " (Total DEF " + o.afterDefense + ").",
                                MessageFeed.Kind.EQUIP,
                                turn
                        );
                    } else if (o.usedItem instanceof KeyItem) {
                        KeyItem key = (KeyItem) o.usedItem;
                        feed.post(
                                key.getName() + ": Face the " + key.getDoorName() + " and press W to unlock.",
                                MessageFeed.Kind.KEY_GOLD,
                                turn
                        );
                    }
                }
                break;

            default:
                break;
        }
        recordEnemyPhaseMessages(o, turn);
    }

    private void recordEnemyAlert(String text, int turn) {
        if (game.isGunAlarmActive()) feed.recordJournalOnly(text, MessageFeed.Kind.WARNING, turn);
        else feed.post(text, MessageFeed.Kind.WARNING, turn);
    }

    private void recordEnemyPhaseMessages(ActionOutcome o, int turn) {
        if (o.enemyEvents == null || o.enemyEvents.isEmpty()) {
            return;
        }
        for (EnemyTurnEvent ev : o.enemyEvents) {
            switch (ev.kind()) {
                case ALERTED:
                    recordEnemyAlert(ev.enemyName() + " spots you!", turn);
                    break;
                case MOVED:
                    if (ev.newlyAlerted()) {
                        recordEnemyAlert(ev.enemyName() + " spots you and closes in!", turn);
                    }
                    break;
                case WINDUP:
                    feed.post(ev.enemyName() + " winds up to strike!", MessageFeed.Kind.WARNING, turn);
                    break;
                case WARDEN_PILLAR:
                    feed.post("Pillar shattered.", MessageFeed.Kind.INFO, turn);
                    break;
                case DRAGON_WARN:
                    feed.post("Dragon breath incoming. Move off the marked tile!", MessageFeed.Kind.WARNING, turn);
                    break;
                case DRAGON_BREATH:
                    if (!ev.hitPlayer()) feed.post("You dodge the Dragon's fire.", MessageFeed.Kind.INFO, turn);
                    break;
                case LOST_TARGET:
                    feed.recordJournalOnly(ev.enemyName() + " loses track of you.", MessageFeed.Kind.INFO, turn);
                    break;
                case STRUCK_PLAYER:
                default:
                    break;
            }
        }
    }

    private static MessageFeed.Kind kindForItem(Item item) {
        if (item instanceof KeyItem) {
            return MessageFeed.Kind.KEY_GOLD;
        }
        if (item instanceof Potion || item instanceof ManaPotion) {
            return MessageFeed.Kind.HEAL;
        }
        return MessageFeed.Kind.EQUIP;
    }

    // ---- GameAnimator.BeatListener ----

    @Override
    public void onFootstepFinished(ActionOutcome outcome) {
        if (outcome.pickedItem != null) sound.play(Cue.PICKUP);
    }

    @Override
    public void onEnemyImpactBeat(ActionOutcome outcome) {
        for (Cue cue : ActionSoundPolicy.impactCuesFor(outcome)) sound.play(cue);
    }

    @Override
    public void onDragonBreathBeat(ActionOutcome outcome, EnemyTurnEvent breath) {
        sound.play(Cue.DRAGON_ATTACK);
    }

    @Override
    public void onEnemyDefeatedBeat(ActionOutcome o) {
        int turn = game.getCommandCount();
        feed.post(
                "Defeated " + o.enemyName + "! (+" + o.expGained + " EXP)",
                MessageFeed.Kind.EXP,
                turn
        );
        if (o.levelsGained > 0) {
            sound.play(Cue.LEVEL_UP);
            feed.post(
                    "LEVEL UP! Reached Level " + o.afterLevel
                            + " (Max HP " + o.afterMaxHp + ", ATK " + o.afterAttack
                            + ", Mana " + o.afterMana + "/" + o.afterMaxMana + ").",
                    MessageFeed.Kind.KEY_GOLD,
                    turn
            );
        }
    }

    @Override
    public void onPlayerCounterattackBeat(ActionOutcome o) {
        if (o.playerDamageTaken > 0) sound.play(Cue.PLAYER_HURT);
        int turn = game.getCommandCount();
        feed.post(
                o.enemyName + " counterattacks for " + o.playerDamageTaken
                        + " damage (HP: " + o.afterHp + "/" + o.afterMaxHp + ").",
                MessageFeed.Kind.COMBAT_HURT,
                turn
        );
        if (o.playerDefeated) {
            feed.post(
                    "You have fallen in the Sunken Ward. Press R to restart or Esc to pause.",
                    MessageFeed.Kind.GAME_OVER,
                    turn
            );
        }
    }

    @Override
    public void onEnemyStrikeBeat(ActionOutcome o, EnemyTurnEvent strike) {
        if (strike.damageToPlayer() > 0) sound.play(Cue.PLAYER_HURT);
        int turn = game.getCommandCount();
        boolean dragonBreath = strike.kind() == EnemyTurnEvent.Kind.DRAGON_BREATH;
        feed.post(
                (dragonBreath ? "Dragon fire hits you for " : strike.enemyName() + " strikes you for ")
                        + strike.damageToPlayer() + " damage (HP: " + strike.playerHpAfter() + "/" + o.afterMaxHp + ")."
                        + (dragonBreath && !strike.playerDefeated() ? " Burn applied." : ""),
                MessageFeed.Kind.COMBAT_HURT,
                turn
        );
        if (strike.playerDefeated()) {
            feed.post(
                    "You have fallen in the Sunken Ward. Press R to restart or Esc to pause.",
                    MessageFeed.Kind.GAME_OVER,
                    turn
            );
        }
    }

    @Override
    public void onAnimationSequenceFinished(ActionOutcome outcome) {
        for (Cue cue : ActionSoundPolicy.completionCuesFor(outcome)) sound.play(cue);
        syncMandatoryOverlaysIfReady();
    }

    private void syncMandatoryOverlaysIfReady() {
        if (animator.isAnimating() || overlay == OverlayMode.PAUSE) {
            return;
        }
        if (animator.isEndOverlayReady(game)) {
            if (game.getMode() == GameMode.GAME_OVER) {
                if (overlay != OverlayMode.GAME_OVER) {
                    sound.stopAmbience();
                    sound.play(Cue.DEFEAT);
                }
                overlay = OverlayMode.GAME_OVER;
                rewardUiState.reset();
                return;
            }
            if (game.getMode() == GameMode.VICTORY) {
                if (overlay != OverlayMode.VICTORY) {
                    sound.stopAmbience();
                    sound.play(Cue.VICTORY);
                }
                overlay = OverlayMode.VICTORY;
                rewardUiState.reset();
                return;
            }
        }
        DungeonMap map = game.getMap();
        if (map.isStairsSealed()) {
            sound.startBossMusic();
            if (map != introducedBossArena) {
                introducedBossArena = map;
                overlay = OverlayMode.BOSS_INTRO;
            }
        } else {
            sound.startAmbience();
        }
        if (overlay == OverlayMode.BOSS_INTRO) return;

        if(game.getInventoryDecision()!=null) {
            if(shownInventoryDecision!=game.getInventoryDecision()) { shownInventoryDecision=game.getInventoryDecision();inventoryChoiceIndex=0; }
            overlay=OverlayMode.INVENTORY_CHOICE;return;
        }
        if(overlay==OverlayMode.INVENTORY_CHOICE) overlay=game.getMode()==GameMode.INVENTORY?OverlayMode.INVENTORY:OverlayMode.NONE;
        if (game.isRiskPromptActive()) {
            overlay = OverlayMode.RISK_CONFIRM;
            rewardUiState.reset();
            return;
        } else if (overlay == OverlayMode.RISK_CONFIRM) {
            overlay = OverlayMode.NONE;
            lastRiskFeedback = "";
        }
        if (game.getMode() == GameMode.FUSION) {
            if (overlay != OverlayMode.FUSION) {
                overlay = OverlayMode.FUSION;
                clearFusionFirst();
                sound.play(Cue.UI_INVENTORY);
            }
            return;
        } else if (overlay == OverlayMode.FUSION) {
            clearFusionFirst();
            overlay = OverlayMode.NONE;
        }
        if (game.getMode() == GameMode.TRADE) {
            if (overlay != OverlayMode.TRADE) {
                merchantSelling = false;
                merchantSelection = 0;
                lastMerchantFeedback = "";
                sound.play(Cue.UI_INVENTORY);
            }
            overlay = OverlayMode.TRADE;
            return;
        } else if (overlay == OverlayMode.TRADE) {
            overlay = OverlayMode.NONE;
        }
        if (game.getMode() == GameMode.REWARD && game.hasPendingRewards()) {
            overlay = OverlayMode.REWARD;
            rewardUiState.syncWithOffer(game.getActiveRewardOffer());
        } else if (overlay == OverlayMode.REWARD) {
            overlay = OverlayMode.NONE;
            rewardUiState.reset();
        }
    }

    /**
     * Advances animation and toast timers by dtSeconds (called from Swing Timer or headless tests).
     */
    public void tick(double dtSeconds) {
        animator.update(dtSeconds, game);
        feed.update(dtSeconds);
        syncMandatoryOverlaysIfReady();
        if (overlay == OverlayMode.REWARD) {
            rewardUiState.update(dtSeconds, game.getActiveRewardOffer());
        }
    }

    /**
     * Completes all currently active animations immediately (headless verification helper).
     */
    public void completeAnimations() {
        animator.completeAnimations(game);
        syncMandatoryOverlaysIfReady();
        if (overlay == OverlayMode.REWARD) {
            rewardUiState.completeFlip(game.getActiveRewardOffer());
        }
    }

    /**
     * Returns a typed contextual target hint for the tile immediately ahead of the player,
     * or {@code null} if nothing interactive is directly in front.
     */
    public ContextHint getFrontContextHint() {
        if (overlay != OverlayMode.NONE || game.getMode() != GameMode.EXPLORE || animator.isAnimating()) {
            return null;
        }
        Player player = game.getPlayer();
        DungeonMap map = game.getMap();
        Direction dir = player.getDirection();
        int fx = player.getX() + dir.getDx();
        int fy = player.getY() + dir.getDy();

        if (!map.inBounds(fx, fy)) {
            return null;
        }

        Enemy enemy = game.getRangedTarget();
        if (enemy == null) enemy = map.getLivingEnemyAt(fx, fy);
        if (enemy != null) {
            String baseHint = player.getEquippedWeapon() != null
                    ? "[W] Attack with " + player.getEquippedWeapon().getName()
                    : "[W] Strike unarmed (ATK " + player.getAttack() + ")";
            if (player.getEquippedWeapon() instanceof RangedWeapon ranged) {
                boolean open = game.hasOpenFirearm();
                boolean hasShot = ranged.requiresReload() ? ranged.loadedCount() > 0
                        : player.ammoCount(ranged.ammoFamily(), player.selectedAmmunition(ranged.ammoFamily())) > 0;
                if (open) return null;
                String action = hasShot ? "[W] Fire" : ranged.requiresReload() ? "[R] Reload" : "No selected arrows";
                return new ContextHint(enemy.getName() + " (" + enemy.getHp() + "/" + enemy.getMaxHp() + " HP)",
                        action, enemy.isWindingUp() ? UiTheme.ACCENT_AMBER : UiTheme.ACCENT_RED);
            }
            String roleTag = enemy.isDormant() ? " [ELITE - DORMANT]"
                    : (enemy.isElite() ? " [ELITE]" : (enemy.isGuard() ? " [Guard]" : ""));
            boolean showWindupHint = enemy != map.getBoss() && enemy.isWindingUp();
            String title = enemy.getName()
                    + roleTag
                    + " (" + enemy.getHp() + "/" + enemy.getMaxHp() + " HP, ATK " + enemy.getAttack() + ")"
                    + (showWindupHint ? " - WINDING UP!" : "");
            String action = enemy.isDormant()
                    ? "[W] Attack to engage (optional risk - dormant until struck)"
                    : (showWindupHint
                            ? baseHint + " | Strike incoming!"
                            : (enemy.isElite() ? baseHint + " | Optional risk (higher EXP)" : baseHint));
            if (showWindupHint && enemy.getBehavior() == RoleBehavior.BARK_SENTINEL) action = baseHint + " | Heavy hit pierces DEF";
            if (enemy.getBarkProtection() > 0) action += " | Bark absorbs 2 damage";
            return new ContextHint(
                    title,
                    action,
                    enemy.isWindingUp() ? UiTheme.ACCENT_AMBER
                            : (enemy.isElite() ? UiTheme.ELITE_GOLD : UiTheme.ACCENT_RED)
            );
        }

        Door door = map.getDoorAt(fx, fy);
        if (door != null) {
            if (!door.isOpen()) {
                KeyItem key = player.findKey(door.getRequiredKeyType());
                if (key != null) {
                    return new ContextHint(
                            door.getName() + " (Locked)",
                            "[W] Unlock with " + key.getName(),
                            UiTheme.ACCENT_GOLD
                    );
                }
                return new ContextHint(
                        door.getName() + " (Locked)",
                        "Requires " + ActionOutcome.capitalize(door.getRequiredKeyType()) + " Key",
                        UiTheme.ACCENT_AMBER
                );
            }
            return new ContextHint(
                    door.getName() + " (Open)",
                    "[W] Step through",
                    UiTheme.TEXT_SECONDARY
            );
        }

        if (game.isFusionTableInReach()) {
            return new ContextHint("Fusion Table",
                    game.isInClosePursuitOrAdjacentThreat() ? "Threat nearby" : "[F] Fuse", UiTheme.ACCENT_CYAN);
        }

        if (game.isMerchantInReach()) {
            return new ContextHint("Wandering Merchant",
                    game.isInClosePursuitOrAdjacentThreat() ? "Threat nearby" : "[T] Trade", UiTheme.ACCENT_GOLD);
        }

        if (map.isStairs(fx, fy)) {
            boolean sealed = map.isStairsSealed();
            return new ContextHint(
                    sealed ? "Sealed stairs" : "Stairs to Floor " + (game.getFloorNumber() + 1),
                    sealed ? "Defeat " + map.getBoss().getName() + " to unseal" : "[W] Descend (No return)",
                    sealed ? UiTheme.ACCENT_AMBER : UiTheme.ACCENT_GOLD
            );
        }
        if (map.isLava(fx, fy)) {
            return new ContextHint("Lava", "Entering deals 2 damage through armor", UiTheme.ACCENT_RED);
        }

        // World chest ahead: strictly neutral for ordinary chests; RISK mark ONLY on cursed/elite (zero category/rarity leak).
        Chest chest = map.getChestAt(fx, fy);
        if (chest != null) {
            if (chest.isUnopened()) {
                if (map.isChestGuardedByLivingElite(chest)) {
                    Enemy guard = map.getEnemyById(chest.getGuardingEnemyId());
                    String guardName = guard != null ? guard.getName() : "Elite Goblin";
                    return new ContextHint(
                            chest.getDisplayName(),
                            "Guarded by " + guardName + " (defeat to unseal)",
                            UiTheme.ELITE_GOLD
                    );
                }
                if (chest.isCursed()) {
                    CurseSpec curse = chest.getCurseSpec();
                    String tag = curse.formatShortGuaranteeTag(game.getRewardConfig(), game.getRiskConfig());
                    return new ContextHint(
                            "Cursed Chest [RISK]",
                            "[W] Review curse (" + curse.formatCostLabel() + " -> " + tag + ")",
                            UiTheme.RISK_CURSE_ACCENT
                    );
                }
                if (chest.isEliteGuarded()) {
                    return new ContextHint(
                            chest.isRootboundGuarded() ? chest.getDisplayName() : "Elite Chest [IMPROVED]",
                            "[W] Open improved chest",
                            UiTheme.ELITE_GOLD
                    );
                }
                return new ContextHint(
                        "Treasure Chest",
                        "[W] Open chest",
                        UiTheme.ACCENT_GOLD
                );
            }
            return new ContextHint(
                    "Opened Chest",
                    "[W] View stored rewards",
                    UiTheme.TEXT_MUTED
            );
        }

        Item floorItem = map.getFloorItemAt(fx, fy);
        if (floorItem != null) {
            Color accent = (floorItem instanceof KeyItem) ? UiTheme.ACCENT_GOLD
                    : (floorItem instanceof Potion) ? UiTheme.ACCENT_GREEN
                    : UiTheme.ACCENT_CYAN;
            return new ContextHint(
                    (floorItem instanceof Ammunition ammo ? ammo.quantityLabel() : floorItem.getName())
                            + " (" + floorItem.getSummary() + ")",
                    "[W] Step forward to pick up",
                    accent
            );
        }

        dungeon.item.Item ground=map.getFloorItemAt(player.getX(),player.getY());
        if(ground!=null) return new ContextHint(ground instanceof Ammunition ammo ? ammo.quantityLabel() : ground.getName(),
                "[Enter] Pick up", UiTheme.ACCENT_SILVER);
        return null;
    }

    /**
     * Returns an accurate, core-faithful detail description for an inventory item.
     */
    public String describeItemDetails(Item item) {
        Player p = game.getPlayer();
        if (item instanceof Accessory a) return a.getRarity().getLabel() + "  " + a.effect();
        if (item instanceof Firearm gun) {
            String loaded = gun.loadedRounds().stream().map(Ammunition.Effect::label)
                    .collect(java.util.stream.Collectors.joining(" / "));
            String reload = " R opens, loads one round per press, and closes when full or out of rounds. C closes early.";
            return "W fires at a target up to " + gun.model().range() + " tiles and alerts the entire floor."
                    + reload + " B cycles spare rounds. Loaded: " + (loaded.isEmpty() ? "empty" : loaded) + ".";
        }
        if (item instanceof ArcheryWeapon weapon) {
            String controls = weapon.requiresReload()
                    ? "R loads one bolt. W fires at a target in range."
                    : "W shoots an arrow at a target in range.";
            return controls + " Enemies react through normal detection.";
        }
        if (item instanceof Ammunition ammo) {
            return p.ammoCount(ammo.family(), ammo.effect()) + " in pouch. " + ammo.getSummary() + switch (ammo.family()) {
                case ROUND, BOLT -> " Select this type for the next reload.";
                case ARROW -> " Select this type for the next bow shot.";
                case DART -> " Select this type for the next dart throw with H.";
            };
        }
        if (item instanceof Weapon) {
            Weapon w = (Weapon) item;
            Weapon cur = p.getEquippedWeapon();
            boolean eq = cur == w;
            int projected = p.getBaseAttack() + w.getAttackBonus();
            String rarityNote = "Rarity: " + w.getRarity().getLabel() + ". ";
            String cmp;
            if (eq) {
                cmp = "Currently equipped. Use the same button to unequip.";
            } else if (cur != null) {
                int diff = w.getAttackBonus() - cur.getAttackBonus();
                String diffStr = (diff >= 0 ? "+" : "") + diff + " ATK";
                cmp = "Not equipped (" + diffStr + " vs equipped " + cur.getName() + " +" + cur.getAttackBonus() + ").";
            } else {
                cmp = "Not equipped (no weapon equipped).";
            }
            return rarityNote + "Raises Attack by +" + w.getAttackBonus() + " (Total ATK: " + projected + "). "
                    + "Drawn in your right hand only while equipped. " + cmp;
        }
        if (item instanceof Armor) {
            Armor a = (Armor) item;
            Armor cur = p.getEquippedArmor();
            boolean eq = cur == a;
            int effectiveDefense = p.effectiveArmorDefense(a.getDefenseBonus());
            int projected = p.getBaseDefense() + effectiveDefense;
            String rarityNote = "Rarity: " + a.getRarity().getLabel() + ". ";
            String cmp;
            if (eq) {
                cmp = "Currently equipped. Use the same button to unequip.";
            } else if (cur != null) {
                int diff = effectiveDefense - p.getArmorDefenseBonus();
                String diffStr = (diff >= 0 ? "+" : "") + diff + " DEF";
                cmp = "Not equipped (" + diffStr + " vs equipped " + cur.getName() + " +" + p.getArmorDefenseBonus() + ").";
            } else {
                cmp = "Not equipped (no armor equipped).";
            }
            Armor.Trait trait = a.getTrait();
            if (trait != Armor.Trait.STANDARD) {
                String mana = a.getManaCostModifier() > 0 ? " Skills cost " + a.getManaCostModifier() + " more Mana." : "";
                return "DEF +" + effectiveDefense + ". " + trait.description(p.effectiveArmorDefense(trait.protection())) + mana;
            }
            return rarityNote + "Raises Defense by +" + effectiveDefense + " (Total DEF: " + projected + "), "
                    + "reducing enemy attacks (minimum 1 damage). " + cmp;
        }
        if (item instanceof ManaPotion) {
            ManaPotion potion = (ManaPotion) item;
            return "Rarity: " + item.getRarity().getLabel() + ". Restores up to " + potion.getManaAmount() + " Mana, capped at Max Mana. "
                    + (p.getMana() >= p.getMaxMana() ? "Mana is full; this bottle will not be consumed."
                            : "Consumed only when Mana is restored.");
        }
        if (item instanceof Potion) {
            Potion pot = (Potion) item;
            String hpNote = p.getHp() >= p.getMaxHp()
                    ? "Your HP is already full (" + p.getHp() + "/" + p.getMaxHp() + "); drinking now will not consume it."
                    : "Your HP is " + p.getHp() + "/" + p.getMaxHp() + ".";
            return "Rarity: " + item.getRarity().getLabel() + ". Restores up to " + pot.getHealAmount() + " HP, capped at Max HP. Consumed on use. " + hpNote;
        }
        if (item instanceof KeyItem) {
            KeyItem key = (KeyItem) item;
            return "Unlocks the " + key.getDoorName() + ". Face the locked door and press W to unlock it "
                    + "(consumed when unlocking). Inspecting in Inventory does not consume the key.";
        }
        return item instanceof KeyItem ? item.getSummary() : "Rarity: " + item.getRarity().getLabel() + ". " + item.getSummary();
    }
}

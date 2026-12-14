package dungeon.swing;

import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyTurnEvent;
import dungeon.game.AdventurerClass;
import dungeon.game.Game;
import dungeon.game.ProjectileShot;
import dungeon.game.GameMode;
import dungeon.game.Player;
import dungeon.item.Armor;
import dungeon.item.Item;
import dungeon.item.KeyItem;
import dungeon.item.ManaPotion;
import dungeon.item.Potion;
import dungeon.item.Weapon;
import dungeon.reward.RewardCard;
import dungeon.reward.RewardOffer;
import dungeon.skill.Skill;
import dungeon.world.Chest;
import dungeon.world.ChestType;
import dungeon.world.Direction;
import dungeon.world.Door;
import dungeon.world.DungeonMap;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Typed before/after snapshot of a single {@link Game#handleCommand(String)} execution.
 * Captures all combat, movement, world-turn, multi-enemy phase events, door, item, and mode
 * transitions directly from core domain objects without parsing log strings.
 */
public final class ActionOutcome {

    public enum Type {
        MOVED,
        TURNED_LEFT,
        TURNED_RIGHT,
        COMBAT,
        PROJECTILE,
        RELOAD,
        DOOR_UNLOCKED,
        DOOR_LOCKED,
        CHEST_OPENED,
        RISK_PROMPT_OPENED,
        RISK_DECLINED,
        BUMPED_WALL,
        INVENTORY_ACTION,
        SKILL_ACTION,
        REWARD_ACTION,
        MODE_CHANGED,
        RESET,
        FLOOR_DESCENDED,
        QUIT,
        NOOP
    }

    public enum TradeAction { NONE, BUY, SELL }

    public final String command;
    public final Type type;
    public final boolean stillRunning;

    public final int beforeWorldTurn, afterWorldTurn;
    public final boolean worldTurnAdvanced;

    public final int beforeX, beforeY;
    public final int afterX, afterY;
    public final Direction beforeDirection, afterDirection;

    public final GameMode beforeMode, afterMode;

    public final int beforeHp, afterHp;
    public final int beforeMaxHp, afterMaxHp;
    public final int beforeExp, afterExp;
    public final int beforeLevel, afterLevel;
    public final int beforeAttack, afterAttack;
    public final int beforeDefense, afterDefense;

    public final int beforeMana, afterMana, beforeMaxMana, afterMaxMana;
    public final int beforeWishdomPoints, afterWishdomPoints;
    public final int beforePendingAttackBonus, afterPendingAttackBonus;
    public final int manaRestored, wpGained;
    public final boolean manaPotionSkippedFullMana, skillLearned, skillActivated;
    public final Skill usedSkill;
    public final RewardCard claimedRewardCard;
    public final ChestType openedChestType;
    public final int openedChestX, openedChestY;
    public final String openedChestName;
    public final int curseHpPaid;
    public final int curseManaPaid;
    public final int lavaDamageTaken;
    public final int burnDamageTaken;
    public final TradeAction tradeAction;
    public final ProjectileShot projectileShot;

    private record ResourceChange(
            int beforeWorldTurn, int afterWorldTurn,
            int beforeMana, int afterMana, int beforeMaxMana, int afterMaxMana,
            int beforeWp, int afterWp, int beforeBonus, int afterBonus,
            Skill skill, boolean learned, boolean activated, RewardCard claimedReward,
            ChestType openedChestType, int openedChestX, int openedChestY, String openedChestName,
            int curseHpPaid, int curseManaPaid, int lavaDamageTaken, int burnDamageTaken,
            String enemyId, boolean enemyWasWindingUp, boolean enemyWasGuard, boolean enemyWasElite,
            boolean enemyIsDragon, int dragonDamageDealt, TradeAction tradeAction,
            List<EnemyTurnEvent> enemyEvents, ProjectileShot projectileShot) {}

    // Movement / Pickup / Victory
    public final Item pickedItem;
    public final boolean reachedStairs;
    public final boolean nowFacingStairs;

    // Player-initiated Combat (typed directly from Enemy & Player before/after)
    public final boolean combatOccurred;
    public final String enemyId;
    public final String enemyName;
    public final int enemyX, enemyY;
    public final int enemyBeforeHp, enemyAfterHp, enemyMaxHp;
    public final boolean enemyWasWindingUp;
    public final boolean enemyWasGuard;
    public final boolean enemyWasElite;
    public final boolean enemyIsDragon;
    public final int enemyDamageDealt;
    public final int dragonDamageDealt;
    public final boolean enemyDefeated;
    public final int playerDamageTaken;
    public final int expGained;
    public final int levelsGained;
    public final boolean armedStrike;
    public final boolean playerDefeated;

    // Authoritative enemy-phase events (stable enemy IDs, multi-enemy moves & strikes)
    public final List<EnemyTurnEvent> enemyEvents;
    public final boolean enemyPhaseHadMovement;
    public final boolean enemyPhaseHadCombat;
    private final boolean enemyPhaseHadDragonBreath;
    public final int totalEnemyDamageTaken;

    // Doors
    public final String doorName;
    public final String doorRequiredKeyType;
    public final int doorX, doorY;

    // Inventory action
    public final Item usedItem;
    public final int hpHealed;
    public final boolean itemConsumed;
    public final boolean weaponChanged;
    public final boolean armorChanged;
    public final boolean unequipped;
    public final boolean potionSkippedFullHp;

    // Raw core message for secondary display only (never parsed for rules)
    public final String lastCoreMessage;

    private ActionOutcome(
            String command,
            Type type,
            boolean stillRunning,
            int beforeX, int beforeY, int afterX, int afterY,
            Direction beforeDirection, Direction afterDirection,
            GameMode beforeMode, GameMode afterMode,
            int beforeHp, int afterHp,
            int beforeMaxHp, int afterMaxHp,
            int beforeExp, int afterExp,
            int beforeLevel, int afterLevel,
            int beforeAttack, int afterAttack,
            int beforeDefense, int afterDefense,
            Item pickedItem,
            boolean reachedStairs,
            boolean nowFacingStairs,
            boolean combatOccurred,
            String enemyName, int enemyX, int enemyY,
            int enemyBeforeHp, int enemyAfterHp, int enemyMaxHp,
            int enemyDamageDealt, boolean enemyDefeated,
            int playerDamageTaken, int expGained, int levelsGained,
            boolean armedStrike, boolean playerDefeated,
            String doorName, String doorRequiredKeyType, int doorX, int doorY,
            Item usedItem, int hpHealed, boolean itemConsumed,
            boolean weaponChanged, boolean armorChanged,
            boolean unequipped, boolean potionSkippedFullHp,
            String lastCoreMessage, ResourceChange resources) {
        this.command = command;
        this.type = type;
        this.stillRunning = stillRunning;
        this.beforeWorldTurn = resources.beforeWorldTurn();
        this.afterWorldTurn = resources.afterWorldTurn();
        this.worldTurnAdvanced = this.afterWorldTurn > this.beforeWorldTurn;
        this.beforeX = beforeX;
        this.beforeY = beforeY;
        this.afterX = afterX;
        this.afterY = afterY;
        this.beforeDirection = beforeDirection;
        this.afterDirection = afterDirection;
        this.beforeMode = beforeMode;
        this.afterMode = afterMode;
        this.beforeHp = beforeHp;
        this.afterHp = afterHp;
        this.beforeMaxHp = beforeMaxHp;
        this.afterMaxHp = afterMaxHp;
        this.beforeExp = beforeExp;
        this.afterExp = afterExp;
        this.beforeLevel = beforeLevel;
        this.afterLevel = afterLevel;
        this.beforeAttack = beforeAttack;
        this.afterAttack = afterAttack;
        this.beforeDefense = beforeDefense;
        this.afterDefense = afterDefense;
        this.pickedItem = pickedItem;
        this.reachedStairs = reachedStairs;
        this.nowFacingStairs = nowFacingStairs;
        this.combatOccurred = combatOccurred;
        this.enemyId = resources.enemyId();
        this.enemyName = enemyName;
        this.enemyX = enemyX;
        this.enemyY = enemyY;
        this.enemyBeforeHp = enemyBeforeHp;
        this.enemyAfterHp = enemyAfterHp;
        this.enemyMaxHp = enemyMaxHp;
        this.enemyWasWindingUp = resources.enemyWasWindingUp();
        this.enemyWasGuard = resources.enemyWasGuard();
        this.enemyWasElite = resources.enemyWasElite();
        this.enemyDamageDealt = enemyDamageDealt;
        this.enemyDefeated = enemyDefeated;
        this.enemyEvents = resources.enemyEvents() != null
                ? Collections.unmodifiableList(resources.enemyEvents())
                : Collections.emptyList();
        boolean moved = false;
        boolean struck = false;
        boolean dragonBreath = false;
        int totalDmg = 0;
        for (EnemyTurnEvent ev : this.enemyEvents) {
            if (ev.moved()) {
                moved = true;
            }
            if (ev.hitPlayer()) {
                struck = true;
                totalDmg += ev.damageToPlayer();
            }
            if (ev.kind() == EnemyTurnEvent.Kind.DRAGON_BREATH) dragonBreath = true;
        }
        this.enemyPhaseHadMovement = moved;
        this.enemyPhaseHadCombat = struck;
        this.enemyPhaseHadDragonBreath = dragonBreath;
        this.totalEnemyDamageTaken = totalDmg;
        this.playerDamageTaken = Math.max(playerDamageTaken, totalDmg);
        this.expGained = expGained;
        this.levelsGained = levelsGained;
        this.armedStrike = armedStrike;
        this.playerDefeated = playerDefeated;
        this.doorName = doorName;
        this.doorRequiredKeyType = doorRequiredKeyType;
        this.doorX = doorX;
        this.doorY = doorY;
        this.usedItem = usedItem;
        this.hpHealed = hpHealed;
        this.itemConsumed = itemConsumed;
        this.weaponChanged = weaponChanged;
        this.armorChanged = armorChanged;
        this.unequipped = unequipped;
        this.potionSkippedFullHp = potionSkippedFullHp;
        this.lastCoreMessage = lastCoreMessage;
        this.beforeMana = resources.beforeMana();
        this.afterMana = resources.afterMana();
        this.beforeMaxMana = resources.beforeMaxMana();
        this.afterMaxMana = resources.afterMaxMana();
        this.beforeWishdomPoints = resources.beforeWp();
        this.afterWishdomPoints = resources.afterWp();
        this.beforePendingAttackBonus = resources.beforeBonus();
        this.afterPendingAttackBonus = resources.afterBonus();
        this.manaRestored = Math.max(0, afterMana - beforeMana);
        this.wpGained = Math.max(0, afterWishdomPoints - beforeWishdomPoints);
        this.manaPotionSkippedFullMana = usedItem instanceof ManaPotion && !itemConsumed
                && beforeMana >= beforeMaxMana;
        this.usedSkill = resources.skill();
        this.skillLearned = resources.learned();
        this.skillActivated = resources.activated();
        this.claimedRewardCard = resources.claimedReward();
        this.openedChestType = resources.openedChestType();
        this.openedChestX = resources.openedChestX();
        this.openedChestY = resources.openedChestY();
        this.openedChestName = resources.openedChestName();
        this.curseHpPaid = resources.curseHpPaid();
        this.curseManaPaid = resources.curseManaPaid();
        this.lavaDamageTaken = resources.lavaDamageTaken();
        this.burnDamageTaken = resources.burnDamageTaken();
        this.enemyIsDragon = resources.enemyIsDragon();
        this.dragonDamageDealt = resources.dragonDamageDealt();
        this.tradeAction = resources.tradeAction();
        this.projectileShot = resources.projectileShot();
    }

    public boolean hasEnemyVisualEvents() {
        return enemyPhaseHadMovement || enemyPhaseHadCombat || enemyPhaseHadDragonBreath;
    }

    /**
     * Captures typed core state before and after invoking {@link Game#handleCommand(String)} exactly once.
     */
    public static ActionOutcome execute(Game game, String rawCommand) {
        String normalized = rawCommand == null ? "" : rawCommand.trim().toUpperCase(Locale.ROOT);

        Player beforePlayer = game.getPlayer();
        int beforeWorldTurn = game.getWorldTurn();
        int beforeMana = beforePlayer.getMana();
        int beforeMaxMana = beforePlayer.getMaxMana();
        int beforeWp = beforePlayer.getWishdomPoints();
        int beforeBonus = beforePlayer.getPendingAttackBonus();
        String[] skillCommand = normalized.split("\\s+", 2);
        Skill requestedSkill = skillCommand.length == 2
                && ("LEARN".equals(skillCommand[0]) || "CAST".equals(skillCommand[0]) || "VIEW".equals(skillCommand[0]))
                ? beforePlayer.findSkillById(skillCommand[1]) : null;
        boolean previouslyLearned = requestedSkill != null && beforePlayer.hasLearnedSkill(requestedSkill);
        DungeonMap beforeMap = game.getMap();
        GameMode beforeMode = game.getMode();
        RewardOffer beforeOffer = game.getActiveRewardOffer();
        Enemy dragon = beforeMap.getDragon();
        int dragonBeforeHp = dragon != null ? dragon.getHp() : 0;

        int beforeX = beforePlayer.getX();
        int beforeY = beforePlayer.getY();
        Direction beforeDir = beforePlayer.getDirection();

        int beforeHp = beforePlayer.getHp();
        int beforeMaxHp = beforePlayer.getMaxHp();
        int beforeExp = beforePlayer.getExp();
        int beforeLevel = beforePlayer.getLevel();
        int beforeAttack = beforePlayer.getAttack();
        int beforeDefense = beforePlayer.getDefense();
        Weapon beforeWeapon = beforePlayer.getEquippedWeapon();
        Armor beforeArmor = beforePlayer.getEquippedArmor();
        boolean closingWithC = beforeMode == GameMode.EXPLORE && "C".equals(normalized) && game.hasOpenFirearm();
        boolean rangedForward = beforeMode == GameMode.EXPLORE && "W".equals(normalized)
                && game.getRangedTarget() != null;
        int beforeInvSize = beforePlayer.getInventory().size();
        boolean beforeAlive = beforePlayer.isAlive();

        Direction actionDirection = switch (normalized) {
            case "S" -> beforeDir.turnLeft().turnLeft();
            case "Z" -> beforeDir.turnLeft();
            case "C" -> closingWithC ? beforeDir : beforeDir.turnRight();
            default -> beforeDir;
        };
        int aheadX = beforeX + actionDirection.getDx();
        int aheadY = beforeY + actionDirection.getDy();

        Enemy aheadEnemy = (beforeMode == GameMode.EXPLORE && beforeAlive)
                ? beforeMap.getLivingEnemyAt(aheadX, aheadY)
                : null;
        if (normalized.startsWith("CAST ") && requestedSkill instanceof dungeon.skill.TacticalSkill) {
            List<Enemy> targets = game.getSkillTargets(requestedSkill);
            aheadEnemy = targets.isEmpty() ? null : targets.get(0);
        }
        int attackRange = requestedSkill instanceof dungeon.skill.TacticalSkill tactical ? tactical.getRange()
                : beforeWeapon != null ? beforeWeapon.getRange() : 1;
        if (beforeMode == GameMode.EXPLORE && (normalized.equals("W") || normalized.startsWith("CAST "))) {
            for (int distance = 1; aheadEnemy == null && distance <= attackRange; distance++) {
                int tx = beforeX + beforeDir.getDx() * distance, ty = beforeY + beforeDir.getDy() * distance;
                if (beforeMap.isSolidForRay(tx, ty) || beforeMap.getChestAt(tx, ty) != null || beforeMap.isStationAt(tx, ty)) break;
                aheadEnemy = beforeMap.getLivingEnemyAt(tx, ty);
            }
        }
        if (aheadEnemy != null) { aheadX = aheadEnemy.getX(); aheadY = aheadEnemy.getY(); }
        String enemyId = aheadEnemy != null ? aheadEnemy.getId() : null;
        int enemyBeforeHp = aheadEnemy != null ? aheadEnemy.getHp() : 0;
        int enemyMaxHp = aheadEnemy != null ? aheadEnemy.getMaxHp() : 0;
        String enemyName = aheadEnemy != null ? aheadEnemy.getName() : null;
        boolean enemyWasWindingUp = aheadEnemy != null && aheadEnemy.isWindingUp();
        boolean enemyWasGuard = aheadEnemy != null && aheadEnemy.isGuard();
        boolean enemyWasElite = aheadEnemy != null && aheadEnemy.isElite();

        Door aheadDoor = (beforeMode == GameMode.EXPLORE)
                ? beforeMap.getDoorAt(aheadX, aheadY)
                : null;
        boolean doorWasOpen = aheadDoor != null && aheadDoor.isOpen();

        Chest aheadChest = (beforeMode == GameMode.EXPLORE && beforeAlive)
                ? beforeMap.getChestAt(aheadX, aheadY)
                : null;
        if (aheadChest == null && beforeMode == GameMode.RISK_CONFIRM && game.getActiveRiskPrompt() != null) {
            aheadChest = game.getActiveRiskPrompt().getChest();
        }
        boolean chestWasUnopened = aheadChest != null && aheadChest.isUnopened();

        boolean aheadWall = !beforeMap.inBounds(aheadX, aheadY) || beforeMap.isWall(aheadX, aheadY);
        Item aheadFloorItem = (beforeMode == GameMode.EXPLORE && !aheadWall)
                ? beforeMap.getFloorItemAt(aheadX, aheadY)
                : null;

        Item inventorySlotItem = null;
        if (beforeMode == GameMode.INVENTORY && !normalized.isEmpty()) {
            try {
                int slot = Integer.parseInt(normalized);
                List<Item> inv = beforePlayer.getInventory();
                if (slot >= 1 && slot <= inv.size()) {
                    inventorySlotItem = inv.get(slot - 1);
                }
            } catch (NumberFormatException ignored) {
                // Non-numeric inventory command
            }
        }

        boolean inventoryTransaction=game.getInventoryDecision()!=null || normalized.equals("TAKE") || normalized.startsWith("DROP ");

        // Execute core command EXACTLY ONCE.
        boolean stillRunning = game.handleCommand(rawCommand);

        Player afterPlayer = game.getPlayer();
        DungeonMap afterMap = game.getMap();
        GameMode afterMode = game.getMode();
        int afterWorldTurn = game.getWorldTurn();
        List<EnemyTurnEvent> turnEvents = game.getLastTurnEvents();

        int afterX = afterPlayer.getX();
        int afterY = afterPlayer.getY();
        Direction afterDir = afterPlayer.getDirection();

        int afterHp = afterPlayer.getHp();
        int afterMaxHp = afterPlayer.getMaxHp();
        int afterExp = afterPlayer.getExp();
        int afterLevel = afterPlayer.getLevel();
        int afterAttack = afterPlayer.getAttack();
        int afterDefense = afterPlayer.getDefense();
        Weapon afterWeapon = afterPlayer.getEquippedWeapon();
        Armor afterArmor = afterPlayer.getEquippedArmor();
        int afterInvSize = afterPlayer.getInventory().size();
        String lastMsg = game.getLastMessage();
        boolean playerDead = !afterPlayer.isAlive() || afterMode == GameMode.GAME_OVER;

        int enemyTurnDamage = 0;
        for (EnemyTurnEvent ev : turnEvents) {
            if (ev.hitPlayer()) {
                enemyTurnDamage += ev.damageToPlayer();
            }
        }

        RewardCard claimedReward = (beforeMode == GameMode.REWARD && beforeOffer != null
                && beforeOffer.isClaimed() && beforeOffer.getClaimedIndex() >= 0)
                ? beforeOffer.getRevealedCard(beforeOffer.getClaimedIndex())
                : null;
        boolean chestJustOpened = ((beforeMode == GameMode.EXPLORE
                && ("W".equals(normalized) || "OPEN".equals(normalized)))
                || (beforeMode == GameMode.RISK_CONFIRM && afterMode == GameMode.REWARD))
                && aheadChest != null && chestWasUnopened && !aheadChest.isUnopened();
        int curseHpPaid = (beforeMode == GameMode.RISK_CONFIRM && chestJustOpened)
                ? Math.max(0, beforeHp - afterHp) : 0;
        int curseManaPaid = (beforeMode == GameMode.RISK_CONFIRM && chestJustOpened)
                ? Math.max(0, beforeMana - afterPlayer.getMana()) : 0;
        int dragonDamageDealt = dragon != null && beforeMap == afterMap
                ? Math.max(0, dragonBeforeHp - dragon.getHp()) : 0;
        TradeAction tradeAction = TradeAction.NONE;
        if (beforeMode == GameMode.TRADE && afterMode == GameMode.TRADE) {
            if (normalized.startsWith("BUY ") && afterInvSize > beforeInvSize) {
                tradeAction = TradeAction.BUY;
            } else if (normalized.startsWith("SELL ") && afterInvSize < beforeInvSize) {
                // Gold can already be at its cap when the merchant accepts the item.
                tradeAction = TradeAction.SELL;
            }
        }

        ResourceChange resources = new ResourceChange(
                beforeWorldTurn, afterWorldTurn,
                beforeMana, afterPlayer.getMana(),
                beforeMaxMana, afterPlayer.getMaxMana(),
                beforeWp, afterPlayer.getWishdomPoints(),
                beforeBonus, afterPlayer.getPendingAttackBonus(),
                requestedSkill,
                requestedSkill != null && !previouslyLearned && afterPlayer.hasLearnedSkill(requestedSkill),
                requestedSkill != null && normalized.startsWith("CAST ") && afterWorldTurn > beforeWorldTurn,
                claimedReward,
                chestJustOpened ? aheadChest.getRevealedType() : null,
                chestJustOpened ? aheadChest.getX() : -1,
                chestJustOpened ? aheadChest.getY() : -1,
                chestJustOpened ? aheadChest.getDisplayName() : null,
                curseHpPaid,
                curseManaPaid,
                game.getLastLavaDamage(), game.getLastBurnDamage(),
                enemyId, enemyWasWindingUp, enemyWasGuard, enemyWasElite,
                aheadEnemy != null && aheadEnemy == dragon, dragonDamageDealt, tradeAction,
                turnEvents, game.getLastProjectileShot());

        if (!stillRunning) {
            return new ActionOutcome(
                    normalized, Type.QUIT, false,
                    beforeX, beforeY, afterX, afterY,
                    beforeDir, afterDir, beforeMode, afterMode,
                    beforeHp, afterHp, beforeMaxHp, afterMaxHp,
                    beforeExp, afterExp, beforeLevel, afterLevel,
                    beforeAttack, afterAttack, beforeDefense, afterDefense,
                    null, false, false,
                    false, null, -1, -1, 0, 0, 0, 0, false, 0, 0, 0, false, false,
                    null, null, -1, -1,
                    null, 0, false, false, false, false, false,
                    lastMsg, resources);
        }

        // Reset detection (e.g. R on VICTORY or GAME_OVER creates a new Player instance)
        if (afterPlayer != beforePlayer || afterMap != beforeMap) {
            return new ActionOutcome(
                    normalized, afterPlayer != beforePlayer ? Type.RESET : Type.FLOOR_DESCENDED, true,
                    beforeX, beforeY, afterX, afterY,
                    beforeDir, afterDir, beforeMode, afterMode,
                    beforeHp, afterHp, beforeMaxHp, afterMaxHp,
                    beforeExp, afterExp, beforeLevel, afterLevel,
                    beforeAttack, afterAttack, beforeDefense, afterDefense,
                    null, false, game.isFacingStairs(),
                    false, null, -1, -1, 0, 0, 0, 0, false, 0, 0, 0, false, false,
                    null, null, -1, -1,
                    null, 0, false, false, false, false, false,
                    lastMsg, resources);
        }

        // Reward action (reveal / select / confirm — may include deferred chest enemy phase!)
        if (beforeMode == GameMode.REWARD) {
            int healed = Math.max(0, (afterHp + enemyTurnDamage) - beforeHp);
            return new ActionOutcome(
                    normalized, Type.REWARD_ACTION, true,
                    beforeX, beforeY, afterX, afterY,
                    beforeDir, afterDir, beforeMode, afterMode,
                    beforeHp, afterHp, beforeMaxHp, afterMaxHp,
                    beforeExp, afterExp, beforeLevel, afterLevel,
                    beforeAttack, afterAttack, beforeDefense, afterDefense,
                    null, false, false,
                    false, null, -1, -1, 0, 0, 0, 0, false, enemyTurnDamage, 0, 0, false, playerDead,
                    null, null, -1, -1,
                    null, healed, false, false, false, false, false,
                    lastMsg, resources);
        }

        // Inventory slot use
        if (beforeMode == GameMode.INVENTORY && inventorySlotItem != null || inventoryTransaction) {
            int healed = Math.max(0, (afterHp + enemyTurnDamage) - beforeHp);
            boolean consumed = afterInvSize < beforeInvSize;
            boolean weaponChanged = afterWeapon != beforeWeapon;
            boolean armorChanged = afterArmor != beforeArmor;
            boolean unequipped = (weaponChanged && afterWeapon == null)
                    || (armorChanged && afterArmor == null)
                    || (inventorySlotItem instanceof dungeon.item.Accessory && !afterPlayer.isEquipped(inventorySlotItem));
            boolean fullHpSkip = !consumed && healed == 0
                    && inventorySlotItem instanceof Potion
                    && beforeHp >= beforeMaxHp;
            return new ActionOutcome(
                    normalized, Type.INVENTORY_ACTION, true,
                    beforeX, beforeY, afterX, afterY,
                    beforeDir, afterDir, beforeMode, afterMode,
                    beforeHp, afterHp, beforeMaxHp, afterMaxHp,
                    beforeExp, afterExp, beforeLevel, afterLevel,
                    beforeAttack, afterAttack, beforeDefense, afterDefense,
                    null, false, false,
                    false, null, -1, -1, 0, 0, 0, 0, false, enemyTurnDamage, 0, 0, false, playerDead,
                    null, null, -1, -1,
                    inventorySlotItem, healed, consumed, weaponChanged, armorChanged, unequipped, fullHpSkip,
                    lastMsg, resources);
        }

        // A weapon attack, spell or Shield Bash against a visible target.
        if (beforeMode == GameMode.EXPLORE && !rangedForward
                && ("W".equals(normalized) || normalized.startsWith("CAST ")
                || ("G".equals(normalized) && beforePlayer.getAdventurerClass() == AdventurerClass.VANGUARD))
                && aheadEnemy != null && ("W".equals(normalized) || aheadEnemy.getHp() < enemyBeforeHp)) {
            int enemyAfterHp = aheadEnemy.getHp();
            int dealt = Math.max(0, enemyBeforeHp - enemyAfterHp);
            boolean defeated = !aheadEnemy.isAlive();
            int taken = Math.max(enemyTurnDamage, Math.max(0, beforeHp - afterHp));
            int expGain = defeated ? afterPlayer.getLastEffectiveExpGained() : 0;
            int lvGain = Math.max(0, afterLevel - beforeLevel);
            return new ActionOutcome(
                    normalized, dealt > 0 ? Type.COMBAT : Type.SKILL_ACTION, true,
                    beforeX, beforeY, afterX, afterY,
                    beforeDir, afterDir, beforeMode, afterMode,
                    beforeHp, afterHp, beforeMaxHp, afterMaxHp,
                    beforeExp, afterExp, beforeLevel, afterLevel,
                    beforeAttack, afterAttack, beforeDefense, afterDefense,
                    null, false, game.isFacingStairs(),
                    dealt > 0, enemyName, aheadX, aheadY,
                    enemyBeforeHp, enemyAfterHp, enemyMaxHp,
                    dealt, defeated, taken, expGain, lvGain,
                    beforeWeapon != null && !"G".equals(normalized), playerDead,
                    null, null, -1, -1,
                    null, 0, false, false, false, false, false,
                    lastMsg, resources);
        }

        if (afterX != beforeX || afterY != beforeY) {
            Item remainingItem = afterMap.getFloorItemAt(afterX, afterY);
            Item picked = remainingItem == null ? aheadFloorItem : null;
            if (aheadFloorItem instanceof dungeon.item.Ammunition pile
                    && remainingItem instanceof dungeon.item.Ammunition rest && pile.quantity() > rest.quantity()) {
                picked = new dungeon.item.Ammunition(pile.family(), pile.effect(), pile.quantity() - rest.quantity());
            }
            boolean won = afterMode == GameMode.VICTORY || afterMap.isStairs(afterX, afterY);
            return new ActionOutcome(
                    normalized, Type.MOVED, true,
                    beforeX, beforeY, afterX, afterY,
                    beforeDir, afterDir, beforeMode, afterMode,
                    beforeHp, afterHp, beforeMaxHp, afterMaxHp,
                    beforeExp, afterExp, beforeLevel, afterLevel,
                    beforeAttack, afterAttack, beforeDefense, afterDefense,
                    picked, won, !won && game.isFacingStairs(),
                    false, null, -1, -1, 0, 0, 0, 0, false, enemyTurnDamage, 0, 0, false, playerDead,
                    null, null, -1, -1,
                    null, 0, false, false, false, false, false,
                    lastMsg, resources);
        }

        // Turned left or right
        if (afterDir != beforeDir) {
            Type turnType = (beforeDir.turnLeft() == afterDir) ? Type.TURNED_LEFT : Type.TURNED_RIGHT;
            return new ActionOutcome(
                    normalized, turnType, true,
                    beforeX, beforeY, afterX, afterY,
                    beforeDir, afterDir, beforeMode, afterMode,
                    beforeHp, afterHp, beforeMaxHp, afterMaxHp,
                    beforeExp, afterExp, beforeLevel, afterLevel,
                    beforeAttack, afterAttack, beforeDefense, afterDefense,
                    null, false, game.isFacingStairs(),
                    false, null, -1, -1, 0, 0, 0, 0, false, enemyTurnDamage, 0, 0, false, playerDead,
                    null, null, -1, -1,
                    null, 0, false, false, false, false, false,
                    lastMsg, resources);
        }

        // Chest opened (direct ordinary/elite chest OR confirmed cursed chest)
        if (chestJustOpened) {
            return new ActionOutcome(
                    normalized, Type.CHEST_OPENED, true,
                    beforeX, beforeY, afterX, afterY,
                    beforeDir, afterDir, beforeMode, afterMode,
                    beforeHp, afterHp, beforeMaxHp, afterMaxHp,
                    beforeExp, afterExp, beforeLevel, afterLevel,
                    beforeAttack, afterAttack, beforeDefense, afterDefense,
                    null, false, false,
                    false, null, -1, -1, 0, 0, 0, 0, false, curseHpPaid, 0, 0, false, playerDead,
                    null, null, -1, -1,
                    null, 0, false, false, false, false, false,
                    lastMsg, resources);
        }

        // Risk confirmation prompt opened (Cursed Chest inspected BEFORE paying)
        if (beforeMode == GameMode.EXPLORE && afterMode == GameMode.RISK_CONFIRM) {
            return new ActionOutcome(
                    normalized, Type.RISK_PROMPT_OPENED, true,
                    beforeX, beforeY, afterX, afterY,
                    beforeDir, afterDir, beforeMode, afterMode,
                    beforeHp, afterHp, beforeMaxHp, afterMaxHp,
                    beforeExp, afterExp, beforeLevel, afterLevel,
                    beforeAttack, afterAttack, beforeDefense, afterDefense,
                    null, false, false,
                    false, null, -1, -1, 0, 0, 0, 0, false, 0, 0, 0, false, false,
                    null, null, -1, -1,
                    null, 0, false, false, false, false, false,
                    lastMsg, resources);
        }

        // Risk confirmation declined (0 cost, 0 turns, chest stays optional)
        if (beforeMode == GameMode.RISK_CONFIRM && afterMode == GameMode.EXPLORE) {
            return new ActionOutcome(
                    normalized, Type.RISK_DECLINED, true,
                    beforeX, beforeY, afterX, afterY,
                    beforeDir, afterDir, beforeMode, afterMode,
                    beforeHp, afterHp, beforeMaxHp, afterMaxHp,
                    beforeExp, afterExp, beforeLevel, afterLevel,
                    beforeAttack, afterAttack, beforeDefense, afterDefense,
                    null, false, false,
                    false, null, -1, -1, 0, 0, 0, 0, false, 0, 0, 0, false, false,
                    null, null, -1, -1,
                    null, 0, false, false, false, false, false,
                    lastMsg, resources);
        }

        // Door unlocked or locked
        if (beforeMode == GameMode.EXPLORE && !rangedForward && "W".equals(normalized) && aheadDoor != null && !doorWasOpen) {
            Type doorType = aheadDoor.isOpen() ? Type.DOOR_UNLOCKED : Type.DOOR_LOCKED;
            return new ActionOutcome(
                    normalized, doorType, true,
                    beforeX, beforeY, afterX, afterY,
                    beforeDir, afterDir, beforeMode, afterMode,
                    beforeHp, afterHp, beforeMaxHp, afterMaxHp,
                    beforeExp, afterExp, beforeLevel, afterLevel,
                    beforeAttack, afterAttack, beforeDefense, afterDefense,
                    null, false, game.isFacingStairs(),
                    false, null, -1, -1, 0, 0, 0, 0, false, enemyTurnDamage, 0, 0, false, playerDead,
                    aheadDoor.getName(), aheadDoor.getRequiredKeyType(), aheadX, aheadY,
                    null, 0, false, false, false, false, false,
                    lastMsg, resources);
        }

        // Wall bump
        if (beforeMode == GameMode.EXPLORE && !rangedForward && ("W".equals(normalized) || "S".equals(normalized)) && aheadWall) {
            return new ActionOutcome(
                    normalized, Type.BUMPED_WALL, true,
                    beforeX, beforeY, afterX, afterY,
                    beforeDir, afterDir, beforeMode, afterMode,
                    beforeHp, afterHp, beforeMaxHp, afterMaxHp,
                    beforeExp, afterExp, beforeLevel, afterLevel,
                    beforeAttack, afterAttack, beforeDefense, afterDefense,
                    null, false, false,
                    false, null, -1, -1, 0, 0, 0, 0, false, 0, 0, 0, false, false,
                    null, null, -1, -1,
                    null, 0, false, false, false, false, false,
                    lastMsg, resources);
        }

        boolean attuned = beforeMode == GameMode.EXPLORE && "G".equals(normalized)
                && beforePlayer.getAdventurerClass() == AdventurerClass.ARCANIST && afterWorldTurn > beforeWorldTurn;
        boolean projectile = resources.projectileShot() != null;
        boolean reload = beforeMode == GameMode.EXPLORE && afterWorldTurn > beforeWorldTurn
                && ("R".equals(normalized) || "CLOSE_RELOAD".equals(normalized) || closingWithC);
        // Mode changed (e.g. EXPLORE <-> INVENTORY or MAP)
        if (afterMode != beforeMode && !attuned && !projectile && !reload) {
            return new ActionOutcome(
                    normalized, Type.MODE_CHANGED, true,
                    beforeX, beforeY, afterX, afterY,
                    beforeDir, afterDir, beforeMode, afterMode,
                    beforeHp, afterHp, beforeMaxHp, afterMaxHp,
                    beforeExp, afterExp, beforeLevel, afterLevel,
                    beforeAttack, afterAttack, beforeDefense, afterDefense,
                    null, false, false,
                    false, null, -1, -1, 0, 0, 0, 0, false, enemyTurnDamage, 0, 0, false, playerDead,
                    null, null, -1, -1,
                    null, 0, false, false, false, false, false,
                    lastMsg, resources);
        }

        return new ActionOutcome(
                normalized, projectile ? Type.PROJECTILE : reload ? Type.RELOAD
                        : ("LEARN".equals(skillCommand[0]) || "CAST".equals(skillCommand[0])
                        || "VIEW".equals(skillCommand[0]) || attuned) ? Type.SKILL_ACTION : Type.NOOP, true,
                beforeX, beforeY, afterX, afterY,
                beforeDir, afterDir, beforeMode, afterMode,
                beforeHp, afterHp, beforeMaxHp, afterMaxHp,
                beforeExp, afterExp, beforeLevel, afterLevel,
                beforeAttack, afterAttack, beforeDefense, afterDefense,
                null, false, false,
                false, null, -1, -1, 0, 0, 0, 0, false, enemyTurnDamage, 0, 0, false, playerDead,
                null, null, -1, -1,
                null, 0, false, false, false, false, false,
                lastMsg, resources);
    }

    public static String capitalize(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    public static boolean isKeyItem(Item item) {
        return item instanceof KeyItem;
    }
}

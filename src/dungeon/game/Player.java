package dungeon.game;

import dungeon.item.Armor;
import dungeon.item.Accessory;
import dungeon.item.EquipmentSlot;
import dungeon.item.Ammunition;
import dungeon.item.RangedWeapon;
import dungeon.item.Item;
import dungeon.item.KeyItem;
import dungeon.item.Weapon;
import dungeon.item.WeaponTrait;
import dungeon.reward.RewardConfig;
import dungeon.reward.RewardRarity;
import dungeon.skill.PendingSkillEffect;
import dungeon.skill.Skill;
import dungeon.skill.SkillCatalog;
import dungeon.skill.SkillLoadout;
import dungeon.skill.SkillProgress;
import dungeon.skill.SkillRegistry;
import dungeon.skill.TacticalSkill;
import dungeon.trade.FusionTable;
import dungeon.world.Direction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

public class Player {
    private static final int START_LEVEL = 1;

    private final RewardConfig rewardConfig;
    private final SkillRegistry skillRegistry;
    private final AdventurerClass adventurerClass;
    private final EnumMap<Mastery, Integer> masteryRanks = new EnumMap<>(Mastery.class);
    private int masteryChoices;
    private boolean braceCounterReady;
    private enum ArcaneFocus { EMPTY, BUILDING, READY, SPENT }
    private ArcaneFocus arcaneFocus = ArcaneFocus.EMPTY;
    private final Random regularSkillOfferRng;
    private int x;
    private int y;
    private Direction direction;
    private int level;
    private int hp;
    private int maxHp;
    private int exp;
    private int expBonusPercent;
    private int expFractionHundredths;
    private int lastEffectiveExpGained;
    private int mana;
    private int maxMana;
    private int wishdomPoints;
    private int bonusBaseAttack;
    private int bonusBaseDefense;
    private final LinkedHashMap<String, SkillProgress> learnedSkills = new LinkedHashMap<>();
    private final SkillLoadout skillLoadout = new SkillLoadout();
    private int floorNumber = 1;

    public int getFloorNumber() { return floorNumber; }
    void setFloorNumber(int floor) {
        int next = Math.max(1, floor);
        if (next != floorNumber) arcaneFocus = ArcaneFocus.EMPTY;
        floorNumber = next;
    }
    public int getItemLevel() { return 1 + (floorNumber - 1) / 2; }
    public int getSkillCapacity() { return skillLoadout.capacity(); }
    public List<String> getEquippedSkillIds() { return skillLoadout.equipped(); }

    public Skill getEquippedSkill(int index) {
        return findSkillById(skillLoadout.at(index));
    }

    public int getEquippedSkillSlot(Skill skill) {
        return skill == null ? -1 : skillLoadout.indexOf(skill.getId());
    }
    public boolean isSkillEquipped(Skill skill) { return skill != null && skillLoadout.contains(skill.getId()); }
    public boolean unlockSkillSlot() { return isAlive() && skillLoadout.unlock(); }
    public boolean equipSkill(Skill skill, int replaceIndex) {
        return isAlive() && hasLearnedSkill(skill) && skillLoadout.equip(skill.getId(), replaceIndex);
    }
    private final LinkedHashSet<String> offeredRegularSkillIds = new LinkedHashSet<>();
    private final Set<String> viewedSkillIds = new HashSet<>();
    private PendingSkillEffect pendingSkillEffect;
    private final java.util.Map<String, Integer> skillReadyTurns = new java.util.HashMap<>();
    private int bracePower;
    private int armorGuard;
    private int armorGuardAbsorbed;

    void prepareArmorGuard(Armor.Trait trigger) {
        armorGuard = equippedArmor != null && equippedArmor.getTrait() == trigger
                ? effectiveArmorDefense(trigger.protection()) : 0;
        armorGuardAbsorbed = 0;
    }

    int finishArmorGuard() {
        armorGuard = 0;
        return armorGuardAbsorbed;
    }
    private int poisonTurns;
    private int burnTurns;
    public int getSkillCooldown(Skill skill, int turn) { return Math.max(0, skillReadyTurns.getOrDefault(skill.getId(), 0) - turn); }
    void setSkillCooldown(Skill skill, int readyTurn) { skillReadyTurns.put(skill.getId(), readyTurn); }
    void brace(int power) { bracePower = Math.max(1, power); }
    public int getBracePower() { return bracePower; }
    public int getPoisonTurns() { return poisonTurns; }
    public void poison(int turns) { poisonTurns = Math.max(poisonTurns, turns); }
    public boolean curePoison() { boolean had = poisonTurns > 0; poisonTurns = 0; return had; }
    int tickPoison() { if (poisonTurns <= 0 || !isAlive()) return 0; poisonTurns--; return takeDamage(1); }
    public int getBurnTurns() { return burnTurns; }
    public void burn(int turns) { burnTurns = Math.max(burnTurns, turns); }

    int tickBurn() {
        if (burnTurns <= 0 || !isAlive()) return 0;
        burnTurns--;
        return takeDamage(1);
    }

    public int receiveStrike(int attack) {
        return receiveStrikeWithDefense(attack, getDefense());
    }

    public int receiveHeavyStrike(int attack) {
        int defense = getDefense();
        return receiveStrikeWithDefense(attack, defense - defense / 4);
    }

    private int receiveStrikeWithDefense(int attack, int defense) {
        int rawDamage = Math.max(1, attack - defense);
        int unbracedDamage = Math.max(1, rawDamage - armorGuard);
        armorGuardAbsorbed += rawDamage - unbracedDamage;
        armorGuard = 0;
        int damage = Math.max(1, unbracedDamage - bracePower);
        if (adventurerClass == AdventurerClass.VANGUARD && damage < unbracedDamage) {
            braceCounterReady = true;
        }
        bracePower = 0;
        return takeDamage(effects.incoming(damage, damage < rawDamage));
    }
    private int gold = 10;

    public int getGold() { return gold; }

    public void addGold(int amount) {
        gold = (int) Math.min(Integer.MAX_VALUE, (long) gold + amount);
    }

    public void spendGold(int amount) {
        gold -= amount;
    }

    final AccessoryEffects effects = new AccessoryEffects(this);
    private final EnumMap<EquipmentSlot, Accessory> accessories = new EnumMap<>(EquipmentSlot.class);
    private int gearHp, gearMana;

    public Accessory accessory(EquipmentSlot slot) { return accessories.get(slot); }
    public Item equipped(EquipmentSlot slot) {
        return switch (slot) {
            case WEAPON -> equippedWeapon;
            case ARMOR -> equippedArmor;
            default -> accessory(slot);
        };
    }
    public boolean isEquipped(Item item) {
        return item != null && (item == equippedWeapon || item == equippedArmor || accessories.containsValue(item));
    }

    public void wear(EquipmentSlot slot, Accessory value) {
        if (value != null && (slot != value.kind().slot || !inventory.contains(value))) {
            throw new IllegalArgumentException("Accessory must be owned and fit the slot");
        }
        if (accessory(slot) == value) return;
        if (value == null) accessories.remove(slot);
        else accessories.put(slot, value);
        effects.changed(slot);
        gearHp = gearMana = 0;
        for (Accessory a : accessories.values()) {
            gearHp += a.kind().hp;
            gearMana += a.kind().mana;
        }
        hp = Math.min(hp, getMaxHp());
        mana = Math.min(mana, getMaxMana());
    }

    public String effectProgress(EquipmentSlot slot, int turn) { return effects.progress(slot, turn); }

    private Weapon equippedWeapon;
    private Armor equippedArmor;
    private final ArrayList<Item> inventory;
    private final int[] inventoryCapacity = {3, 3, 5, 20, 6};
    private final EnumMap<Ammunition.Family, Ammunition.Effect> selectedAmmunition = new EnumMap<>(Ammunition.Family.class);

    public Ammunition.Effect selectedAmmunition(Ammunition.Family family) {
        return selectedAmmunition.getOrDefault(family, Ammunition.Effect.STANDARD);
    }

    public void selectAmmunition(Ammunition.Family family, Ammunition.Effect effect) {
        selectedAmmunition.put(family, effect);
    }

    public boolean hasAmmunition(Ammunition.Family family) {
        return inventory.stream().anyMatch(item -> item instanceof Ammunition ammo && ammo.family() == family);
    }

    public int ammoCount(Ammunition.Family family, Ammunition.Effect effect) {
        return (int) inventory.stream().filter(Ammunition.class::isInstance).map(Ammunition.class::cast)
                .filter(ammo -> ammo.family() == family && ammo.effect() == effect).count();
    }

    public Ammunition takeSelectedAmmunition(Ammunition.Family family) {
        Ammunition.Effect effect = selectedAmmunition(family);
        for (int i = 0; i < inventory.size(); i++) {
            if (inventory.get(i) instanceof Ammunition ammo && ammo.family() == family && ammo.effect() == effect) {
                inventory.remove(i);
                return ammo;
            }
        }
        return null;
    }

    public Ammunition.Effect cycleAmmunition(Ammunition.Family family) {
        Ammunition.Effect[] effects = Ammunition.Effect.values();
        int current = selectedAmmunition(family).ordinal();
        for (int i = 1; i <= effects.length; i++) {
            Ammunition.Effect next = effects[(current + i) % effects.length];
            if (ammoCount(family, next) > 0) {
                selectAmmunition(family, next);
                return next;
            }
        }
        return selectedAmmunition(family);
    }
    private boolean inventoryLimited = true;
    public boolean isInventoryLimited() { return inventoryLimited; }
    /** Only the explicit content-gallery review scenario bypasses storage limits. */
    public void allowInventoryGallery() { inventoryLimited = false; }
    public int getInventoryCapacity(InventoryPolicy.Category category) {
        return category == InventoryPolicy.Category.KEY ? Integer.MAX_VALUE : inventoryCapacity[category.ordinal()];
    }
    public void increaseInventoryCapacity(InventoryPolicy.Category category, int amount) {
        if(amount<=0 || category==InventoryPolicy.Category.KEY || category==InventoryPolicy.Category.AMMUNITION || category==InventoryPolicy.Category.ACCESSORY) return;
        inventoryCapacity[category.ordinal()] = (int)Math.min(Integer.MAX_VALUE,(long)getInventoryCapacity(category)+amount);
    }
    public boolean canAddItem(Item item) { return item!=null && !inventory.contains(item) && InventoryPolicy.canAdd(this,item); }
    Item fuseItems(Item first, Item second) {
        Item result = FusionTable.preview(this, first, second);
        if (result == null) return null;
        boolean replaceWeapon = first == equippedWeapon || second == equippedWeapon;
        boolean replaceArmor = first == equippedArmor || second == equippedArmor;
        inventory.set(inventory.indexOf(first), result);
        inventory.remove(second);
        if (replaceWeapon) equippedWeapon = (Weapon) result;
        if (replaceArmor) equippedArmor = (Armor) result;
        if (result instanceof Accessory a && (isEquipped(first) || isEquipped(second))) wear(a.kind().slot, a);
        if (first instanceof RangedWeapon a && second instanceof RangedWeapon b) {
            for (RangedWeapon gun : List.of(a, b)) {
                for (Ammunition.Effect effect : gun.loadedRounds()) {
                    inventory.add(new Ammunition(gun.ammoFamily(), effect));
                }
            }
        }
        return result;
    }

    public boolean replaceItem(Item outgoing, Item incoming) {
        if (incoming == null || inventory.contains(incoming) || outgoing instanceof KeyItem
                || isEquipped(outgoing)
                || InventoryPolicy.category(outgoing) != InventoryPolicy.category(incoming)) return false;
        int index = inventory.indexOf(outgoing);
        if (index < 0) return false;
        if (incoming instanceof RangedWeapon gun) {
            int removedAmmo = outgoing instanceof RangedWeapon old ? old.loadedCount() : 0;
            int ammo = InventoryPolicy.usedSlots(this, InventoryPolicy.Category.AMMUNITION);
            if (ammo - removedAmmo + gun.loadedCount() > getInventoryCapacity(InventoryPolicy.Category.AMMUNITION)) return false;
        }
        inventory.set(index, incoming);
        return true;
    }

    public Player(int startX, int startY, Direction startDirection) {
        this(startX, startY, startDirection, RewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY, new Random(0L));
    }

    public Player(int startX, int startY, Direction startDirection, RewardConfig rewardConfig) {
        this(startX, startY, startDirection, rewardConfig, SkillCatalog.DEFAULT_REGISTRY, new Random(0L));
    }

    public Player(int startX, int startY, Direction startDirection, RewardConfig rewardConfig,
                  SkillRegistry skillRegistry, Random regularSkillOfferRng) {
        this(startX, startY, startDirection, rewardConfig, skillRegistry, regularSkillOfferRng, AdventurerClass.WANDERER);
    }

    public Player(int startX, int startY, Direction startDirection, RewardConfig rewardConfig,
                  SkillRegistry skillRegistry, Random regularSkillOfferRng, AdventurerClass adventurerClass) {
        this.adventurerClass = Objects.requireNonNull(adventurerClass);
        this.rewardConfig = rewardConfig != null ? rewardConfig : RewardConfig.DEFAULT;
        this.skillRegistry = skillRegistry != null ? skillRegistry : SkillCatalog.DEFAULT_REGISTRY;
        this.regularSkillOfferRng = regularSkillOfferRng != null ? regularSkillOfferRng : new Random(0L);
        this.x = startX;
        this.y = startY;
        this.direction = startDirection;
        this.level = START_LEVEL;
        this.maxHp = adventurerClass.hp();
        this.hp = maxHp;
        this.maxMana = adventurerClass.mana();
        this.mana = maxMana;
        this.exp = 0;
        this.expBonusPercent = 0;
        this.expFractionHundredths = 0;
        this.lastEffectiveExpGained = 0;
        this.bonusBaseAttack = 0;
        this.bonusBaseDefense = 0;
        this.equippedWeapon = null;
        this.equippedArmor = null;
        this.inventory = new ArrayList<>();
        if (adventurerClass.weapon() != null) {
            Weapon weapon = (Weapon) adventurerClass.weapon().createItem(RewardRarity.NORMAL);
            equipWeapon(weapon);
        }
        if (adventurerClass.armor() != null) {
            Armor armor = (Armor) adventurerClass.armor().createItem(RewardRarity.NORMAL);
            equipArmor(armor);
        }
        Item spare = adventurerClass.createSpare();
        if (spare != null) addItem(spare);
        Skill starterSkill = adventurerClass.starterSkill();
        if (starterSkill != null) {
            learnedSkills.put(starterSkill.getId(),
                    new SkillProgress(starterSkill, starterSkill.getAttackBonus() * 2, RewardRarity.NORMAL, false));
            skillLoadout.equip(starterSkill.getId(), -1);
        }
    }

    public AdventurerClass getAdventurerClass() {
        return adventurerClass;
    }

    public int getMasteryRank(Mastery mastery) {
        return masteryRanks.getOrDefault(mastery, 0);
    }

    public void addMasteryRank(Mastery mastery, int milestone) {
        if (!adventurerClass.masteries().contains(mastery) || !adventurerClass.offersMasteryAt(milestone)
                || milestone > level || milestone != (masteryChoices + 1) * 3) {
            throw new IllegalArgumentException("Mastery choice is not available.");
        }
        masteryRanks.merge(mastery, 1, Integer::sum);
        masteryChoices++;
    }

    public boolean hasBraceCounter() {
        return braceCounterReady;
    }

    int consumeBraceCounterBonus() {
        if (!braceCounterReady) return 0;
        braceCounterReady = false;
        return 2 + 2 * getMasteryRank(Mastery.RIPOSTE);
    }

    boolean recordArcaneImpact(boolean fullCharge) {
        if (adventurerClass != AdventurerClass.ARCANIST || hasArcaneFocus() || usedArcaneFocus()) return false;
        arcaneFocus = fullCharge || arcaneFocus == ArcaneFocus.BUILDING ? ArcaneFocus.READY : ArcaneFocus.BUILDING;
        return hasArcaneFocus();
    }

    public int getArcaneFocusProgress() {
        return arcaneFocus == ArcaneFocus.BUILDING ? 1 : 0;
    }

    public boolean hasArcaneFocus() {
        return arcaneFocus == ArcaneFocus.READY;
    }

    public boolean usedArcaneFocus() {
        return arcaneFocus == ArcaneFocus.SPENT;
    }

    int consumeArcaneFocus() {
        if (!hasArcaneFocus() || mana == getMaxMana()) return 0;
        arcaneFocus = ArcaneFocus.SPENT;
        return restoreMana(5);
    }

    int getBasicAttackManaRecovery() {
        return adventurerClass == AdventurerClass.ARCANIST ? 0 : 2;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public Direction getDirection() {
        return direction;
    }

    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }

    void relocate(int x, int y, Direction facing) {
        setPosition(x, y);
        direction = facing;
    }

    void clearFloorKeys() { inventory.removeIf(item -> item instanceof KeyItem); }

    public void turnLeft() {
        this.direction = direction.turnLeft();
    }

    public void turnRight() {
        this.direction = direction.turnRight();
    }

    public int getLevel() {
        return level;
    }

    public int getHp() {
        return hp;
    }

    public int getMaxHp() {
        return Math.max(1, maxHp + gearHp);
    }

    public int getExp() {
        return exp;
    }

    public int getExpThreshold() {
        return 10 + 5 * (level - 1);
    }

    /** Additive percentage points above the 100% baseline EXP multiplier (e.g. 10 = 110%). */
    public int getExpBonusPercent() {
        return expBonusPercent;
    }

    /** Effective EXP rate percentage applied to future EXP awards (100% baseline + bonus). */
    public int getExpMultiplierPercent() {
        return 100 + expBonusPercent;
    }

    public int getMaxExpBonusPercent() {
        return rewardConfig.getMaxExpBonusPercent();
    }

    /** Carried fractional EXP remainder in hundredths of 1 EXP (0..99). */
    public int getExpFractionHundredths() {
        return expFractionHundredths;
    }

    public double getExpFraction() {
        return expFractionHundredths / 100.0;
    }

    /** Whole EXP added by the most recent {@link #gainExp(int)} call after multiplier & fraction carry. */
    public int getLastEffectiveExpGained() {
        return lastEffectiveExpGained;
    }

    /** Base ATK including level growth (0 by provisional Phase 1 default) and permanent-for-run boosts, excluding equipped weapon. */
    public int getBaseAttack() {
        return adventurerClass.attack() + (level - 1) * rewardConfig.getAutoLevelAtkBonus() + bonusBaseAttack;
    }

    /** Permanent-for-run base ATK boosts granted by status rewards (separate from equipped weapon). */
    public int getBonusBaseAttack() {
        return bonusBaseAttack;
    }

    public int getWeaponAttackBonus() {
        return equippedWeapon != null ? equippedWeapon.getAttackBonus() : 0;
    }

    public int getAttack() {
        return getBaseAttack() + getWeaponAttackBonus();
    }

    /** Base DEF from permanent-for-run status boosts (separate from equipped armor). */
    public int getBaseDefense() {
        return bonusBaseDefense;
    }

    /** Permanent-for-run base DEF boosts granted by status rewards (separate from equipped armor). */
    public int getBonusBaseDefense() {
        return bonusBaseDefense;
    }

    public int getArmorDefenseBonus() {
        return equippedArmor != null ? effectiveArmorDefense(equippedArmor.getDefenseBonus()) : 0;
    }

    public int effectiveArmorDefense(int equipmentDefense) {
        return adventurerClass == AdventurerClass.DUELIST ? equipmentDefense / 2 : equipmentDefense;
    }

    public int getDefense() {
        return getBaseDefense() + getArmorDefenseBonus();
    }

    public int getMana() { return mana; }
    public int getMaxMana() { return maxMana + gearMana; }
    public int getWishdomPoints() { return wishdomPoints; }
    public PendingSkillEffect getPendingSkillEffect() { return pendingSkillEffect; }

    public int getPendingAttackBonus() {
        return pendingSkillEffect == null ? 0 : pendingSkillEffect.getAttackBonus();
    }

    public String getAttackDisplay() {
        int bonus = getPendingAttackBonus();
        return Integer.toString(getAttack()) + (bonus > 0 ? " (+" + bonus + ")" : "");
    }

    public int restoreMana(int amount) {
        if (!isAlive() || amount <= 0) return 0;
        int restored = Math.min(amount, getMaxMana() - mana);
        mana += restored;
        return restored;
    }

    public boolean spendMana(int amount) {
        if (!isAlive() || amount < 0 || amount > mana) return false;
        mana -= amount;
        return true;
    }

    public void addWishdomPoints(int amount) {
        if (isAlive() && amount > 0) wishdomPoints += amount;
    }

    // ---- Package-private status reward mutators (called only by core reward application) ----

    public int increaseMaxHp(int amount) {
        if (!isAlive() || amount <= 0) {
            return 0;
        }
        maxHp += amount;
        return amount;
    }

    public int increaseMaxMana(int amount) {
        if (!isAlive() || amount <= 0) {
            return 0;
        }
        maxMana += amount;
        return amount;
    }

    public int addBaseAttack(int amount) {
        if (!isAlive() || amount <= 0) {
            return 0;
        }
        bonusBaseAttack += amount;
        return amount;
    }

    public int addBaseDefense(int amount) {
        if (!isAlive() || amount <= 0) {
            return 0;
        }
        bonusBaseDefense += amount;
        return amount;
    }

    public int addExpBonusPercent(int percentagePoints) {
        if (!isAlive() || percentagePoints <= 0) {
            return 0;
        }
        int cap = rewardConfig.getMaxExpBonusPercent();
        int actual = Math.min(percentagePoints, Math.max(0, cap - expBonusPercent));
        expBonusPercent += actual;
        return actual;
    }

    public SkillRegistry getSkillRegistry() {
        return skillRegistry;
    }

    public Skill findSkillById(String id) {
        if (id == null) return null;
        Skill starter = adventurerClass.starterSkill();
        return starter != null && starter.getId().equalsIgnoreCase(id.trim()) ? starter : skillRegistry.findById(id);
    }

    /**
     * Authoritative list of skills visible in the Skill screen:
     * all learned skills (including chest-acquired skills at any level)
     * plus all offered-but-unlearned regular level-up skills.
     */
    public List<Skill> getAvailableSkills() {
        List<Skill> available = new ArrayList<>();
        for (SkillProgress progress : learnedSkills.values()) {
            available.add(progress.getSkill());
        }
        for (String id : offeredRegularSkillIds) {
            if (!learnedSkills.containsKey(id)) {
                Skill s = skillRegistry.findById(id);
                if (s != null) {
                    available.add(s);
                }
            }
        }
        return Collections.unmodifiableList(available);
    }

    /** Regular skills offered during level-ups in this run (persistent until learned; readable after chest learn). */
    public List<Skill> getOfferedRegularSkills() {
        List<Skill> offered = new ArrayList<>();
        for (String id : offeredRegularSkillIds) {
            Skill s = skillRegistry.findById(id);
            if (s != null) {
                offered.add(s);
            }
        }
        return Collections.unmodifiableList(offered);
    }

    public List<Skill> getLearnedSkills() {
        List<Skill> learned = new ArrayList<>();
        for (SkillProgress progress : learnedSkills.values()) {
            learned.add(progress.getSkill());
        }
        return Collections.unmodifiableList(learned);
    }

    public boolean hasLearnedSkill(Skill skill) {
        return skill != null && learnedSkills.containsKey(skill.getId());
    }

    public boolean hasOfferedSkill(Skill skill) {
        return skill != null && offeredRegularSkillIds.contains(skill.getId());
    }

    public boolean canSeeSkill(Skill skill) {
        return hasLearnedSkill(skill) || hasOfferedSkill(skill);
    }

    public SkillProgress getSkillProgress(Skill skill) {
        return skill == null ? null : learnedSkills.get(skill.getId());
    }

    /** Exact power in half-units for this player (learned upgraded power if learned, otherwise base * 2). */
    public int getSkillPowerHalves(Skill skill) {
        if (skill == null) {
            return 0;
        }
        SkillProgress progress = learnedSkills.get(skill.getId());
        return progress != null ? progress.getCurrentPowerHalves() : skill.getAttackBonus() * 2;
    }

    /** Effective floored integer combat bonus for this player. */
    public int getEffectiveSkillCombatPower(Skill skill) {
        if (skill == null) {
            return 0;
        }
        SkillProgress progress = learnedSkills.get(skill.getId());
        int power = progress != null ? progress.getResolvedCombatPower() : skill.getAttackBonus();
        return power + masteryPowerBonus(skill);
    }

    private int masteryPowerBonus(Skill skill) {
        if (skill instanceof TacticalSkill tactical) {
            if (tactical.getEffect() == TacticalSkill.Effect.BRACE) return getMasteryRank(Mastery.BULWARK);
            if (tactical.dealsDamage()) return getMasteryRank(Mastery.OVERCHARGE);
        }
        return 0;
    }

    public String getSkillPowerDisplay(Skill skill) {
        return SkillProgress.formatHalves(getSkillPowerHalves(skill) + 2 * masteryPowerBonus(skill));
    }

    public String getSkillDescription(Skill skill) {
        if (skill == null) {
            return "";
        }
        return skill.formatDescriptionForPowerHalves(getSkillPowerHalves(skill) + 2 * masteryPowerBonus(skill));
    }

    public boolean hasViewedSkill(Skill skill) {
        return skill != null && viewedSkillIds.contains(skill.getId());
    }

    public void markSkillViewed(Skill skill) {
        if (isAlive() && skill != null && findSkillById(skill.getId()) == skill
                && canSeeSkill(skill)) {
            viewedSkillIds.add(skill.getId());
        }
    }

    /** Regular WP unlock path: requires authoritative level-up offer, min level, unlearned, and WP. */
    public boolean learnSkill(Skill skill) {
        if (!isAlive() || skill == null || skillRegistry.findById(skill.getId()) != skill
                || skill.isChestExclusive() || !hasOfferedSkill(skill)
                || level < skill.getRequiredLevel() || hasLearnedSkill(skill)
                || wishdomPoints < skill.getWpCost()) {
            return false;
        }
        wishdomPoints -= skill.getWpCost();
        learnedSkills.put(skill.getId(),
                new SkillProgress(skill, skill.getAttackBonus() * 2, RewardRarity.NORMAL, false));
        skillLoadout.equip(skill.getId(), -1);
        return true;
    }

    /**
     * Package-private Skill Chest claim path (0 WP cost, bypasses min-level, supports
     * non-compounding duplicate +half-base upgrades in exact half-units).
     * Never mutates an already-prepared PendingSkillEffect snapshot.
     */
    public String acquireOrUpgradeSkillFromChest(Skill skill, RewardRarity rarity, int cardBasePower) {
        if (!isAlive() || skill == null || skillRegistry.findById(skill.getId()) != skill || cardBasePower <= 0) {
            return "Cannot apply skill reward.";
        }
        RewardRarity resolvedRarity = rarity != null ? rarity : RewardRarity.NORMAL;
        SkillProgress existing = learnedSkills.get(skill.getId());
        if (existing == null) {
            SkillProgress created = new SkillProgress(skill, cardBasePower * 2, resolvedRarity, true);
            learnedSkills.put(skill.getId(), created);
            skillLoadout.equip(skill.getId(), -1);
            return "Learned [" + resolvedRarity.getLabel() + "] " + skill.getName()
                    + " (+" + created.getFormattedPower() + " " + skill.getPowerLabel() + ", 0 WP, " + getSkillManaCost(skill) + " Mana to use)."
                    + (isSkillEquipped(skill) ? "" : " Slots full: select it in Skills and press a slot number.");
        }
        int beforeHalves = existing.getCurrentPowerHalves();
        existing.applyDuplicateHalfBase(cardBasePower, resolvedRarity);
        return "Upgraded " + skill.getName()
                + " (+" + SkillProgress.formatHalves(beforeHalves)
                + " -> +" + existing.getFormattedPower()
                + " " + skill.getPowerLabel() + ", Rank " + existing.getRank() + ").";
    }

    /** Casts any learned skill (even if acquired from a chest below its regular min-level). */
    public boolean activateSkill(Skill skill) {
        if (!isAlive() || skill == null || skillRegistry.findById(skill.getId()) != skill
                || !hasLearnedSkill(skill) || !isSkillEquipped(skill)
                || skill instanceof TacticalSkill || pendingSkillEffect != null || mana < getSkillManaCost(skill)) {
            return false;
        }
        int combatPower = learnedSkills.get(skill.getId()).getResolvedCombatPower();
        PendingSkillEffect effect = skill.createEffect(combatPower);
        if (!spendMana(getSkillManaCost(skill))) {
            return false;
        }
        pendingSkillEffect = effect;
        return true;
    }

    public int getSkillManaCost(Skill skill) {
        int adjustment = equippedArmor != null ? equippedArmor.getManaCostModifier() : 0;
        if (equippedWeapon != null && equippedWeapon.getTrait() == WeaponTrait.FOCUS) adjustment -= 2;
        boolean damaging = skill instanceof TacticalSkill tactical && tactical.dealsDamage();
        if (damaging) adjustment -= getMasteryRank(Mastery.CHANNELING);
        int cost = Math.max(1, skill.getManaCost() + adjustment);
        return damaging && adventurerClass == AdventurerClass.VANGUARD ? cost + 2 : cost;
    }

    private void rollRegularSkillOffersForCurrentLevel(int count) {
        if (count <= 0 || !isAlive()) {
            return;
        }
        List<Skill> candidates = new ArrayList<>();
        for (Skill skill : skillRegistry.getRegularSkills()) {
            if (!skill.isChestExclusive()
                    && level >= skill.getRequiredLevel()
                    && !hasLearnedSkill(skill)
                    && !offeredRegularSkillIds.contains(skill.getId())) {
                candidates.add(skill);
            }
        }
        for (int i = 0; i < count && !candidates.isEmpty(); i++) {
            Skill picked = candidates.remove(regularSkillOfferRng.nextInt(candidates.size()));
            offeredRegularSkillIds.add(picked.getId());
        }
    }

    /** Only Game.resolveCombat calls this, after checking that a living enemy is attacked. */
    public int consumePendingAttackBonus() {
        int bonus = getPendingAttackBonus();
        pendingSkillEffect = null;
        return bonus;
    }

    public Weapon getEquippedWeapon() {
        return equippedWeapon;
    }

    public Armor getEquippedArmor() {
        return equippedArmor;
    }

    public boolean isAlive() {
        return hp > 0;
    }

    public List<Item> getInventory() {
        return Collections.unmodifiableList(inventory);
    }

    public int freeAmmunitionSlots() {
        var category = InventoryPolicy.Category.AMMUNITION;
        return Math.max(0, getInventoryCapacity(category) - InventoryPolicy.usedSlots(this, category));
    }

    public boolean addItem(Item item) {
        if (item instanceof Ammunition ammo && ammo.quantity() > 1) {
            if (!canAddItem(ammo)) return false;
            for (int i = 0; i < ammo.quantity(); i++) inventory.add(new Ammunition(ammo.family(), ammo.effect()));
            return true;
        }
        if (!canAddItem(item)) return false;
        inventory.add(item);
        return true;
    }

    public boolean removeItem(Item item) {
        return !isEquipped(item) && inventory.remove(item);
    }

    public boolean equipWeapon(Weapon weapon) {
        if (weapon != null && !inventory.contains(weapon) && !addItem(weapon)) return false;
        this.equippedWeapon = weapon;
        return true;
    }

    public boolean equipArmor(Armor armor) {
        if (armor != null && !inventory.contains(armor) && !addItem(armor)) return false;
        this.equippedArmor = armor;
        return true;
    }

    public int takeDamage(int rawDamage) {
        if (!isAlive() || rawDamage <= 0) {
            return 0;
        }
        int actual = Math.min(rawDamage, hp);
        hp = Math.max(0, hp - actual);
        if (!isAlive()) pendingSkillEffect = null;
        return actual;
    }

    public int heal(int amount) {
        if (!isAlive() || amount <= 0 || hp >= getMaxHp()) {
            return 0;
        }
        int actual = Math.min(amount, getMaxHp() - hp);
        hp = Math.min(getMaxHp(), hp + actual);
        return actual;
    }

    /**
     * Grants base EXP with additive EXP bonus multiplier and fractional carry,
     * then performs small automatic per-level growth according to {@link RewardConfig}.
     * With provisional Phase 1 defaults: Max HP +1, Max Mana +1, WP +1, ATK +0,
     * and current HP/Mana are not refilled automatically.
     */
    public int gainExp(int baseAmount) {
        if (baseAmount <= 0 || !isAlive()) {
            lastEffectiveExpGained = 0;
            return 0;
        }
        long totalHundredths = (long) baseAmount * (100L + expBonusPercent) + expFractionHundredths;
        int effectiveWholeExp = (int) (totalHundredths / 100L);
        expFractionHundredths = (int) (totalHundredths % 100L);
        lastEffectiveExpGained = effectiveWholeExp;

        exp += effectiveWholeExp;
        int levelsGained = 0;
        while (exp >= getExpThreshold()) {
            exp -= getExpThreshold();
            level++;
            maxHp += rewardConfig.getAutoLevelMaxHpBonus();
            if (rewardConfig.getAutoLevelHpRefill() > 0) {
                heal(rewardConfig.getAutoLevelHpRefill());
            }
            maxMana += rewardConfig.getAutoLevelMaxManaBonus();
            if (rewardConfig.getAutoLevelManaRefill() > 0) {
                restoreMana(rewardConfig.getAutoLevelManaRefill());
            }
            addWishdomPoints(rewardConfig.getAutoLevelWpBonus());
            rollRegularSkillOffersForCurrentLevel(rewardConfig.getRegularSkillOffersPerLevel());
            levelsGained++;
        }
        return levelsGained;
    }

    public KeyItem findKey(String keyType) {
        if (keyType == null) {
            return null;
        }
        for (Item item : inventory) {
            if (item instanceof KeyItem) {
                KeyItem key = (KeyItem) item;
                if (keyType.equalsIgnoreCase(key.getKeyType())) {
                    return key;
                }
            }
        }
        return null;
    }

    public KeyItem consumeKey(String keyType) {
        KeyItem key = findKey(keyType);
        if (key != null) {
            inventory.remove(key);
        }
        return key;
    }

    public int countKeys(String keyType) {
        int count = 0;
        for (Item item : inventory) {
            if (item instanceof KeyItem) {
                KeyItem key = (KeyItem) item;
                if (keyType.equalsIgnoreCase(key.getKeyType())) {
                    count++;
                }
            }
        }
        return count;
    }
}

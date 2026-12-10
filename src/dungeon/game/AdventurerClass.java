package dungeon.game;

import dungeon.item.EquipmentCatalog;
import dungeon.item.Item;
import dungeon.item.ItemDefinition;
import dungeon.item.ManaPotion;
import dungeon.reward.RewardRarity;
import dungeon.skill.Skill;
import dungeon.skill.SkillCatalog;

import java.util.List;
import java.util.function.Supplier;

public enum AdventurerClass {
    VANGUARD("Vanguard", 24, 8, 2, EquipmentCatalog.IRON_SWORD, EquipmentCatalog.LEATHER_ARMOR, null,
            SkillCatalog.BRACE, "Brace into a hit, then strike back.",
            "Damaging spells cost 2 extra Mana after gear discounts.", Mastery.BULWARK, Mastery.RIPOSTE),
    DUELIST("Duelist", 18, 9, 3, EquipmentCatalog.SPEAR, null,
            () -> EquipmentCatalog.DAGGER.createItem(RewardRarity.NORMAL), null,
            "Step Back [S], then hit next turn for +2 damage.",
            "Armor grants half its listed DEF, rounded down.", Mastery.KNIFEPLAY, Mastery.SPEARWORK),
    ARCANIST("Arcanist", 16, 14, 2, EquipmentCatalog.STAFF, null,
            () -> new ManaPotion(RewardRarity.NORMAL), SkillCatalog.ARCANE_SPARK,
            "Cast Arcane Spark from up to 3 tiles away.",
            "Basic attacks never restore Mana.", Mastery.OVERCHARGE, Mastery.CHANNELING),
    WANDERER("Wanderer", 20, 10, 2, null, null, null, null, "", "");

    public static final List<AdventurerClass> PLAYABLE = List.of(VANGUARD, DUELIST, ARCANIST);

    private final String title;
    private final int hp;
    private final int mana;
    private final int attack;
    private final ItemDefinition weapon;
    private final ItemDefinition armor;
    private final Supplier<Item> spare;
    private final Skill starterSkill;
    private final String strength;
    private final String drawback;
    private final List<Mastery> masteries;

    AdventurerClass(String title, int hp, int mana, int attack, ItemDefinition weapon, ItemDefinition armor,
                    Supplier<Item> spare, Skill starterSkill, String strength, String drawback, Mastery... masteries) {
        this.title = title;
        this.hp = hp;
        this.mana = mana;
        this.attack = attack;
        this.weapon = weapon;
        this.armor = armor;
        this.spare = spare;
        this.starterSkill = starterSkill;
        this.strength = strength;
        this.drawback = drawback;
        this.masteries = List.of(masteries);
    }

    public String title() { return title; }
    public int hp() { return hp; }
    public int mana() { return mana; }
    public int attack() { return attack; }
    public ItemDefinition weapon() { return weapon; }
    public ItemDefinition armor() { return armor; }
    public Item createSpare() { return spare == null ? null : spare.get(); }
    public Skill starterSkill() { return starterSkill; }
    public String strength() { return strength; }
    public String drawback() { return drawback; }
    public List<Mastery> masteries() { return masteries; }

    public boolean offersMasteryAt(int level) {
        return !masteries.isEmpty() && (level == 3 || level == 6 || level == 9);
    }
}

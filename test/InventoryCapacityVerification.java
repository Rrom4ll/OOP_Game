package dungeon;

import dungeon.reward.RewardTestAccess;
import dungeon.game.PlayerTestAccess;
import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyAiConfig;
import dungeon.enemy.GuardBehavior;
import dungeon.game.Game;
import dungeon.game.GameMode;
import dungeon.game.InventoryPolicy;
import dungeon.game.Player;
import dungeon.item.Armor;
import dungeon.item.EquipmentCatalog;
import dungeon.item.Item;
import dungeon.item.KeyItem;
import dungeon.item.ManaPotion;
import dungeon.item.Potion;
import dungeon.item.Weapon;
import dungeon.review.ReviewScenarios;
import dungeon.reward.CapacityRewardDefinition;
import dungeon.reward.RewardCard;
import dungeon.reward.RewardCatalog;
import dungeon.reward.RewardConfig;
import dungeon.reward.RewardOffer;
import dungeon.reward.RewardQualityTier;
import dungeon.reward.RewardRarity;
import dungeon.reward.RewardSource;
import dungeon.skill.SkillCatalog;
import dungeon.world.Chest;
import dungeon.world.ChestType;
import dungeon.world.CurseCostType;
import dungeon.world.CurseSpec;
import dungeon.world.Direction;
import dungeon.world.DungeonMap;

import java.util.*;

/** Capacity, identity, transaction boundaries and paid turns, using the authoritative engine. */
public final class InventoryCapacityVerification {
    private static int checks;
    private static void check(boolean ok,String msg) { checks++;if(!ok)throw new AssertionError(msg); }
    public static void main(String[] args) throws Exception {
        limits(); floor(); chest(false); chest(true); discard(); growth(); dismiss();
        Game oneSlot = ReviewScenarios.createScenario(ReviewScenarios.WARDEN_ARENA);
        oneSlot.getPlayer().acquireOrUpgradeSkillFromChest(SkillCatalog.FIRE_BOLT, RewardRarity.NORMAL, 7);
        dungeon.swing.SkillInventoryUiVerification.verify(oneSlot);
        Game preview=chamber(false,false);
        preview.enqueueScenarioRewardOffer(new RewardOffer(RewardSource.STATUS_CHEST,0,"CAPACITY CARDS",List.of(
                new CapacityRewardDefinition(InventoryPolicy.Category.WEAPON).createCard(RewardRarity.NORMAL,RewardConfig.DEFAULT),
                new CapacityRewardDefinition(InventoryPolicy.Category.ARMOR).createCard(RewardRarity.RARE,RewardConfig.DEFAULT),
                new CapacityRewardDefinition(null).createCard(RewardRarity.LEGENDARY,RewardConfig.DEFAULT))));
        for(int i=1;i<=3;i++)preview.handleCommand("REVEAL "+i);
        dungeon.swing.SkillInventoryUiVerification.previewCapacity(preview);
        System.out.println("InventoryCapacityVerification: "+checks+" core checks passed, plus skill/inventory UI verification.");
    }
    private static void fillGear(Player p) {
        for(int i=0;i<3;i++) {
            check(p.addItem(EquipmentCatalog.IRON_SWORD.createItem(RewardRarity.NORMAL)),"Fill weapon reserve");
            check(p.addItem(EquipmentCatalog.LEATHER_ARMOR.createItem(RewardRarity.NORMAL)),"Fill armor reserve");
        }
    }
    private static void limits() {
        Player p=new Player(1,1,Direction.NORTH);
        check(p.getInventoryCapacity(InventoryPolicy.Category.WEAPON)==3 && p.getInventoryCapacity(InventoryPolicy.Category.ARMOR)==3
                && p.getInventoryCapacity(InventoryPolicy.Category.CONSUMABLE)==5,"Initial 3/3/5");
        fillGear(p);Item refused=EquipmentCatalog.AXE.createItem(RewardRarity.LEGENDARY);
        List<Item> before=List.copyOf(p.getInventory());check(!p.addItem(refused)&&p.getInventory().equals(before),"Full reserve refuses without loss");
        Weapon equipped = (Weapon) p.getInventory().get(0);
        Armor armor = (Armor) p.getInventory().get(1);
        check(p.equipWeapon(equipped) && p.equipArmor(armor), "Can equip owned items at capacity");
        check(InventoryPolicy.usedSlots(p, InventoryPolicy.Category.WEAPON) == 3
                && InventoryPolicy.usedSlots(p, InventoryPolicy.Category.ARMOR) == 3, "Equipped gear counts");
        check(!p.addItem(refused) && p.equipWeapon(null), "Equipping frees no slot and unequipping needs none");
        check(p.equipWeapon(equipped) && !p.removeItem(equipped)
                && !p.replaceItem(equipped, refused), "Equipped gear is protected from discard and replacement");
        for (int i = 0; i < 20; i++) check(p.addItem(new KeyItem("Copper Key", 'k', "copper", "Door")), "Keys are exempt");
        check(InventoryPolicy.usedSlots(p, InventoryPolicy.Category.KEY) == 20, "Each key is shown individually");
        for (int i = 0; i < 5; i++) check(p.addItem(new Potion("Healing Potion", '!', 10)), "Each potion occupies one slot");
        check(InventoryPolicy.usedSlots(p, InventoryPolicy.Category.CONSUMABLE) == 5, "Five identical potions fill five slots");
        var rows = InventoryPolicy.rows(p).stream().filter(r -> r.category() == InventoryPolicy.Category.CONSUMABLE).toList();
        check(rows.size() == 5, "Each potion has its own row");
        check(!p.addItem(new Potion("Healing Potion", '!', 10)), "Sixth identical potion is refused");
        Item incoming = new ManaPotion("Mana Potion", '?', 8);
        check(p.replaceItem(rows.getFirst().item(), incoming), "Replace exactly one potion");
        check(p.getInventory().stream().filter(Potion.class::isInstance).count() == 4
                && InventoryPolicy.usedSlots(p, InventoryPolicy.Category.CONSUMABLE) == 5, "Replacement preserves four other potions");
        p.takeDamage(10);
        rows.get(1).item().useFromInventory(p);
        check(InventoryPolicy.usedSlots(p, InventoryPolicy.Category.CONSUMABLE) == 4, "Drinking a potion frees one slot");
        Item same= p.getInventory().get(0);check(!p.addItem(same),"Cannot duplicate the same object identity");
    }
    private static Game chamber(boolean chest,boolean enemy) {
        String[] rows={"#########","#.......#","#.......#","#.......#","#.......#","#.......#","#########"};
        Item[][] items=new Item[7][9];if(!chest)items[3][3]=EquipmentCatalog.AXE.createItem(RewardRarity.RARE);
        DungeonMap map=DungeonMap.createScenarioMap(rows,3,4,Direction.NORTH,7,1,items,List.of(),
                enemy?List.of(new Enemy("capacity_guard",3,5,"Guard",12,3,5,1,GuardBehavior.INSTANCE)):List.of(),
                chest?List.of(new Chest("capacity_chest",3,3,ChestType.EQUIPMENT)):List.of());
        return Game.createTestScenario(3001,map,3,4,Direction.NORTH,RewardConfig.DEFAULT,SkillCatalog.DEFAULT_REGISTRY,EnemyAiConfig.DEFAULT);
    }
    private static void floor() {
        Game g=chamber(false,false);Player p=g.getPlayer();fillGear(p);
        Item incoming=g.getMap().getFloorItemAt(3,3);List<Item> original=List.copyOf(p.getInventory());
        g.handleCommand("W");check(g.getWorldTurn()==1&&g.getInventoryDecision()!=null,"Full pickup keeps paid movement");
        check(p.getInventory().equals(original)&&g.getMap().getFloorItemAt(3,3)==incoming,"Prompt does not remove either item");
        g.handleCommand("DECLINE");check(g.getInventoryDecision()==null&&g.getMap().getFloorItemAt(3,3)==incoming,"Decline leaves world item available");
        g.handleCommand("TAKE");check(g.getWorldTurn()==1&&g.getInventoryDecision()!=null,"Opening same-cell pickup choice is free");
        g.handleCommand("REPLACE 2");check(g.getInventoryDecision()!=null&&p.getInventory().equals(original),"Cannot replace wrong category");
        g.handleCommand("REPLACE 1");check(g.getWorldTurn()==2&&p.getInventory().contains(incoming),"Same-cell acceptance pays exactly one turn");
        check(g.getMap().getFloorItemAt(3,3)==null&&p.getInventory().size()==6,"World transfer commits once");
        g.handleCommand("REPLACE 1");check(p.getInventory().size()==6&&g.getWorldTurn()==2,"Repeated confirmation cannot duplicate");
        Game paid=chamber(false,false);fillGear(paid.getPlayer());paid.handleCommand("W");paid.handleCommand("REPLACE 1");
        check(paid.getWorldTurn()==1,"Finishing original movement pickup charges no second turn");
    }
    private static void chest(boolean decline) {
        Game g=chamber(true,true);Player p=g.getPlayer();fillGear(p);List<Item> original=List.copyOf(p.getInventory());
        g.handleCommand("W");check(g.getWorldTurn()==1&&g.isPendingDeferredChestEnemyPhase(),"Chest charges once then defers enemies");
        RewardOffer offer=g.getActiveRewardOffer();for(int i=1;i<=3;i++)g.handleCommand("REVEAL "+i);
        g.handleCommand("SELECT 1");g.handleCommand("CONFIRM");
        check(g.getInventoryDecision()!=null&&!offer.isClaimed()&&p.getInventory().equals(original),"Full reward stays unclaimed and unchanged");
        int index=InventoryPolicy.replacementRows(p,g.getInventoryDecision().item()).get(0).inventoryIndex();
        g.handleCommand(decline?"DECLINE":"REPLACE "+(index+1));
        check(g.getInventoryDecision()==null&&offer.isClaimed()!=decline&&g.getActiveRewardOffer()==null,"Accept claims; decline preserves the offer");
        check(decline?g.getMap().getChestAt(3,3)!=null:g.getMap().getChestAt(3,3)==null,"Only a collected chest disappears");
        check(g.getWorldTurn()==1&&!g.isPendingDeferredChestEnemyPhase(),"Deferred turn is not charged again");
        check(g.getLastTurnEvents().size()==1,"One deferred enemy action after replacement or decline");
        check(decline?p.getInventory().equals(original):!p.getInventory().equals(original),"Only acceptance exchanges equipment");
        g.handleCommand("DECLINE");check(g.getWorldTurn()==1&&p.getInventory().size()==6,"Resolved chest cannot be claimed again");
    }
    private static void discard() {
        Game g=chamber(false,false);Player p=g.getPlayer();fillGear(p);
        g.handleCommand("I");g.handleCommand("DROP 1");check(g.getInventoryDecision()!=null&&p.getInventory().size()==6&&g.getWorldTurn()==0,"Discard needs confirmation");
        g.handleCommand("DECLINE");check(p.getInventory().size()==6,"Cancel preserves original item");
        g.handleCommand("DROP 1");g.handleCommand("CONFIRM");check(p.getInventory().size()==5&&g.getWorldTurn()==1,"Confirmed permanent discard costs one turn");
        g.handleCommand("CONFIRM");check(g.getWorldTurn()==1&&p.getInventory().size()==5,"Repeat confirm does nothing");
        p.addItem(new KeyItem("Key",'k',"copper","Door"));g.handleCommand("DROP 6");check(g.getInventoryDecision()==null&&p.findKey("copper")!=null,"Quest key cannot be discarded");
    }
    private static void growth() {
        Game g=new Game(777);Player p=g.getPlayer();
        var weapon=new CapacityRewardDefinition(InventoryPolicy.Category.WEAPON);
        for(int i=0;i<100;i++)RewardTestAccess.apply(weapon.createCard(RewardRarity.NORMAL,RewardConfig.DEFAULT), p);
        check(p.getInventoryCapacity(InventoryPolicy.Category.WEAPON)==103,"No gameplay upgrade ceiling");
        var all=new CapacityRewardDefinition(null);
        check(!all.supportsRarity(RewardRarity.NORMAL)&&all.supportsRarity(RewardRarity.RARE),"All-capacity is rarer without rarity rerolls");
        int mana=p.getMana(),hp=p.getHp(),turn=g.getWorldTurn();
        RewardCard allCard = all.createCard(RewardRarity.RARE,RewardConfig.DEFAULT);
        check(allCard.getHeadlineDelta().equals("+2 Slots Each")
                && allCard.getDescription().contains("weapons, armor, and consumables"),
                "All-capacity card spells out the number and the affected bags");
        check(!allCard.preview(p).formatTransition().contains("/") && !RewardTestAccess.apply(allCard, p).contains("/"),
                "Capacity preview and claim avoid unlabeled slash-separated values");
        check(p.getInventoryCapacity(InventoryPolicy.Category.WEAPON)==105&&p.getInventoryCapacity(InventoryPolicy.Category.ARMOR)==5
                &&p.getInventoryCapacity(InventoryPolicy.Category.CONSUMABLE)==7,"All capacity increases each storage category");
        check(p.getMana()==mana&&p.getHp()==hp&&g.getWorldTurn()==turn,"Growth does not refill resources or pay a turn");
        for(int floor=1;floor<4;floor++) {
            DungeonMap map=g.getMap();Direction direction=Direction.NORTH;
            for(Direction d:Direction.values())if(!map.isWall(map.getStairsX()-d.getDx(),map.getStairsY()-d.getDy())
                    &&map.getChestAt(map.getStairsX()-d.getDx(),map.getStairsY()-d.getDy())==null){direction=d;break;}
            PlayerTestAccess.relocate(p, map.getStairsX()-direction.getDx(),map.getStairsY()-direction.getDy(),direction);g.handleCommand("W");
            check(p.getInventoryCapacity(InventoryPolicy.Category.WEAPON)==105,"Capacity persists between floors");
        }
        p.takeDamage(p.getHp());g.handleCommand("A");g.handleCommand("R");
        check(g.getPlayer()!=p&&g.getPlayer().getInventoryCapacity(InventoryPolicy.Category.WEAPON)==3
                &&g.getPlayer().getInventoryCapacity(InventoryPolicy.Category.ARMOR)==3&&g.getPlayer().getInventoryCapacity(InventoryPolicy.Category.CONSUMABLE)==5,"Death resets capacity to 3/3/5");
        check(RewardCatalog.getStatusDefinitions().stream().filter(d->d instanceof CapacityRewardDefinition).count()==4,"Four capacity cards in Status pool");
    }
    private static void dismiss() {
        Game g=chamber(true,false);Player p=g.getPlayer();p.poison(3);
        g.handleCommand("W");RewardOffer offer=g.getActiveRewardOffer();Chest chest=g.getMap().getChestAt(3,3);
        g.handleCommand("REVEAL 1");RewardCard first=offer.getRevealedCard(0);g.handleCommand("DISMISS");
        check(g.getMode()==GameMode.EXPLORE&&chest.isOpening()&&!offer.isClaimed(),"Esc keeps chest offer available");
        check(g.getWorldTurn()==1&&p.getPoisonTurns()==2,"Close completes exactly the already-paid chest turn");
        int hp=p.getHp();p.gainExp(1000);g.handleCommand("W");
        check(g.getActiveRewardOffer()==offer&&offer.getRevealedCard(0)==first&&g.getWorldTurn()==1,"Reopen retains exact cards/reveal state at a later level without a turn");
        g.handleCommand("DISMISS");check(p.getHp()==hp&&p.getPoisonTurns()==2,"Repeated inspection does not tick poison");
        g.handleCommand("W");for(int i=1;i<=3;i++)g.handleCommand("REVEAL "+i);g.handleCommand("SELECT 1");g.handleCommand("CONFIRM");
        check(chest.isClaimed()&&g.getMap().getChestAt(3,3)==null&&g.getMap().getChests().isEmpty(),"Collected chest removed from the live map");
        check(g.getWorldTurn()==2&&p.getPoisonTurns()==1,"Collecting a previously left chest pays one turn");
        g.handleCommand("W");check(p.getX()==3&&p.getY()==3,"Player walks through collected chest tile");
        Game level=chamber(false,false);level.grantExp(10);RewardOffer skipped=level.getActiveRewardOffer();
        check(skipped!=null,"Level offer created");int inventory=level.getPlayer().getInventory().size();int turn=level.getWorldTurn();
        level.handleCommand("DISMISS");check(level.getMode()==GameMode.EXPLORE&&!level.hasPendingRewards()&&skipped.isClaimed()&&skipped.getClaimedIndex()==-1,"Esc permanently skips current level reward even before reveal");
        check(level.getWorldTurn()==turn&&level.getPlayer().getInventory().size()==inventory,"Skipping grants no reward and pays no turn");
        Game fatal=chamber(true,false);fatal.handleCommand("W");fatal.handleCommand("DISMISS");fatal.handleCommand("W");
        for(int i=1;i<=3;i++)fatal.handleCommand("REVEAL "+i);fatal.handleCommand("SELECT 1");
        fatal.getPlayer().takeDamage(19);fatal.getPlayer().poison(1);fatal.grantExp(10);fatal.handleCommand("CONFIRM");
        check(!fatal.getPlayer().isAlive()&&fatal.getMode()==GameMode.GAME_OVER&&!fatal.hasPendingRewards(),"Fatal collection turn clears queued level rewards and preserves game-over priority");
        String[] rows={"#########","#.......#","#.......#","#.......#","#.......#","#.......#","#########"};
        Chest cursed=Chest.createCursed("esc_curse",3,3,ChestType.EQUIPMENT,new CurseSpec(CurseCostType.HP,4,RewardQualityTier.IMPROVED));
        DungeonMap map=DungeonMap.createScenarioMap(rows,3,4,Direction.NORTH,7,1,null,List.of(),List.of(),List.of(cursed));
        Game cg=Game.createTestScenario(33,map,3,4,Direction.NORTH,RewardConfig.DEFAULT,SkillCatalog.DEFAULT_REGISTRY,EnemyAiConfig.DEFAULT);
        cg.handleCommand("W");cg.handleCommand("CONFIRM");int paidHp=cg.getPlayer().getHp();RewardOffer stored=cg.getActiveRewardOffer();
        cg.handleCommand("DISMISS");cg.handleCommand("W");
        check(cg.getPlayer().getHp()==paidHp&&cg.getActiveRewardOffer()==stored&&cg.getMode()==GameMode.REWARD,"Cursed chest reopens without a second curse payment");
    }
}

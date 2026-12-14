package dungeon.game;

import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyTurnEvent;
import dungeon.item.*;
import dungeon.review.ReviewScenarios;
import dungeon.reward.*;
import dungeon.swing.GameController;
import dungeon.swing.OverlayMode;
import dungeon.swing.render.OverlayRenderer;
import dungeon.trade.Merchant;
import dungeon.world.Direction;
import dungeon.world.DungeonMap;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

import static dungeon.item.Accessory.Kind.*;
import static dungeon.item.EquipmentSlot.*;
import static dungeon.reward.RewardRarity.*;

public final class AccessoryVerification {
    private static int checks;
    private static final Consumer<String> SILENT = msg -> {};

    public static void main(String[] args) {
        inventory();
        rolls();
        normalRuns();
        effects();
        workshops();
        System.out.println("AccessoryVerification: " + checks + " checks passed.");
    }

    private static void check(boolean value, String context) {
        checks++;
        if (!value) throw new AssertionError(context);
    }

    private static Player player() { return new Player(3,4,Direction.EAST); }

    private static Accessory put(Player p, Accessory.Kind k) {
        var a = new Accessory(k,NORMAL);
        check(p.addItem(a), "add " + k);
        p.wear(k.slot,a);
        return a;
    }

    private static void inventory() {
        Player p = player();
        int baseHp = p.getHp(), mana = p.getMana();
        Accessory ring = put(p,EMBER);
        check(p.getMaxMana() == mana+1 && p.getMana() == mana, "equipping never refills");
        p.restoreMana(2);
        Accessory second = put(p,BRIAR);
        check(p.getMaxHp() == baseHp+1 && p.getMana() == mana, "replace and clamp");
        check(!p.removeItem(second) && !Merchant.canSell(p,second) && Merchant.canSell(p,ring), "protect worn");
        var copy = new Accessory(BRIAR,NORMAL);
        p.addItem(copy);
        p.heal(10);
        check(!ring.preview(p).warning().isEmpty() && p.getHp()==baseHp+1, "preview warns without mutating");
        check(p.fuseItems(ring,second) == null && p.fuseItems(second,second) == null, "reject non pair");
        var result = (Accessory)p.fuseItems(copy,second);
        check(p.accessory(RING)==result && result.getRarity()==RARE && result.power()==4, "fusion preserves worn copy");
        check(!p.getInventory().contains(second) && !p.getInventory().contains(copy), "consume exactly two");
        put(p,PRISM);
        put(p,ANCHOR);
        put(p,VOW);
        put(p,SLIP);
        check(InventoryPolicy.usedSlots(p,InventoryPolicy.Category.ACCESSORY)==6, "include worn");
        var spare = new Accessory(ASH,EPIC);
        check(!p.canAddItem(spare) && !p.replaceItem(result,spare), "no overflow");
        var shop = new Merchant(1,1,List.of(spare));
        p.addGold(100);
        int balance = p.getGold();
        shop.buy(p,0);
        check(!shop.isSold(0) && p.getGold()==balance, "atomic full bag");
        shop.sell(p,p.getInventory().indexOf(ring));
        shop.buy(p,0);
        check(shop.isSold(0) && p.getInventory().contains(spare), "sell and buy");
        for (var kind : Accessory.Kind.values()) {
            int price = 0;
            for (var rarity : RewardRarity.values()) {
                var card = new EquipmentRewardCard(EquipmentCatalog.findById(kind.id()), rarity, 99);
                var a = (Accessory)card.createItem();
                check(a.power() == card.getMagnitude() && a.effect().equals(card.getDescriptionForPlayer(p)), "preview " + kind);
                check(Merchant.buyPrice(a)>price, "rarity price");
                price = Merchant.buyPrice(a);
            }
        }
    }

    private static void rolls() {
        var generator = new RewardGenerator();
        var p = player();
        var found = EnumSet.noneOf(Accessory.Kind.class);
        for (var quality : RewardQualityTier.values()) {
            int offered = 0;
            for (int seed=1; seed<=1000; seed++) {
                var offer = generator.generateOffer(RewardSource.EQUIPMENT_CHEST,0,p,new Random(seed),quality,RiskRewardConfig.DEFAULT);
                var repeat = generator.generateOffer(RewardSource.EQUIPMENT_CHEST,0,p,new Random(seed),quality,RiskRewardConfig.DEFAULT);
                int count = 0;
                for (int i=0;i<3;i++) {
                    offer.revealCard(i);
                    repeat.revealCard(i);
                    var card = (EquipmentRewardCard)offer.getRevealedCard(i);
                    var other = repeat.getRevealedCard(i);
                    check(card.getDefinitionId().equals(other.getDefinitionId()) && card.getRarity()==other.getRarity(),"replay");
                    if (card.createItem() instanceof Accessory a) {
                        found.add(a.kind());
                        count++;
                    }
                }
                check(count <= 1, "two guaranteed base options");
                offered += count;
            }
            System.out.println(quality + " accessory offers " + offered + "/1000");
            check(Math.abs(offered-(quality.isImproved()?750:500)) < 60,"frequency");
        }
        check(found.size()==12, "all kinds in regular pool");
    }

    private static void normalRuns() {
        // Stage the starting tile beside a normal chest. The map, chest, offer and turn logic are real.
        String expected = null;
        for (var hero : AdventurerClass.PLAYABLE) {
            boolean tested = false;
            for (int seed=1; seed<=80 && !tested; seed++) {
                var run = Game.createClassRun(seed,true,hero);
                var p = run.getPlayer();
                check(p.isInventoryLimited() && p.getInventory().stream().noneMatch(Accessory.class::isInstance), "fresh run");
                for (var chest : run.getMap().getChests()) {
                    if (chest.isCursed() || chest.isEliteGuarded()) continue;
                    int x = chest.getX()-p.getDirection().getDx(), y = chest.getY()-p.getDirection().getDy();
                    if (run.getMap().isSolidForRay(x,y) || run.getMap().getLivingEnemyAt(x,y)!=null) continue;
                    p.setPosition(x,y);
                    run.handleCommand("OPEN");
                    var offer = run.getActiveRewardOffer();
                    if (offer==null) continue;
                    for(int i=0;i<3;i++) run.handleCommand("REVEAL "+(i+1));
                    for(int i=0;i<3;i++) {
                        if (!(offer.getRevealedCard(i) instanceof EquipmentRewardCard gear)
                                || gear.getItemDefinition().accessory()==null) continue;
                        String identity = seed+"/"+chest.getId()+"/"+gear.getDefinitionId()+"/"+gear.getRarity();
                        if (expected==null) expected=identity;
                        check(identity.equals(expected), "class-independent gear rolls");
                        run.handleCommand("DISMISS");
                        run.handleCommand("OPEN");
                        check(offer==run.getActiveRewardOffer(),"reopening keeps accessory roll");
                        run.handleCommand("SELECT "+(i+1));
                        run.handleCommand("CONFIRM");
                        Item item = p.getInventory().getLast();
                        check(item instanceof Accessory && !p.isEquipped(item) && chest.isClaimed(),"claim into bag");
                        run.handleCommand("I");
                        run.handleCommand(Integer.toString(p.getInventory().size()));
                        check(p.isEquipped(item),"equip in normal run");
                        tested = true;
                        break;
                    }
                    break;
                }
            }
            check(tested, "normal equipment chest for "+hero);
        }
        System.out.println("Shared normal chest across all classes " + expected);
    }

    private static void effects() {
        DungeonMap map = ReviewScenarios.createScenario("gear-gallery").getMap();
        Enemy e = map.getEnemies().getFirst(), neighbor = map.getEnemies().get(1);
        Player p = player();
        put(p,EMBER);
        put(p,CINDER);
        var fx = p.effects;
        var fixed = new Random(0) { @Override public int nextInt(int bound) { return 0; } };
        check(fx.direct(e,1,null,0,true,SILENT)==0,"first hit");
        fx.afterHit(e,map,1,fixed,SILENT);
        check(e.burnLeft(1)==2 && e.ammoStatusDamage(1)==0,"burn begins next turn");
        e.burn(2,2);
        check(e.ammoStatusDamage(2)==1 && e.burnLeft(2)==2,"refresh retains due tick");
        check(fx.direct(e,2,null,0,true,SILENT)==3 && e.burnLeft(2)==0,"consume burn");
        check(fx.direct(neighbor,2,null,0,true,SILENT)==0 && !fx.firstHit(2),"one target per action");
        check(fx.direct(e,3,null,0,true,SILENT)==1 && fx.direct(neighbor,4,null,0,true,SILENT)==0,"same enemy");
        put(p,BRIAR);
        for (int i=1;i<=3;i++) fx.afterHit(e,map,i,fixed,SILENT);
        check(e.poisonLeft(3)==3 && e.statusSuffix(3).contains("Poison 3"),"poison counter");
        put(p,ASH);
        fx.defeated(e,4);
        fx.spread(map,4,other->{},SILENT);
        check(neighbor.poisonLeft(4)==2, "transfer unspent ticks");
        fx.defeated(e,6);
        fx.spread(map,6,other->{},SILENT);
        check(neighbor.getHp()==neighbor.getMaxHp()-1,"no expired poison transfer");
        p = player();
        fx = p.effects;
        put(p,PRISM);
        put(p,ECHO);
        p.spendMana(5);
        int before = p.getMana();
        fx.direct(e,1,"a",1,false,SILENT);
        check(fx.direct(e,2,"b",3,false,SILENT)==2 && fx.direct(e,3,"b",4,false,SILENT)==0, "alternate with cost increase");
        check(p.getMana()==before+2,"third spell");
        put(p,ROOT);
        fx.moving(map,4);
        fx.moving(map,5);
        fx.afterHit(e,map,6,fixed,SILENT);
        check(e.isRooted(6) && !e.isRooted(7),"root duration");
        p = player();
        fx = p.effects;
        put(p,BELL);
        put(p,OATH);
        put(p,ANCHOR);
        put(p,VOW);
        p.takeDamage(p.getHp()-3);
        fx.startPhase(1);
        check(fx.incoming(4,true)==4,"prime anchor");
        fx.observe(new EnemyTurnEvent(e.getId(),e.getName(),EnemyTurnEvent.Kind.STRUCK_PLAYER,7,4,7,4,4,3,false,48,48,e.getIntent(),false),SILENT);
        check(fx.direct(e,2,null,0,true,SILENT)==4 && p.getHp()==4,"counter, low hp and heal");
        fx.startPhase(2);
        check(fx.incoming(4,true)==3,"anchor blocks second hit");
        fx.direct(e,3,null,0,true,SILENT);
        check(p.getHp()==4,"heal cooldown");
        fx.moving(map,4);
        fx.startPhase(4);
        check(fx.incoming(4,false)==4, "anchor broken by movement");
        fx.newFloor();
        check(p.effectProgress(RING,1).isEmpty(), "no counter on next floor");
    }

    private static void workshops() {
        for (String id : List.of("gear-gallery","gear-duelist","gear-arcanist")) {
            var game = ReviewScenarios.createScenario(id);
            var c = new GameController(game);
            try {
                var p = game.getPlayer();
                c.dispatchKey("P");
                check(c.getOverlay()==OverlayMode.CHARACTER && c.characterSlot()==RING, "P opens rings");
                check(c.gearOptions().size()==4, "duplicates available");
                for (int[] size : new int[][]{{764,461},{800,500},{960,540},{1024,640},{1280,720},{1920,1080}}) {
                    var image = new BufferedImage(size[0],size[1],BufferedImage.TYPE_INT_RGB);
                    var g = image.createGraphics();
                    try {
                        for (var slot : EquipmentSlot.values()) {
                            c.selectSlot(slot);
                            var hits = new ArrayList<OverlayRenderer.HitRegion>();
                            new OverlayRenderer().paintOverlay(g,size[0],size[1],c,null,hits);
                            check(hits.size()>=8,"character controls");
                            for(int i=0;i<hits.size();i++) {
                                var rect=hits.get(i).bounds;
                                check(new Rectangle(0,0,size[0],size[1]).contains(rect),"visible controls");
                                for(int j=0;j<i;j++) check(!rect.intersects(hits.get(j).bounds),"no overlapping controls");
                            }
                            hits.get(2+RING.ordinal()).onClick.run();
                            check(c.characterSlot()==RING,"click slot");
                        }
                    } finally { g.dispose(); }
                }
                c.dispatchKey("RIGHT");
                Item choice = c.gearOptions().get(c.gearIndex());
                c.dispatchKey("I");
                check(p.getInventory().get(c.getSelectedInventoryIndex())==choice,"keep item across panels");
                c.dispatchKey("P");
                check(c.gearOptions().get(c.gearIndex())==choice && game.getWorldTurn()==0, "inspect for free");
                c.dispatchKey("ENTER");
                c.completeAnimations();
                check(p.isEquipped(choice) && game.getWorldTurn()==1, "wear costs one turn");
                c.dispatchKey("ENTER");
                c.completeAnimations();
                check(!p.isEquipped(choice) && game.getWorldTurn()==2,"remove costs one turn");
                c.dispatchKey("ESCAPE");
                check(c.getOverlay()==OverlayMode.NONE && game.getMode()==GameMode.EXPLORE,"back to world");
                c.dispatchKey("A"); c.completeAnimations(); c.dispatchKey("F");
                check(c.getOverlay()==OverlayMode.FUSION,"face table");
                c.dispatchKey("ESCAPE"); c.dispatchKey("D"); c.completeAnimations();
                c.dispatchKey("D"); c.completeAnimations(); c.dispatchKey("T");
                check(c.getOverlay()==OverlayMode.TRADE,"face shop");
            } finally { c.closeAudio(); }
        }
        var spells=ReviewScenarios.createScenario("gear-arcanist");
        var casting = new GameController(spells);
        try {
            for (String key : List.of("W","1","1","2")) {
                casting.dispatchKey(key);
                casting.completeAnimations();
            }
            var journal = casting.getMessageFeed().getJournalEntries();
            check(journal.stream().anyMatch(row -> row.text.startsWith("Fire Bolt hits Iron Guard")),
                    "combat journal names the spell");
            check(casting.getMessageFeed().getActiveToasts().stream()
                    .anyMatch(row -> row.text.contains("Echo") && row.text.contains("Prism") && row.text.contains("Briar")),
                    "one toast reports all effects");
        } finally { casting.closeAudio(); }
        check(spells.gearEvents().contains("Prism Wraps  +3 damage"), "Prism enhances the costlier third cast");
        check(spells.gearEvents().contains("Echo  +4 Mana"), "Echo refunds mana on spell 3");
        check(spells.getMap().getEnemies().getFirst().statusSuffix(4).contains("Poison 4"),"spells feed Briar");
        var fusion = ReviewScenarios.createScenario("gear-duelist");
        var table = new GameController(fusion);
        try {
            table.dispatchKey("A"); table.completeAnimations(); table.dispatchKey("F");
            table.dispatchKey("ENTER"); table.dispatchKey("ENTER"); table.completeAnimations();
            Accessory ring = fusion.getPlayer().accessory(RING);
            check(ring.kind()==EMBER && ring.getRarity()==RARE && ring.power()==30,"workshop equips fused result");
        } finally { table.closeAudio(); }
        var battle=ReviewScenarios.createScenario("gear-arcanist");
        for(int i=0;i<6;i++) battle.handleCommand("W");
        var target=battle.getMap().getEnemies().getFirst();
        check(target.poisonLeft(battle.getWorldTurn())==4,"third hit applies rare poison in melee");
        check(battle.getPlayer().getHp()>0 && battle.gearEvents().stream().anyMatch(s->s.contains("Poison")), "effect feedback");
        var wounded = ReviewScenarios.createScenario("gear-gallery");
        for (int i=0;i<3;i++) wounded.handleCommand("W");
        wounded.getPlayer().takeDamage(wounded.getPlayer().getHp()-1);
        var view = new GameController(wounded);
        try {
            view.dispatchKey("P");
            for (int i=0;i<4 && wounded.getPlayer().isAlive();i++) {
                view.dispatchKey("ENTER");
                view.completeAnimations();
            }
            check(!wounded.getPlayer().isAlive() && view.getOverlay()==OverlayMode.GAME_OVER,
                    "equipment turns cannot hide lethal enemy phases");
        } finally { view.closeAudio(); }
        var dodge=ReviewScenarios.createScenario("gear-duelist");
        dodge.getPlayer().setPosition(15,4);
        dodge.handleCommand("A"); dodge.handleCommand("D"); dodge.handleCommand("S");
        check(dodge.getPlayer().effectProgress(FEET,3).startsWith("Dodge"), "dodge a mage on resolution");
    }
}

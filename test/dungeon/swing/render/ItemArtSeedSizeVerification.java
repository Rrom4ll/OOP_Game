package dungeon.swing.render;

import dungeon.enemy.Enemy;
import dungeon.game.Game;
import dungeon.game.Player;
import dungeon.game.ProjectileShot;
import dungeon.item.Ammunition;
import dungeon.item.Antidote;
import dungeon.item.Bomb;
import dungeon.item.EquipmentCatalog;
import dungeon.item.Firearm;
import dungeon.item.Item;
import dungeon.item.ItemDefinition;
import dungeon.item.KeyItem;
import dungeon.item.ManaPotion;
import dungeon.item.Potion;
import dungeon.item.Weapon;
import dungeon.review.ReviewScenarios;
import dungeon.reward.RewardConfig;
import dungeon.reward.RewardRarity;
import dungeon.swing.GameController;
import dungeon.swing.GamePanel;
import dungeon.swing.OverlayMode;
import dungeon.swing.SwingMain;
import dungeon.world.Chest;
import dungeon.world.Door;
import dungeon.world.DungeonGenerationConfig;
import dungeon.world.DungeonMap;
import dungeon.world.DungeonSizePreset;
import dungeon.world.FloorPlan;
import dungeon.world.FloorValidator;
import dungeon.world.ProceduralDungeonGenerator;
import dungeon.world.RunFloorFactory;
import dungeon.world.SeedCode;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

/** Checks actual packaged portraits/held silhouettes, compact reachability and code replay. */
public final class ItemArtSeedSizeVerification {
    private static int checks;
    private static void check(boolean ok,String message) { checks++; if(!ok) throw new AssertionError(message); }
    public static void main(String[] args) throws Exception {
        Path out=Path.of("build/item-art-previews"); Files.createDirectories(out);
        codes(); floors(); firearmViews();
        SwingUtilities.invokeAndWait(()->{ try { art(out); } catch(Exception e) { throw new RuntimeException(e); } });
        System.out.println("ItemArtSeedSizeVerification: "+checks+" checks passed.");
    }
    private static void firearmViews() {
        Rectangle viewport = new Rectangle(0, 44, 1024, 570);
        int center = viewport.width / 2;
        var pose = new Presentation();
        var gun = (Firearm) EquipmentCatalog.REVOLVER.createItem(RewardRarity.NORMAL);
        BufferedImage ready = paintFirearm(viewport, pose, gun);
        gun.openChamber();
        BufferedImage open = paintFirearm(viewport, pose, gun);
        check(!hash(ready).equals(hash(open)), "Opening the cylinder switches ASCII poses");
        gun.load(Ammunition.Effect.PIERCING);
        gun.load(Ammunition.Effect.FIRE);
        BufferedImage filled = paintFirearm(viewport, pose, gun);
        var colors = Arrays.stream(filled.getRGB(0, 0, 1024, 720, null, 0, 1024)).boxed().collect(java.util.stream.Collectors.toSet());
        check(colors.contains(0xFFA8DFFF) && colors.contains(0xFFFF9050) && colors.contains(0xFF8596A4),
                "The open cylinder shows the loaded types and its empty chambers");
        gun.closeChamber();
        pose.projectile = new ProjectileShot(Ammunition.Family.ROUND, Ammunition.Effect.STANDARD,
                Firearm.Model.REVOLVER, 1, 1, List.of(), List.of());
        pose.gunKick = 1;
        BufferedImage fire = paintFirearm(viewport, pose, gun);
        var shot = Arrays.stream(fire.getRGB(center - 12, viewport.y, 25, viewport.height, null, 0, 25));
        check(shot.anyMatch(pixel -> pixel == 0xFFFFFAE4), "The muzzle flash appears on the center sight line");
        int bottom = viewport.y + viewport.height;
        var hud = Arrays.stream(fire.getRGB(0, bottom, 1024, 720 - bottom, null, 0, 1024));
        check(hud.allMatch(pixel -> pixel == 0), "ASCII recoil remains inside the scene");
        var rifle = (Firearm) EquipmentCatalog.SNIPER_RIFLE.createItem(RewardRarity.NORMAL);
        var riflePose = new Presentation();
        var closedRifle = paintFirearm(viewport, riflePose, rifle);
        rifle.openChamber();
        var emptyChamber = paintFirearm(viewport, riflePose, rifle);
        check(!hash(closedRifle).equals(hash(emptyChamber)), "Rifle switches to an open chamber pose");
        rifle.load(Ammunition.Effect.PIERCING);
        var loadedChamber = paintFirearm(viewport, riflePose, rifle);
        var loadedColors = Arrays.stream(loadedChamber.getRGB(0, 0, 1024, 720, null, 0, 1024));
        check(rifle.isOpen() && loadedColors.anyMatch(pixel -> pixel == 0xFFA8DFFF),
                "The rifle chamber stays open and shows the loaded round");
    }

    private static BufferedImage paintFirearm(Rectangle viewport, Presentation pose, Firearm gun) {
        BufferedImage image = new BufferedImage(1024, 720, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            FirearmView.paint(g, viewport, pose, gun);
        } finally {
            g.dispose();
        }
        return image;
    }

    private static void codes() {
        Random random=new Random(92731);
        for(int i=0;i<10000;i++) {
            long seed=random.nextLong(); String code=SeedCode.encode(seed);
            check(code.matches("[A-HJ-NP-Z](?:[A-HJ-NP-Z2-9]{7}|[A-HJ-NP-Z2-9]{11})"),
                    "Eight or twelve unambiguous characters");
            check(SeedCode.parse(code.toLowerCase(Locale.ROOT))==SeedCode.normalize(seed),"Reversible code");
        }
        for(long n:new long[]{0,42,SeedCode.LEGACY_SPACE-1,SeedCode.LEGACY_SPACE,
                SeedCode.SPACE-1,SeedCode.SPACE,Long.MIN_VALUE,Long.MAX_VALUE,-1})
            check(SeedCode.parse(SeedCode.encode(n))==SeedCode.normalize(n),"Code boundary round trip");
        for(String invalid:List.of("","ABC","IO123456","AAAAAAAAA","9AAAAAAA","K7MP4X0R")) {
            try { SeedCode.parse(invalid); throw new AssertionError("Accepted invalid seed "+invalid); }
            catch(IllegalArgumentException expected) { checks++; }
        }
        Game a=SwingMain.createGameFromArgs(new String[]{"--seed","K7MP4X9R"});
        Game b=SwingMain.createGameFromArgs(new String[]{"--seed",a.getSeedCode()});
        check(a.toStateJson().equals(b.toStateJson()),"CLI code reproduces full initial state");
        String state=a.toStateJson();a.reset();check(a.toStateJson().equals(state),"Explicit code restart replays state");
        check(a.getMessageLog().stream().anyMatch(s->s.contains("K7MP4X9R")),"Core log uses replay code");
    }
    private static void floors() {
        RunFloorFactory factory=new RunFloorFactory(new ProceduralDungeonGenerator());
        Set<String> layouts=new HashSet<>();
        for(long seed=0;seed<300;seed++) for(int floor=1;floor<=10;floor++) {
            DungeonMap m=factory.createFloor(seed,floor,RewardConfig.DEFAULT);
            int width=floor<3||floor%5==0?17:floor<5?25:floor<9?35:45;
            check(m.getWidth()==width && m.getHeight()==(width==17?13:width==25?19:width==35?25:31),"Floor size at F"+floor);
            FloorValidator.requireValid(m,FloorPlan.roll(seed,floor));
            if(floor<=2) {
                check(m.getEnemies().stream().allMatch(e->Math.abs(e.getX()-m.getStartX())+Math.abs(e.getY()-m.getStartY())>=5),"Safe compact spawn");
                StringBuilder walls=new StringBuilder();
                for(int y=0;y<m.getHeight();y++) for(int x=0;x<m.getWidth();x++) walls.append(m.isWall(x,y)?'#':'.');
                layouts.add(walls.toString());
                check(m.getChests().size()==3,"Compact optional risk and ordinary rewards");
            }
        }
        check(layouts.size()>200,"Compact topology still varies by seed");
        for(DungeonSizePreset size:DungeonSizePreset.values()) {
            Game forced=Game.createSeededRun(42,DungeonGenerationConfig.forSizePreset(size),true);
            check(forced.getMap().getWidth()==size.getWidth(),"Explicit review size override");
        }
        for(int floor:new int[]{1,2,3,5,9,30}) {
            DungeonMap a=factory.createFloor(SeedCode.parse("K7MP4X9R"),floor,RewardConfig.DEFAULT);
            DungeonMap b=factory.createFloor(SeedCode.parse(SeedCode.encode(SeedCode.parse("K7MP4X9R"))),floor,RewardConfig.DEFAULT);
            check(fingerprint(a).equals(fingerprint(b)),"Code replays items/monsters/chests/doors at F"+floor);
        }
    }
    private static String fingerprint(DungeonMap m) {
        StringBuilder b=new StringBuilder();
        for(int y=0;y<m.getHeight();y++) for(int x=0;x<m.getWidth();x++) {
            b.append(m.isWall(x,y)?'#':'.'); Item item=m.getFloorItemAt(x,y);
            if(item!=null)b.append(item.getArtId()).append(item.getName()).append(item.getSummary());
        }
        for(Enemy e:m.getEnemies())b.append(e.getId()).append(e.getX()).append(e.getY()).append(e.getName()).append(e.getMaxHp());
        for(Chest c:m.getChests())b.append(c.getId()).append(c.getX()).append(c.getY()).append(c.getRiskType());
        for(Door d:m.getDoors())b.append(d.getRequiredKeyType()).append(d.getX()).append(d.getY());
        return b.toString();
    }
    private static void art(Path out) throws Exception {
        List<Item> items=new ArrayList<>();
        for(ItemDefinition def:EquipmentCatalog.getAll()) {
            Item item=def.createItem(RewardRarity.NORMAL);items.add(item);
            for(RewardRarity rarity:RewardRarity.values())check(def.createItem(rarity,30).getArtId().equals(def.getId()),"Identity independent of rarity/iLv");
        }
        items.add(new Potion("Healing Potion",'!',10));items.add(new ManaPotion("Mana Potion",'?',8));
        items.add(new Antidote());items.add(new Bomb());
        for (var family : dungeon.item.Ammunition.Family.values()) {
            items.add(new dungeon.item.Ammunition(family, dungeon.item.Ammunition.Effect.STANDARD));
        }
        for(String key:List.of("copper","silver","iron"))items.add(new KeyItem(key,"k".charAt(0),key,key+" Door"));
        for (var kind : dungeon.item.Accessory.Kind.values()) items.add(new dungeon.item.Accessory(kind, RewardRarity.NORMAL));
        Set<String> glyphs=new HashSet<>(),portraits=new HashSet<>();
        BufferedImage sheet=new BufferedImage(1200,3200,BufferedImage.TYPE_INT_RGB);Graphics2D sg=sheet.createGraphics();
        sg.setColor(new Color(0x10151F));sg.fillRect(0,0,1200,3200);
        for(int i=0;i<items.size();i++) {
            Item item=items.get(i);AsciiArt.Sprite sprite=ItemArtCatalog.get(item.getArtId());
            glyphs.add(String.join("\n",sprite.glyphs));
            for(String row:sprite.glyphs)check(row.chars().allMatch(c->c>=32&&c<=126),"Printable ASCII asset");
            BufferedImage image=new BufferedImage(280,270,BufferedImage.TYPE_INT_RGB);Graphics2D g=image.createGraphics();
            ItemArtPainter.paint(g,item.getArtId(),new Rectangle(0,0,280,270));g.dispose();portraits.add(hash(image));
            int x=(i%4)*300,y=(i/4)*320;sg.drawImage(image,x+10,y+30,null);sg.setColor(Color.WHITE);
            sg.setFont(new Font(Font.MONOSPACED,Font.PLAIN,15));sg.drawString(item.getName(),x+12,y+24);
        }
        sg.dispose();ImageIO.write(sheet,"png",out.resolve("all-items.png").toFile());
        check(glyphs.size()==items.size()&&portraits.size()==items.size()&&ItemArtCatalog.ids().size()==items.size(),"Every item has a unique silhouette and rendered portrait");
        Game game=ReviewScenarios.createScenario(ReviewScenarios.TACTICAL_LOADOUT);Player player=game.getPlayer();
        GameController controller=new GameController(game);GamePanel panel=new GamePanel(controller);
        SceneRenderer scene=new SceneRenderer();Presentation presentation=new Presentation();
        presentation.cameraX=player.getX()+0.5;presentation.cameraY=player.getY()+0.5;presentation.cameraAngle=-Math.PI/2;
        Set<String> idle=new HashSet<>(),attack=new HashSet<>();
        for(Item item:items)if(item instanceof Weapon weapon) {
            player.equipWeapon(weapon);
            for(double swing:new double[]{-1,0.12,0.4,0.8}) {
                presentation.swordSwing=swing;BufferedImage image=new BufferedImage(1440,794,BufferedImage.TYPE_INT_RGB);
                Graphics2D g=image.createGraphics();scene.paint(g,new Rectangle(0,0,1440,794),game,presentation);g.dispose();
                if(swing<0)idle.add(hash(image));else if(swing==0.4)attack.add(hash(image));
                ImageIO.write(image,"png",out.resolve(item.getArtId()+"-"+swing+".png").toFile());
            }
        }
        check(idle.size()==9&&attack.size()==9,"All held weapons remain distinct in idle and strike frames");
        controller.openInventory(); int turn=game.getWorldTurn(),hp=player.getHp();
        for(int width:new int[]{1024,1440}) {
            for(int i=0;i<player.getInventory().size();i++) {
                controller.selectInventoryIndex(i);BufferedImage image=new BufferedImage(width,width==1024?720:900,BufferedImage.TYPE_INT_RGB);
                panel.setSize(image.getWidth(),image.getHeight());Graphics2D g=image.createGraphics();panel.paint(g);g.dispose();
                if(player.getInventory().get(i).getArtId().equals("equip_axe"))ImageIO.write(image,"png",out.resolve("inventory-axe-"+width+".png").toFile());
            }
        }
        check(turn==game.getWorldTurn()&&hp==player.getHp(),"Portrait browsing is read-only and free");
        controller.closeOverlay();controller.openJournal();
        check(controller.getMessageFeed().getJournalEntries().stream().anyMatch(e->e.text.contains(game.getSeedCode())),"Swing journal uses canonical code");
        Game normal=SwingMain.createGameFromArgs(new String[]{"--seed","K7MP4X9R"});
        GameController normalController=new GameController(normal);GamePanel normalPanel=new GamePanel(normalController);
        normalController.openMap();
        savePanel(normalPanel,out.resolve("compact-map-1024.png"),1024,720);
        normalController.closeOverlay();normal.getPlayer().takeDamage(normal.getPlayer().getHp());
        normal.handleCommand("A");
        GameController endController=new GameController(normal);GamePanel endPanel=new GamePanel(endController);
        check(endController.getOverlay()==OverlayMode.GAME_OVER,"Death summary uses canonical replay code");
        savePanel(endPanel,out.resolve("end-summary-seed-code-1440.png"),1440,900);
    }
    private static void savePanel(GamePanel panel,Path file,int w,int h) throws Exception {
        panel.setSize(w,h);BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=image.createGraphics();panel.paint(g);g.dispose();ImageIO.write(image,"png",file.toFile());
    }
    private static String hash(BufferedImage image) {
        long h=1125899906842597L;for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++)h=31*h+image.getRGB(x,y);
        return Long.toHexString(h);
    }
}

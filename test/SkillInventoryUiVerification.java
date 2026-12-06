package dungeon.swing;

import dungeon.game.Game;
import dungeon.game.Player;
import dungeon.item.Item;
import dungeon.review.ReviewScenarios;
import dungeon.reward.RewardOffer;
import dungeon.skill.SkillCatalog;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

public final class SkillInventoryUiVerification {
    private static int checks;
    private static void check(boolean ok,String message) { checks++;if(!ok)throw new AssertionError(message); }
    public static void verify(Game oneSlot) throws Exception {
        SwingUtilities.invokeAndWait(()->{ try { run(oneSlot); }catch(Exception e){throw new RuntimeException(e);} });
        System.out.println("SkillInventoryUiVerification: "+checks+" checks passed.");
    }
    private static void run(Game oneSlot) throws Exception {
        Path out=Path.of("build/skill-inventory-previews");Files.createDirectories(out);
        Game game=ReviewScenarios.createScenario(ReviewScenarios.INVENTORY_CAPACITY);Player p=game.getPlayer();
        p.restoreMana(30);
        GameController c=new GameController(game);GamePanel panel=new GamePanel(c);
        check(SkillStatusView.key(p,SkillCatalog.SURGE)==1,"Surge mapped to actual first slot");
        check(SkillStatusView.status(game,SkillCatalog.SURGE).usable(),"Ready buff");
        check(SkillStatusView.status(game,SkillCatalog.CLEAVE).state()==SkillStatusView.State.NO_TARGET,"No-target status reflects actual target query");
        check(SkillStatusView.key(p,SkillCatalog.FIRE_BOLT)==0,"Stored unequipped skill has no hotkey");
        int turn=game.getWorldTurn();c.onKeyPressed("1");c.onKeyReleased("1");c.completeAnimations();
        check(game.getWorldTurn()==turn+1 && SkillStatusView.status(game,SkillCatalog.SURGE).state()==SkillStatusView.State.ACTIVE,"Actual key cast becomes active");
        c.onKeyPressed("3");c.onKeyReleased("3");c.completeAnimations();
        check(SkillStatusView.status(game,SkillCatalog.BRACE).state()==SkillStatusView.State.ACTIVE,"Brace shows active ahead of cooldown");
        turn=game.getWorldTurn();
        for(int width:new int[]{1024,1440}) save(panel,out.resolve("hud-active-"+width+".png"),width,width==1024?720:900);
        c.openSkills();c.selectSkill(SkillCatalog.FIRE_BOLT.getId());
        c.onKeyPressed("4");c.onKeyReleased("4");c.completeAnimations();
        check(SkillStatusView.key(p,SkillCatalog.FIRE_BOLT)==4 && SkillStatusView.key(p,SkillCatalog.FROST_BIND)==0,"Swap refreshes key associations without losing learned skill");
        for(int width:new int[]{1024,1440}) save(panel,out.resolve("skills-four-keys-"+width+".png"),width,width==1024?720:900);
        check(game.getWorldTurn()==turn,"Browsing/status queries/skill swap are free");
        c.closeOverlay();c.openInventory();
        Item selected=p.getInventory().get(c.getSelectedInventoryIndex());int count=p.getInventory().size();
        c.onKeyPressed("1");c.onKeyReleased("1");c.onKeyPressed("9");c.onKeyReleased("9");
        check(game.getWorldTurn()==turn&&p.getInventory().size()==count&&p.getInventory().get(c.getSelectedInventoryIndex())==selected,"Inventory digits neither select nor use items");
        c.closeOverlay();c.onKeyPressed("W");c.onKeyReleased("W");c.completeAnimations();
        check(c.getOverlay()==OverlayMode.INVENTORY_CHOICE,"Full floor pickup opens replacement modal");
        save(panel,out.resolve("full-bag-replace-1024.png"),1024,720);
        c.onKeyPressed("E");c.onKeyReleased("E");check(c.getOverlay()==OverlayMode.INVENTORY_CHOICE,"Cannot bypass pending transaction with E");
        c.confirmInventoryChoice();c.completeAnimations();check(game.getInventoryDecision()==null,"Confirmed replacement closes transaction");
        c.openInventory();c.selectInventoryIndex(p.getInventory().size()-1);
        for(int width:new int[]{1024,1440})save(panel,out.resolve("inventory-individual-items-"+width+".png"),width,width==1024?720:900);
        count=p.getInventory().size();turn=game.getWorldTurn();c.onKeyPressed("X");c.onKeyReleased("X");
        check(game.getInventoryDecision()!=null&&count==p.getInventory().size(),"X asks before destruction");
        save(panel,out.resolve("discard-confirm-1024.png"),1024,720);
        c.onKeyPressed("ESCAPE");c.onKeyReleased("ESCAPE");c.completeAnimations();
        check(game.getInventoryDecision()==null&&p.getInventory().size()==count&&game.getWorldTurn()==turn,"Esc cancels discard without a turn");
        Player one = oneSlot.getPlayer();
        GameController oneKey = new GameController(oneSlot);
        oneKey.closeBossIntro();
        int beforeAssignment = oneSlot.getWorldTurn();
        int manaBefore = one.getMana();
        oneKey.dispatchKey("E");
        oneKey.selectSkill(SkillCatalog.FIRE_BOLT.getId());
        oneKey.dispatchKey("2");
        check(one.getEquippedSkill(0) == SkillCatalog.BRACE, "Locked slot leaves current assignment alone");
        oneKey.dispatchKey("1");
        check(one.getEquippedSkill(0) == SkillCatalog.FIRE_BOLT && one.hasLearnedSkill(SkillCatalog.BRACE),
                "A single slot replaces its assignment with number 1 and retains the old skill");
        check(oneSlot.getWorldTurn() == beforeAssignment && one.getMana() == manaBefore, "Assigning never casts or spends a turn");
        oneKey.selectSkill(SkillCatalog.BRACE.getId());
        oneKey.dispatchKey("ENTER");
        check(one.getEquippedSkill(0) == SkillCatalog.BRACE, "Enter can assign the selected skill to the only slot");
        oneKey.closeOverlay();
        oneKey.dispatchKey("1");
        oneKey.completeAnimations();
        check(SkillStatusView.status(oneSlot, SkillCatalog.BRACE).state() == SkillStatusView.State.ACTIVE,
                "Hotkey in play uses the current assignment");
        oneKey.closeAudio();

        Game stored=ReviewScenarios.createScenario(ReviewScenarios.CHESTS_THREE_TYPES);
        GameController chestController=new GameController(stored);GamePanel chestPanel=new GamePanel(chestController);
        chestController.dispatchKey("W");chestController.completeAnimations();RewardOffer sameOffer=stored.getActiveRewardOffer();
        chestController.dispatchKey("1");chestController.completeAnimations();
        chestController.dispatchKey("ESCAPE");chestController.completeAnimations();
        check(chestController.getOverlay()==OverlayMode.NONE&&!sameOffer.isClaimed(),"GUI Esc leaves chest offer unclaimed");
        save(chestPanel,out.resolve("opened-chest-for-later-1440.png"),1440,900);
        chestController.dispatchKey("W");chestController.completeAnimations();
        check(stored.getActiveRewardOffer()==sameOffer&&chestController.getRewardUiState().isFaceVisible(sameOffer,0),"Reopened GUI restores revealed card face");
        save(chestPanel,out.resolve("stored-chest-rewards-1024.png"),1024,720);
        Game tactical=ReviewScenarios.createScenario(ReviewScenarios.TACTICAL_LOADOUT);
        GameController cooldown=new GameController(tactical);GamePanel cooldownPanel=new GamePanel(cooldown);
        cooldown.dispatchKey("W");cooldown.completeAnimations();cooldown.dispatchKey("4");cooldown.completeAnimations();
        check(SkillStatusView.status(tactical,SkillCatalog.FIRE_BOLT).state()==SkillStatusView.State.COOLDOWN,"Real ranged cast shows cooldown");
        tactical.getPlayer().spendMana(tactical.getPlayer().getMana());
        check(SkillStatusView.status(tactical,SkillCatalog.SURGE).state()==SkillStatusView.State.NO_MANA,"Insufficient Mana is visible");
        save(cooldownPanel,out.resolve("hud-cooldown-mana-1024.png"),1024,720);
        chestController.closeAudio();cooldown.closeAudio();
        c.closeAudio();
    }
    public static void previewCapacity(Game game) throws Exception {
        SwingUtilities.invokeAndWait(()->{try {
            GameController c=new GameController(game);GamePanel panel=new GamePanel(c);c.completeAnimations();
            save(panel,Path.of("build/skill-inventory-previews/capacity-cards-1024.png"),1024,720);c.closeAudio();
        }catch(Exception e){throw new RuntimeException(e);} });
    }
    private static void save(GamePanel panel,Path out,int width,int height) throws Exception {
        panel.setSize(width,height);BufferedImage image=new BufferedImage(width,height,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=image.createGraphics();panel.paint(g);g.dispose();ImageIO.write(image,"png",out.toFile());
    }
}

package dungeon;

import dungeon.game.PlayerTestAccess;
import dungeon.enemy.Enemy;
import dungeon.enemy.EnemyAiConfig;
import dungeon.enemy.EnemyTurnEvent;
import dungeon.enemy.GuardBehavior;
import dungeon.game.Game;
import dungeon.game.Player;
import dungeon.item.Antidote;
import dungeon.item.Bomb;
import dungeon.item.EquipmentCatalog;
import dungeon.item.Potion;
import dungeon.item.Weapon;
import dungeon.review.ReviewScenarios;
import dungeon.reward.RewardConfig;
import dungeon.reward.RewardRarity;
import dungeon.skill.Skill;
import dungeon.skill.SkillCatalog;
import dungeon.swing.ActionOutcome;
import dungeon.swing.GameAnimator;
import dungeon.swing.GameController;
import dungeon.swing.GamePanel;
import dungeon.swing.OverlayMode;
import dungeon.swing.audio.ActionSoundPolicy;
import dungeon.swing.audio.SoundManager.Cue;
import dungeon.swing.render.OverlayRenderer;
import dungeon.world.Chest;
import dungeon.world.ChestType;
import dungeon.world.CurseCostType;
import dungeon.world.CurseSpec;
import dungeon.world.Direction;
import dungeon.world.DungeonMap;

import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.swing.SwingUtilities;

/** Tests real input, typed cue routing and animation beats without requiring an audio device. */
public final class AudioIntegrationVerification {
    private static int checks;
    private static void check(boolean ok, String message) { checks++; if (!ok) throw new AssertionError(message); }
    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        decodeSuppliedCues();
        SwingUtilities.invokeAndWait(() -> {
            try { slotHotkeysAndPause(); combatBeats(); skillAndItemCues(); dragonBeats(); chestsAndFloors(); tradeCues(); }
            catch (Exception e) { throw new RuntimeException(e); }
        });
        System.out.println("AudioIntegrationVerification: ALL " + checks + " checks passed.");
    }
    private static Game chamber(List<Enemy> enemies, List<Chest> chests) {
        String[] rows={"#########","#.......#","#.......#","#.......#","#.......#","#.......#","#########"};
        DungeonMap map=DungeonMap.createScenarioMap(rows,3,4,Direction.NORTH,7,5,null,List.of(),enemies,chests);
        return Game.createTestScenario(901,map,3,4,Direction.NORTH,RewardConfig.DEFAULT,SkillCatalog.DEFAULT_REGISTRY,EnemyAiConfig.DEFAULT);
    }
    private static Enemy enemy(int y,int hp,int exp) { return new Enemy("audio_enemy",3,y,"Goblin",hp,2,exp,1,GuardBehavior.INSTANCE); }
    private static void learn(Player p,Skill skill) { p.acquireOrUpgradeSkillFromChest(skill,RewardRarity.NORMAL,skill.getAttackBonus()); }
    private static GameController controller(Game game) { GameController c=new GameController(game);new GamePanel(c);return c; }
    private static boolean tap(GameController c,String key) { boolean result=c.onKeyPressed(key);c.onKeyReleased(key);return result; }
    private static void cues(ActionOutcome o,Cue... expected) {
        List<Cue> actual=ActionSoundPolicy.cuesFor(o);
        check(actual.equals(List.of(expected)),"Cues for "+o.command+"/"+o.type+": "+actual+" expected "+List.of(expected));
        try { actual.add(Cue.STEP); throw new AssertionError("Mutable cue list"); }
        catch(UnsupportedOperationException expectedException) { checks++; }
    }

    private static void decodeSuppliedCues() throws Exception {
        AudioFormat mixer = new AudioFormat(22_050, 16, 1, true, false);
        for (String name : List.of("surge", "cleave", "brace", "frost-bind", "fire-bolt", "life-drain",
                "dragon-attack", "dragon-hurt", "chest-unlock", "buy", "sell")) {
            var resource = AudioIntegrationVerification.class.getResource("/audio/" + name + ".wav");
            check(resource != null, name + ".wav is bundled");
            try (var decoded = AudioSystem.getAudioInputStream(resource);
                 var converted = AudioSystem.getAudioInputStream(mixer, decoded)) {
                check(converted.readAllBytes().length > 0, name + ".wav decodes to mixer frames");
            }
        }
    }
    private static void slotHotkeysAndPause() throws Exception {
        Game g=ReviewScenarios.createScenario(ReviewScenarios.TACTICAL_LOADOUT);Player p=g.getPlayer();GameController c=controller(g);
        var learnedBefore = List.copyOf(p.getLearnedSkills());
        int turn=g.getWorldTurn(),mana=p.getMana();
        check(tap(c,"E")&&c.getOverlay()==OverlayMode.SKILLS,"E opens skills after merge");
        Skill[] replacements={SkillCatalog.FROST_BIND,SkillCatalog.SURGE,SkillCatalog.CLEAVE,SkillCatalog.BRACE};
        for(int slot=0;slot<4;slot++) {
            c.selectSkill(replacements[slot].getId());String key=""+(slot+1);
            check(c.onKeyPressed(key),"Slot hotkey accepted "+key);
            check(!c.onKeyPressed(key),"Held slot key does not repeat "+key);c.onKeyReleased(key);
            check(p.getEquippedSkillIds().get(slot).equals(replacements[slot].getId()),"Slot "+key+" replaces correct entry");
            check(c.getOverlay()==OverlayMode.SKILLS,"Slot does not close sheet");
            check(c.getLastOutcome().type==ActionOutcome.Type.NOOP,"Equip sound owned by slot UI, not generic Skill action");
            check(ActionSoundPolicy.cuesFor(c.getLastOutcome()).isEmpty(),"Slot equip cannot produce a second generic cue");
        }
        check(List.copyOf(p.getLearnedSkills()).equals(learnedBefore),"Replaced skills remain learned");
        check(g.getWorldTurn()==turn&&p.getMana()==mana,"Slot/input sounds cost no turns or Mana");
        check(!tap(c,"5"),"Invalid slot key rejected");
        check(tap(c,"E")&&c.getOverlay()==OverlayMode.NONE,"Global E closes skills");
        check(tap(c,"E")&&c.getOverlay()==OverlayMode.SKILLS,"E reopens skills");tap(c,"ESCAPE");
        check(c.getOverlay()==OverlayMode.NONE,"Escape closes skills");
        tap(c,"ESCAPE");check(c.getOverlay()==OverlayMode.PAUSE,"Pause opens");
        int volume=c.getSoundVolume();tap(c,"LEFT");check(c.getSoundVolume()==volume-10,"Pause Left lowers volume");
        tap(c,"M");check(c.isSoundMuted()&&c.getOverlay()==OverlayMode.PAUSE,"Pause M mutes rather than opening map");
        tap(c,"RIGHT");check(c.getSoundVolume()==volume,"Volume adjustable while muted");
        tap(c,"M");check(!c.isSoundMuted(),"Pause M unmutes");
        c.adjustSoundVolume(Integer.MAX_VALUE);check(c.getSoundVolume()==100,"Upper volume cap");
        c.adjustSoundVolume(Integer.MIN_VALUE);check(c.getSoundVolume()==0,"Lower volume cap");c.adjustSoundVolume(volume);
        check(g.getWorldTurn()==turn&&p.getMana()==mana,"Audio controls do not advance gameplay");
        GamePanel panel=new GamePanel(c);Path out=Path.of("build/audio-integration-previews");Files.createDirectories(out);
        for(int[] size:new int[][]{{1024,720},{1440,900},{1920,1080}}) {
            panel.setSize(size[0],size[1]);panel.doLayout();BufferedImage image=new BufferedImage(size[0],size[1],BufferedImage.TYPE_INT_RGB);
            var graphics=image.createGraphics();panel.paint(graphics);List<OverlayRenderer.HitRegion> hits=new ArrayList<>();
            new OverlayRenderer().paintOverlay(graphics,size[0],size[1],c,null,hits);graphics.dispose();
            check(hits.size()==6,"Pause retains three actions and three audio controls");
            for(var hit:hits)check(hit.bounds.x>=0&&hit.bounds.y>=0&&hit.bounds.getMaxX()<=size[0]&&hit.bounds.getMaxY()<=size[1],"Pause hit target inside viewport");
            ImageIO.write(image,"png",out.resolve("pause-audio-"+size[0]+".png").toFile());
        }
        c.toggleSoundMuted();c.restartGame();check(c.isSoundMuted()&&c.getSoundVolume()==volume,"Restart preserves audio preferences");c.closeAudio();
    }
    private static final class Beats implements GameAnimator.BeatListener {
        final GameController delegate;int impacts,strikes,defeats,steps,dragonBreaths;
        Beats(GameController delegate) { this.delegate=delegate; }
        public void onFootstepFinished(ActionOutcome o){steps++;delegate.onFootstepFinished(o);}
        public void onEnemyImpactBeat(ActionOutcome o){impacts++;delegate.onEnemyImpactBeat(o);}
        public void onEnemyDefeatedBeat(ActionOutcome o){defeats++;delegate.onEnemyDefeatedBeat(o);}
        public void onPlayerCounterattackBeat(ActionOutcome o){delegate.onPlayerCounterattackBeat(o);}
        public void onEnemyStrikeBeat(ActionOutcome o,EnemyTurnEvent e){strikes++;delegate.onEnemyStrikeBeat(o,e);}
        public void onDragonBreathBeat(ActionOutcome o, EnemyTurnEvent breath) {
            dragonBreaths++;
            delegate.onDragonBreathBeat(o, breath);
        }
        public void onAnimationSequenceFinished(ActionOutcome o){delegate.onAnimationSequenceFinished(o);}
    }
    private static void combatBeats() {
        Enemy target=enemy(3,30,0);Game g=chamber(List.of(target),List.of());Player p=g.getPlayer();
        p.equipWeapon(new Weapon("Iron Sword",'W',5));GameController c=controller(g);Beats beats=new Beats(c);c.getAnimator().setBeatListener(beats);
        ActionOutcome hit=c.executeCoreAction("W");cues(hit,Cue.SWORD);check(beats.impacts==0,"Hit sound waits for impact beat");
        c.completeAnimations();check(beats.impacts==1&&beats.strikes==0,"One impact, windup without hurt sound");
        check(target.getHp()==23&&g.getWorldTurn()==1,"Animation/sound does not apply damage or turn twice");
        c.completeAnimations();check(beats.impacts==1,"Finishing again never repeats impact");
        cues(c.executeCoreAction("W"),Cue.SWORD);c.completeAnimations();
        check(beats.impacts==2&&beats.strikes==1,"Second attack one hit and one enemy strike beat");
        check(p.getHp()==18&&target.getHp()==16&&g.getWorldTurn()==2,"Single authoritative enemy damage");c.closeAudio();
        Enemy ranged=enemy(2,30,0);Game spell=chamber(List.of(ranged),List.of());learn(spell.getPlayer(),SkillCatalog.FIRE_BOLT);
        spell.getPlayer().equipWeapon((Weapon)EquipmentCatalog.STAFF.createItem(RewardRarity.NORMAL));GameController caster=controller(spell);
        Beats magic=new Beats(caster);caster.getAnimator().setBeatListener(magic);
        ActionOutcome fire=caster.executeCoreAction("CAST fire_bolt");cues(fire,Cue.FIRE_BOLT);
        check(fire.armedStrike&&fire.skillActivated,"Test spell cast while armed");caster.completeAnimations();
        check(magic.impacts==1&&ranged.getHp()==23&&spell.getPlayer().getMana()==7,"Magic impact once, Staff cost once");
        cues(caster.executeCoreAction("CAST fire_bolt"),Cue.UI_CLICK);caster.completeAnimations();
        check(spell.getWorldTurn()==1&&spell.getPlayer().getMana()==7,"Failed cooldown has no cast sound/turn/Mana");caster.closeAudio();
        Game axe=chamber(List.of(enemy(3,40,0)),List.of());axe.getPlayer().equipWeapon((Weapon)EquipmentCatalog.AXE.createItem(RewardRarity.NORMAL));
        GameController heavy=controller(axe);cues(heavy.executeCoreAction("W"),Cue.UI_CLICK);heavy.completeAnimations();
        cues(heavy.executeCoreAction("W"),Cue.SWORD);heavy.completeAnimations();check(axe.getWorldTurn()==2,"Heavy windup and strike remain distinct");heavy.closeAudio();
    }
    private static void skillAndItemCues() {
        check(ActionSoundPolicy.cuesFor(null).isEmpty(),"Null outcome has no cues");
        Game g=chamber(List.of(),List.of());learn(g.getPlayer(),SkillCatalog.SURGE);GameController c=controller(g);
        cues(c.executeCoreAction("CAST surge"),Cue.SURGE);c.completeAnimations();
        check(g.getWorldTurn()==1&&g.getPlayer().getPendingAttackBonus()==5,"Surge still prepares single buff");c.closeAudio();
        Enemy side=new Enemy("side",4,3,"Goblin",20,2,0,1,GuardBehavior.INSTANCE);
        Game sweep=chamber(List.of(side,enemy(3,3,10)),List.of());learn(sweep.getPlayer(),SkillCatalog.CLEAVE);
        GameController cleave=controller(sweep);Beats beats=new Beats(cleave);cleave.getAnimator().setBeatListener(beats);
        ActionOutcome multi=cleave.executeCoreAction("CAST cleave");cues(multi,Cue.CLEAVE);
        check(multi.afterLevel==2&&!multi.enemyDefeated,"Side kill levels up while primary target survives");
        check(ActionSoundPolicy.completionCuesFor(multi).equals(List.of(Cue.LEVEL_UP)),"Side-target level sound deferred to completion");
        cleave.completeAnimations();check(beats.defeats==0&&sweep.hasPendingRewards()&&sweep.getWorldTurn()==1,"Cleave level cue has no duplicate defeat beat/turn");cleave.closeAudio();

        Game defense = chamber(List.of(), List.of());
        learn(defense.getPlayer(), SkillCatalog.BRACE);
        GameController brace = controller(defense);
        cues(brace.executeCoreAction("CAST brace"), Cue.BRACE);
        brace.completeAnimations();
        check(defense.getPlayer().getBracePower() == 4, "Brace cue accompanies the prepared guard");
        brace.closeAudio();

        Enemy rooted = enemy(2, 30, 0);
        Game bind = chamber(List.of(rooted), List.of());
        learn(bind.getPlayer(), SkillCatalog.FROST_BIND);
        GameController frost = controller(bind);
        cues(frost.executeCoreAction("CAST frost_bind"), Cue.FROST_BIND);
        frost.completeAnimations();
        check(rooted.isRooted(bind.getWorldTurn()) && rooted.getHp() == 30, "Frost Bind has a cast cue without a hit");
        frost.closeAudio();

        Enemy drained = enemy(2, 30, 0);
        Game drain = chamber(List.of(drained), List.of());
        learn(drain.getPlayer(), SkillCatalog.LIFE_DRAIN);
        drain.getPlayer().takeDamage(5);
        GameController life = controller(drain);
        cues(life.executeCoreAction("CAST life_drain"), Cue.LIFE_DRAIN);
        life.completeAnimations();
        check(drained.getHp() == 25 && drain.getPlayer().getHp() == 17, "Life Drain cue follows one cast and one heal");
        life.closeAudio();
        Game heal=chamber(List.of(),List.of());heal.getPlayer().addItem(new Potion("Potion",'!',10));heal.getPlayer().takeDamage(5);GameController drink=controller(heal);
        drink.executeCoreAction("I");cues(drink.executeCoreAction("1"),Cue.UI_CLICK,Cue.POTION);drink.completeAnimations();
        check(heal.getPlayer().getHp()==20&&heal.getWorldTurn()==1,"Potion used once");drink.closeAudio();
        Game cure=chamber(List.of(),List.of());cure.getPlayer().addItem(new Antidote());cure.getPlayer().poison(3);GameController antidote=controller(cure);
        antidote.executeCoreAction("I");cues(antidote.executeCoreAction("1"),Cue.UI_CLICK,Cue.POTION);antidote.completeAnimations();
        check(cure.getPlayer().getPoisonTurns()==0&&cure.getWorldTurn()==1,"Antidote cue does not change cure turn");antidote.closeAudio();
        Game bomb=chamber(List.of(enemy(3,5,10)),List.of());bomb.getPlayer().addItem(new Bomb());GameController blast=controller(bomb);
        blast.executeCoreAction("I");ActionOutcome explosion=blast.executeCoreAction("1");
        cues(explosion,Cue.UI_CLICK,Cue.SURGE,Cue.ENEMY_HIT,Cue.LEVEL_UP);blast.completeAnimations();
        check(bomb.getWorldTurn()==1&&bomb.getPlayer().getLevel()==2&&bomb.getMap().getEnemyById("audio_enemy").getHp()==0,"Bomb kill/reward still one turn");
        check(bomb.getPlayer().getInventory().isEmpty()&&bomb.hasPendingRewards(),"Bomb consumed once; level card queue retained");blast.closeAudio();
        check(ActionSoundPolicy.completionCuesFor(explosion).isEmpty(),"Bomb level sound is not repeated on animation completion");
        Game miss=chamber(List.of(),List.of());miss.getPlayer().addItem(new Bomb());GameController noTarget=controller(miss);noTarget.executeCoreAction("I");
        cues(noTarget.executeCoreAction("1"),Cue.UI_CLICK);check(miss.getWorldTurn()==0&&miss.getPlayer().getInventory().size()==1,"Failed bomb no blast/no turn");noTarget.closeAudio();
        Game poison=chamber(List.of(),List.of());poison.getPlayer().poison(3);GameController toxic=controller(poison);
        cues(toxic.executeCoreAction("A"),Cue.UI_CLICK,Cue.PLAYER_HURT);toxic.completeAnimations();
        check(poison.getWorldTurn()==1&&poison.getPlayer().getHp()==19,"Poison hurt cue neither skips nor doubles damage");toxic.closeAudio();
    }

    private static void dragonBeats() {
        for (String command : List.of("D", "W")) {
            Game game = ReviewScenarios.createScenario(ReviewScenarios.DRAGON_ARENA);
            GameController controller = controller(game);
            controller.closeBossIntro();
            Beats beats = new Beats(controller);
            controller.getAnimator().setBeatListener(beats);

            controller.executeCoreAction("D");
            controller.completeAnimations();
            check(beats.dragonBreaths == 0, "Dragon preparation is silent before fire breath");
            ActionOutcome breath = controller.executeCoreAction(command);
            check(beats.dragonBreaths == 0 && !ActionSoundPolicy.cuesFor(breath).contains(Cue.DRAGON_ATTACK),
                    "Dragon attack waits for the projectile, including on a dodge");
            for (int i = 0; i < 20 && beats.dragonBreaths == 0; i++) controller.tick(0.025);
            check(beats.dragonBreaths == 1 && controller.getAnimator().getPhase() == GameAnimator.Phase.DRAGON_BREATH
                    && controller.getPresentation().dragonBreath != null && beats.strikes == 0,
                    "Dragon attack sound is triggered once when the fire starts, before any player hit");
            controller.completeAnimations();
            check(beats.dragonBreaths == 1 && beats.strikes == (command.equals("D") ? 1 : 0),
                    "Breath plays once on hit or dodge; the player hurt beat only plays on contact");
            controller.closeAudio();
        }

        Game game = ReviewScenarios.createScenario(ReviewScenarios.DRAGON_ARENA);
        Enemy dragon = game.getMap().getDragon();
        PlayerTestAccess.relocate(game.getPlayer(), dragon.getX(), dragon.getY() + 1, Direction.NORTH);
        GameController controller = controller(game);
        controller.closeBossIntro();
        Beats beats = new Beats(controller);
        controller.getAnimator().setBeatListener(beats);
        ActionOutcome impact = controller.executeCoreAction("W");
        check(beats.impacts == 0 && !ActionSoundPolicy.cuesFor(impact).contains(Cue.DRAGON_HURT),
                "Damage to Dragon waits for the weapon impact beat");
        check(ActionSoundPolicy.impactCuesFor(impact).equals(List.of(Cue.DRAGON_HURT)),
                "A Dragon hit uses its own hurt cue");
        controller.completeAnimations();
        check(beats.impacts == 1, "The Dragon hit animates only one impact");
        controller.closeAudio();

        Game bombGame = ReviewScenarios.createScenario(ReviewScenarios.DRAGON_ARENA);
        Enemy bombTarget = bombGame.getMap().getDragon();
        Player player = bombGame.getPlayer();
        PlayerTestAccess.relocate(player, bombTarget.getX(), bombTarget.getY() + 2, Direction.NORTH);
        Bomb bomb = new Bomb();
        check(player.addItem(bomb), "The Dragon trial can carry a bomb");
        GameController bomber = controller(bombGame);
        bomber.closeBossIntro();
        bomber.executeCoreAction("I");
        ActionOutcome explosion = bomber.executeCoreAction(Integer.toString(player.getInventory().indexOf(bomb) + 1));
        cues(explosion, Cue.UI_CLICK, Cue.SURGE, Cue.DRAGON_HURT);
        check(explosion.dragonDamageDealt == bomb.getDamage() && ActionSoundPolicy.impactCuesFor(explosion).isEmpty(),
                "Bomb damage uses a single Dragon hurt cue without a weapon impact animation");
        bomber.completeAnimations();
        bomber.closeAudio();
    }

    private static void chestsAndFloors() {
        Game chest=chamber(List.of(),List.of(new Chest("sound_chest",3,3,ChestType.STATUS)));GameController opening=controller(chest);
        cues(opening.executeCoreAction("W"),Cue.CHEST_OPEN);opening.completeAnimations();
        check(chest.getWorldTurn()==1&&opening.getOverlay()==OverlayMode.REWARD,"Chest open cue retains mandatory reward/deferred turn");opening.closeAudio();
        Chest cursed = Chest.createCursed("cursed_sound_chest", 3, 3, ChestType.STATUS, new CurseSpec(CurseCostType.HP, 4));
        GameController risk = controller(chamber(List.of(), List.of(cursed)));
        cues(risk.executeCoreAction("W"), Cue.UI_CLICK);
        check(risk.getOverlay() == OverlayMode.RISK_CONFIRM, "A curse prompt does not open the chest");
        cues(risk.executeCoreAction("CONFIRM"), Cue.CHEST_OPEN);
        risk.completeAnimations();
        check(risk.getOverlay() == OverlayMode.REWARD, "A paid curse triggers the chest unlock cue once");
        risk.closeAudio();
        Game run=new Game(42);Player p=run.getPlayer();DungeonMap map=run.getMap();Direction entry=null;
        for(Direction d:Direction.values())if(!map.isWall(map.getStairsX()-d.getDx(),map.getStairsY()-d.getDy())&&map.getChestAt(map.getStairsX()-d.getDx(),map.getStairsY()-d.getDy())==null){entry=d;break;}
        check(entry!=null,"Stairs entry exists");PlayerTestAccess.relocate(p, map.getStairsX()-entry.getDx(),map.getStairsY()-entry.getDy(),entry);p.takeDamage(3);p.spendMana(2);
        GameController descending=controller(run);descending.adjustSoundVolume(-20);descending.toggleSoundMuted();
        ActionOutcome floor=descending.executeCoreAction("W");cues(floor,Cue.STEP);descending.completeAnimations();
        check(run.getFloorNumber()==2&&run.getPlayer()==p&&!run.isWon(),"Audio merge preserves endless descent");
        check(p.getHp()==17&&p.getMana()==8&&run.getWorldTurn()==1,"No audio-triggered heal or extra turn on stairs");
        check(descending.isSoundMuted()&&descending.getSoundVolume()==45&&descending.getOverlay()==OverlayMode.NONE,"Audio preferences preserved over floor transition");
        AtomicInteger quits=new AtomicInteger();descending.setQuitHandler(quits::incrementAndGet);descending.requestQuit();descending.requestQuit();
        check(quits.get()==1&&descending.isQuitRequested(),"Quit/close idempotent without audio device");
    }

    private static void tradeCues() {
        Game game = ReviewScenarios.createScenario(ReviewScenarios.MERCHANT_STALL);
        GameController controller = controller(game);
        tap(controller, "T");
        check(controller.getOverlay() == OverlayMode.TRADE, "Merchant overlay opens");
        int turn = game.getWorldTurn();

        controller.tradeSelectedMerchantRow();
        ActionOutcome buy = controller.getLastOutcome();
        cues(buy, Cue.BUY);
        check(buy.tradeAction == ActionOutcome.TradeAction.BUY, "The completed purchase is tagged BUY");
        controller.tradeSelectedMerchantRow();
        ActionOutcome soldStock = controller.getLastOutcome();
        check(soldStock.tradeAction == ActionOutcome.TradeAction.NONE && ActionSoundPolicy.cuesFor(soldStock).isEmpty(),
                "Trying to buy sold stock does not play a purchase cue");

        game.getPlayer().addGold(Integer.MAX_VALUE);
        controller.showMerchantTab(true);
        controller.tradeSelectedMerchantRow();
        ActionOutcome sell = controller.getLastOutcome();
        cues(sell, Cue.SELL);
        check(sell.tradeAction == ActionOutcome.TradeAction.SELL && game.getPlayer().getGold() == Integer.MAX_VALUE,
                "The completed sale is tagged SELL even at the gold cap");
        ActionOutcome reject = controller.executeCoreAction("SELL 1");
        check(reject.tradeAction == ActionOutcome.TradeAction.NONE && ActionSoundPolicy.cuesFor(reject).isEmpty(),
                "An equipped item cannot trigger a sell cue");
        check(game.getWorldTurn() == turn, "Trade sounds keep the existing turn cost");
        controller.closeAudio();
    }
}

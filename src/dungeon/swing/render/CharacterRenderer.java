package dungeon.swing.render;

import dungeon.game.Player;
import dungeon.game.InventoryPolicy;
import dungeon.item.*;
import dungeon.swing.GameController;
import dungeon.swing.menu.ClassSelectionPanel;
import dungeon.swing.render.OverlayRenderer.HitRegion;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import static dungeon.swing.render.UiTheme.*;

/** Uses the inventory's identity and action path. The preview never mutates a player. */
final class CharacterRenderer {
    private CharacterRenderer() {}

    static void paint(Graphics2D target, int width, int height, GameController c, Point mouse, List<HitRegion> hits) {
        int w = Math.max(928, Math.min(1064, width - 64));
        int h = Math.max(550, Math.min(646, height - 90));
        double scale = Math.min(1, Math.min((width-16.0)/w, (height-58.0)/h));
        if (scale <= 0) return;
        int x = (width - (int)(scale*w))/2, y = (height + 40 - (int)(scale*h))/2;
        Graphics2D g = (Graphics2D)target.create();
        var local = new ArrayList<HitRegion>();
        Point hover = mouse == null ? new Point(-1,-1) : new Point((int)((mouse.x-x)/scale), (int)((mouse.y-y)/scale));
        try {
            g.translate(x, y);
            g.scale(scale, scale);
            drawRetroFrame(g, new Rectangle(0,0,w,h), BG_CARD, BORDER_STRONG);
            Player p = c.getGame().getPlayer();
            int split = (int)(w*.46);
            label(g,"Character",22,38,FONT_PIXEL_TITLE,TEXT_PRIMARY);
            if (p.isInventoryLimited()) {
                var bag=InventoryPolicy.Category.ACCESSORY;
                int free=p.getInventoryCapacity(bag)-InventoryPolicy.usedSlots(p,bag);
                label(g,free==0 ? "Accessory bag full" : "Accessory bag    "+free+" free",212,36,
                        FONT_PIXEL_SMALL,free==0 ? THORN_WARNING : TEXT_SECONDARY);
            }
            button(g,new Rectangle(w-306,12,148,34),"[I] Inventory",hover,local,c::openInventory);
            button(g,new Rectangle(w-148,12,128,34),"[Esc] Back",hover,local,c::closeOverlay);
            profile(g,p,split,h,c,hover,local);
            options(g,p,split+10,w-split-30,h,c,hover,local);
            label(g,"Up/Down  Slot       Left/Right  Item       Enter  Equip / Remove",22,h-16,FONT_PIXEL_SMALL,TEXT_SECONDARY);
        } finally { g.dispose(); }
        for (HitRegion r : local) {
            Rectangle b = r.bounds;
            hits.add(new HitRegion(new Rectangle(x+(int)(scale*b.x), y+(int)(scale*b.y),
                    (int)(scale*b.width), (int)(scale*b.height)), r.onClick, r.onDoubleClick));
        }
    }

    private static void profile(Graphics2D g, Player p, int w, int h, GameController c, Point mouse, List<HitRegion> hits) {
        var hero = p.getAdventurerClass();
        drawBox(g,new Rectangle(20,58,w-22,h-100),BG_PANE,BORDER_SUBTLE);
        ClassSelectionPanel.paintPortrait(g,new Rectangle(30,68,150,115),hero,ClassSelectionPanel.accentFor(hero));
        label(g,hero.title()+"   Lv "+p.getLevel(),190,94,FONT_PIXEL_LARGE,ClassSelectionPanel.accentFor(hero));
        label(g,"HP    "+p.getHp()+" / "+p.getMaxHp(),190,122,FONT_PIXEL_BODY,THORN_WARNING);
        label(g,"Mana  "+p.getMana()+" / "+p.getMaxMana(),190,146,FONT_PIXEL_BODY,ACCENT_SILVER);
        label(g,"ATK "+p.getAttack()+"     DEF "+p.getDefense(),190,171,FONT_PIXEL_SMALL_BOLD,TEXT_PRIMARY);
        String mastery = hero.masteries().stream().map(m->m.title()+" "+p.getMasteryRank(m))
                .collect(java.util.stream.Collectors.joining("    "));
        fit(g,mastery,34,194,w-48,ACCENT_CYAN);
        fit(g,hero.strength(),34,214,w-48,TEXT_PRIMARY);
        fit(g,hero.drawback(),34,234,w-48,TEXT_SECONDARY);
        int step=(h-292)/6;
        for (EquipmentSlot slot:EquipmentSlot.values()) {
            Rectangle r=new Rectangle(30,242+step*slot.ordinal(),w-42,step-4);
            boolean picked=slot==c.characterSlot();
            Item item=p.equipped(slot);
            drawBox(g,r,picked?BG_BUTTON_ACTIVE:r.contains(mouse)?BG_BUTTON_HOVER:BG_BUTTON,
                    picked?ACCENT_CYAN:BORDER_SUBTLE);
            int baseline=r.y+r.height/2+5;
            label(g,slot.getLabel(),r.x+10,baseline,FONT_PIXEL_SMALL,picked?ACCENT_CYAN:TEXT_SECONDARY);
            String status=p.effectProgress(slot,c.getGame().getWorldTurn());
            int right=r.x+r.width-8;
            if (!status.isEmpty()) {
                g.setFont(FONT_PIXEL_SMALL);
                right-=textWidth(g.getFontMetrics(),status);
                label(g,status,right,baseline,FONT_PIXEL_SMALL,ACCENT_GOLD);
            }
            fit(g,item==null?"Empty":item.getName(),r.x+108,baseline,right-r.x-114,
                    item==null?TEXT_MUTED:RewardOverlayRenderer.rarityBorderColor(item.getRarity()));
            hits.add(new HitRegion(r,()->c.selectSlot(slot),null));
        }
    }

    private static void options(Graphics2D g, Player p, int x, int w, int h, GameController c, Point mouse, List<HitRegion> hits) {
        var slot=c.characterSlot();
        List<Item> options=c.gearOptions();
        int pos=c.gearIndex();
        Item worn=p.equipped(slot);
        drawBox(g,new Rectangle(x,58,w,h-100),BG_PANE,BORDER_SUBTLE);
        int left=x+16;
        label(g,slot.getLabel(),left,90,FONT_PIXEL_LARGE,TEXT_PRIMARY);
        if (options.isEmpty()) {
            label(g,"No gear for this slot.",left,138,FONT_PIXEL_BODY,TEXT_PRIMARY);
            fit(g,"Look in equipment chests or visit a merchant.",left,166,w-30,TEXT_SECONDARY);
            return;
        }
        Item item=options.get(pos);
        boolean remove=worn==item;
        int artW=w/3;
        int rowW=w-artW-30;
        ItemArtPainter.paint(g,item.getArtId(),new Rectangle(x+w-artW-8,88,artW,154));
        int first=Math.min(Math.max(0,pos-1),Math.max(0,options.size()-3));
        if (options.size()>3) {
            int right=left+rowW;
            button(g,new Rectangle(right-136,67,32,28),"<",mouse,hits,()->c.selectGear(Math.floorMod(pos-1,options.size())));
            label(g,(pos+1)+" / "+options.size(),right-95,87,FONT_PIXEL_SMALL,TEXT_SECONDARY);
            button(g,new Rectangle(right-32,67,32,28),">",mouse,hits,()->c.selectGear((pos+1)%options.size()));
        }
        for (int i=first;i<Math.min(options.size(),first+3);i++) {
            Rectangle r=new Rectangle(left,106+46*(i-first),rowW,42);
            Item choice=options.get(i);
            drawBox(g,r,pos==i?BG_BUTTON_ACTIVE:r.contains(mouse)?BG_BUTTON_HOVER:BG_BUTTON,pos==i?ACCENT_CYAN:BORDER_SUBTLE);
            fit(g,choice.getName(),left+9,r.y+17,rowW-18,TEXT_PRIMARY);
            String sub=choice.getRarity().getLabel()+(choice==worn?"   [Equipped]":"");
            label(g,sub,left+9,r.y+35,pixelFont(14),RewardOverlayRenderer.rarityBorderColor(choice.getRarity()));
            int index=i;
            hits.add(new HitRegion(r,()->c.selectGear(index),null));
        }
        int y=268;
        if (item instanceof Accessory a) {
            Accessory old=p.accessory(slot);
            var change=a.preview(p);
            int hp=change.maxHp(), mp=change.maxMana();
            String delta=(hp==p.getMaxHp()?"":"Max HP  "+p.getMaxHp()+" -> "+hp+"    ")
                    +(mp==p.getMaxMana()?"":"Max Mana  "+p.getMaxMana()+" -> "+mp);
            fit(g,delta.isEmpty()?"Max HP and Mana unchanged":(remove?"If removed    ":"")+delta,left,y,w-30,ACCENT_GOLD);
            y=effect(g,(remove?"Wearing   ":"Gain   ")+a.getName()+"   "+a.kind().stat(),a.effect(),left,y+29,w-32,ACCENT_CYAN);
            if (!remove && old!=null)
                effect(g,"Lose   "+old.getName(),old.effect(),left,y+26,w-32,THORN_WARNING);
            if (!change.warning().isEmpty())
                fit(g,change.warning(),left,h-107,w-32,THORN_WARNING);
        } else {
            String stat=item instanceof Weapon weapon ? "ATK   "+p.getAttack()+" -> "+(p.getBaseAttack()+(remove?0:weapon.getAttackBonus()))
                    : "DEF   "+p.getDefense()+" -> "+(p.getBaseDefense()+(remove?0:p.effectiveArmorDefense(((Armor)item).getDefenseBonus())));
            if (!remove && item instanceof RangedWeapon ranged) {
                String before = worn instanceof RangedWeapon old ? old.shotDamage()+" -> " : "";
                stat = "Damage   "+before+ranged.shotDamage()+"     Range   "+ranged.shotRange();
            }
            fit(g,(remove?"If removed    ":"")+stat,left,y,w-30,ACCENT_GOLD);
            var def=EquipmentCatalog.findById(item.getArtId());
            y=effect(g,item.getSummary(),def==null?"":def.getDescription(),left,y+30,w-32,ACCENT_CYAN);
            if (!remove && worn!=null) effect(g,"Lose   "+worn.getName(),worn.getSummary(),left,y+26,w-32,THORN_WARNING);
        }
        button(g,new Rectangle(left,h-95,w-32,39),remove?"[Enter] Remove   (1 turn)":"[Enter] Equip   (1 turn)",mouse,hits,c::wearSelected);
    }

    private static int effect(Graphics2D g,String title,String detail,int x,int y,int w,Color color) {
        fit(g,title,x,y,w,color);
        g.setFont(FONT_PIXEL_SMALL);
        for(String line:wrapText(detail,g.getFontMetrics(),w))
            label(g,line,x,y+=20,FONT_PIXEL_SMALL,TEXT_PRIMARY);
        return y;
    }

    private static void button(Graphics2D g,Rectangle r,String text,Point mouse,List<HitRegion> hits,Runnable click) {
        drawFlatButton(g,r,text,r.contains(mouse),false,BORDER_STRONG,FONT_PIXEL_SMALL_BOLD);
        hits.add(new HitRegion(r,click,null));
    }

    private static void fit(Graphics2D g,String text,int x,int y,int width,Color color) {
        int size=16;
        while(size>12 && textWidth(g.getFontMetrics(pixelFont(size)),text)>width) size--;
        label(g,text,x,y,pixelFont(size),color);
    }

    private static void label(Graphics2D g,String text,int x,int y,Font font,Color color) {
        g.setColor(color);
        g.setFont(font);
        drawText(g,text,x,y);
    }
}

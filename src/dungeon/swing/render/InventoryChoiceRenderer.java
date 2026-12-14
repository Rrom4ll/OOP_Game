package dungeon.swing.render;

import dungeon.game.InventoryDecision;
import dungeon.item.Armor;
import dungeon.item.Bomb;
import dungeon.item.Item;
import dungeon.item.ManaPotion;
import dungeon.item.Potion;
import dungeon.item.Weapon;
import dungeon.swing.GameController;

import java.awt.*;
import java.util.List;

/** Explicit, keyboard/mouse equivalent confirmation. Merely selecting never deletes an item. */
final class InventoryChoiceRenderer {
    void paint(Graphics2D g,int w,int h,GameController c,Point hover,List<OverlayRenderer.HitRegion> hits) {
        InventoryDecision decision=c.getGame().getInventoryDecision();if(decision==null) return;
        boolean discard=decision.kind()==InventoryDecision.Kind.DISCARD;
        Rectangle box=new Rectangle((w-Math.min(900,w-48))/2,64,Math.min(900,w-48),Math.min(590,h-140));
        UiTheme.drawRetroFrame(g,box,UiTheme.BG_CARD,UiTheme.ACCENT_SILVER);
        g.setFont(UiTheme.FONT_PIXEL_TITLE);g.setColor(UiTheme.TEXT_PRIMARY);
        UiTheme.drawText(g,discard?"Discard permanently?":"Bag full",box.x+24,box.y+38);
        OverlayRenderer.paintItemName(g,decision.item(),new Rectangle(box.x+24,box.y+56,box.width-48,32),UiTheme.FONT_PIXEL_LARGE);
        g.setFont(UiTheme.FONT_PIXEL_BODY);g.setColor(UiTheme.TEXT_SECONDARY);
        String offer = shortStat(decision.item());
        if (decision.item() instanceof dungeon.item.Accessory a) {
            g.setFont(UiTheme.FONT_PIXEL_SMALL);
            offer = a.getRarity().getLabel() + "    " + a.getSummary() + "    " + a.effect();
        }
        UiTheme.drawText(g,offer,box.x+24,box.y+112);
        int foot=box.y+box.height-60;
        Rectangle art=new Rectangle(box.x+box.width-260,box.y+140,220,Math.max(30,foot-box.y-170));
        ItemArtPainter.paint(g,decision.item().getArtId(),art);
        if(discard) {
            g.setFont(UiTheme.FONT_PIXEL_BODY);g.setColor(UiTheme.ACCENT_RED);
            UiTheme.drawText(g,"This item will be lost.",box.x+24,box.y+130);
        } else {
            var rows=c.getInventoryReplacementRows();
            Rectangle list=new Rectangle(box.x+24,box.y+140,box.width-304,Math.max(36,foot-box.y-164));
            int selected=Math.min(c.getInventoryChoiceIndex(),Math.max(0,rows.size()-1));
            int visible=Math.max(1,list.height/40),first=Math.max(0,Math.min(selected-visible/2,rows.size()-visible));
            Graphics2D listG=(Graphics2D)g.create();listG.clip(list);
            try {
                for(int i=first;i<Math.min(rows.size(),first+visible);i++) {
                    var row=rows.get(i);final int index=i;
                    Rectangle target=new Rectangle(list.x,list.y+(i-first)*40,list.width-4,36);
                    UiTheme.drawBox(listG,target,i==selected?UiTheme.BG_BUTTON_ACTIVE:UiTheme.BG_PANE,
                            i==selected?UiTheme.ACCENT_CYAN:UiTheme.BORDER_SUBTLE);
                    OverlayRenderer.paintItemName(listG,row.item(),new Rectangle(target.x+6,target.y+4,target.width-190,28),UiTheme.FONT_PIXEL_BODY);
                    listG.setFont(UiTheme.FONT_PIXEL_SMALL);listG.setColor(UiTheme.TEXT_SECONDARY);
                    UiTheme.drawText(listG,shortStat(row.item()),target.x+target.width-176,target.y+24);
                    hits.add(new OverlayRenderer.HitRegion(target,()->c.selectInventoryReplacement(index),null));
                }
            } finally { listG.dispose(); }
            if(!rows.isEmpty()) {
                g.setFont(UiTheme.FONT_PIXEL_SMALL);g.setColor(UiTheme.ACCENT_RED);
                UiTheme.drawText(g,"The selected item will be discarded.",box.x+24,foot-12);
            }
        }
        Rectangle cancel=new Rectangle(box.x+24,foot,box.width/2-36,38);
        Rectangle confirm=new Rectangle(box.x+box.width/2+12,foot,box.width/2-36,38);
        UiTheme.drawFlatButton(g,cancel,discard?"[Esc] Keep":"[Esc] Don't take",hover!=null&&cancel.contains(hover),false,UiTheme.BORDER_STRONG,UiTheme.FONT_PIXEL_MED);
        UiTheme.drawFlatButton(g,confirm,discard?"[Enter] Discard":"[Enter] Replace",hover!=null&&confirm.contains(hover),false,UiTheme.ACCENT_RED,UiTheme.FONT_PIXEL_MED);
        hits.add(new OverlayRenderer.HitRegion(cancel,c::declineInventoryChoice,null));
        hits.add(new OverlayRenderer.HitRegion(confirm,c::confirmInventoryChoice,null));
    }
    private static String shortStat(Item item) {
        if (item instanceof dungeon.item.Accessory a) return a.getRarity().getLabel()+"   "+a.kind().stat();
        if (item instanceof dungeon.item.RangedWeapon gun) return gun.shotDamage() + " damage / shot";
        if(item instanceof Weapon weapon) return "ATK +"+weapon.getAttackBonus();
        if(item instanceof Armor armor) return "DEF +"+armor.getDefenseBonus();
        if(item instanceof Potion potion) return "HP +"+potion.getHealAmount();
        if(item instanceof ManaPotion potion) return "Mana +"+potion.getManaAmount();
        return item instanceof Bomb bomb ? "Damage " + bomb.getDamage() : item.getSummary();
    }

}

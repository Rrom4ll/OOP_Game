package dungeon.game;

import dungeon.item.Item;

/** Pending choice owns item identities only; no item is removed before explicit confirmation. */
public record InventoryDecision(Kind kind,Item item,int x,int y,boolean turnPaid) {
    public enum Kind { FLOOR, REWARD, DISCARD }
    static InventoryDecision floor(Item item,int x,int y,boolean paid) {
        return new InventoryDecision(Kind.FLOOR,item,x,y,paid);
    }
    static InventoryDecision reward(Item item) {
        return new InventoryDecision(Kind.REWARD,item,-1,-1,true);
    }
}

package dungeon;

import java.util.List;

/** Pending choice owns item identities only; no item is removed before explicit confirmation. */
public record InventoryDecision(Kind kind,Item item,List<Item> members,int x,int y,boolean turnPaid) {
    public enum Kind { FLOOR, REWARD, DISCARD }
    public InventoryDecision { members=List.copyOf(members); }
    static InventoryDecision floor(Item item,int x,int y,boolean paid) {
        return new InventoryDecision(Kind.FLOOR,item,List.of(),x,y,paid);
    }
    static InventoryDecision reward(Item item) {
        return new InventoryDecision(Kind.REWARD,item,List.of(),-1,-1,true);
    }
}

package dungeon;

/** Run-long bag growth. A null category means every storage category; keys remain exempt. */
public final class CapacityRewardDefinition implements RewardDefinition {
    private final InventoryPolicy.Category category;
    public CapacityRewardDefinition(InventoryPolicy.Category category) {
        if(category==InventoryPolicy.Category.KEY) throw new IllegalArgumentException("Keys never use bag capacity");
        this.category=category;
    }
    public String getId() { return "status_capacity_"+(category==null?"all":category.name().toLowerCase(java.util.Locale.ROOT)); }
    public String getName() { return (category==null?"All":category==InventoryPolicy.Category.WEAPON?"Weapon":category==InventoryPolicy.Category.ARMOR?"Armor":"Consumable")+" Capacity"; }
    public RewardCategory getCategory() { return RewardCategory.STATUS; }
    public boolean isEligible(Player p,RewardConfig config) { return p!=null && p.isAlive(); }
    public boolean supportsRarity(RewardRarity rarity) { return category!=null || rarity!=RewardRarity.NORMAL; }
    public RewardCard createCard(RewardRarity rarity,RewardConfig config) {
        int amount=rarity.ordinal()+1;
        return new RewardCard(getId(),getName(),"More bag slots for this run.",RewardCategory.STATUS,rarity,amount) {
            public String getHeadlineDelta() { return "+"+amount+(category==null?" Each":" Slots"); }
            public RewardPreview preview(Player p) {
                return new RewardPreview(category==null?"All bag slots":"Bag slots",capacityText(p,0),capacityText(p,amount),getHeadlineDelta());
            }
            String apply(Player p) {
                if(p==null || !p.isAlive()) return "Cannot upgrade while defeated.";
                for(InventoryPolicy.Category c:InventoryPolicy.Category.values())
                    if(c!=InventoryPolicy.Category.KEY && (category==null || c==category)) p.increaseInventoryCapacity(c,amount);
                return getName()+" "+getHeadlineDelta()+" ("+capacityText(p,0)+").";
            }
        };
    }
    private String capacityText(Player p,int add) {
        if(category!=null) return ""+((long)p.getInventoryCapacity(category)+add);
        return ((long)p.getInventoryCapacity(InventoryPolicy.Category.WEAPON)+add)+"/"
                +((long)p.getInventoryCapacity(InventoryPolicy.Category.ARMOR)+add)+"/"
                +((long)p.getInventoryCapacity(InventoryPolicy.Category.CONSUMABLE)+add);
    }
}

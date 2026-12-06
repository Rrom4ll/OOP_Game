package dungeon.world;

import dungeon.enemy.Enemy;
import dungeon.enemy.PursuerBehavior;
import dungeon.item.Armor;
import dungeon.item.Item;
import dungeon.item.KeyItem;
import dungeon.item.ManaPotion;
import dungeon.item.Potion;
import dungeon.item.Weapon;
import dungeon.reward.RewardConfig;
import dungeon.reward.RewardRarity;
import dungeon.reward.RiskRewardConfig;

import java.util.*;

/** Two compact wards for F1-2. Reserved routes keep every random layout solvable. */
final class CompactFloorGenerator implements DungeonMapFactory {
    private final RiskRewardConfig risk;
    CompactFloorGenerator(RiskRewardConfig risk) { this.risk = risk; }
    @Override public DungeonMap createMap(long seed, RewardConfig rewards) {
        int w=17, h=13;
        Random topology=new Random(ProceduralDungeonGenerator.mix64(seed ^ 0x624791L));
        Random placement=new Random(ProceduralDungeonGenerator.mix64(seed ^ 0x975341L));
        Random types=new Random(ProceduralDungeonGenerator.mix64(seed ^ 0x753192L));
        RewardConfig cfg=rewards == null ? RewardConfig.DEFAULT : rewards;
        boolean[][] walls=new boolean[h][w], reserved=new boolean[h][w];
        String[][] zones=new String[h][w]; Item[][] items=new Item[h][w];
        int gate=3+topology.nextInt(7);
        for(int y=0;y<h;y++) for(int x=0;x<w;x++) {
            walls[y][x]=x==0||y==0||x==w-1||y==h-1||x==8&&y!=gate;
            zones[y][x]=x<8 ? "ENTRY WARD" : "DESCENT CHAMBER";
        }
        // A cross in each room preserves routes around pillars and all chest obstacles.
        for(int y=1;y<h-1;y++) { reserved[y][2]=true; reserved[y][14]=true; }
        for(int x=1;x<w-1;x++) { reserved[2][x]=true; reserved[gate][x]=true; }
        items[8][2]=new Weapon("Iron Sword",'W',5);
        items[9][3]=new Armor("Leather Armor",'A',2);
        items[6][1]=new Potion("Healing Potion",'!',10);
        items[3][13]=new Potion("Healing Potion",'!',10);
        items[9][6]=new ManaPotion(RewardRarity.NORMAL);
        items[2][6]=new KeyItem("Copper Key",'k',"copper","Copper Door");
        List<Door> doors=List.of(new Door(8,gate,"Copper Door",'K',"copper"));
        List<Enemy> enemies=new ArrayList<>();
        enemies.add(new Enemy("compact_1",5,3,"Goblin",12,5,5,1,PursuerBehavior.INSTANCE));
        enemies.add(new Enemy("compact_2",12,5,"Goblin",12,5,5,1,PursuerBehavior.INSTANCE));
        List<Chest> chests=new ArrayList<>();
        if(risk.isEnableEliteRooms()) {
            enemies.add(Enemy.createEliteGoblin("compact_elite",12,9,"Elite Goblin",risk));
            for(int y=8;y<=11;y++) for(int x=11;x<=13;x++) reserved[y][x]=true;
        }
        // Chest cells are off the guaranteed route. Their adjacent cells are also reserved.
        List<int[]> candidates=new ArrayList<>();
        for(int y=3;y<h-2;y++) for(int x=4;x<w-2;x++)
            if(x!=8 && !reserved[y][x] && items[y][x]==null
                    && !(x==5&&y==3) && !(x==12&&y==5)) candidates.add(new int[]{x,y});
        Collections.shuffle(candidates,placement);
        for(int[] p:candidates) {
            if(chests.size()==2) break;
            if(chests.stream().anyMatch(c -> Math.abs(c.getX()-p[0])+Math.abs(c.getY()-p[1])<3)) continue;
            String id="compact_chest_"+chests.size(); ChestType type=cfg.rollChestType(types);
            chests.add(chests.isEmpty() && risk.isEnableCursedChests()
                    ? Chest.createCursed(id,p[0],p[1],type,risk.rollCurseSpec(placement))
                    : new Chest(id,p[0],p[1],type));
            for(int yy=p[1]-1;yy<=p[1]+1;yy++) for(int xx=p[0]-1;xx<=p[0]+1;xx++) reserved[yy][xx]=true;
        }
        if(risk.isEnableEliteRooms()) chests.add(Chest.createEliteGuarded("compact_elite_chest",12,10,
                cfg.rollChestType(types),"compact_elite"));
        for(int y=1;y<h-1;y++) for(int x=1;x<w-1;x++) {
            if(items[y][x]!=null) {
                reserved[y][x]=true;
                for(Direction d:Direction.values()) reserved[y+d.getDy()][x+d.getDx()]=true;
            }
        }
        for(Enemy e:enemies) {
            reserved[e.getY()][e.getX()]=true;
            for(Direction d:Direction.values()) reserved[e.getY()+d.getDy()][e.getX()+d.getDx()]=true;
        }
        // Sparse isolated pillars cannot partition a room; never place adjacent obstacles.
        for(int y=3;y<h-2;y++) for(int x=3;x<w-2;x++) {
            if(walls[y][x]||reserved[y][x]||topology.nextInt(8)!=0) continue;
            boolean clear=true;
            for(int yy=y-1;yy<=y+1;yy++) for(int xx=x-1;xx<=x+1;xx++) if(walls[yy][xx]) clear=false;
            if(clear) walls[y][x]=true;
        }
        return DungeonMap.createGenerated(w,h,2,10,Direction.NORTH,14,2,seed,null,"Compact 17x13",
                false,false,1,0,walls,zones,items,doors,enemies,chests);
    }
}

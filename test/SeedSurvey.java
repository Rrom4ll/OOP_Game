import dungeon.enemy.Enemy;
import dungeon.game.Player;
import dungeon.item.*;
import dungeon.reward.*;
import dungeon.world.*;

import java.util.*;
import java.util.stream.IntStream;

/** Reproducible sample of the packaged game. Usage: java -cp game.jar test/SeedSurvey.java 10000 */
public final class SeedSurvey {
    private record Sample(String first, String second, String spawn, String boss,
                          int shops, int tables, int fallback, int offers, int slots) {}

    public static void main(String[] args) {
        int n = args.length == 0 ? 128 : Integer.parseInt(args[0]);
        if (n < 1) throw new IllegalArgumentException("Positive sample size required");
        long[] seeds = new SplittableRandom(20261213).longs(SeedCode.LEGACY_SPACE, SeedCode.SPACE)
                .distinct().limit(n).toArray();
        List<Sample> runs = Arrays.stream(seeds).parallel().mapToObj(SeedSurvey::survey).toList();
        int[] offers = runs.stream().mapToInt(Sample::offers).sorted().toArray();
        System.out.printf(Locale.ROOT, "%d seeds, %d floors, %d fallback, %d merchants, %d tables%n",
                n, 15L*n, runs.stream().mapToInt(Sample::fallback).sum(), runs.stream().mapToInt(Sample::shops).sum(),
                runs.stream().mapToInt(Sample::tables).sum());
        System.out.printf("F1 walls %d, F2 walls %d, start poses %d, F5 Warden %d, Dragon %d%n",
                runs.stream().map(Sample::first).distinct().count(), runs.stream().map(Sample::second).distinct().count(),
                runs.stream().map(Sample::spawn).distinct().count(), runs.stream().filter(s->s.boss.equals("Warden")).count(),
                runs.stream().filter(s->s.boss.equals("Dragon")).count());
        System.out.printf(Locale.ROOT, "F1-4 accessory offers mean %.3f median %d, none %d, all four slots %d%n",
                Arrays.stream(offers).average().orElseThrow(), offers[n/2], Arrays.stream(offers).filter(i->i==0).count(),
                runs.stream().filter(s->s.slots==4).count());
        var old = IntStream.rangeClosed(1,n).parallel().mapToObj(i -> layout(factory().createFloor(i,1,RewardConfig.DEFAULT))).distinct().count();
        System.out.printf("Legacy F1 walls %d/%d%n",old,n);
    }

    private static RunFloorFactory factory() {
        return new RunFloorFactory(new ProceduralDungeonGenerator(DungeonGenerationConfig.DEFAULT));
    }

    private static String layout(DungeonMap map) {
        StringBuilder cells = new StringBuilder();
        for (int y=1; y<map.getHeight()-1; y++) for (int x=1; x<map.getWidth()-1; x++)
            cells.append(map.isWall(x,y) ? '#' : '.');
        return cells.toString();
    }

    private static Sample survey(long seed) {
        String code = SeedCode.encode(seed);
        if (code.length()!=12 || SeedCode.parse(code)!=seed) throw new AssertionError("Code " + seed);
        RunFloorFactory floors = factory();
        Player player = new Player(0,0,Direction.EAST);
        RewardGenerator rewards = new RewardGenerator();
        int shops=0,tables=0,fallback=0,offers=0;
        var slots=EnumSet.noneOf(EquipmentSlot.class);
        String first="",second="",spawn="",boss="";
        for (int floor=1; floor<=15; floor++) {
            try {
                // Includes FloorValidator before and after stations and loose drops are placed.
                DungeonMap map = floors.createFloor(seed,floor,RewardConfig.DEFAULT);
                if (map.isFallbackUsed()) fallback++;
                if (floor%5==0) {
                    if (!map.isStairsSealed() || map.getMerchant()!=null || map.getFusionTable()!=null)
                        throw new AssertionError("Invalid boss arena");
                    if (floor==5) boss = map.getWarden()!=null ? "Warden" : "Dragon";
                    if (floor==10 && (map.getDragon()!=null)!=boss.equals("Warden")
                            || floor==15 && map.getTreantArena()==null) throw new AssertionError("Boss rotation");
                    continue;
                }
                if (floor==1) {
                    first=layout(map);
                    spawn=map.getStartX()+","+map.getStartY()+","+map.getStartDirection();
                }
                if (floor==2) second=layout(map);
                if (floor<=2) {
                    if (map.getChests().size()!=3) throw new AssertionError("Missing compact chest");
                    for (Enemy e:map.getEnemies()) {
                        if (Math.abs(e.getX()-map.getStartX())+Math.abs(e.getY()-map.getStartY())<5)
                            throw new AssertionError("Enemy near spawn");
                    }
                }
                if (map.getFusionTable()!=null) tables++;
                if (map.getMerchant()!=null) {
                    shops++;
                    var accessories=map.getMerchant().getOffers().stream().map(o->o.item())
                            .filter(i->i instanceof Accessory).toList();
                    if (accessories.size()!=1) throw new AssertionError("Merchant stock");
                    if (floor<=4) {
                        slots.add(((Accessory)accessories.getFirst()).kind().slot);
                        offers++;
                    }
                }
                if (floor<=4) for (Chest chest:map.getChests()) {
                    RewardOffer offer=chest.open(player,rewards,chest.offerRng(seed,floor),RiskRewardConfig.DEFAULT);
                    if (offer==null || offer.getSource()!=RewardSource.EQUIPMENT_CHEST) continue;
                    for (int i=0; i<3; i++) {
                        offer.revealCard(i);
                        if (((EquipmentRewardCard)offer.getRevealedCard(i)).createItem() instanceof Accessory a) {
                            slots.add(a.kind().slot);
                            offers++;
                        }
                    }
                }
            } catch (RuntimeException | AssertionError failure) {
                throw new AssertionError(code+" F"+floor,failure);
            }
        }
        return new Sample(first,second,spawn,boss,shops,tables,fallback,offers,slots.size());
    }
}

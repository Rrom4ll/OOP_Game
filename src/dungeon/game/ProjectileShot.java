package dungeon.game;

import dungeon.item.Ammunition;
import dungeon.item.Firearm;

import java.util.List;

/** Presentation snapshot for a completed shot; game rules run before the animation. */
public record ProjectileShot(Ammunition.Family family, Ammunition.Effect effect, Firearm.Model firearm,
                             int fromX, int fromY, List<Lane> lanes, List<Impact> impacts) {
    public record Lane(int x, int y) {}
    public record Impact(String name, int x, int y, int damage, boolean defeated) {}

    public ProjectileShot {
        lanes = List.copyOf(lanes);
        impacts = List.copyOf(impacts);
    }
}

package dungeon.game;

import dungeon.item.Item;
import dungeon.world.Direction;

/** Fixture operations for integration tests spanning more than one package. */
public final class PlayerTestAccess {
    private PlayerTestAccess() {}

    public static void relocate(Player player, int x, int y, Direction direction) {
        player.relocate(x, y, direction);
    }

    public static Item fuseItems(Player player, Item first, Item second) {
        return player.fuseItems(first, second);
    }
}

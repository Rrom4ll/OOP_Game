package dungeon.item;

import dungeon.game.Player;
import dungeon.reward.RewardRarity;

public class KeyItem extends Item {
    private final String keyType;
    private final String doorName;

    public KeyItem(String name, char symbol, String keyType, String doorName) {
        super(name, symbol, "key", RewardRarity.NORMAL, "key_" + keyType.toLowerCase(java.util.Locale.ROOT));
        this.keyType = keyType;
        this.doorName = doorName;
    }

    public String getKeyType() {
        return keyType;
    }

    public String getDoorName() {
        return doorName;
    }

    @Override
    public String getSummary() {
        return "Unlocks " + doorName;
    }

    @Override
    public String useFromInventory(Player player) {
        return getName() + ": Unlocks the " + doorName + ". Face the door and press W to unlock it.";
    }
}

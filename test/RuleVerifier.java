import dungeon.cli.RenderSize;
import dungeon.cli.Renderer;
import dungeon.enemy.Enemy;
import dungeon.game.Game;
import dungeon.game.GameMode;
import dungeon.game.Player;
import dungeon.world.Direction;
import dungeon.world.Door;
import dungeon.world.DungeonMap;

public class RuleVerifier {
    private static int passed = 0;

    public static void main(String[] args) {
        verifyMapAndStart();
        verifyInvalidInputAndRotation();
        verifyEquipmentPotionAndMapDiscovery();
        verifyDoorLockingAndCombatLevelUp();
        verifyGameOverAndReset();
        verifyEofExit();
        verifyAllRenderSizesAndModes();
        System.out.println("RuleVerifier: ALL " + passed + " checks passed.");
    }

    private static void verifyMapAndStart() {
        Game g = TestFixtures.surgeFixture();
        DungeonMap m = g.getMap();
        Player p = g.getPlayer();

        assertEquals(444, m.getTraversableCellCount(), "Traversable/clearable cells must be 444");
        assertEquals(3, p.getX(), "Start X");
        assertEquals(21, p.getY(), "Start Y");
        assertEquals(Direction.NORTH, p.getDirection(), "Start direction NORTH");
        assertEquals(1, p.getLevel(), "Start level");
        assertEquals(20, p.getHp(), "Start HP");
        assertEquals(20, p.getMaxHp(), "Start maxHP");
        assertEquals(0, p.getExp(), "Start EXP");
        assertEquals(2, p.getAttack(), "Start ATK");
        assertEquals(0, p.getDefense(), "Start DEF");
        assertTrue(p.getInventory().isEmpty(), "Start inventory empty");
        assertTrue(p.getEquippedWeapon() == null, "No starting weapon");
        assertTrue(p.getEquippedArmor() == null, "No starting armor");
        assertEquals(11, m.countRemainingFloorItems(), "11 floor items (sword, armor, 4 HP potions, 2 Mana potions, 3 keys)");
        assertEquals(3, m.getDoors().size(), "3 locked doors");
        assertEquals(6, m.getEnemies().size(), "6 goblins");
        assertEquals(4, m.getChests().size(), "4 world chests");
        assertEquals(0, g.getWorldTurn(), "Start worldTurn is 0");
        assertTrue(m.getEnemyById("goblin_4").isGuard(), "Goblin 4 (Silver) is stationary Guard");
        assertTrue(m.getEnemyById("goblin_6").isGuard(), "Goblin 6 (Iron) is stationary Guard");
        assertFalse(m.getEnemyById("goblin_1").isGuard(), "Goblin 1 is Pursuer");
    }

    private static void verifyInvalidInputAndRotation() {
        Game g = TestFixtures.surgeFixture();
        Player p = g.getPlayer();
        g.handleCommand("");
        g.handleCommand("   ");
        g.handleCommand("S");
        g.handleCommand("X");
        g.handleCommand("teleport 28 3");
        assertEquals(3, p.getX(), "Invalid input keeps X");
        assertEquals(21, p.getY(), "Invalid input keeps Y");
        assertEquals(Direction.NORTH, p.getDirection(), "Invalid input keeps direction");
        assertEquals(0, g.getWorldTurn(), "Invalid input and S retreat consume 0 world turns");

        // Case-insensitive + whitespace trimming; turning consumes 1 world turn each
        g.handleCommand("  d ");
        assertEquals(Direction.EAST, p.getDirection(), "Turn right to EAST");
        assertEquals(1, g.getWorldTurn(), "Turn right consumes 1 world turn");
        g.handleCommand("  a\t");
        assertEquals(Direction.NORTH, p.getDirection(), "Turn left back to NORTH");
        assertEquals(2, g.getWorldTurn(), "Turn left consumes 1 world turn");
    }

    private static void verifyEquipmentPotionAndMapDiscovery() {
        Game g = TestFixtures.surgeFixture();
        Player p = g.getPlayer();
        DungeonMap m = g.getMap();
        Renderer renderer = new Renderer();

        // Undiscovered distant tiles must not be revealed at start
        assertFalse(m.isDiscovered(3, 2), "Copper key tile undiscovered at start");
        assertFalse(m.isDiscovered(28, 3), "Stairs undiscovered at start");

        // Walk to Healing Potion at (7, 20): from (3,21) NORTH -> W to (3,20), D (EAST), W*4 to (7,20)
        runCommands(g, "W", "D", "W", "W", "W", "W");
        assertEquals(7, p.getX(), "Reached potion X");
        assertEquals(20, p.getY(), "Reached potion Y");
        assertEquals(1, p.getInventory().size(), "Picked up potion");
        assertTrue(m.getFloorItemAt(7, 20) == null, "Potion removed from map");

        // Step away and step back: never collect twice
        runCommands(g, "A", "W", "A", "A", "W");
        assertEquals(1, p.getInventory().size(), "Cannot collect potion twice");

        // Try using potion at full HP -> must NOT consume
        runCommands(g, "I", "1", "0");
        assertEquals(GameMode.EXPLORE, g.getMode(), "Returned from inventory");
        assertEquals(20, p.getHp(), "HP remains 20");
        assertEquals(1, p.getInventory().size(), "Potion not consumed at full HP");

        // Walk to Iron Sword at (3, 15):
        // From (7,20) SOUTH -> D (WEST), W*5 to (2,20), D (NORTH), W*5 to (2,15), D (EAST), W to (3,15)
        runCommands(g, "D", "W", "W", "W", "W", "W", "D", "W", "W", "W", "W", "W", "D", "W");
        assertEquals(3, p.getX(), "Reached sword X");
        assertEquals(15, p.getY(), "Reached sword Y");
        assertEquals(2, p.getInventory().size(), "Inventory has potion + sword");
        assertTrue(p.getEquippedWeapon() == null, "First carried weapon must NOT auto-equip");
        assertEquals(2, p.getAttack(), "ATK still 2 before equipping");

        String frameBeforeEquip = String.join("\n", renderer.render(g, RenderSize.LARGE));
        // The same inventory slot toggles equipment without consuming the item.
        runCommands(g, "I", "2");
        assertEquals("Iron Sword", p.getEquippedWeapon().getName(), "Iron Sword equipped");
        assertEquals(7, p.getAttack(), "ATK = 2 + 5 while equipped");
        g.handleCommand("2");
        assertTrue(p.getEquippedWeapon() == null, "Same slot unequips Iron Sword");
        assertEquals(2, p.getAttack(), "Unequipping restores base ATK");
        assertEquals(2, p.getInventory().size(), "Unequipped sword stays in inventory");
        assertTrue(g.getLastMessage().contains("Unequipped Iron Sword"), "Core reports unequip");
        runCommands(g, "2", "0");
        assertEquals(7, p.getAttack(), "Re-equipping applies the bonus once");
        String frameAfterEquip = String.join("\n", renderer.render(g, RenderSize.LARGE));
        assertFalse(frameBeforeEquip.equals(frameAfterEquip), "Equipped sword updates rendered view/HUD");

        // Open explored map: verify collected items are not shown, player marker accurate, M/0 closes
        g.handleCommand("M");
        assertEquals(GameMode.MAP, g.getMode(), "Entered map mode");
        String mapFrame = String.join("\n", renderer.render(g, RenderSize.LARGE));
        assertTrue(mapFrame.contains("@>"), "Player facing EAST marker rendered on map");
        assertTrue(mapFrame.contains("??"), "Unexplored tiles rendered as ??");
        g.handleCommand("0");
        assertEquals(GameMode.EXPLORE, g.getMode(), "0 exits map mode");
    }

    private static void verifyDoorLockingAndCombatLevelUp() {
        Game g = TestFixtures.surgeFixture();
        Player p = g.getPlayer();
        DungeonMap m = g.getMap();

        // Walk to Sword (3,15), equip it, walk to Armor (8,13), equip it
        // From (3,21) NORTH -> W*3(3,18), A(WEST), W(2,18), D(NORTH), W*3(2,15), D(EAST), W(3,15)
        runCommands(g, "W", "W", "W", "A", "W", "D", "W", "W", "W", "D", "W");
        assertEquals(3, p.getX(), "At sword");
        assertEquals(15, p.getY(), "At sword Y");
        runCommands(g, "I", "1", "0"); // equip Iron Sword (ATK 7)

        // Go to Armor (8,13): A(NORTH), W*2(3,13), D(EAST), W*5(8,13)
        runCommands(g, "A", "W", "W", "D", "W", "W", "W", "W", "W");
        assertEquals(8, p.getX(), "At armor X");
        assertEquals(13, p.getY(), "At armor Y");
        runCommands(g, "I", "2");
        assertEquals(2, p.getDefense(), "Leather Armor gives DEF 2");
        g.handleCommand("2");
        assertTrue(p.getEquippedArmor() == null, "Same slot unequips Leather Armor");
        assertEquals(0, p.getDefense(), "Unequipping restores DEF 0");
        assertEquals(7, p.getAttack(), "Removing armor preserves equipped weapon");
        assertEquals(2, p.getInventory().size(), "Unequipped armor stays in inventory");
        runCommands(g, "2", "0");
        assertEquals(2, p.getDefense(), "Re-equipping armor applies the bonus once");

        // Go to Copper Door (11,7) BEFORE getting Copper Key:
        // From (8,13) EAST -> D(SOUTH), W(8,14), A(EAST), W(9,14), A(NORTH), W*7(9,7), D(EAST), W(10,7)
        runCommands(g, "D", "W", "A", "W", "A", "W", "W", "W", "W", "W", "W", "W", "D", "W");
        assertEquals(10, p.getX(), "Adjacent to Copper Door X");
        assertEquals(7, p.getY(), "Adjacent to Copper Door Y");
        Door copperDoor = m.getDoorAt(11, 7);
        assertFalse(copperDoor.isOpen(), "Copper Door starts locked");
        g.handleCommand("W"); // try without key
        assertFalse(copperDoor.isOpen(), "Copper Door stays locked without key");
        assertEquals(10, p.getX(), "Player stays at (10,7) when door locked");

        // Fight pursuing Goblin 1: after approaching (10,7), Goblin 1 closed in to (8,7);
        // turning around (A, A) lets Goblin 1 step to (9,7) and enter windup directly in front of (10,7) WEST.
        runCommands(g, "A", "A");
        assertEquals(10, p.getX(), "Facing pursuing Goblin 1 X");
        assertEquals(7, p.getY(), "Facing pursuing Goblin 1 Y");
        assertEquals(Direction.WEST, p.getDirection(), "Facing WEST toward Goblin 1");
        Enemy gob1 = m.getLivingEnemyAt(9, 7);
        assertTrue(gob1 != null && "goblin_1".equals(gob1.getId()), "Goblin 1 pursued to (9,7)");
        assertTrue(gob1.isWindingUp(), "Goblin 1 wound up before striking");

        // Opening inventory / map / invalid input / S does NOT advance world turn or cause free enemy attacks
        int turnBeforeMenus = g.getWorldTurn();
        runCommands(g, "I", "0", "M", "0", "BADCMD", "S");
        assertEquals(turnBeforeMenus, g.getWorldTurn(), "Menus, invalid commands, and S consume 0 world turns");
        assertEquals(20, p.getHp(), "No free enemy attacks on I/M/invalid/S");

        // Attack 1: player deals 7 -> Goblin 12->5; wound-up Goblin strikes once max(1, 5-2)=3 -> Player 20->17; stays at (10,7)
        g.handleCommand("W");
        assertEquals(10, p.getX(), "Stay in place after attack 1");
        assertEquals(7, p.getY(), "Stay in place after attack 1 Y");
        assertEquals(5, gob1.getHp(), "Goblin 1 HP 12 - 7 = 5");
        assertEquals(17, p.getHp(), "Player HP 20 - 3 = 17 (single strike from unified enemy phase)");

        // Attack 2 (killing blow): player deals 5 actual -> Goblin dies, NO counterattack, +5 EXP, stays at (10,7)!
        g.handleCommand("W");
        assertFalse(gob1.isAlive(), "Goblin 1 defeated");
        assertTrue(m.getLivingEnemyAt(9, 7) == null, "Goblin 1 tile cleared");
        assertEquals(10, p.getX(), "Stay in original cell even when enemy dies");
        assertEquals(7, p.getY(), "Stay in original cell Y even when enemy dies");
        assertEquals(17, p.getHp(), "Dead enemy deals NO counterattack");
        assertEquals(5, p.getExp(), "Granted 5 EXP once");

        // Now go get Copper Key at (3,2):
        // From (10,7) WEST -> W*4(6,7), D(NORTH), W(6,6), A(WEST), W*3(3,6), D(NORTH), W*4(3,2)
        runCommands(g, "W", "W", "W", "W", "D", "W", "A", "W", "W", "W", "D", "W", "W", "W", "W");
        assertEquals(3, p.getX(), "Picked up Copper Key X");
        assertEquals(2, p.getY(), "Picked up Copper Key Y");
        assertEquals(1, p.countKeys("copper"), "Carrying 1 Copper Key");

        // Inspecting Copper Key in inventory does NOT consume it or advance world turn
        int turnBeforeInspect = g.getWorldTurn();
        runCommands(g, "I", "3", "0");
        assertEquals(1, p.countKeys("copper"), "Inspecting key in inventory does not consume it");
        assertEquals(turnBeforeInspect, g.getWorldTurn(), "Inspecting key consumes 0 world turns");

        // Return to (10,7) facing EAST and unlock Copper Door:
        // From (3,2) NORTH -> D,D (SOUTH), W*4(3,6), A(EAST), W*3(6,6), D(SOUTH), W(6,7), A(EAST), W*4(10,7)
        runCommands(g, "D", "D", "W", "W", "W", "W", "A", "W", "W", "W", "D", "W", "A", "W", "W", "W", "W");
        assertEquals(10, p.getX(), "Back at Copper Door X");
        assertEquals(7, p.getY(), "Back at Copper Door Y");
        g.handleCommand("W"); // unlock Copper Door
        assertTrue(copperDoor.isOpen(), "Copper Door unlocked");
        assertEquals(0, p.countKeys("copper"), "Copper Key consumed on unlock");
        assertEquals(10, p.getX(), "Unlocking stops in original cell");
        g.handleCommand("W"); // walk into opened doorway
        assertEquals(11, p.getX(), "Walked into unlocked Copper Door tile");

        // Pick up Healing Potion at (14,8) and test actual healing (HP 17 -> 20 capped at maxHp):
        // From (11,7) EAST -> W*3(14,7), D(SOUTH), W(14,8)
        runCommands(g, "W", "W", "W", "D", "W");
        assertEquals(14, p.getX(), "At potion (14,8) X");
        assertEquals(8, p.getY(), "At potion (14,8) Y");
        assertEquals(3, p.getInventory().size(), "Inventory: Sword, Armor, Potion");
        runCommands(g, "I", "3", "0");
        assertEquals(20, p.getHp(), "Potion healed 17 -> 20 (capped at maxHp 20)");
        assertEquals(2, p.getInventory().size(), "Potion consumed after healing");

        // Fight pursuing Goblin 2 (starts at (20,5)) to test LEVEL UP WITHOUT HEALING!
        // From (14,8) SOUTH -> A(EAST), W*6(20,8), A(NORTH) -> Goblin 2 stepped to (20,7) directly ahead!
        runCommands(g, "A", "W", "W", "W", "W", "W", "W", "A");
        assertEquals(20, p.getX(), "Facing Goblin 2 X");
        assertEquals(8, p.getY(), "Facing Goblin 2 Y");
        Enemy gob2 = m.getLivingEnemyAt(20, 7);
        assertTrue(gob2 != null && "goblin_2".equals(gob2.getId()), "Goblin 2 pursued to (20,7)");
        g.handleCommand("W"); // hit 1: Gob 12->5; Goblin 2 just moved on prior turn so enters WINDUP (HP stays 20)
        assertEquals(5, gob2.getHp(), "Goblin 2 HP 12 -> 5");
        assertTrue(gob2.isWindingUp(), "Goblin 2 enters windup before striking");
        runCommands(g, "A", "D"); // turn left (Goblin 2 strikes 20->17), turn right back NORTH (Goblin 2 winds up)
        assertEquals(17, p.getHp(), "HP 17 before killing blow");
        g.handleCommand("W"); // hit 2: kills Goblin 2 -> +5 EXP -> 10/10 -> LEVEL 2!
        assertEquals(2, p.getLevel(), "Leveled up to Level 2");
        assertEquals(21, p.getMaxHp(), "Small automatic MaxHP growth 20 -> 21");
        assertEquals(17, p.getHp(), "CRITICAL: Current HP remains unchanged (17) on level-up!");
        assertEquals(11, p.getMaxMana(), "Small automatic MaxMana growth 10 -> 11");
        assertEquals(0, p.getExp(), "EXP remainder is 0");
        assertEquals(15, p.getExpThreshold(), "Level 2 EXP threshold is 15");
        assertEquals(7, p.getAttack(), "Level 2 ATK = 2 base + 0 auto + 5 sword = 7");
        assertEquals(GameMode.REWARD, g.getMode(), "Level-up enters mandatory REWARD mode");
        assertTrue(g.hasPendingRewards(), "Mandatory level-up reward offer is pending");
        int turnDuringReward = g.getWorldTurn();
        g.handleCommand("W"); // blocked while reward pending
        assertEquals(GameMode.REWARD, g.getMode(), "Exploration blocked until reward is claimed");
        assertEquals(20, p.getX(), "Player cannot move while reward offer is pending");
        assertEquals(turnDuringReward, g.getWorldTurn(), "Blocked command during REWARD consumes 0 world turns");
        runCommands(g, "1", "2", "3", "1", "ENTER");
        assertEquals(GameMode.EXPLORE, g.getMode(), "Returns to EXPLORE after confirming reward");
        assertFalse(g.hasPendingRewards(), "Reward queue empty after claiming");
        assertEquals(turnDuringReward, g.getWorldTurn(), "Level-up reward reveal/select/confirm consumes 0 extra world turns");
    }

    private static void verifyGameOverAndReset() {
        Game g = TestFixtures.surgeFixture();
        Player p = g.getPlayer();

        // Walk empty-handed toward Goblin 1 (7,6):
        // From (3,21) NORTH -> W*3(3,18), A(WEST), W(2,18), D(NORTH), W*10(2,8), D(EAST), W*5(7,8)
        // Goblin 1 spots player at (6,8), moves to (7,7), and enters WINDUP when player reaches (7,8).
        runCommands(g, "W", "W", "W", "A", "W", "D",
                "W", "W", "W", "W", "W", "W", "W", "W", "W", "W",
                "D", "W", "W", "W", "W", "W");
        assertEquals(7, p.getX(), "At (7,8) unarmed adjacent to Goblin 1");
        assertEquals(8, p.getY(), "At (7,8) Y unarmed");
        assertTrue(g.getMap().getLivingEnemyAt(7, 7) != null, "Goblin 1 closed in to (7,7)");

        // Turning in place consumes world turns: 4 windup+strike cycles deal 5*4 = 20 damage (20 -> 15 -> 10 -> 5 -> 0)
        runCommands(g, "A", "D", "A", "D", "A", "D", "A");
        assertEquals(0, p.getHp(), "HP dropped to 0");
        assertEquals(GameMode.GAME_OVER, g.getMode(), "Game over mode triggered");

        // Gameplay actions blocked after Game Over
        int turnAtDeath = g.getWorldTurn();
        runCommands(g, "W", "A", "D", "I", "M");
        assertEquals(GameMode.GAME_OVER, g.getMode(), "Still in Game Over");
        assertEquals(7, p.getX(), "Cannot move during Game Over");
        assertEquals(turnAtDeath, g.getWorldTurn(), "World turn frozen on Game Over");

        // R resets completely fresh (including worldTurn, enemy home positions, HP, and AI state)
        g.handleCommand("R");
        assertEquals(GameMode.EXPLORE, g.getMode(), "Reset returns to EXPLORE");
        assertEquals(0, g.getWorldTurn(), "Reset clears worldTurn");
        assertEquals(3, g.getPlayer().getX(), "Reset X=3");
        assertEquals(21, g.getPlayer().getY(), "Reset Y=21");
        assertEquals(20, g.getPlayer().getHp(), "Reset HP=20");
        Enemy resetGob = g.getMap().getLivingEnemyAt(7, 6);
        assertTrue(resetGob != null && resetGob.getHp() == 12 && !resetGob.isAlerted() && !resetGob.isWindingUp(),
                "Goblin 1 restored to original spawn (7,6), full HP, and IDLE AI state on reset");
    }

    private static void verifyEofExit() {
        Game g = TestFixtures.surgeFixture();
        assertTrue(g.isRunning(), "Running initially");
        boolean still = g.handleCommand(null);
        assertFalse(still, "EOF returns false");
        assertFalse(g.isRunning(), "EOF stops game cleanly");
    }

    private static void verifyAllRenderSizesAndModes() {
        Renderer renderer = new Renderer();
        Game g = TestFixtures.surgeFixture();

        for (RenderSize size : RenderSize.values()) {
            // EXPLORE
            verifyFrameDimensions(renderer.render(g, size), size, "EXPLORE");
            // INVENTORY
            g.handleCommand("I");
            verifyFrameDimensions(renderer.render(g, size), size, "INVENTORY");
            g.handleCommand("0");
            // MAP
            g.handleCommand("M");
            String[] mapFrame = renderer.render(g, size);
            verifyFrameDimensions(mapFrame, size, "MAP");
            String mapJoined = String.join("\n", mapFrame);
            assertTrue(mapJoined.contains(" 0 "), size.getLabel() + " MAP shows row 0");
            assertTrue(mapJoined.contains("24 "), size.getLabel() + " MAP shows row 24");
            assertTrue(mapJoined.contains("@^/>/v/< You | ?? Unknown | ## Wall | K/L/M Locked | / Open | g Goblin"),
                    size.getLabel() + " MAP legend line 1 fits without truncation");
            assertTrue(mapJoined.contains("> Stairs | W Sword | A Armor | ! HP / ? Mana | k/l/m Keys | M/0 Back"),
                    size.getLabel() + " MAP legend line 2 fits without truncation");
            g.handleCommand("M");
            // REWARD
            Game rewardGame = TestFixtures.surgeFixture(101L);
            rewardGame.grantExp(10);
            verifyFrameDimensions(renderer.render(rewardGame, size), size, "REWARD_HIDDEN");
            rewardGame.handleCommand("1");
            verifyFrameDimensions(renderer.render(rewardGame, size), size, "REWARD_PARTIAL");
        }
    }

    private static void verifyFrameDimensions(String[] frame, RenderSize size, String context) {
        assertEquals(size.getRows(), frame.length, size.getLabel() + " " + context + " row count");
        for (int r = 0; r < frame.length; r++) {
            String line = frame[r];
            assertEquals(size.getCols(), line.length(),
                    size.getLabel() + " " + context + " col width on row " + r);
            for (int c = 0; c < line.length(); c++) {
                char ch = line.charAt(c);
                if (ch < 0x20 || ch > 0x7E) {
                    throw new AssertionError("Non-printable ASCII char 0x" + Integer.toHexString(ch)
                            + " at " + size.getLabel() + " " + context + " (" + r + "," + c + ")");
                }
            }
        }
    }

    private static void runCommands(Game g, String... cmds) {
        for (String c : cmds) {
            g.handleCommand(c);
        }
    }

    private static void assertEquals(Object expected, Object actual, String msg) {
        if ((expected == null && actual != null) || (expected != null && !expected.equals(actual))) {
            throw new AssertionError(msg + " | expected=" + expected + ", actual=" + actual);
        }
        passed++;
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
        passed++;
    }

    private static void assertFalse(boolean cond, String msg) {
        if (cond) {
            throw new AssertionError(msg);
        }
        passed++;
    }
}

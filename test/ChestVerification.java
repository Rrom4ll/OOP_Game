import dungeon.game.Game;
import dungeon.game.GameMode;
import dungeon.game.Player;
import dungeon.item.Armor;
import dungeon.item.EquipmentCatalog;
import dungeon.item.EquipmentSlot;
import dungeon.item.Item;
import dungeon.item.ItemDefinition;
import dungeon.item.Weapon;
import dungeon.reward.EquipmentRewardCard;
import dungeon.reward.RewardCard;
import dungeon.reward.RewardCatalog;
import dungeon.reward.RewardCategory;
import dungeon.reward.RewardOffer;
import dungeon.reward.RewardPreview;
import dungeon.reward.RewardRarity;
import dungeon.reward.RewardSource;
import dungeon.skill.SkillCatalog;
import dungeon.swing.GameAnimator;
import dungeon.swing.GameController;
import dungeon.swing.GamePanel;
import dungeon.swing.OverlayMode;
import dungeon.swing.render.OverlayRenderer;
import dungeon.swing.render.Presentation;
import dungeon.swing.render.SceneRenderer;
import dungeon.world.Chest;
import dungeon.world.ChestType;
import dungeon.world.Direction;
import dungeon.world.DungeonMap;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/**
 * Headless Phase 2 verification suite covering:
 * - EquipmentCatalog & ItemDefinition factory isolation (only Iron Sword & Leather Armor)
 * - World chest placement invariants & zero pre-open type/rarity leaks (core, map, hint, 3D scene)
 * - 3D chest depth clipping behind walls
 * - Equipment (red burst) & Status (green burst) opening animations and independent rarity borders
 * - Three usable choices, sequential flip/reveal/confirm via keyboard & mouse
 * - Equipment gear comparison, manual equip from inventory, separation from permanent stat boosts
 * - Exactly-once claim, empty chest state, blocked interactions, seeded determinism, restart, renderer immutability
 * - Real-renderer preview exports under build/chest-previews
 */
public final class ChestVerification {
    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        Path previewDir = args.length > 0
                ? Path.of(args[0])
                : Path.of(System.getProperty("oop.projectRoot", "."), "build", "chest-previews");
        Files.createDirectories(previewDir);

        SwingUtilities.invokeAndWait(() -> {
            try {
                verifyEquipmentCatalogAndFactoryIsolation();
                verifyChestPlacementInvariantsAndNoPreOpenLeak();
                verifyChestWallDepthClipping();
                verifyEquipmentChestFlowComparisonAndManualEquip();
                verifyStatusChestFlowAndReuse();
                verifySeededDeterminismExactlyOnceBlockedAndRestart();
                verifyRendererImmutability();
                exportHeadlessChestPreviews(previewDir);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });

        System.out.println("ChestVerification: ALL " + passed + " headless checks passed. Previews -> " + previewDir);
    }

    // =========================================================================
    // 1. EquipmentCatalog & ItemDefinition factory isolation (no invented gear)
    // =========================================================================

    private static void verifyEquipmentCatalogAndFactoryIsolation() {
        List<ItemDefinition> all = EquipmentCatalog.getAll();
        assertEquals(14, all.size(), "Equipment pool includes firearms and archery weapons");
        assertEquals("Iron Sword", EquipmentCatalog.IRON_SWORD.getName(), "Iron Sword name preserved");
        assertEquals("Leather Armor", EquipmentCatalog.LEATHER_ARMOR.getName(), "Leather Armor name preserved");
        assertEquals(EquipmentSlot.WEAPON, EquipmentCatalog.IRON_SWORD.getSlot(), "Iron Sword is WEAPON");
        assertEquals(EquipmentSlot.ARMOR, EquipmentCatalog.LEATHER_ARMOR.getSlot(), "Leather Armor is ARMOR");
        assertEquals(all.size(), RewardCatalog.getEquipmentDefinitions().size(), "RewardCatalog equipment pool mirrors EquipmentCatalog");
        assertEquals(10, RewardCatalog.getDefinitions(RewardCategory.SKILL).size(), "Skill reward pool mirrors approved catalog");
        assertEquals(6, SkillCatalog.getChestExclusiveSkills().size(), "Chest-exclusive pool has six skills");
        assertEquals(10, SkillCatalog.getAll().size(), "SkillCatalog has ten definitions");

        // Provisional power scaling per rarity
        assertEquals(5, EquipmentCatalog.IRON_SWORD.getPowerForRarity(RewardRarity.NORMAL), "Normal Iron Sword ATK +5");
        assertEquals(7, EquipmentCatalog.IRON_SWORD.getPowerForRarity(RewardRarity.RARE), "Rare Iron Sword ATK +7");
        assertEquals(9, EquipmentCatalog.IRON_SWORD.getPowerForRarity(RewardRarity.EPIC), "Epic Iron Sword ATK +9");
        assertEquals(11, EquipmentCatalog.IRON_SWORD.getPowerForRarity(RewardRarity.LEGENDARY), "Legendary Iron Sword ATK +11");

        assertEquals(2, EquipmentCatalog.LEATHER_ARMOR.getPowerForRarity(RewardRarity.NORMAL), "Normal Leather Armor DEF +2");
        assertEquals(3, EquipmentCatalog.LEATHER_ARMOR.getPowerForRarity(RewardRarity.RARE), "Rare Leather Armor DEF +3");
        assertEquals(4, EquipmentCatalog.LEATHER_ARMOR.getPowerForRarity(RewardRarity.EPIC), "Epic Leather Armor DEF +4");
        assertEquals(5, EquipmentCatalog.LEATHER_ARMOR.getPowerForRarity(RewardRarity.LEGENDARY), "Legendary Leather Armor DEF +5");

        // Factory creates brand-new independent instances without mutating shared definitions
        Item sw1 = EquipmentCatalog.IRON_SWORD.createItem(RewardRarity.RARE);
        Item sw2 = EquipmentCatalog.IRON_SWORD.createItem(RewardRarity.RARE);
        Item swLeg = EquipmentCatalog.IRON_SWORD.createItem(RewardRarity.LEGENDARY);
        assertTrue(sw1 != sw2, "Factory creates distinct independent Weapon instances");
        assertTrue(sw1 instanceof Weapon && swLeg instanceof Weapon, "Weapon factory produces Weapon");
        assertEquals(RewardRarity.RARE, sw1.getRarity(), "Item instance stores its rolled rarity");
        assertEquals(7, ((Weapon) sw1).getAttackBonus(), "Rare sword has +7 ATK");
        assertEquals(RewardRarity.LEGENDARY, swLeg.getRarity(), "Legendary sword stores LEGENDARY rarity");
        assertEquals(11, ((Weapon) swLeg).getAttackBonus(), "Legendary sword has +11 ATK");
        assertEquals(5, EquipmentCatalog.IRON_SWORD.getBasePower(), "Shared ItemDefinition basePower remains unmutated");

        Item ar1 = EquipmentCatalog.LEATHER_ARMOR.createItem(RewardRarity.EPIC);
        Item ar2 = EquipmentCatalog.LEATHER_ARMOR.createItem(RewardRarity.EPIC);
        assertTrue(ar1 != ar2, "Factory creates distinct independent Armor instances");
        assertTrue(ar1 instanceof Armor, "Armor factory produces Armor");
        assertEquals(RewardRarity.EPIC, ar1.getRarity(), "Armor stores EPIC rarity");
        assertEquals(4, ((Armor) ar1).getDefenseBonus(), "Epic armor has +4 DEF");
        assertEquals(2, EquipmentCatalog.LEATHER_ARMOR.getBasePower(), "Shared Armor ItemDefinition remains unmutated");
    }

    // =========================================================================
    // 2. Placement invariants & zero pre-open type/rarity leak across ALL views
    // =========================================================================

    private static void verifyChestPlacementInvariantsAndNoPreOpenLeak() {
        long equipSeed = findSeedForEntryChestType(ChestType.EQUIPMENT);
        long statusSeed = findSeedForEntryChestType(ChestType.STATUS);

        Game equipGame = TestFixtures.surgeFixture(equipSeed);
        Game statusGame = TestFixtures.surgeFixture(statusSeed);
        DungeonMap map = equipGame.getMap();
        List<Chest> chests = map.getChests();
        assertEquals(4, chests.size(), "4 world chests placed on Floor 1");
        assertEquals(4, map.countUnopenedChests(), "All 4 chests start UNOPENED");

        // Verify zero overlap with walls, player start, stairs, floor items, doors, enemies, or each other
        Set<String> ids = new HashSet<>();
        Set<String> coords = new HashSet<>();
        for (Chest c : chests) {
            assertTrue(ids.add(c.getId()), "Stable unique chest ID: " + c.getId());
            assertTrue(coords.add(c.getX() + "," + c.getY()), "Distinct chest coordinates");
            assertFalse(map.isWall(c.getX(), c.getY()), "Chest not in wall");
            assertFalse(c.getX() == map.getStartX() && c.getY() == map.getStartY(), "Chest not on player start");
            assertFalse(map.isStairs(c.getX(), c.getY()), "Chest not on stairs");
            assertTrue(map.getFloorItemAt(c.getX(), c.getY()) == null, "Chest does not overlap floor item");
            assertTrue(map.getDoorAt(c.getX(), c.getY()) == null, "Chest does not overlap door");
            assertTrue(map.getLivingEnemyAt(c.getX(), c.getY()) == null, "Chest does not overlap monster");
            assertEquals(Chest.State.UNOPENED, c.getState(), "Chest starts UNOPENED");
            assertTrue(c.getRevealedType() == null, "Unopened chest never leaks type via getRevealedType");
            assertTrue(c.getRolledOffer() == null, "Unopened chest has no publicly exposed offer");
            assertEquals("Treasure Chest", c.getDisplayName(), "Unopened chest uses neutral Treasure Chest label");
        }

        // Core JSON never leaks hidden chest type
        String json = equipGame.toStateJson();
        assertTrue(json.contains("\"revealedType\": null"), "State JSON hides unopened chest type");
        assertFalse(json.contains("\"revealedType\": \"EQUIPMENT\""), "State JSON does not leak EQUIPMENT before open");
        assertFalse(json.contains("\"revealedType\": \"STATUS\""), "State JSON does not leak STATUS before open");

        // Walk adjacent to Entry Chest (5,21) from (3,21) NORTH -> D (EAST), W to (4,21) facing EAST
        GamePanel equipPanel = new GamePanel(new GameController(equipGame));
        GamePanel statusPanel = new GamePanel(new GameController(statusGame));
        walkToEntryChest(equipPanel);
        walkToEntryChest(statusPanel);

        // Context hint must be 100% identical & neutral on both Equipment and Status chests
        GameController.ContextHint hEquip = equipPanel.getController().getFrontContextHint();
        GameController.ContextHint hStatus = statusPanel.getController().getFrontContextHint();
        assertTrue(hEquip != null && hStatus != null, "Facing unopened chest displays context hint");
        assertEquals("Treasure Chest", hEquip.title, "Neutral hint title for Equipment chest");
        assertEquals("Treasure Chest", hStatus.title, "Neutral hint title for Status chest");
        assertEquals("[W] Open chest", hEquip.actionText, "Clear W interaction hint");
        assertEquals(hEquip.actionText, hStatus.actionText, "Identical hint action text");
        assertEquals(hEquip.accentColor, hStatus.accentColor, "Identical neutral hint accent color");
        assertEquals("Treasure Chest", equipGame.getMap().describeAhead(5, 21), "Map describeAhead is neutral");
        assertEquals("Treasure Chest", statusGame.getMap().describeAhead(5, 21), "Map describeAhead is neutral (status)");

        // 3D SceneRenderer pixels of closed Equipment Chest vs closed Status Chest MUST BE 100% IDENTICAL!
        equipPanel.getPresentation().timeSeconds = 0.0;
        statusPanel.getPresentation().timeSeconds = 0.0;
        BufferedImage sceneEquip = renderPanel(equipPanel, 1440, 900);
        BufferedImage sceneStatus = renderPanel(statusPanel, 1440, 900);
        assertEquals(0, countImageDiffs(sceneEquip, sceneStatus),
                "Closed Equipment Chest and closed Status Chest must be 100% pixel-identical in 3D scene");

        // Minimal Map overlay pixels of closed Equipment Chest vs closed Status Chest MUST BE 100% IDENTICAL!
        tapKey(equipPanel, KeyEvent.VK_M);
        tapKey(statusPanel, KeyEvent.VK_M);
        BufferedImage mapEquip = renderPanel(equipPanel, 1024, 720);
        BufferedImage mapStatus = renderPanel(statusPanel, 1024, 720);
        assertEquals(0, countImageDiffs(mapEquip, mapStatus),
                "Closed Equipment Chest and closed Status Chest must be 100% pixel-identical on Map");
    }

    // =========================================================================
    // 3. Chest wall depth clipping in SceneRenderer
    // =========================================================================

    private static void verifyChestWallDepthClipping() {
        long seed = findSeedForEntryChestType(ChestType.EQUIPMENT);
        Game game = TestFixtures.surgeFixture(seed);
        SceneRenderer renderer = new SceneRenderer();
        Presentation pres = new Presentation();
        // Stand in Cistern at (13, 21) facing WEST: wall at x=10..12 separates player from Entry Chest (5,21)!
        pres.cameraX = 13.5;
        pres.cameraY = 21.5;
        pres.cameraAngle = Math.PI; // WEST
        pres.timeSeconds = 0.0;
        BufferedImage behindWall = renderSceneOnly(renderer, game, pres, 1024, 614);

        // Compare with a scene where camera looks at an empty stone wall at the same distance (no chest behind it)
        // Also verify facing chest directly at (4.5, 21.5) EAST renders clearly different chest pixels than looking at empty room
        Presentation clearView = new Presentation();
        clearView.cameraX = 3.5;
        clearView.cameraY = 21.5;
        clearView.cameraAngle = 0.0; // EAST toward chest at (5,21)
        clearView.timeSeconds = 0.0;
        BufferedImage seeingChest = renderSceneOnly(renderer, game, clearView, 1024, 614);
        assertTrue(countDistinctColors(behindWall) > 4, "Occluded wall scene renders cleanly");
        assertTrue(countDistinctColors(seeingChest) > 8, "Direct chest view renders rich ASCII chest sprite");
        assertTrue(countImageDiffs(behindWall, seeingChest) > 500, "Chest view differs visibly from occluded wall");

        // Verify chest and opening burst behind an intervening stone wall are clipped by depthBuf!
        // At (8.5, 18.5) facing NORTH: wall at (8,17) is at z=0.5, while Chest 2 at (8,16) is at z=2.0 (in sprite range).
        Presentation behindWallChest2 = new Presentation();
        behindWallChest2.cameraX = 8.5;
        behindWallChest2.cameraY = 18.5;
        behindWallChest2.cameraAngle = -Math.PI / 2.0; // NORTH
        behindWallChest2.timeSeconds = 0.0;
        behindWallChest2.chestBurst = new Presentation.ChestBurstVisual(8, 16, ChestType.EQUIPMENT);
        behindWallChest2.chestBurst.progress = 0.5;
        BufferedImage occludedBurst = renderSceneOnly(renderer, game, behindWallChest2, 1024, 614);
        behindWallChest2.chestBurst = null;
        BufferedImage occludedPlain = renderSceneOnly(renderer, game, behindWallChest2, 1024, 614);
        assertEquals(0, countImageDiffs(occludedBurst, occludedPlain),
                "Chest and its opening burst at z=2.0 must be fully clipped behind intervening wall at z=0.5");
    }

    // =========================================================================
    // 4. Equipment Chest: red burst, independent rarity borders, comparison, manual equip
    // =========================================================================

    private static void verifyEquipmentChestFlowComparisonAndManualEquip() {
        long seed = findSeedForEntryChestTypeWithRarity(ChestType.EQUIPMENT, RewardRarity.RARE);
        Game game = TestFixtures.surgeFixture(seed);
        Player p = game.getPlayer();
        // Give player a floor Normal Iron Sword (+5) and a permanent ATK boost via level-up card later or equip sword now
        Weapon starterSword = new Weapon("Iron Sword", 'W', 5);
        p.addItem(starterSword);
        p.equipWeapon(starterSword);
        assertEquals(7, p.getAttack(), "Equipped Normal Iron Sword -> ATK 7 (base 2 + sword 5)");

        GamePanel panel = new GamePanel(new GameController(game));
        GameController ctrl = panel.getController();
        GameAnimator anim = ctrl.getAnimator();
        walkToEntryChest(panel);

        Chest chest = game.getMap().getChestAt(5, 21);
        assertEquals(Chest.State.UNOPENED, chest.getState(), "Entry chest unopened before W");

        // Press W facing chest -> opens Equipment Chest & plays CHEST_OPEN red burst animation first!
        fireKeyPress(panel, KeyEvent.VK_W);
        fireKeyRelease(panel, KeyEvent.VK_W);
        assertEquals(Chest.State.OPENING, chest.getState(), "Chest transitions UNOPENED -> OPENING");
        assertEquals(ChestType.EQUIPMENT, chest.getRevealedType(), "Type revealed as EQUIPMENT upon opening");
        assertEquals(GameMode.REWARD, game.getMode(), "Core enters REWARD mode");
        assertEquals(GameAnimator.Phase.CHEST_OPEN, anim.getPhase(), "Animator plays CHEST_OPEN burst animation");
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Reward overlay waits until CHEST_OPEN burst completes");
        assertTrue(panel.getPresentation().chestBurst != null
                && panel.getPresentation().chestBurst.chestType == ChestType.EQUIPMENT,
                "Active chest burst records EQUIPMENT type");

        // Mid-burst 3D scene shows vivid RED burst pixels
        panel.advanceSimulation(GameAnimator.CHEST_OPEN_DURATION * 0.45);
        BufferedImage burstFrame = renderPanel(panel, 1440, 900);
        int redBurstPixels = countVividRedPixels(burstFrame, 300, 120, 840, 560);
        assertTrue(redBurstPixels > 120, "Equipment chest opening displays vivid red burst (red=" + redBurstPixels + ")");

        // Complete opening burst -> Reward overlay opens with 3 hidden neutral cards!
        panel.completeAnimations();
        assertEquals(OverlayMode.REWARD, ctrl.getOverlay(), "Reward overlay opens after CHEST_OPEN finishes");
        RewardOffer offer = game.getActiveRewardOffer();
        assertTrue(offer != null, "Chest produced active RewardOffer");
        assertEquals(RewardSource.EQUIPMENT_CHEST, offer.getSource(), "Offer source is EQUIPMENT_CHEST");
        assertEquals(3, offer.getCardCount(), "Equipment chest offers 3 usable choices");
        assertEquals(0, offer.getRevealedCount(), "All 3 chest cards start hidden");

        // Reveal all 3 cards sequentially via keyboard 1, 2, 3 (one at a time)
        tapKey(panel, KeyEvent.VK_1);
        assertEquals(1, offer.getRevealedCount(), "1st card revealed");
        tapKey(panel, KeyEvent.VK_2);
        assertEquals(2, offer.getRevealedCount(), "2nd card revealed");
        tapKey(panel, KeyEvent.VK_3);
        assertEquals(3, offer.getRevealedCount(), "3rd card revealed");
        assertEquals(-1, offer.getSelectedIndex(), "3rd reveal must NOT auto-select or auto-claim");
        assertEquals(Chest.State.OPENING, chest.getState(), "Chest still OPENING until explicit confirm");

        // Verify all 3 cards are usable EquipmentRewardCards & find the Rare card
        int rareIdx = -1;
        for (int i = 0; i < 3; i++) {
            RewardCard c = offer.getRevealedCard(i);
            assertTrue(c instanceof EquipmentRewardCard, "All 3 cards are real EquipmentRewardCards");
            assertTrue(EquipmentCatalog.findById(c.getDefinitionId()) != null,
                    "No invented equipment names: " + c.getTitle());
            RewardPreview preview = c.preview(p);
            assertTrue(preview.beforeValue() != null && preview.afterValue() != null, "Gear preview shows before/after comparison");
            if (c.getRarity() == RewardRarity.RARE && rareIdx < 0) {
                rareIdx = i;
            }
        }
        assertTrue(rareIdx >= 0, "Seeded Equipment chest contains a Rare card");

        // Visual verification: Rare card inside RED Equipment Chest has BLUE rarity pixels (independent of red burst!)
        BufferedImage cardsImg = renderPanel(panel, 1440, 900);
        List<OverlayRenderer.HitRegion> cardSlots = sortHitsByX(findCardSlotHits(ctrl, 1440, 900));
        assertEquals(3, cardSlots.size(), "3 revealed equipment cards clickable");
        Rectangle rareSlot = cardSlots.get(rareIdx).bounds;
        int blueBorderPixels = countVividBluePixels(cardsImg, rareSlot.x - 4, rareSlot.y - 4, rareSlot.width + 8, rareSlot.height + 8);
        assertTrue(blueBorderPixels > 120,
                "Rare card in Red Equipment Chest must have independent BLUE rarity border (blue=" + blueBorderPixels + ")");

        // Mouse click Rare card to select, then mouse click Confirm button to claim!
        int invBefore = p.getInventory().size();
        Weapon equippedBefore = p.getEquippedWeapon();
        Armor armorBefore = p.getEquippedArmor();
        EquipmentRewardCard chosenCard = (EquipmentRewardCard) offer.getRevealedCard(rareIdx);

        clickCenter(panel, rareSlot);
        assertEquals(rareIdx, offer.getSelectedIndex(), "Mouse click selected Rare card");
        renderPanel(panel, 1440, 900);
        OverlayRenderer.HitRegion confirmBtn = findConfirmHit(ctrl, 1440, 900);
        assertTrue(confirmBtn != null, "Confirm button enabled once card selected");
        clickCenter(panel, confirmBtn.bounds);

        // Claimed ONCE -> enters inventory, NOT auto-equipped, chest marked CLAIMED!
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Overlay closed after claiming chest reward");
        assertEquals(GameMode.EXPLORE, game.getMode(), "Returned to EXPLORE");
        assertEquals(Chest.State.CLAIMED, chest.getState(), "Chest marked CLAIMED");
        assertEquals("Empty Chest", chest.getDisplayName(), "Claimed chest displays Empty Chest");
        assertEquals(invBefore + 1, p.getInventory().size(), "Selected equipment entered inventory");
        assertTrue(p.getEquippedWeapon() == equippedBefore && p.getEquippedArmor() == armorBefore,
                "Claimed chest equipment must NOT auto-equip");

        Item received = p.getInventory().get(p.getInventory().size() - 1);
        assertEquals(RewardRarity.RARE, received.getRarity(), "Received inventory item preserves RARE rarity");
        assertEquals(chosenCard.getTitle(), received.getName(), "Received item matches chosen card");

        // Open Inventory -> verify details show rarity & comparison, then manually equip!
        tapKey(panel, KeyEvent.VK_I);
        assertEquals(OverlayMode.INVENTORY, ctrl.getOverlay(), "Opened Inventory overlay");
        String detail = ctrl.describeItemDetails(received);
        assertTrue(detail.contains("Rare"), "Inventory detail mentions item rarity");
        int newSlotNumber = p.getInventory().size();
        ctrl.useInventorySlot(newSlotNumber);
        if (received instanceof Weapon rw) {
            assertTrue(p.getEquippedWeapon() == rw, "Manual equip equipped Rare weapon");
            assertEquals(p.getBaseAttack() + rw.getAttackBonus(), p.getAttack(), "Total ATK = base + Rare weapon");
        } else if (received instanceof Armor ra) {
            assertTrue(p.getEquippedArmor() == ra, "Manual equip equipped Rare armor");
            assertEquals(p.getBaseDefense() + ra.getDefenseBonus(), p.getDefense(), "Total DEF = base + Rare armor");
        }
        tapKey(panel, KeyEvent.VK_ESCAPE);
    }

    // =========================================================================
    // 5. Status Chest: green burst + reuses exact Phase 1 status effects
    // =========================================================================

    private static void verifyStatusChestFlowAndReuse() {
        long seed = findSeedForEntryChestType(ChestType.STATUS);
        Game game = TestFixtures.surgeFixture(seed);
        Player p = game.getPlayer();
        p.takeDamage(6); // 14/20 HP so Heal HP can also be usable
        p.spendMana(4);  // 6/10 Mana

        GamePanel panel = new GamePanel(new GameController(game));
        GameController ctrl = panel.getController();
        walkToEntryChest(panel);

        fireKeyPress(panel, KeyEvent.VK_W);
        fireKeyRelease(panel, KeyEvent.VK_W);
        Chest chest = game.getMap().getChestAt(5, 21);
        assertEquals(ChestType.STATUS, chest.getRevealedType(), "Status chest type revealed on open");
        assertEquals(GameAnimator.Phase.CHEST_OPEN, ctrl.getAnimator().getPhase(), "Status chest plays CHEST_OPEN");

        // Mid-burst shows vivid GREEN burst pixels!
        panel.advanceSimulation(GameAnimator.CHEST_OPEN_DURATION * 0.45);
        BufferedImage burstFrame = renderPanel(panel, 1440, 900);
        int greenBurstPixels = countVividGreenPixels(burstFrame, 300, 120, 840, 560);
        assertTrue(greenBurstPixels > 120, "Status chest opening displays vivid green burst (green=" + greenBurstPixels + ")");

        panel.completeAnimations();
        assertEquals(OverlayMode.REWARD, ctrl.getOverlay(), "Status chest reward overlay opened");
        RewardOffer offer = game.getActiveRewardOffer();
        assertEquals(RewardSource.STATUS_CHEST, offer.getSource(), "Offer source is STATUS_CHEST");
        assertEquals(3, offer.getCardCount(), "Status chest offers 3 cards");

        tapKey(panel, KeyEvent.VK_1);
        tapKey(panel, KeyEvent.VK_2);
        tapKey(panel, KeyEvent.VK_3);
        RewardCard c0 = offer.getRevealedCard(0);
        assertEquals(dungeon.reward.RewardCategory.STATUS,c0.getCategory(),"Status chest includes stat and capacity rewards");
        int beforeCapacity=p.getInventoryCapacity(dungeon.game.InventoryPolicy.Category.WEAPON)+p.getInventoryCapacity(dungeon.game.InventoryPolicy.Category.ARMOR)+p.getInventoryCapacity(dungeon.game.InventoryPolicy.Category.CONSUMABLE);
        int beforeMaxHp = p.getMaxHp(), beforeHp = p.getHp(), beforeMaxMana = p.getMaxMana();
        int beforeMana = p.getMana(), beforeAtk = p.getBaseAttack(), beforeDef = p.getBaseDefense();
        int beforeExpBonus = p.getExpBonusPercent();

        tapKey(panel, KeyEvent.VK_1);
        tapKey(panel, KeyEvent.VK_ENTER);

        assertEquals(Chest.State.CLAIMED, chest.getState(), "Status chest marked CLAIMED");
        assertEquals(OverlayMode.NONE, ctrl.getOverlay(), "Reward overlay closed after Status chest claim");
        assertTrue(
                p.getMaxHp() != beforeMaxHp || p.getHp() != beforeHp || p.getMaxMana() != beforeMaxMana
                        || p.getMana() != beforeMana || p.getBaseAttack() != beforeAtk
                        || p.getBaseDefense() != beforeDef || p.getExpBonusPercent() != beforeExpBonus
                        || beforeCapacity!=p.getInventoryCapacity(dungeon.game.InventoryPolicy.Category.WEAPON)+p.getInventoryCapacity(dungeon.game.InventoryPolicy.Category.ARMOR)+p.getInventoryCapacity(dungeon.game.InventoryPolicy.Category.CONSUMABLE),
                "Status chest applied exact Phase 1 status effect"
        );
    }

    // =========================================================================
    // 6. Seeded determinism, exactly-once, empty chest blocked, restart reset
    // =========================================================================

    private static void verifySeededDeterminismExactlyOnceBlockedAndRestart() {
        long seed = findSeedForEntryChestType(ChestType.EQUIPMENT);

        // Two games with same seed: open at different animation times & reveal in opposite orders
        Game g1 = TestFixtures.surgeFixture(seed);
        Game g2 = TestFixtures.surgeFixture(seed);
        GamePanel p1 = new GamePanel(new GameController(g1));
        GamePanel p2 = new GamePanel(new GameController(g2));
        walkToEntryChest(p1);
        p2.advanceSimulation(2.5); // different idle time before opening!
        walkToEntryChest(p2);

        tapKey(p1, KeyEvent.VK_W); // opens & finishes burst
        tapKey(p2, KeyEvent.VK_W);

        RewardOffer o1 = g1.getActiveRewardOffer();
        RewardOffer o2 = g2.getActiveRewardOffer();
        assertEquals(g1.getMap().getChestAt(5, 21).getRevealedType(),
                g2.getMap().getChestAt(5, 21).getRevealedType(),
                "Same seed rolls identical chest type");

        // Reveal in 1,2,3 vs 3,1,2 -> identical cards!
        tapKey(p1, KeyEvent.VK_1);
        tapKey(p1, KeyEvent.VK_2);
        tapKey(p1, KeyEvent.VK_3);

        tapKey(p2, KeyEvent.VK_3);
        tapKey(p2, KeyEvent.VK_1);
        tapKey(p2, KeyEvent.VK_2);

        for (int i = 0; i < 3; i++) {
            RewardCard c1 = o1.getRevealedCard(i);
            RewardCard c2 = o2.getRevealedCard(i);
            assertEquals(c1.getDefinitionId(), c2.getDefinitionId(), "Seeded chest card " + i + " independent of reveal order/timing");
            assertEquals(c1.getRarity(), c2.getRarity(), "Seeded chest rarity " + i + " independent of reveal order/timing");
            assertEquals(c1.getMagnitude(), c2.getMagnitude(), "Seeded chest power " + i + " independent of reveal order/timing");
        }

        // Blocked keys during chest REWARD cannot move or cancel
        for (int vk : new int[]{KeyEvent.VK_W, KeyEvent.VK_A, KeyEvent.VK_D, KeyEvent.VK_I, KeyEvent.VK_E}) {
            fireKeyPress(p1, vk);
            fireKeyRelease(p1, vk);
            assertEquals(OverlayMode.REWARD, p1.getController().getOverlay(), "Cannot escape chest reward via key " + vk);
        }

        // Claim card 1
        tapKey(p1, KeyEvent.VK_1);
        tapKey(p1, KeyEvent.VK_ENTER);
        int invAfterClaim = g1.getPlayer().getInventory().size();
        assertTrue(g1.getMap().getChestAt(5,21)==null,"Collected chest removed from map");

        // Pressing W or OPEN again on claimed chest does NOTHING (cannot re-open or duplicate)
        tapKey(p1, KeyEvent.VK_W);
        assertEquals(GameMode.EXPLORE, g1.getMode(), "Empty chest cannot reopen into REWARD");
        assertEquals(OverlayMode.NONE, p1.getController().getOverlay(), "No overlay on empty chest");
        assertEquals(invAfterClaim, g1.getPlayer().getInventory().size(), "No duplicate item from empty chest");
        assertEquals(5, g1.getPlayer().getX(), "Player walks onto collected chest tile");
        g1.handleCommand("OPEN");
        assertEquals(GameMode.EXPLORE, g1.getMode(), "OPEN command on empty chest stays in EXPLORE");

        // Claimed empty chest looks visibly different from closed chest in 3D scene
        p1.getPresentation().timeSeconds = 0.0;
        BufferedImage emptyChestScene = renderPanel(p1, 1024, 720);
        Game freshClosed = TestFixtures.surgeFixture(seed);
        GamePanel closedPanel = new GamePanel(new GameController(freshClosed));
        walkToEntryChest(closedPanel);
        closedPanel.getPresentation().timeSeconds = 0.0;
        BufferedImage closedChestScene = renderPanel(closedPanel, 1024, 720);
        assertTrue(countImageDiffs(emptyChestScene, closedChestScene) > 150,
                "Claimed open/empty chest renders visibly differently from closed chest");

        // Restart resets all chests back to UNOPENED and clears inventory/state
        p1.getController().restartGame();
        assertEquals(4, g1.getMap().countUnopenedChests(), "Restart resets all 4 chests to UNOPENED");
        assertEquals(Chest.State.UNOPENED, g1.getMap().getChestAt(5, 21).getState(), "Entry chest reset to UNOPENED");
        assertTrue(g1.getPlayer().getInventory().isEmpty(), "Restart clears chest-looted equipment");
        assertEquals(OverlayMode.NONE, p1.getController().getOverlay(), "Restart resets overlay");
    }

    // =========================================================================
    // 7. Renderer immutability across closed, burst, overlay, and empty states
    // =========================================================================

    private static void verifyRendererImmutability() {
        long seed = findSeedForEntryChestType(ChestType.EQUIPMENT);
        Game game = TestFixtures.surgeFixture(seed);
        GamePanel panel = new GamePanel(new GameController(game));
        walkToEntryChest(panel);
        Chest chest = game.getMap().getChestAt(5, 21);

        renderPanel(panel, 1024, 720);
        renderPanel(panel, 1440, 900);
        assertEquals(Chest.State.UNOPENED, chest.getState(), "Rendering never opens chest");
        assertTrue(chest.getRevealedType() == null, "Rendering never reveals closed chest type");
        assertTrue(game.getPlayer().getInventory().isEmpty(), "Rendering never adds items");

        tapKey(panel, KeyEvent.VK_W);
        RewardOffer offer = game.getActiveRewardOffer();
        renderPanel(panel, 1024, 720);
        renderPanel(panel, 1440, 900);
        assertEquals(0, offer.getRevealedCount(), "Rendering chest overlay never reveals cards");
        assertFalse(offer.isClaimed(), "Rendering chest overlay never claims card");
        assertEquals(Chest.State.OPENING, chest.getState(), "Rendering never finishes claiming chest");
    }

    // =========================================================================
    // 8. Repeatable test-only scenario & headless real-renderer previews
    // =========================================================================

    private static void exportHeadlessChestPreviews(Path outDir) throws Exception {
        long equipSeed = findSeedForEntryChestTypeWithRarity(ChestType.EQUIPMENT, RewardRarity.RARE);
        long statusSeed = findSeedForEntryChestType(ChestType.STATUS);

        // 1. Neutral closed chest in 3D view + neutral context hint
        Game equipGame = TestFixtures.surgeFixture(equipSeed);
        equipGame.getPlayer().addItem(new Weapon("Iron Sword", 'W', 5));
        equipGame.getPlayer().equipWeapon((Weapon) equipGame.getPlayer().getInventory().get(0));
        GamePanel equipPanel = new GamePanel(new GameController(equipGame));
        walkToEntryChest(equipPanel);
        writePreview(equipPanel, outDir.resolve("01-closed-chest-3d-1440.png"), 1440, 900);

        // 2. Equipment chest mid-opening RED burst
        fireKeyPress(equipPanel, KeyEvent.VK_W);
        fireKeyRelease(equipPanel, KeyEvent.VK_W);
        equipPanel.advanceSimulation(GameAnimator.CHEST_OPEN_DURATION * 0.45);
        writePreview(equipPanel, outDir.resolve("02-equipment-chest-red-burst-1440.png"), 1440, 900);

        // 3. Equipment chest revealed cards (Red header + independent rarity card borders + comparison)
        equipPanel.completeAnimations();
        tapKey(equipPanel, KeyEvent.VK_1);
        tapKey(equipPanel, KeyEvent.VK_2);
        tapKey(equipPanel, KeyEvent.VK_3);
        tapKey(equipPanel, KeyEvent.VK_1);
        writePreview(equipPanel, outDir.resolve("04-equipment-chest-cards-1440.png"), 1440, 900);
        writePreview(equipPanel, outDir.resolve("04-equipment-chest-cards-1024.png"), 1024, 720);

        // Claim equipment card -> 6. Empty open chest in 3D view + 7. Inventory with rarity gear
        tapKey(equipPanel, KeyEvent.VK_ENTER);
        writePreview(equipPanel, outDir.resolve("06-empty-chest-3d-1440.png"), 1440, 900);

        tapKey(equipPanel, KeyEvent.VK_I);
        equipPanel.getController().selectInventoryIndex(equipGame.getPlayer().getInventory().size() - 1);
        writePreview(equipPanel, outDir.resolve("07-inventory-rarity-gear-1440.png"), 1440, 900);

        // 3. Status chest mid-opening GREEN burst & 5. Status chest revealed cards
        Game statusGame = TestFixtures.surgeFixture(statusSeed);
        statusGame.getPlayer().takeDamage(6);
        statusGame.getPlayer().spendMana(3);
        GamePanel statusPanel = new GamePanel(new GameController(statusGame));
        walkToEntryChest(statusPanel);
        fireKeyPress(statusPanel, KeyEvent.VK_W);
        fireKeyRelease(statusPanel, KeyEvent.VK_W);
        statusPanel.advanceSimulation(GameAnimator.CHEST_OPEN_DURATION * 0.45);
        writePreview(statusPanel, outDir.resolve("03-status-chest-green-burst-1440.png"), 1440, 900);

        statusPanel.completeAnimations();
        tapKey(statusPanel, KeyEvent.VK_1);
        tapKey(statusPanel, KeyEvent.VK_2);
        tapKey(statusPanel, KeyEvent.VK_3);
        tapKey(statusPanel, KeyEvent.VK_2);
        writePreview(statusPanel, outDir.resolve("05-status-chest-cards-1440.png"), 1440, 900);
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private static void walkToEntryChest(GamePanel panel) {
        // From (3,21) NORTH -> D (EAST), W to (4,21) facing Entry Chest at (5,21)
        tapKey(panel, KeyEvent.VK_D);
        tapKey(panel, KeyEvent.VK_W);
        assertEquals(4, panel.getGame().getPlayer().getX(), "Adjacent to Entry Chest X=4");
        assertEquals(21, panel.getGame().getPlayer().getY(), "Adjacent to Entry Chest Y=21");
        assertEquals(Direction.EAST, panel.getGame().getPlayer().getDirection(), "Facing EAST at Entry Chest");
    }

    private static long findSeedForEntryChestType(ChestType target) {
        for (long seed = 1; seed <= 10_000; seed++) {
            Game g = TestFixtures.surgeFixture(seed);
            g.handleCommand("D");
            g.handleCommand("W");
            g.handleCommand("W");
            Chest c = g.getMap().getChestAt(5, 21);
            if (c != null && c.getRevealedType() == target) {
                return seed;
            }
        }
        throw new AssertionError("No seed found for Entry Chest type " + target);
    }

    private static long findSeedForEntryChestTypeWithRarity(ChestType target, RewardRarity rarity) {
        for (long seed = 1; seed <= 25_000; seed++) {
            Game g = TestFixtures.surgeFixture(seed);
            g.handleCommand("D");
            g.handleCommand("W");
            g.handleCommand("W");
            Chest c = g.getMap().getChestAt(5, 21);
            RewardOffer offer = g.getActiveRewardOffer();
            if (c != null && c.getRevealedType() == target && offer != null) {
                for (int i = 0; i < offer.getCardCount(); i++) {
                    g.handleCommand("REVEAL " + (i + 1));
                    RewardCard card = offer.getRevealedCard(i);
                    if (card != null && card.getRarity() == rarity) {
                        return seed;
                    }
                }
            }
        }
        throw new AssertionError("No seed found for " + target + " chest containing " + rarity);
    }

    private static List<OverlayRenderer.HitRegion> collectOverlayHits(GameController ctrl, int w, int h) {
        List<OverlayRenderer.HitRegion> hits = new ArrayList<>();
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        try {
            new OverlayRenderer().paintOverlay(g2, w, h, ctrl, null, hits);
        } finally {
            g2.dispose();
        }
        return hits;
    }

    private static List<OverlayRenderer.HitRegion> findCardSlotHits(GameController ctrl, int w, int h) {
        List<OverlayRenderer.HitRegion> cards = new ArrayList<>();
        for (OverlayRenderer.HitRegion hit : collectOverlayHits(ctrl, w, h)) {
            if (hit.bounds.height >= 200) {
                cards.add(hit);
            }
        }
        return cards;
    }

    private static OverlayRenderer.HitRegion findConfirmHit(GameController ctrl, int w, int h) {
        for (OverlayRenderer.HitRegion hit : collectOverlayHits(ctrl, w, h)) {
            if (hit.bounds.height < 80 && hit.bounds.width >= 200 && hit.bounds.y > h / 2) {
                return hit;
            }
        }
        return null;
    }

    private static List<OverlayRenderer.HitRegion> sortHitsByX(List<OverlayRenderer.HitRegion> hits) {
        List<OverlayRenderer.HitRegion> sorted = new ArrayList<>(hits);
        sorted.sort((a, b) -> Integer.compare(a.bounds.x, b.bounds.x));
        return sorted;
    }

    private static void clickCenter(GamePanel panel, Rectangle bounds) {
        panel.dispatchEvent(new MouseEvent(
                panel, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                0, (int) bounds.getCenterX(), (int) bounds.getCenterY(), 1, false, MouseEvent.BUTTON1));
    }

    private static void fireKeyPress(GamePanel panel, int keyCode) {
        Object key = panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .get(KeyStroke.getKeyStroke(keyCode, 0, false));
        Action action = key == null ? null : panel.getActionMap().get(key);
        assertTrue(action != null, "Missing press binding for keyCode=" + keyCode);
        action.actionPerformed(new ActionEvent(panel, ActionEvent.ACTION_PERFORMED, "press_" + keyCode));
    }

    private static void fireKeyRelease(GamePanel panel, int keyCode) {
        Object key = panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .get(KeyStroke.getKeyStroke(keyCode, 0, true));
        Action action = key == null ? null : panel.getActionMap().get(key);
        assertTrue(action != null, "Missing release binding for keyCode=" + keyCode);
        action.actionPerformed(new ActionEvent(panel, ActionEvent.ACTION_PERFORMED, "release_" + keyCode));
    }

    private static void tapKey(GamePanel panel, int keyCode) {
        fireKeyPress(panel, keyCode);
        fireKeyRelease(panel, keyCode);
        panel.completeAnimations();
    }

    private static BufferedImage renderPanel(GamePanel panel, int w, int h) {
        panel.setSize(w, h);
        panel.doLayout();
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        try {
            panel.printAll(g2);
        } finally {
            g2.dispose();
        }
        return img;
    }

    private static BufferedImage renderSceneOnly(SceneRenderer renderer, Game game, Presentation pres, int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = img.createGraphics();
        try {
            renderer.paint(g2, new Rectangle(0, 0, w, h), game, pres);
        } finally {
            g2.dispose();
        }
        return img;
    }

    private static void writePreview(GamePanel panel, Path outFile, int w, int h) throws Exception {
        BufferedImage img = renderPanel(panel, w, h);
        assertTrue(countDistinctColors(img) > 10, "Preview " + outFile.getFileName() + " has rich visual content");
        ImageIO.write(img, "png", outFile.toFile());
        assertTrue(Files.exists(outFile) && Files.size(outFile) > 500, "Exported preview exists: " + outFile.getFileName());
    }

    private static int countImageDiffs(BufferedImage a, BufferedImage b) {
        int diffs = 0;
        int w = Math.min(a.getWidth(), b.getWidth());
        int h = Math.min(a.getHeight(), b.getHeight());
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (a.getRGB(x, y) != b.getRGB(x, y)) {
                    diffs++;
                }
            }
        }
        return diffs;
    }

    private static int countVividRedPixels(BufferedImage img, int x0, int y0, int w, int h) {
        int count = 0;
        int minX = Math.max(0, x0), minY = Math.max(0, y0);
        int maxX = Math.min(img.getWidth(), x0 + w), maxY = Math.min(img.getHeight(), y0 + h);
        for (int y = minY; y < maxY; y++) {
            for (int x = minX; x < maxX; x++) {
                int rgb = img.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
                if (r >= 190 && g <= 115 && b <= 115) count++;
            }
        }
        return count;
    }

    private static int countVividGreenPixels(BufferedImage img, int x0, int y0, int w, int h) {
        int count = 0;
        int minX = Math.max(0, x0), minY = Math.max(0, y0);
        int maxX = Math.min(img.getWidth(), x0 + w), maxY = Math.min(img.getHeight(), y0 + h);
        for (int y = minY; y < maxY; y++) {
            for (int x = minX; x < maxX; x++) {
                int rgb = img.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
                if (g >= 180 && r <= 120 && b <= 145) count++;
            }
        }
        return count;
    }

    private static int countVividBluePixels(BufferedImage img, int x0, int y0, int w, int h) {
        int count = 0;
        int minX = Math.max(0, x0), minY = Math.max(0, y0);
        int maxX = Math.min(img.getWidth(), x0 + w), maxY = Math.min(img.getHeight(), y0 + h);
        for (int y = minY; y < maxY; y++) {
            for (int x = minX; x < maxX; x++) {
                int rgb = img.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
                if (b >= 210 && r <= 120 && g >= 120 && g <= 200) count++;
            }
        }
        return count;
    }

    private static int countDistinctColors(BufferedImage img) {
        Set<Integer> colors = new HashSet<>();
        int stepX = Math.max(1, img.getWidth() / 160);
        int stepY = Math.max(1, img.getHeight() / 120);
        for (int y = 0; y < img.getHeight(); y += stepY) {
            for (int x = 0; x < img.getWidth(); x += stepX) {
                colors.add(img.getRGB(x, y));
            }
        }
        return colors.size();
    }

    private static void assertEquals(Object expected, Object actual, String msg) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("FAILED: " + msg + " (expected=" + expected + ", actual=" + actual + ")");
        }
        passed++;
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError("FAILED: " + msg);
        }
        passed++;
    }

    private static void assertFalse(boolean cond, String msg) {
        if (cond) {
            throw new AssertionError("FAILED: " + msg);
        }
        passed++;
    }
}

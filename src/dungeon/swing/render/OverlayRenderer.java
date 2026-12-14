package dungeon.swing.render;

import dungeon.game.Game;
import dungeon.game.Player;
import dungeon.item.Armor;
import dungeon.item.Item;
import dungeon.item.KeyItem;
import dungeon.item.ManaPotion;
import dungeon.item.Potion;
import dungeon.item.Weapon;
import dungeon.reward.RewardRarity;
import dungeon.skill.Skill;
import dungeon.skill.SkillProgress;
import dungeon.swing.GameAnimator;
import dungeon.swing.GameController;
import dungeon.swing.MessageFeed;
import dungeon.swing.OverlayMode;
import dungeon.swing.SkillStatusView;
import dungeon.world.Chest;
import dungeon.world.CurseCostType;
import dungeon.world.CurseSpec;
import dungeon.world.Direction;
import dungeon.world.Door;
import dungeon.world.DungeonBiome;
import dungeon.world.DungeonMap;
import dungeon.world.RiskPrompt;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;
import java.util.List;

/**
 * Retro pixel custom Java2D renderer for modal overlays (Inventory, Skills, Minimal Map,
 * Log, Reward Cards, Boss Intro, Risk Confirm, Pause, Victory, Game Over), registering clickable
 * hit-regions for consistent mouse and keyboard interaction.
 */
public final class OverlayRenderer {

    private static final int TOP_CLEARANCE = 52;
    private final RewardOverlayRenderer rewardOverlayRenderer = new RewardOverlayRenderer();
    private final BossIntroRenderer bossIntroRenderer = new BossIntroRenderer();

    public static final class HitRegion {
        public final Rectangle bounds;
        public final Runnable onClick;
        public final Runnable onDoubleClick;

        public HitRegion(Rectangle bounds, Runnable onClick, Runnable onDoubleClick) {
            this.bounds = bounds;
            this.onClick = onClick;
            this.onDoubleClick = onDoubleClick;
        }
    }

    public void paintOverlay(
            Graphics2D g2,
            int width,
            int height,
            GameController controller,
            Point hoverPoint,
            List<HitRegion> hitRegions) {
        OverlayMode mode = controller.getOverlay();
        if (mode == OverlayMode.NONE) {
            return;
        }

        UiTheme.enablePixelRendering(g2);

        if (mode == OverlayMode.MAP) {
            paintMinimalMap(g2, width, height, controller);
            return;
        }

        // Flat dark scrim covering full panel so overlay clicks never leak to world.
        g2.setColor(UiTheme.BG_SCRIM);
        g2.fillRect(0, 0, width, height);

        boolean equipmentPanel = switch (mode) {
            case REWARD, INVENTORY, INVENTORY_CHOICE, FUSION, TRADE -> true;
            default -> false;
        };
        // Keep hover and click coordinates aligned when the window is smaller than the layout.
        double scale = Math.min(width / 900.0, (height - TOP_CLEARANCE) / (540.0 - TOP_CLEARANCE));
        if (equipmentPanel && scale > 0 && scale < 1) {
            int offset = (int)Math.round(TOP_CLEARANCE * (1 - scale));
            Graphics2D small = (Graphics2D)g2.create();
            var local = new java.util.ArrayList<HitRegion>();
            try {
                small.translate(0,offset);
                small.scale(scale,scale);
                Point mouse = hoverPoint == null ? null : new Point((int)(hoverPoint.x/scale),
                        (int)((hoverPoint.y-offset)/scale));
                paintModal(small,(int)(width/scale),(int)((height-offset)/scale),controller,mouse,local,mode);
            } finally { small.dispose(); }
            for (var hit : local) {
                var b = hit.bounds;
                hitRegions.add(new HitRegion(new Rectangle((int)(b.x*scale),offset+(int)(b.y*scale),
                        (int)(b.width*scale),(int)(b.height*scale)),hit.onClick,hit.onDoubleClick));
            }
            return;
        }
        paintModal(g2,width,height,controller,hoverPoint,hitRegions,mode);
    }

    private void paintModal(Graphics2D g2, int width, int height, GameController controller,
                            Point hoverPoint, List<HitRegion> hitRegions, OverlayMode mode) {
        switch (mode) {
            case BOSS_INTRO:
                bossIntroRenderer.paint(g2, width, height, controller, hoverPoint, hitRegions);
                break;
            case RISK_CONFIRM:
                paintRiskConfirm(g2, width, height, controller, hoverPoint, hitRegions);
                break;
            case REWARD:
                rewardOverlayRenderer.paint(g2, width, height, controller, hoverPoint, hitRegions);
                break;
            case SKILLS:
                paintSkills(g2, width, height, controller, hoverPoint, hitRegions);
                break;
            case INVENTORY_CHOICE:
                new InventoryChoiceRenderer().paint(g2,width,height,controller,hoverPoint,hitRegions);
                break;
            case FUSION:
                new FusionRenderer().paint(g2, width, height, controller, hoverPoint, hitRegions);
                break;
            case TRADE:
                new MerchantRenderer().paint(g2, width, height, controller, hoverPoint, hitRegions);
                break;
            case CHARACTER:
                CharacterRenderer.paint(g2, width, height, controller, hoverPoint, hitRegions);
                break;
            case INVENTORY:
                paintInventory(g2, width, height, controller, hoverPoint, hitRegions);
                break;
            case JOURNAL:
                paintLog(g2, width, height, controller, hoverPoint, hitRegions);
                break;
            case PAUSE:
                paintPause(g2, width, height, controller, hoverPoint, hitRegions);
                break;
            case VICTORY:
                paintVictory(g2, width, height, controller, hoverPoint, hitRegions);
                break;
            case GAME_OVER:
                paintGameOver(g2, width, height, controller, hoverPoint, hitRegions);
                break;
            default:
                break;
        }
    }

    // ==================== MINIMAL MAP OVERLAY ====================

    /**
     * Renders ONLY the floor title, discovered map terrain/doors, and player cyan marker.
     * Underlying HUD and top bar are hidden while this view is active.
     */
    private void paintMinimalMap(Graphics2D g2, int w, int h, GameController controller) {
        g2.setColor(new Color(8, 10, 15));
        g2.fillRect(0, 0, w, h);

        Game game = controller.getGame();
        Player player = game.getPlayer();
        DungeonMap map = game.getMap();

        // Floor title only (24px bold Pixelify Sans, fits cleanly at 1024x720+)
        boolean bossArena = map.isBossArena();
        boolean dragonArena = map.getDragonArena() != null;
        var boss = map.getBoss();
        boolean grove = map.getBiome() == DungeonBiome.ROOTBOUND_GROVE;
        String zone = bossArena ? map.getZoneName(player.getX(), player.getY())
                : map.getBiome().getTitle().toUpperCase(java.util.Locale.ROOT);
        String title = "FLOOR " + game.getFloorNumber() + " - " + zone;
        g2.setFont(UiTheme.FONT_PIXEL_TITLE);
        FontMetrics tfm = g2.getFontMetrics();
        int titleY = 50;
        g2.setColor(UiTheme.TEXT_PRIMARY);
        int titleX = (w - UiTheme.textWidth(tfm, title)) / 2;
        UiTheme.drawText(g2, title, titleX, titleY);

        int topMargin = titleY + 26;
        int bottomMargin = 32;
        int sideMargin = 40;
        int availW = Math.max(200, w - sideMargin * 2);
        int availH = Math.max(160, h - topMargin - bottomMargin);

        int mapW = Math.max(1, map.getWidth());
        int mapH = Math.max(1, map.getHeight());
        int cellSize = Math.max(4, Math.min(36, Math.min(availW / mapW, availH / mapH)));
        int mapPixelW = cellSize * mapW;
        int mapPixelH = cellSize * mapH;
        int originX = (w - mapPixelW) / 2;
        int originY = topMargin + (availH - mapPixelH) / 2;

        g2.setColor(new Color(34, 42, 58));
        g2.drawRect(originX - 2, originY - 2, mapPixelW + 3, mapPixelH + 3);

        Color wallFill = new Color(grove ? 0x3F5137 : 0x38445A);
        Color wallBevel = new Color(grove ? 0x697B50 : 0x4C5C78);
        Color floorFill = new Color(grove ? 0x20261B : 0x151B26);
        Color floorEdge = new Color(grove ? 0x313E28 : 0x1C2432);
        Color lockedDoorFill = new Color(168, 114, 34);
        Color lockedDoorBar = new Color(240, 196, 78);
        Color openDoorJamb = new Color(110, 142, 120);
        Color stairsStep = new Color(164, 146, 86);
        Color lavaFill = new Color(ScenePalette.LAVA_BG[0]);
        Color lavaEdge = new Color(ScenePalette.LAVA_CRUST[0]);
        Color warningEdge = new Color(ScenePalette.FIRE_WARNING_EDGE[0]);
        Color dragonMarker = new Color(ScenePalette.TORCH_CORE);

        for (int y = 0; y < mapH; y++) {
            for (int x = 0; x < mapW; x++) {
                if (!bossArena && !map.isDiscovered(x, y)) {
                    continue;
                }

                int cx = originX + x * cellSize;
                int cy = originY + y * cellSize;

                if (map.isPillar(x, y)) {
                    int inset = Math.max(2, cellSize / 5);
                    g2.setColor(new Color(174, 153, 129));
                    g2.drawRect(cx + inset, cy + inset, cellSize - inset * 2, cellSize - inset * 2);
                    g2.drawLine(cx + inset, cy + inset, cx + cellSize - inset, cy + cellSize - inset);
                    g2.drawLine(cx + cellSize - inset, cy + inset, cx + inset, cy + cellSize - inset);
                    continue;
                }
                if (map.isWall(x, y)) {
                    g2.setColor(wallFill);
                    g2.fillRect(cx, cy, cellSize, cellSize);
                    g2.setColor(wallBevel);
                    g2.fillRect(cx, cy, cellSize, 2);
                    if (grove && map.isGroveTrunk(x, y)) {
                        int inset = Math.max(2, cellSize / 4);
                        g2.setColor(new Color(ScenePalette.GROVE_BARK_LIGHT[0]));
                        g2.drawOval(cx + inset, cy + inset, cellSize - inset * 2, cellSize - inset * 2);
                    }
                    continue;
                }

                boolean lava = map.isLava(x, y);
                g2.setColor(lava ? lavaFill : floorFill);
                g2.fillRect(cx, cy, cellSize, cellSize);
                g2.setColor(lava ? lavaEdge : floorEdge);
                g2.drawRect(cx, cy, cellSize - 1, cellSize - 1);

                if (map.isDragonWarning(x, y)) {
                    g2.setColor(warningEdge);
                    g2.drawRect(cx + 1, cy + 1, cellSize - 3, cellSize - 3);
                    g2.drawLine(cx + 2, cy + cellSize - 3, cx + cellSize - 3, cy + 2);
                }
                if (boss != null && boss.isAlive() && x == boss.getX() && y == boss.getY()) {
                    g2.setColor(dragonArena ? dragonMarker : UiTheme.ACCENT_AMBER);
                    int inset = Math.max(2, cellSize / 4);
                    g2.fillOval(cx + inset, cy + inset, cellSize - inset * 2, cellSize - inset * 2);
                }

                Door door = map.getDoorAt(x, y);
                if (door != null) {
                    if (!door.isOpen()) {
                        g2.setColor(lockedDoorFill);
                        g2.fillRect(cx + 1, cy + 1, cellSize - 2, cellSize - 2);
                        g2.setColor(lockedDoorBar);
                        int barH = Math.max(2, cellSize / 5);
                        g2.fillRect(cx + 2, cy + (cellSize - barH) / 2, cellSize - 4, barH);
                    } else {
                        int jamb = Math.max(2, cellSize / 5);
                        g2.setColor(openDoorJamb);
                        g2.fillRect(cx + 1, cy + 1, jamb, jamb);
                        g2.fillRect(cx + cellSize - jamb - 1, cy + 1, jamb, jamb);
                        g2.fillRect(cx + 1, cy + cellSize - jamb - 1, jamb, jamb);
                        g2.fillRect(cx + cellSize - jamb - 1, cy + cellSize - jamb - 1, jamb, jamb);
                    }
                }

                if (map.isFusionTableAt(x, y)) {
                    int r = Math.max(2, cellSize / 4);
                    int centerX = cx + cellSize / 2;
                    int centerY = cy + cellSize / 2;
                    g2.setColor(UiTheme.ACCENT_CYAN);
                    g2.drawPolygon(new int[] {centerX, centerX + r, centerX, centerX - r},
                            new int[] {centerY - r, centerY, centerY + r, centerY}, 4);
                }
                if (map.isMerchantAt(x, y)) {
                    g2.setColor(UiTheme.ACCENT_GOLD);
                    int marker = Math.max(2, cellSize / 2);
                    int mx = cx + (cellSize - marker) / 2;
                    int my = cy + (cellSize - marker) / 2;
                    g2.drawRect(mx, my, marker, marker);
                    g2.drawLine(mx, my + marker / 2, mx + marker, my + marker / 2);
                }

                if (map.isStairs(x, y)) {
                    g2.setColor(map.isStairsSealed() ? lockedDoorFill : stairsStep);
                    int stepGap = Math.max(3, cellSize / 4);
                    for (int s = 1; s <= 3; s++) {
                        int sy = cy + s * stepGap - 1;
                        if (sy < cy + cellSize - 2) {
                            g2.fillRect(cx + 3, sy, cellSize - 6, Math.max(2, cellSize / 10));
                        }
                    }
                }

                if (x == player.getX() && y == player.getY()) {
                    paintPlayerMapMarker(g2, cx, cy, cellSize, player.getDirection());
                }
                if (map.isTreantWarning(x, y) || (grove && map.isThornWarning(x, y)) || map.isSporeCloud(x, y)) {
                    g2.setColor(map.isTreantWarning(x, y) ? UiTheme.ACCENT_AMBER
                            : map.isThornWarning(x, y) ? UiTheme.THORN_WARNING : UiTheme.ACCENT_GREEN);
                    g2.drawRect(cx, cy, cellSize - 1, cellSize - 1);
                }
                Chest chest = map.getChestAt(x, y);
                if (chest != null && chest.isRootboundGuarded() && !chest.isClaimed()) {
                    g2.setColor(UiTheme.ACCENT_GREEN);
                    int inset = Math.max(2, cellSize / 4);
                    g2.drawRect(cx + inset, cy + inset, cellSize - 2 * inset, cellSize - 2 * inset);
                }
            }
        }

        if (dragonArena && boss != null && boss.isAlive()) {
            g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
            FontMetrics legendFm = g2.getFontMetrics();
            String warningLabel = "Fire breath";
            String lavaLabel = "Lava";
            int gap = 26;
            int legendX = (w - UiTheme.textWidth(legendFm, warningLabel)
                    - UiTheme.textWidth(legendFm, lavaLabel) - gap) / 2;
            int legendY = originY + mapPixelH + 26;
            g2.setColor(warningEdge);
            UiTheme.drawText(g2, warningLabel, legendX, legendY);
            g2.setColor(lavaEdge);
            UiTheme.drawText(g2, lavaLabel, legendX + UiTheme.textWidth(legendFm, warningLabel) + gap, legendY);
        }
    }

    private static void paintPlayerMapMarker(Graphics2D g2, int cx, int cy, int cellSize, Direction dir) {
        g2.setColor(new Color(18, 76, 94));
        g2.fillRect(cx + 1, cy + 1, cellSize - 2, cellSize - 2);
        g2.setColor(UiTheme.ACCENT_CYAN);
        g2.drawRect(cx, cy, cellSize - 1, cellSize - 1);

        int pad = Math.max(3, cellSize / 4);
        int x0 = cx + pad;
        int x1 = cx + cellSize - 1 - pad;
        int xm = cx + cellSize / 2;
        int y0 = cy + pad;
        int y1 = cy + cellSize - 1 - pad;
        int ym = cy + cellSize / 2;

        int[] px;
        int[] py;
        switch (dir) {
            case NORTH:
                px = new int[]{xm, x1, x0};
                py = new int[]{y0, y1, y1};
                break;
            case EAST:
                px = new int[]{x1, x0, x0};
                py = new int[]{ym, y0, y1};
                break;
            case SOUTH:
                px = new int[]{xm, x1, x0};
                py = new int[]{y1, y0, y0};
                break;
            case WEST:
            default:
                px = new int[]{x0, x1, x1};
                py = new int[]{ym, y0, y1};
                break;
        }
        g2.setColor(UiTheme.ACCENT_CYAN);
        g2.fillPolygon(px, py, 3);
    }

    // ==================== INVENTORY OVERLAY ====================

    private void paintInventory(
            Graphics2D g2,
            int w,
            int h,
            GameController controller,
            Point hover,
            List<HitRegion> hits) {
        int cardW = Math.min(940, Math.max(820, w - 56));
        int cardH = Math.min(600, Math.max(480, h - 104));
        Rectangle card = modalRect(w, h, cardW, cardH);
        UiTheme.drawRetroFrame(g2, card, UiTheme.BG_CARD, UiTheme.BORDER_STRONG);

        Player p = controller.getGame().getPlayer();
        List<Item> inv = p.getInventory();
        int selected = controller.getSelectedInventoryIndex();

        // Header
        g2.setFont(UiTheme.FONT_PIXEL_TITLE);
        g2.setColor(UiTheme.TEXT_PRIMARY);
        var adventurer = p.getAdventurerClass();
        boolean showClass = !adventurer.masteries().isEmpty();
        UiTheme.drawText(g2, showClass ? "Inventory · " + adventurer.title() : "Inventory", card.x + 22, card.y + 38);

        Rectangle closeBtn = new Rectangle(card.x + card.width - 144, card.y + 14, 122, 32);
        UiTheme.drawFlatButton(g2, closeBtn, "[Esc] Back", isHovered(closeBtn, hover), false, UiTheme.BORDER_STRONG, UiTheme.FONT_PIXEL_SMALL_BOLD);
        hits.add(new HitRegion(closeBtn, controller::closeOverlay, null));

        Rectangle character = new Rectangle(closeBtn.x - 158, closeBtn.y, 150, closeBtn.height);
        UiTheme.drawFlatButton(g2, character, "[P] Character", isHovered(character, hover), false,
                UiTheme.ACCENT_CYAN, UiTheme.FONT_PIXEL_SMALL_BOLD);
        hits.add(new HitRegion(character, controller::openCharacter, null));

        // Character stat summary bar
        Rectangle statStrip = new Rectangle(card.x + 20, card.y + 56, card.width - 40, showClass ? 98 : 58);
        UiTheme.drawBox(g2, statStrip, UiTheme.BG_PANE, UiTheme.BORDER_SUBTLE);
        g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);

        String lineA = "HP " + p.getHp() + "/" + p.getMaxHp()
                + "    Mana " + p.getMana() + "/" + p.getMaxMana()
                + "    LV " + p.getLevel() + "    EXP " + p.getExp() + "/" + p.getExpThreshold()
                + "    ATK " + p.getAttackDisplay() + "    DEF " + p.getDefense();
        String weaponName = p.getEquippedWeapon() != null ? p.getEquippedWeapon().getName() : "None";
        String armorName = p.getEquippedArmor() != null ? p.getEquippedArmor().getName() : "None";
        String lineB = "Weapon: " + weaponName + "    |    Armor: " + armorName;

        g2.setColor(UiTheme.TEXT_PRIMARY);
        drawClippedString(g2, lineA, statStrip.x + 14, statStrip.y + 23, statStrip.width - 28);
        g2.setColor(UiTheme.TEXT_SECONDARY);
        drawClippedString(g2, lineB, statStrip.x + 14, statStrip.y + 47, statStrip.width - 28);
        if (showClass) {
            String ranks = adventurer.masteries().stream().map(mastery -> mastery.title() + " " + p.getMasteryRank(mastery))
                    .collect(java.util.stream.Collectors.joining("   |   "));
            g2.setColor(UiTheme.ACCENT_GOLD);
            drawClippedString(g2, ranks, statStrip.x + 14, statStrip.y + 68, statStrip.width - 28);
            g2.setColor(UiTheme.TEXT_SECONDARY);
            drawClippedString(g2, adventurer.drawback(), statStrip.x + 14, statStrip.y + 88, statStrip.width - 28);
        }

        // Two-column body
        int bodyY = statStrip.y + statStrip.height + 12;
        int bodyH = card.y + card.height - bodyY - 62;
        int leftW = (int) ((card.width - 52) * 0.44);
        int rightW = (card.width - 52) - leftW;
        Rectangle leftPane = new Rectangle(card.x + 20, bodyY, leftW, bodyH);
        Rectangle rightPane = new Rectangle(leftPane.x + leftPane.width + 12, bodyY, rightW, bodyH);

        UiTheme.drawBox(g2, leftPane, UiTheme.BG_PANE, UiTheme.BORDER_SUBTLE);
        UiTheme.drawBox(g2, rightPane, UiTheme.BG_PANE, UiTheme.BORDER_SUBTLE);

        paintInventoryItems(g2, leftPane, controller, hover, hits);

        // Right pane: selected item details & Equip/Unequip/Use button
        g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        g2.setColor(UiTheme.TEXT_SECONDARY);
        UiTheme.drawText(g2, "Details", rightPane.x + 16, rightPane.y + 24);

        if (!inv.isEmpty() && selected >= 0 && selected < inv.size()) {
            Item item = inv.get(selected);
            Color accent = itemAccentColor(item);
            if (!(item instanceof KeyItem)) {
                int badgeWidth = RarityStyle.badgeWidth(g2, item.getRarity());
                RarityStyle.paintBadge(g2, rightPane.x + rightPane.width - 16 - badgeWidth, rightPane.y + 8,
                        24, badgeWidth, item.getRarity());
            }

            g2.setFont(UiTheme.FONT_PIXEL_TITLE);
            g2.setColor(accent);
            paintItemName(g2,item,new Rectangle(rightPane.x+16,rightPane.y+38,rightPane.width-32,32),UiTheme.FONT_PIXEL_TITLE);

            g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
            g2.setColor(UiTheme.TEXT_SECONDARY);
            drawClippedString(g2, itemCategoryLabel(item) + "  |  " + item.getSummary(),
                    rightPane.x + 16, rightPane.y + 88, rightPane.width - 32);

            g2.setColor(UiTheme.BORDER_SUBTLE);
            g2.drawLine(rightPane.x + 16, rightPane.y + 100, rightPane.x + rightPane.width - 16, rightPane.y + 100);

            int artW=Math.min(200,Math.max(90,rightPane.width/3));
            Rectangle artArea=new Rectangle(rightPane.x+rightPane.width-artW-12,rightPane.y+110,
                    artW,Math.max(0,rightPane.height-180));
            ItemArtPainter.paint(g2,item.getArtId(),artArea);
            g2.setFont(UiTheme.FONT_PIXEL_BODY);
            g2.setColor(UiTheme.TEXT_PRIMARY);
            String effect = controller.describeItemDetails(item);
            if (item instanceof dungeon.item.Accessory a) {
                effect = a.effect();
                g2.setFont(UiTheme.FONT_PIXEL_SMALL);
                String warning = a.preview(p).warning();
                if (!warning.isEmpty()) {
                    g2.setColor(UiTheme.THORN_WARNING);
                    drawClippedString(g2, warning, rightPane.x+16, rightPane.y+rightPane.height-68, rightPane.width-32);
                    g2.setColor(UiTheme.TEXT_PRIMARY);
                }
            }
            List<String> descLines=UiTheme.wrapText(effect,g2.getFontMetrics(),
                    Math.max(80,rightPane.width-artW-44));
            int dy=rightPane.y+128;
            int maxDescY=rightPane.y+rightPane.height-64;
            for(String line:descLines) {
                if(dy>maxDescY) break;
                UiTheme.drawText(g2,line,rightPane.x+16,dy);
                dy+=item instanceof dungeon.item.Accessory ? 18 : 24;
            }

            String btnLabel = itemActionLabel(item, p);
            boolean hasFusionMatch = controller.hasFusionMatch(item);
            int fusionWidth = hasFusionMatch ? 110 : 0;
            Rectangle actionBtn = new Rectangle(
                    rightPane.x + 16,
                    rightPane.y + rightPane.height - 56,
                    rightPane.width - 136 - fusionWidth,
                    42
            );
            UiTheme.drawFlatButton(g2, actionBtn, btnLabel, isHovered(actionBtn, hover), false, accent, UiTheme.FONT_PIXEL_MED);
            hits.add(new HitRegion(actionBtn, controller::useSelectedInventoryItem, null));
            int nextButtonX = actionBtn.x + actionBtn.width + 8;
            if (hasFusionMatch) {
                Rectangle fuse = new Rectangle(nextButtonX, actionBtn.y, fusionWidth - 8, 42);
                UiTheme.drawFlatButton(g2, fuse, "[F] Fuse", isHovered(fuse, hover), false,
                        UiTheme.ACCENT_CYAN, UiTheme.FONT_PIXEL_SMALL_BOLD);
                hits.add(new HitRegion(fuse, controller::openFusionFromInventory, null));
                nextButtonX += fusionWidth;
            }
            Rectangle discard=new Rectangle(nextButtonX,actionBtn.y,96,42);
            boolean disposable=!(item instanceof KeyItem) && !p.isEquipped(item);
            UiTheme.drawFlatButton(g2,discard,"[X] Discard",isHovered(discard,hover),false,
                    disposable?UiTheme.ACCENT_RED:UiTheme.TEXT_MUTED,UiTheme.FONT_PIXEL_SMALL);
            if(disposable) hits.add(new HitRegion(discard,controller::discardSelectedInventoryItem,null));
        } else {
            g2.setFont(UiTheme.FONT_PIXEL_BODY);
            g2.setColor(UiTheme.TEXT_MUTED);
            List<String> emptyLines = UiTheme.wrapText("Select an item to view stats.", g2.getFontMetrics(), rightPane.width - 32);
            int dy = rightPane.y + 60;
            for (String line : emptyLines) {
                UiTheme.drawText(g2, line, rightPane.x + 16, dy);
                dy += 24;
            }
        }

        // Footer feedback + concise key line
        int feedbackY = card.y + card.height - 38;
        String feedback = controller.getLastInventoryFeedback();
        if (feedback != null && !feedback.isEmpty()) {
            g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
            g2.setColor(UiTheme.ACCENT_CYAN);
            drawClippedString(g2, feedback, card.x + 20, feedbackY, card.width - 40);
        }
        g2.setFont(UiTheme.FONT_PIXEL_SMALL);
        g2.setColor(UiTheme.TEXT_MUTED);
        drawClippedString(g2, "Up/Down Select  |  Enter Use  |  Esc Back",
                card.x + 20, card.y + card.height - 14, card.width - 40);
    }

    private void paintInventoryItems(
            Graphics2D g2, Rectangle pane, GameController controller, Point hover, List<HitRegion> hits) {
        Player player = controller.getGame().getPlayer();
        List<Item> items = player.getInventory();
        List<Integer> order = controller.getInventoryDisplayOrder();
        int selected = controller.getSelectedInventoryIndex();
        String[] categories = {"Weapon", "Armor", "Consumable", "Ammunition", "Accessory", "Key"};
        Color[] accents = {UiTheme.ACCENT_SILVER, UiTheme.ACCENT_CYAN, UiTheme.ACCENT_GREEN,
                UiTheme.ACCENT_GOLD, UiTheme.ACCENT_CYAN, UiTheme.ACCENT_GOLD};
        int[] counts = new int[categories.length];
        int[] headerTops = new int[categories.length];
        int[] itemTops = new int[items.size()];
        int[] displayNumbers = new int[items.size()];
        int rowH = 34;
        int contentHeight = 0;

        for (int category = 0; category < categories.length; category++) {
            for (int index : order) {
                if (categories[category].equals(itemCategoryLabel(items.get(index)))) counts[category]++;
            }
            // Keep the four standard categories visible even when empty.
            headerTops[category] = contentHeight;
            contentHeight += 28;
            int ordinal=0;
            for (int index : order) {
                if (categories[category].equals(itemCategoryLabel(items.get(index)))) {
                    displayNumbers[index]=++ordinal;
                    itemTops[index] = contentHeight;
                    contentHeight += rowH + 4;
                }
            }
            if (counts[category] == 0) contentHeight += 24;
            contentHeight += 8;
        }

        g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        g2.setColor(UiTheme.TEXT_SECONDARY);
        UiTheme.drawText(g2, "Items by type", pane.x + 14, pane.y + 24);

        Rectangle listArea = new Rectangle(pane.x + 10, pane.y + 36, pane.width - 20, pane.height - 66);
        int maxScroll = Math.max(0, contentHeight - listArea.height);
        int selectedTop = items.isEmpty() ? 0 : itemTops[selected];
        int scroll = Math.min(maxScroll, Math.max(0, selectedTop - (listArea.height - rowH) / 2));
        Graphics2D listG = (Graphics2D) g2.create();
        try {
            listG.clip(listArea);
            for (int category = 0; category < categories.length; category++) {
                    int headerY = listArea.y + headerTops[category] - scroll;
                listG.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
                listG.setColor(accents[category]);
                var storageType=dungeon.game.InventoryPolicy.Category.values()[category];
                String count=(player.isInventoryLimited() || storageType==dungeon.game.InventoryPolicy.Category.AMMUNITION)
                        && storageType!=dungeon.game.InventoryPolicy.Category.KEY
                        ? dungeon.game.InventoryPolicy.usedSlots(player,storageType)+"/"+player.getInventoryCapacity(storageType)
                        : ""+counts[category];
                UiTheme.drawText(listG, categories[category] + " (" + count + ")",
                        listArea.x + 4, headerY + 18);
                if (counts[category] == 0) {
                    listG.setFont(UiTheme.FONT_PIXEL_SMALL);
                    listG.setColor(UiTheme.TEXT_MUTED);
                    UiTheme.drawText(listG, "None", listArea.x + 12, headerY + 46);
                }
            }

            for (int index : order) {
                Item item = items.get(index);
                Rectangle row = new Rectangle(listArea.x, listArea.y + itemTops[index] - scroll,
                        listArea.width - 12, rowH);
                Rectangle visibleRow = row.intersection(listArea);
                if (visibleRow.isEmpty()) continue;
                boolean isSel = index == selected;
                boolean isHov = isHovered(visibleRow, hover);
                Color rowBg = isSel ? UiTheme.BG_BUTTON_ACTIVE
                        : (isHov ? UiTheme.BG_BUTTON_HOVER : new Color(23, 28, 39));
                if (item instanceof KeyItem) {
                    UiTheme.drawBox(listG, row, rowBg, isSel ? UiTheme.ACCENT_GOLD : UiTheme.BORDER_SUBTLE);
                } else {
                    RarityStyle.paintRow(listG, row, item.getRarity(), isSel || isHov,
                            isSel ? UiTheme.TEXT_PRIMARY : UiTheme.BORDER_SUBTLE);
                }
                hits.add(new HitRegion(visibleRow,
                        () -> controller.selectInventoryIndex(index),
                        () -> controller.useInventorySlot(index + 1)));

                listG.setFont(UiTheme.FONT_PIXEL_BODY_BOLD);
                FontMetrics fm = listG.getFontMetrics();
                int baseline = row.y + (row.height - fm.getHeight()) / 2 + fm.getAscent();
                listG.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
                listG.setColor(UiTheme.TEXT_SECONDARY);
                UiTheme.drawText(listG, displayNumbers[index] + ".", row.x + 10, baseline);

                boolean equipped = player.isEquipped(item);
                int nameRight = row.x + row.width - (equipped ? 39 : 9);
                if (item instanceof dungeon.item.Ammunition ammo) {
                    String count = "×" + player.ammoCount(ammo.family(), ammo.effect());
                    listG.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
                    listG.setColor(UiTheme.ACCENT_GOLD);
                    int countWidth = UiTheme.textWidth(listG.getFontMetrics(), count);
                    UiTheme.drawText(listG, count, nameRight - countWidth, baseline);
                    nameRight -= countWidth + 9;
                } else if (!(item instanceof KeyItem)) {
                    int badgeWidth = RarityStyle.badgeWidth(listG, item.getRarity());
                    int nameWidth = UiTheme.textWidth(listG.getFontMetrics(UiTheme.FONT_PIXEL_BODY),item.getName());
                    if (nameRight - row.x - badgeWidth < nameWidth + 56) badgeWidth = Math.min(badgeWidth, 43);
                    RarityStyle.paintBadge(listG, nameRight - badgeWidth, row.y + 7, 20, badgeWidth, item.getRarity());
                    nameRight -= badgeWidth + 7;
                }
                int nameX = row.x + (displayNumbers[index] >= 10 ? 45 : 32);
                paintItemName(listG, item, new Rectangle(nameX, row.y + 4,
                        nameRight - nameX, 26), UiTheme.FONT_PIXEL_BODY_BOLD);
                if (equipped) {
                    listG.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
                    listG.setColor(UiTheme.ACCENT_CYAN);
                    UiTheme.drawText(listG, "[E]", row.x + row.width
                            - UiTheme.textWidth(listG.getFontMetrics(), "[E]") - 10, baseline);
                }
            }
        } finally {
            listG.dispose();
        }

        if (maxScroll > 0) {
            int trackX = listArea.x + listArea.width - 4;
            int thumbH = Math.max(24, listArea.height * listArea.height / contentHeight);
            int thumbY = listArea.y + (listArea.height - thumbH) * scroll / maxScroll;
            g2.setColor(UiTheme.BORDER_SUBTLE);
            g2.fillRect(trackX, listArea.y, 3, listArea.height);
            g2.setColor(UiTheme.ACCENT_CYAN);
            g2.fillRect(trackX, thumbY, 3, thumbH);
            g2.setFont(UiTheme.FONT_PIXEL_SMALL);
            g2.setColor(UiTheme.TEXT_MUTED);
            UiTheme.drawText(g2, "Up/Down / Wheel to scroll", pane.x + 14, pane.y + pane.height - 10);
        }
    }

    static void paintItemName(Graphics2D g, Item item, Rectangle area, Font font) {
        if (area.width <= 4 || area.height <= 2) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.clip(area);
            Font textFont = UiTheme.pixelFont(font.getSize2D());
            g2.setFont(textFont);
            FontMetrics fm = g2.getFontMetrics();
            int x = area.x + 2;
            int width = area.width - 4;
            int baseline = area.y + (area.height - fm.getHeight()) / 2 + fm.getAscent();
            String name = item.getName();

            Color outline;
            if (item.getRarity() == RewardRarity.NORMAL) {
                outline = new Color(0x080B12);
            } else {
                Color c = RewardOverlayRenderer.rarityBorderColor(item.getRarity());
                outline = new Color(
                        Math.round(c.getRed() * 0.55f),
                        Math.round(c.getGreen() * 0.55f),
                        Math.round(c.getBlue() * 0.55f));
            }

            g2.setColor(outline);
            drawClippedString(g2, name, x - 1, baseline, width);
            drawClippedString(g2, name, x + 1, baseline, width);
            drawClippedString(g2, name, x, baseline - 1, width);
            drawClippedString(g2, name, x, baseline + 1, width);

            g2.setColor(UiTheme.TEXT_PRIMARY);
            drawClippedString(g2, name, x, baseline, width);
        } finally {
            g2.dispose();
        }
    }


    private static Color itemAccentColor(Item item) {
        if (item instanceof KeyItem) {
            return UiTheme.ACCENT_GOLD;
        }
        if (item instanceof ManaPotion) {
            return UiTheme.MANA_WHITE;
        }
        if (item instanceof Potion) {
            return UiTheme.ACCENT_GREEN;
        }
        if (item instanceof Weapon) {
            return item.getRarity() != RewardRarity.NORMAL
                    ? RewardOverlayRenderer.rarityBorderColor(item.getRarity())
                    : UiTheme.ACCENT_SILVER;
        }
        if (item instanceof Armor) {
            return item.getRarity() != RewardRarity.NORMAL
                    ? RewardOverlayRenderer.rarityBorderColor(item.getRarity())
                    : UiTheme.ACCENT_CYAN;
        }
        return UiTheme.TEXT_PRIMARY;
    }

    private static String itemCategoryLabel(Item item) {
        if (item instanceof dungeon.item.Accessory) return "Accessory";
        if (item instanceof dungeon.item.Ammunition) return "Ammunition";
        if (item instanceof Weapon) {
            return "Weapon";
        }
        if (item instanceof Armor) {
            return "Armor";
        }
        if (item instanceof Potion || item instanceof ManaPotion) {
            return "Consumable";
        }
        if (item instanceof KeyItem) {
            return "Key";
        }
        return "Consumable";
    }

    private static String itemActionLabel(Item item, Player p) {
        if (item instanceof dungeon.item.Accessory) return p.isEquipped(item) ? "Remove (1 turn)" : "Equip (1 turn)";
        if (item instanceof dungeon.item.Ammunition ammo) {
            return p.selectedAmmunition(ammo.family()) == ammo.effect() ? "Selected" : "Select Ammo";
        }
        if (item instanceof Weapon) {
            return (p.getEquippedWeapon() == item)
                    ? "Unequip"
                    : "Equip";
        }
        if (item instanceof Armor) {
            return (p.getEquippedArmor() == item)
                    ? "Unequip"
                    : "Equip";
        }
        if (item instanceof ManaPotion) {
            return (p.getMana() >= p.getMaxMana())
                    ? "Mana Full"
                    : "Drink";
        }
        if (item instanceof Potion) {
            return (p.getHp() >= p.getMaxHp())
                    ? "HP Full"
                    : "Drink";
        }
        if (item instanceof KeyItem) {
            return "Inspect";
        }
        return "Use";
    }

    // ==================== SKILLS OVERLAY (E) ====================

    private void paintSkills(
            Graphics2D g2, int w, int h, GameController controller, Point hover, List<HitRegion> hits) {
        int cardW = Math.min(1060, w - 48);
        int cardH = Math.min(664, h - TOP_CLEARANCE - 84);
        Rectangle card = new Rectangle((w - cardW) / 2,
                TOP_CLEARANCE + (h - TOP_CLEARANCE - 84 - cardH) / 2, cardW, cardH);
        UiTheme.drawRetroFrame(g2, card, UiTheme.BG_CARD, UiTheme.ACCENT_SILVER);
        Player player = controller.getGame().getPlayer();
        GameAnimator animator = controller.getAnimator();

        g2.setFont(UiTheme.FONT_PIXEL_TITLE);
        g2.setColor(UiTheme.TEXT_PRIMARY);
        UiTheme.drawText(g2, "Skill", card.x + 28, card.y + 44);
        Rectangle back = new Rectangle(card.x + card.width - 180, card.y + 16, 152, 32);
        UiTheme.drawFlatButton(g2, back, "[E / Esc] Back", isHovered(back, hover), false,
                UiTheme.BORDER_STRONG, UiTheme.FONT_PIXEL_SMALL_BOLD);
        hits.add(new HitRegion(back, controller::closeOverlay, null));

        Rectangle stats = new Rectangle(card.x + 28, card.y + 74, card.width - 56, 190);
        UiTheme.drawBox(g2, stats, UiTheme.BG_CARD, UiTheme.BORDER_SUBTLE);
        g2.setFont(UiTheme.FONT_PIXEL_BODY_BOLD);
        g2.setColor(UiTheme.TEXT_PRIMARY);
        int bonus = animator.getDisplayedPendingAttackBonus(player);
        String attack = player.getAttack() + (bonus > 0 ? " (+" + bonus + ")" : "");
        UiTheme.drawText(g2, "ATK " + attack + "    DEF " + player.getDefense(), stats.x + 20, stats.y + 32);
        g2.setColor(UiTheme.TEXT_SECONDARY);
        UiTheme.drawText(g2, "WP " + animator.getDisplayedWishdomPoints(player), stats.x + 20, stats.y + 62);
        int slots=player.getSkillCapacity();
        int slotWidth=(stats.width-40-8*(slots-1))/slots;
        for(int i=0;i<slots;i++) {
            final int slot=i;
            Skill skill = player.getEquippedSkill(i);
            Rectangle target=new Rectangle(stats.x+20+i*(slotWidth+8),stats.y+76,slotWidth,48);
            Color color=skill==null?UiTheme.TEXT_MUTED:SkillStatusView.color(SkillStatusView.status(controller.getGame(),skill));
            UiTheme.drawBox(g2,target,UiTheme.BG_PANE,color);
            g2.setFont(UiTheme.FONT_PIXEL_BODY_BOLD);g2.setColor(UiTheme.TEXT_PRIMARY);
            UiTheme.drawText(g2,"["+(i+1)+"]",target.x+8,target.y+22);
            g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
            drawClippedString(g2,skill==null?"Empty":skill.getName(),target.x+48,target.y+20,target.width-56);
            g2.setFont(UiTheme.FONT_PIXEL_SMALL);g2.setColor(color);
            drawClippedString(g2,skill==null?"":SkillStatusView.status(controller.getGame(),skill).text(),
                    target.x+48,target.y+40,target.width-56);
            hits.add(new HitRegion(target,()->controller.equipSelectedSkill(slot),null));
        }
        int barGap = 24;
        int barW = (stats.width - 40 - barGap) / 2;
        paintSkillResourceBar(g2, stats.x + 20, stats.y + 148, barW, "HP",
                animator.getDisplayedHp(player), animator.getDisplayedMaxHp(player),
                UiTheme.ACCENT_RED, UiTheme.ACCENT_RED_DARK);
        paintSkillResourceBar(g2, stats.x + 20 + barW + barGap, stats.y + 148, barW, "Mana",
                animator.getDisplayedMana(player), animator.getDisplayedMaxMana(player),
                UiTheme.MANA_WHITE, UiTheme.MANA_TRACK);

        int bodyY = card.y + 278;
        int paneW = (card.width - 80) / 2;
        int bodyH = card.height - 326;
        Rectangle left = new Rectangle(card.x + 28, bodyY, paneW, bodyH);
        Rectangle right = new Rectangle(left.x + left.width + 24, bodyY, paneW, bodyH);
        UiTheme.drawBox(g2, left, UiTheme.BG_CARD, UiTheme.BORDER_SUBTLE);
        UiTheme.drawBox(g2, right, UiTheme.BG_CARD, UiTheme.BORDER_SUBTLE);
        paintSkillList(g2, left, controller, hover, hits);

        g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        g2.setColor(UiTheme.TEXT_SECONDARY);

        Skill selected = controller.getSelectedSkill();
        if (selected == null || !player.canSeeSkill(selected)) {
            g2.setFont(UiTheme.FONT_PIXEL_BODY);
            g2.setColor(UiTheme.TEXT_MUTED);
            List<String> prompt = UiTheme.wrapText("Select a skill to view its details.",
                    g2.getFontMetrics(), right.width - 40);
            int textY = right.y + 74;
            for (String line : prompt) {
                UiTheme.drawText(g2, line, right.x + 20, textY);
                textY += 24;
            }
        } else {
            boolean learned = player.hasLearnedSkill(selected);
            SkillProgress progress = player.getSkillProgress(selected);
            int assignedKey=SkillStatusView.key(player,selected);
            String title = (assignedKey>0?"["+assignedKey+"] ":"") + ((learned && progress != null && progress.getRank() > 1)
                    ? selected.getName() + " (Rank " + progress.getRank() + ")"
                    : selected.getName());
            g2.setFont(UiTheme.FONT_PIXEL_TITLE);
            g2.setColor(UiTheme.ACCENT_SILVER);
            drawClippedString(g2, title, right.x + 20, right.y + 54, right.width - 40);
            g2.setColor(UiTheme.BORDER_SUBTLE);
            g2.drawLine(right.x + 20, right.y + 66, right.x + right.width - 20, right.y + 66);
            g2.setFont(UiTheme.FONT_PIXEL_BODY);
            g2.setColor(UiTheme.TEXT_PRIMARY);
            int textY = right.y + 94;
            for (String line : UiTheme.wrapText(player.getSkillDescription(selected), g2.getFontMetrics(), right.width - 40)) {
                if (textY > right.y + right.height - 104) break;
                UiTheme.drawText(g2, line, right.x + 20, textY);
                textY += 24;
            }

            SkillStatusView.Status skillStatus=SkillStatusView.status(controller.getGame(),selected);
            boolean threatBlocked=!learned && controller.getGame().isInClosePursuitOrAdjacentThreat();
            boolean assignOnlySlot = learned && assignedKey == 0 && slots == 1;
            boolean enabled=(learned?skillStatus.usable() || assignOnlySlot:!threatBlocked && player.getWishdomPoints()>=selected.getWpCost())
                    && !animator.isInputLocked();
            String cost=learned?player.getSkillManaCost(selected)+" Mana  |  +"+player.getSkillPowerDisplay(selected)+" "+selected.getPowerLabel():selected.getWpCost()+" WP";
            String action=learned?(skillStatus.usable()?"Use ["+assignedKey+"]":skillStatus.text())
                    :threatBlocked?"Threat nearby":player.getWishdomPoints()<selected.getWpCost()?"Not enough WP":"Unlock";
            if (learned && assignedKey == 0) action = assignOnlySlot ? "Assign to [1]" : "Press 1–" + slots + " to assign";
            g2.setFont(UiTheme.FONT_PIXEL_BODY);
            g2.setColor(UiTheme.TEXT_SECONDARY);
            UiTheme.drawText(g2, cost, right.x + 20, right.y + right.height - 80);
            Rectangle button = new Rectangle(right.x + 20, right.y + right.height - 64, right.width - 40, 44);
            if (enabled) {
                UiTheme.drawFlatButton(g2, button, action, isHovered(button, hover), false,
                        UiTheme.ACCENT_SILVER, UiTheme.FONT_PIXEL_MED);
                hits.add(new HitRegion(button, controller::activateSelectedSkill, null));
            } else {
                UiTheme.drawBox(g2, button, UiTheme.BG_CARD, UiTheme.BORDER_SUBTLE);
                g2.setFont(UiTheme.FONT_PIXEL_MED);
                g2.setColor(UiTheme.TEXT_MUTED);
                drawCenteredString(g2, action, button.x, button.width, button.y + 29);
            }
        }

        g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        g2.setColor(UiTheme.ACCENT_CYAN);
        String feedback = controller.getLastSkillFeedback();
        if (feedback != null && !feedback.isEmpty()) {
            drawClippedString(g2, feedback, card.x + 28, card.y + card.height - 28, card.width - 56);
        }
        g2.setFont(UiTheme.FONT_PIXEL_SMALL);
        g2.setColor(UiTheme.TEXT_MUTED);
        drawClippedString(g2, "Up/Down Select  |  " + (slots == 1 ? "1 Assign" : "1–" + slots + " Assign") + "  |  E / Esc Back",
                card.x + 28, card.y + card.height - 10, card.width - 56);
    }

    private void paintSkillList(
            Graphics2D g2, Rectangle pane, GameController controller, Point hover, List<HitRegion> hits) {
        Player player = controller.getGame().getPlayer();
        List<Skill> skills = controller.getSkillDisplayOrder();
        Skill selected = controller.getSelectedSkill();
        int[] tops = new int[skills.size()];
        int[] headers = new int[2];
        int[] counts = new int[2];
        int height = 0;
        int selectedTop = 0;
        for (int group = 0; group < 2; group++) {
            headers[group] = height;
            height += 32;
            for (int i = 0; i < skills.size(); i++) {
                Skill skill = skills.get(i);
                if (!player.canSeeSkill(skill)
                        || player.hasLearnedSkill(skill) != (group == 0)) continue;
                counts[group]++;
                tops[i] = height;
                if (selected != null && selected.getId().equals(skill.getId())) selectedTop = height;
                height += 42;
            }
            if (counts[group] == 0) height += 30;
            height += 20;
        }
        Rectangle area = new Rectangle(pane.x + 20, pane.y + 16, pane.width - 40, pane.height - 32);
        int maxScroll = Math.max(0, height - area.height);
        int scroll = Math.min(maxScroll, Math.max(0, selectedTop - (area.height - 34) / 2));
        Graphics2D listG = (Graphics2D) g2.create();
        try {
            listG.clip(area);
            for (int group = 0; group < 2; group++) {
                int y = area.y + headers[group] - scroll;
                listG.setFont(UiTheme.FONT_PIXEL_BODY);
                listG.setColor(UiTheme.TEXT_SECONDARY);
                UiTheme.drawText(listG, group == 0 ? "Learned" : "Offered", area.x, y + 20);
                if (counts[group] == 0) {
                    listG.setFont(UiTheme.FONT_PIXEL_SMALL);
                    listG.setColor(UiTheme.TEXT_MUTED);
                    UiTheme.drawText(listG, group == 0 ? "No learned skills." : "None at this level.", area.x, y + 50);
                }
            }
            for (int i = 0; i < skills.size(); i++) {
                Skill skill = skills.get(i);
                if (!player.canSeeSkill(skill)) continue;
                Rectangle row = new Rectangle(area.x, area.y + tops[i] - scroll, area.width - 8, 34);
                Rectangle visible = row.intersection(area);
                if (visible.isEmpty()) continue;
                boolean isSelected = selected != null && selected.getId().equals(skill.getId());
                UiTheme.drawBox(listG, row, isSelected ? UiTheme.BG_BUTTON_ACTIVE
                                : isHovered(visible, hover) ? UiTheme.BG_BUTTON_HOVER : UiTheme.BG_BUTTON,
                        isSelected ? UiTheme.ACCENT_SILVER : UiTheme.BORDER_SUBTLE);
                listG.setFont(UiTheme.FONT_PIXEL_BODY);
                listG.setColor(UiTheme.ACCENT_SILVER);
                SkillProgress prog = player.getSkillProgress(skill);
                String rankTag = (prog != null && prog.getRank() > 1) ? " (R" + prog.getRank() + ")" : "";
                String label = skill.getName() + rankTag + (!player.hasViewedSkill(skill) ? " [NEW]" : "");
                int key=SkillStatusView.key(player,skill);
                drawClippedString(listG,label,row.x+10,row.y+23,row.width-20-(key>0?44:0));
                if(key>0) {
                    listG.setFont(UiTheme.FONT_PIXEL_BODY_BOLD);
                    listG.setColor(UiTheme.ACCENT_CYAN);
                    UiTheme.drawText(listG,"["+key+"]",row.x+row.width-40,row.y+23);
                }
                hits.add(new HitRegion(visible, () -> controller.selectSkill(skill.getId()), null));
            }
        } finally {
            listG.dispose();
        }
        if (maxScroll > 0) {
            int thumbH = Math.max(24, area.height * area.height / height);
            g2.setColor(UiTheme.ACCENT_SILVER);
            g2.fillRect(pane.x + pane.width - 9,
                    area.y + (area.height - thumbH) * scroll / maxScroll, 3, thumbH);
        }
    }

    private static void paintSkillResourceBar(
            Graphics2D g2, int x, int labelY, int width, String name, int current, int maximum,
            Color fill, Color track) {
        g2.setFont(UiTheme.FONT_PIXEL_BODY);
        g2.setColor(fill);
        UiTheme.drawText(g2, name + " " + current + "/" + maximum, x, labelY);
        Rectangle bar = new Rectangle(x, labelY + 14, width, 18);
        UiTheme.drawBox(g2, bar, track, UiTheme.BORDER_STRONG);
        double fraction = Math.max(0.0, Math.min(1.0, (double) current / Math.max(1, maximum)));
        int fillWidth = (int) Math.round((width - 2) * fraction);
        if (fillWidth > 0) {
            g2.setColor(fill);
            g2.fillRect(bar.x + 1, bar.y + 1, fillWidth, bar.height - 2);
        }
    }

    // ==================== LOG OVERLAY (F3) ====================

    private void paintLog(
            Graphics2D g2,
            int w,
            int h,
            GameController controller,
            Point hover,
            List<HitRegion> hits) {
        int cardW = Math.min(920, Math.max(780, w - 56));
        int cardH = Math.min(600, Math.max(480, h - 104));
        Rectangle card = modalRect(w, h, cardW, cardH);
        UiTheme.drawRetroFrame(g2, card, UiTheme.BG_CARD, UiTheme.BORDER_STRONG);

        List<MessageFeed.Entry> entries = controller.getMessageFeed().getJournalEntries();

        g2.setFont(UiTheme.FONT_PIXEL_TITLE);
        g2.setColor(UiTheme.TEXT_PRIMARY);
        UiTheme.drawText(g2, "Log", card.x + 22, card.y + 38);

        Game logGame = controller.getGame();
        DungeonMap logMap = logGame.getMap();
        String seedMeta = "Seed: " + logGame.getSeedCode() + "  |  "
                + logMap.getWidth() + "x" + logMap.getHeight() + " (" + logMap.getSizeLabel() + ")";
        g2.setFont(UiTheme.FONT_PIXEL_SMALL);
        g2.setColor(UiTheme.TEXT_SECONDARY);
        drawClippedString(g2, seedMeta, card.x + 92, card.y + 36, card.width - 280);

        Rectangle closeBtn = new Rectangle(card.x + card.width - 172, card.y + 14, 150, 32);
        UiTheme.drawFlatButton(g2, closeBtn, "[F3 / Esc] Back", isHovered(closeBtn, hover), false, UiTheme.BORDER_STRONG, UiTheme.FONT_PIXEL_SMALL_BOLD);
        hits.add(new HitRegion(closeBtn, controller::closeOverlay, null));

        Rectangle logPane = new Rectangle(card.x + 20, card.y + 58, card.width - 40, card.height - 116);
        UiTheme.drawBox(g2, logPane, UiTheme.BG_PANE, UiTheme.BORDER_SUBTLE);

        Shape oldClip = g2.getClip();
        g2.clipRect(logPane.x + 4, logPane.y + 4, logPane.width - 8, logPane.height - 8);

        g2.setFont(UiTheme.FONT_PIXEL_BODY);
        FontMetrics fm = g2.getFontMetrics();
        int textLeftOffset = 74;
        int maxTextW = logPane.width - textLeftOffset - 16;

        if (entries.isEmpty()) {
            g2.setColor(UiTheme.TEXT_MUTED);
            UiTheme.drawText(g2, "No messages yet.", logPane.x + 16, logPane.y + 34);
        } else {
            int scrollFromBottom = controller.getJournalScrollFromBottom();
            int endIdx = Math.max(0, entries.size() - 1 - scrollFromBottom);
            int y = logPane.y + logPane.height - 12;

            for (int i = endIdx; i >= 0 && y > logPane.y + 10; i--) {
                MessageFeed.Entry entry = entries.get(i);
                List<String> wrapped = UiTheme.wrapText(entry.text, fm, maxTextW);
                int lineCount = Math.max(1, wrapped.size());
                int blockH = lineCount * 24 + 10;
                int topY = y - blockH;
                if (topY < logPane.y + 4 && i != endIdx) break;

                g2.setColor(new Color(30, 38, 52));
                g2.drawLine(logPane.x + 10, y + 2, logPane.x + logPane.width - 10, y + 2);

                g2.setFont(UiTheme.FONT_PIXEL_SMALL);
                g2.setColor(UiTheme.TEXT_MUTED);
                String tag = String.format("#%03d", entry.actionNumber);
                UiTheme.drawText(g2, tag, logPane.x + 14, topY + 21);

                g2.setFont(UiTheme.FONT_PIXEL_BODY);
                g2.setColor(UiTheme.colorForFeedKind(entry.kind));
                int lineY = topY + 21;
                for (String line : wrapped) {
                    UiTheme.drawText(g2, line, logPane.x + textLeftOffset, lineY);
                    lineY += 24;
                }
                y = topY - 4;
            }
        }
        g2.setClip(oldClip);

        int btnY = card.y + card.height - 46;
        Rectangle olderBtn = new Rectangle(card.x + 20, btnY, 96, 32);
        Rectangle newerBtn = new Rectangle(card.x + 126, btnY, 96, 32);
        UiTheme.drawFlatButton(g2, olderBtn, "Older", isHovered(olderBtn, hover), false, null, UiTheme.FONT_PIXEL_SMALL_BOLD);
        UiTheme.drawFlatButton(g2, newerBtn, "Newer", isHovered(newerBtn, hover), false, null, UiTheme.FONT_PIXEL_SMALL_BOLD);
        hits.add(new HitRegion(olderBtn, () -> controller.scrollJournal(3), null));
        hits.add(new HitRegion(newerBtn, () -> controller.scrollJournal(-3), null));

        g2.setFont(UiTheme.FONT_PIXEL_SMALL);
        g2.setColor(UiTheme.TEXT_MUTED);
        drawClippedString(g2, "Up/Down Scroll  |  F3 / Esc Back", card.x + 240, btnY + 22, card.width - 260);
    }

    // ==================== RISK CONFIRMATION OVERLAY ====================

    private void paintRiskConfirm(
            Graphics2D g2,
            int w,
            int h,
            GameController controller,
            Point hover,
            List<HitRegion> hits) {
        Game game = controller.getGame();
        Player player = game.getPlayer();
        RiskPrompt prompt = game.getActiveRiskPrompt();

        int modalW = Math.min(680, Math.max(600, w - 64));
        int modalH = Math.min(344, Math.max(312, h - TOP_CLEARANCE - 140));
        Rectangle card = modalRect(w, h, modalW, modalH);
        UiTheme.drawRetroFrame(g2, card, UiTheme.BG_CARD, UiTheme.RISK_CURSE_ACCENT);

        // Top amber accent stripe
        g2.setColor(UiTheme.RISK_CURSE_ACCENT);
        g2.fillRect(card.x + 2, card.y + 2, card.width - 4, 4);

        // Concise title (no duplicate [RISK] + OPTIONAL RISK badge clutter)
        g2.setFont(UiTheme.FONT_PIXEL_TITLE);
        g2.setColor(UiTheme.RISK_CURSE_ACCENT);
        UiTheme.drawText(g2, "Cursed Chest", card.x + 24, card.y + 40);

        if (prompt == null) {
            return;
        }
        CurseSpec curse = prompt.getCurse();
        boolean affordable = prompt.canAfford(player);

        // Two clean side-by-side boxes: Left = Cost & exact HP/Mana transition, Right = Improved guarantee
        int boxY = card.y + 58;
        int boxH = card.height - 166;
        int gap = 16;
        int colW = (card.width - 48 - gap) / 2;
        Rectangle costBox = new Rectangle(card.x + 24, boxY, colW, boxH);
        Rectangle rewardBox = new Rectangle(costBox.x + colW + gap, boxY, colW, boxH);

        UiTheme.drawBox(g2, costBox, UiTheme.RISK_CURSE_BG,
                affordable ? UiTheme.ACCENT_RED : UiTheme.BORDER_STRONG);
        UiTheme.drawBox(g2, rewardBox, UiTheme.BG_PANE, UiTheme.ACCENT_GOLD);

        // Left box: seal name, exact cost, and exact before -> after resource transition
        g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        g2.setColor(UiTheme.RISK_CURSE_ACCENT);
        UiTheme.drawText(g2, curse.getCostType().getSealName(), costBox.x + 14, costBox.y + 26);

        g2.setFont(UiTheme.FONT_PIXEL_HERO);
        g2.setColor(curse.getCostType() == CurseCostType.HP ? UiTheme.ACCENT_RED : UiTheme.MANA_WHITE);
        drawCenteredString(g2, curse.formatCostLabel(), costBox.x + 8, costBox.width - 16, costBox.y + 76);

        g2.setFont(UiTheme.FONT_PIXEL_BODY_BOLD);
        g2.setColor(UiTheme.TEXT_PRIMARY);
        drawCenteredString(g2, prompt.getResourcePreview(player), costBox.x + 8, costBox.width - 16, costBox.y + 114);

        if (!affordable) {
            String req = curse.getCostType() == CurseCostType.HP
                    ? ("Requires > " + curse.getCostAmount() + " HP")
                    : ("Requires " + curse.getCostAmount() + " Mana");
            g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
            g2.setColor(UiTheme.ACCENT_RED);
            drawCenteredString(g2, req, costBox.x + 10, costBox.width - 20, costBox.y + boxH - 18);
        }

        // Right box: actual config-driven improved reward guarantee (zero leak of hidden category/rarity)
        g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        g2.setColor(UiTheme.ACCENT_GOLD);
        UiTheme.drawText(g2, "Improved Reward", rewardBox.x + 14, rewardBox.y + 26);

        g2.setFont(UiTheme.FONT_PIXEL_LARGE);
        g2.setColor(UiTheme.RARITY_RARE);
        drawCenteredString(g2, prompt.getGuaranteeHeadline(), rewardBox.x + 8, rewardBox.width - 16, rewardBox.y + 68);

        g2.setFont(UiTheme.FONT_PIXEL_BODY);
        g2.setColor(UiTheme.TEXT_PRIMARY);
        List<String> gLines = UiTheme.wrapText(
                prompt.getGuaranteeBody(),
                g2.getFontMetrics(), rewardBox.width - 28);
        int gy = rewardBox.y + 102;
        for (String line : gLines) {
            if (gy > rewardBox.y + rewardBox.height - 12) break;
            UiTheme.drawText(g2, line, rewardBox.x + 14, gy);
            gy += 22;
        }

        // Optional feedback line if user pressed Enter while unaffordable
        String feedback = controller.getLastRiskFeedback();
        if (feedback != null && !feedback.isEmpty()) {
            g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
            g2.setColor(UiTheme.ACCENT_RED);
            drawClippedString(g2, feedback, card.x + 24, card.y + card.height - 92, card.width - 48);
        }

        // Action buttons: Pay & Open vs Leave
        int btnY = card.y + card.height - 80;
        int btnW = (card.width - 48 - gap) / 2;
        Rectangle confirmBtn = new Rectangle(card.x + 24, btnY, btnW, 44);
        Rectangle declineBtn = new Rectangle(confirmBtn.x + btnW + gap, btnY, btnW, 44);

        if (affordable) {
            UiTheme.drawFlatButton(
                    g2, confirmBtn,
                    "Pay " + curse.formatCostLabel() + " & Open [Enter]",
                    isHovered(confirmBtn, hover), false, UiTheme.RISK_CURSE_ACCENT, UiTheme.FONT_PIXEL_MED);
            hits.add(new HitRegion(confirmBtn, controller::confirmRiskPrompt, null));
        } else {
            UiTheme.drawBox(g2, confirmBtn, UiTheme.BG_PANE, UiTheme.BORDER_SUBTLE);
            g2.setFont(UiTheme.FONT_PIXEL_MED);
            g2.setColor(UiTheme.TEXT_MUTED);
            drawCenteredString(g2, "Cannot Afford", confirmBtn.x, confirmBtn.width, confirmBtn.y + 29);
        }

        UiTheme.drawFlatButton(
                g2, declineBtn,
                "Leave [Esc]",
                isHovered(declineBtn, hover), false, UiTheme.ACCENT_CYAN, UiTheme.FONT_PIXEL_MED);
        hits.add(new HitRegion(declineBtn, controller::declineRiskPrompt, null));

        // Concise key hint footer
        g2.setFont(UiTheme.FONT_PIXEL_SMALL);
        g2.setColor(UiTheme.TEXT_MUTED);
        drawCenteredString(g2, "Enter / Y Pay & Open  |  Esc / N Leave",
                card.x + 16, card.width - 32, card.y + card.height - 14);
    }

    // ==================== PAUSE OVERLAY (3 OPTIONS: RESUME / RESTART / QUIT) ====================

    private void paintPause(
            Graphics2D g2,
            int w,
            int h,
            GameController controller,
            Point hover,
            List<HitRegion> hits) {
        Rectangle card = modalRect(w, h, 420, 410);
        UiTheme.drawRetroFrame(g2, card, UiTheme.BG_CARD, UiTheme.BORDER_STRONG);

        g2.setFont(UiTheme.FONT_PIXEL_TITLE);
        g2.setColor(UiTheme.TEXT_PRIMARY);
        drawCenteredString(g2, "Paused", card.x, card.width, card.y + 48);

        String[] labels = {
                "Resume",
                "Restart",
                "Quit"
        };
        Color[] accents = {
                UiTheme.ACCENT_CYAN,
                UiTheme.ACCENT_GOLD,
                UiTheme.ACCENT_RED
        };

        int selected = controller.getPauseSelectionIndex();
        int btnY = card.y + 82;
        for (int i = 0; i < labels.length; i++) {
            Rectangle btn = new Rectangle(card.x + 48, btnY + i * 60, card.width - 96, 44);
            boolean hov = isHovered(btn, hover);
            boolean act = (i == selected);
            UiTheme.drawFlatButton(g2, btn, labels[i], hov, act, accents[i], UiTheme.FONT_PIXEL_MED);
            final int option = i;
            hits.add(new HitRegion(btn, () -> controller.activatePauseOption(option), null));
        }

        Rectangle sound = new Rectangle(card.x + 28, card.y + 264, card.width - 56, 122);
        paintSoundControls(g2, sound, controller, hover, hits);
    }

    private void paintSoundControls(Graphics2D g2, Rectangle sound, GameController controller,
                                    Point hover, List<HitRegion> hits) {
        boolean muted = controller.isSoundMuted();
        int volume = controller.getSoundVolume();
        int x = sound.x + 14;
        int right = sound.x + sound.width - 14;
        UiTheme.drawBox(g2, sound, UiTheme.BG_PANE, UiTheme.BORDER_SUBTLE);

        g2.setFont(UiTheme.FONT_PIXEL_MED);
        g2.setColor(UiTheme.TEXT_PRIMARY);
        UiTheme.drawText(g2, "Sound", x, sound.y + 34);

        Rectangle muteButton = new Rectangle(right - 128, sound.y + 12, 128, 32);
        UiTheme.drawFlatButton(g2, muteButton, muted ? "Unmute [M]" : "Mute [M]",
                isHovered(muteButton, hover), false, UiTheme.ACCENT_SILVER, UiTheme.FONT_PIXEL_SMALL_BOLD);
        hits.add(new HitRegion(muteButton, controller::toggleSoundMuted, null));

        Rectangle lower = new Rectangle(x, sound.y + 54, 36, 34);
        Rectangle raise = new Rectangle(right - 36, lower.y, 36, lower.height);
        UiTheme.drawFlatButton(g2, lower, "-", isHovered(lower, hover), false,
                UiTheme.ACCENT_SILVER, UiTheme.FONT_PIXEL_MED);
        UiTheme.drawFlatButton(g2, raise, "+", isHovered(raise, hover), false,
                UiTheme.ACCENT_SILVER, UiTheme.FONT_PIXEL_MED);
        hits.add(new HitRegion(lower, () -> controller.adjustSoundVolume(-10), null));
        hits.add(new HitRegion(raise, () -> controller.adjustSoundVolume(10), null));

        int meterX = lower.x + lower.width + 12;
        int meterWidth = raise.x - 12 - meterX;
        g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        g2.setColor(UiTheme.TEXT_PRIMARY);
        drawCenteredString(g2, "Volume " + volume + "%", meterX, meterWidth, sound.y + 68);
        Rectangle meter = new Rectangle(meterX, sound.y + 75, meterWidth, 10);
        UiTheme.drawBox(g2, meter, UiTheme.BG_CARD, UiTheme.BORDER_SUBTLE);
        int fillWidth = (meter.width - 2) * volume / 100;
        g2.setColor(muted ? UiTheme.TEXT_MUTED : UiTheme.ACCENT_SILVER);
        g2.fillRect(meter.x + 1, meter.y + 1, fillWidth, meter.height - 2);

        g2.setFont(UiTheme.FONT_PIXEL_SMALL);
        g2.setColor(UiTheme.TEXT_SECONDARY);
        drawCenteredString(g2, "Left / Right adjust volume", x, right - x, sound.y + 108);
    }

    // ==================== VICTORY / GAME OVER OVERLAYS ====================

    private void paintVictory(
            Graphics2D g2,
            int w,
            int h,
            GameController controller,
            Point hover,
            List<HitRegion> hits) {
        paintEndCard(
                g2, w, h, controller, hover, hits,
                "FLOOR 1 COMPLETE",
                "You descend from the Sunken Ward.",
                UiTheme.ACCENT_GOLD
        );
    }

    private void paintGameOver(
            Graphics2D g2,
            int w,
            int h,
            GameController controller,
            Point hover,
            List<HitRegion> hits) {
        paintEndCard(
                g2, w, h, controller, hover, hits,
                "YOU HAVE FALLEN",
                "Defeated in the Sunken Ward.",
                UiTheme.ACCENT_RED
        );
    }

    private void paintEndCard(
            Graphics2D g2,
            int w,
            int h,
            GameController controller,
            Point hover,
            List<HitRegion> hits,
            String title,
            String subtitle,
            Color accent) {
        Rectangle card = modalRect(w, h, 640, 444);
        UiTheme.drawRetroFrame(g2, card, UiTheme.BG_CARD, accent);

        g2.setColor(accent);
        g2.fillRect(card.x + 2, card.y + 2, card.width - 4, 4);

        g2.setFont(UiTheme.FONT_PIXEL_HERO);
        g2.setColor(accent);
        drawCenteredString(g2, title, card.x, card.width, card.y + 56);

        g2.setFont(UiTheme.FONT_PIXEL_BODY);
        g2.setColor(UiTheme.TEXT_SECONDARY);
        drawCenteredString(g2, subtitle, card.x, card.width, card.y + 88);

        Game game = controller.getGame();
        Player p = game.getPlayer();
        DungeonMap m = game.getMap();

        Rectangle summary = new Rectangle(card.x + 26, card.y + 108, card.width - 52, 224);
        UiTheme.drawBox(g2, summary, UiTheme.BG_PANE, UiTheme.BORDER_SUBTLE);

        String doorsList = game.getUnlockedDoorOrder().isEmpty()
                ? "None"
                : String.join(", ", game.getUnlockedDoorOrder());

        String[] lines = {
                String.format("Seed: %s   Map: %dx%d (%s)",
                        game.getSeedCode(), m.getWidth(), m.getHeight(), m.getSizeLabel()),
                String.format("Position: (%d, %d)   Level: %d   EXP: %d/%d",
                        p.getX(), p.getY(), p.getLevel(), p.getExp(), p.getExpThreshold()),
                String.format("HP: %d/%d   ATK: %s   DEF: %d",
                        p.getHp(), p.getMaxHp(), p.getAttackDisplay(), p.getDefense()),
                String.format("Doors Unlocked (%d/%d): %s",
                        game.getUnlockedDoorOrder().size(), m.getDoors().size(), doorsList),
                String.format("Goblins Defeated: %d / %d",
                        game.getDefeatedEnemyCoords().size(), m.getEnemies().size()),
                String.format("Discovered: %d   Turns: %d   Actions: %d",
                        m.getDiscoveredCount(), game.getWorldTurn(), game.getCommandCount())
        };

        g2.setFont(UiTheme.FONT_PIXEL_BODY);
        g2.setColor(UiTheme.TEXT_PRIMARY);
        int ly = summary.y + 32;
        for (String line : lines) {
            drawClippedString(g2, line, summary.x + 16, ly, summary.width - 32);
            ly += 32;
        }

        int btnY = card.y + card.height - 72;
        int btnW = (card.width - 68) / 2;
        Rectangle restartBtn = new Rectangle(card.x + 26, btnY, btnW, 44);
        Rectangle quitBtn = new Rectangle(card.x + 42 + btnW, btnY, btnW, 44);

        UiTheme.drawFlatButton(g2, restartBtn, "Restart [R]", isHovered(restartBtn, hover), false, UiTheme.ACCENT_GOLD, UiTheme.FONT_PIXEL_MED);
        UiTheme.drawFlatButton(g2, quitBtn, "Pause [Esc]", isHovered(quitBtn, hover), false, UiTheme.ACCENT_RED, UiTheme.FONT_PIXEL_MED);

        hits.add(new HitRegion(restartBtn, controller::restartGame, null));
        hits.add(new HitRegion(quitBtn, controller::openPause, null));
    }

    // ==================== HELPERS ====================

    private static Rectangle modalRect(int w, int h, int rw, int rh) {
        int clampedW = Math.min(rw, w - 24);
        int clampedH = Math.min(rh, h - TOP_CLEARANCE - 16);
        int x = Math.max(12, (w - clampedW) / 2);
        int y = Math.max(TOP_CLEARANCE, TOP_CLEARANCE + (h - TOP_CLEARANCE - clampedH) / 2);
        return new Rectangle(x, y, clampedW, clampedH);
    }

    private static boolean isHovered(Rectangle r, Point hover) {
        return hover != null && r.contains(hover);
    }

    private static void drawCenteredString(Graphics2D g2, String text, int x, int width, int baselineY) {
        FontMetrics fm = g2.getFontMetrics();
        int tx = x + (width - UiTheme.textWidth(fm, text)) / 2;
        UiTheme.drawText(g2, text, tx, baselineY);
    }

    private static void drawClippedString(Graphics2D g2, String text, int x, int y, int maxWidth) {
        FontMetrics fm = g2.getFontMetrics();
        if (UiTheme.textWidth(fm, text) <= maxWidth) {
            UiTheme.drawText(g2, text, x, y);
            return;
        }
        String ellipsis = "..";
        int limit = maxWidth - UiTheme.textWidth(fm, ellipsis);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            if (UiTheme.textWidth(fm, sb.toString() + text.charAt(i)) > limit) {
                break;
            }
            sb.append(text.charAt(i));
        }
        UiTheme.drawText(g2, sb.append(ellipsis).toString(), x, y);
    }
}

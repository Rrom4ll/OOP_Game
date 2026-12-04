package dungeon.swing;

import dungeon.Armor;
import dungeon.Direction;
import dungeon.Door;
import dungeon.DungeonMap;
import dungeon.Game;
import dungeon.Item;
import dungeon.KeyItem;
import dungeon.Player;
import dungeon.Potion;
import dungeon.Weapon;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;
import java.util.List;

/**
 * Retro pixel custom Java2D renderer for modal overlays (Inventory, Minimal Map, Log,
 * Pause, Victory, Game Over), registering clickable hit-regions for consistent
 * mouse and keyboard interaction.
 */
public final class OverlayRenderer {

    private static final int TOP_CLEARANCE = 52;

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

        switch (mode) {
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
        String title = "FLOOR 1 - THE SUNKEN WARD";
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

        int cellSize = Math.max(10, Math.min(availW / DungeonMap.WIDTH, availH / DungeonMap.HEIGHT));
        int mapPixelW = cellSize * DungeonMap.WIDTH;
        int mapPixelH = cellSize * DungeonMap.HEIGHT;
        int originX = (w - mapPixelW) / 2;
        int originY = topMargin + (availH - mapPixelH) / 2;

        g2.setColor(new Color(34, 42, 58));
        g2.drawRect(originX - 2, originY - 2, mapPixelW + 3, mapPixelH + 3);

        Color wallFill = new Color(56, 68, 90);
        Color wallBevel = new Color(76, 92, 120);
        Color floorFill = new Color(21, 27, 38);
        Color floorEdge = new Color(28, 36, 50);
        Color lockedDoorFill = new Color(168, 114, 34);
        Color lockedDoorBar = new Color(240, 196, 78);
        Color openDoorJamb = new Color(110, 142, 120);
        Color stairsStep = new Color(164, 146, 86);

        for (int y = 0; y < DungeonMap.HEIGHT; y++) {
            for (int x = 0; x < DungeonMap.WIDTH; x++) {
                if (!map.isDiscovered(x, y)) {
                    continue;
                }

                int cx = originX + x * cellSize;
                int cy = originY + y * cellSize;

                if (map.isWall(x, y)) {
                    g2.setColor(wallFill);
                    g2.fillRect(cx, cy, cellSize, cellSize);
                    g2.setColor(wallBevel);
                    g2.fillRect(cx, cy, cellSize, 2);
                    continue;
                }

                g2.setColor(floorFill);
                g2.fillRect(cx, cy, cellSize, cellSize);
                g2.setColor(floorEdge);
                g2.drawRect(cx, cy, cellSize - 1, cellSize - 1);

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

                if (map.isStairs(x, y)) {
                    g2.setColor(stairsStep);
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
            }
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
        UiTheme.drawText(g2, "Inventory", card.x + 22, card.y + 38);

        Rectangle closeBtn = new Rectangle(card.x + card.width - 144, card.y + 14, 122, 32);
        UiTheme.drawFlatButton(g2, closeBtn, "[Esc] Back", isHovered(closeBtn, hover), false, UiTheme.BORDER_STRONG, UiTheme.FONT_PIXEL_SMALL_BOLD);
        hits.add(new HitRegion(closeBtn, controller::closeOverlay, null));

        // Character stat summary bar (two clean rows at 16px bold)
        Rectangle statStrip = new Rectangle(card.x + 20, card.y + 56, card.width - 40, 58);
        UiTheme.drawBox(g2, statStrip, UiTheme.BG_PANE, UiTheme.BORDER_SUBTLE);
        g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);

        String lineA = String.format(
                "HP %d/%d    LV %d    EXP %d/%d    ATK %d    DEF %d",
                p.getHp(), p.getMaxHp(), p.getLevel(), p.getExp(), p.getExpThreshold(),
                p.getAttack(), p.getDefense()
        );
        String weaponName = p.getEquippedWeapon() != null ? p.getEquippedWeapon().getName() : "None";
        String armorName = p.getEquippedArmor() != null ? p.getEquippedArmor().getName() : "None";
        String lineB = "Weapon: " + weaponName + "    |    Armor: " + armorName;

        g2.setColor(UiTheme.TEXT_PRIMARY);
        drawClippedString(g2, lineA, statStrip.x + 14, statStrip.y + 23, statStrip.width - 28);
        g2.setColor(UiTheme.TEXT_SECONDARY);
        drawClippedString(g2, lineB, statStrip.x + 14, statStrip.y + 47, statStrip.width - 28);

        // Two-column body
        int bodyY = statStrip.y + statStrip.height + 12;
        int bodyH = card.y + card.height - bodyY - 62;
        int leftW = (int) ((card.width - 52) * 0.44);
        int rightW = (card.width - 52) - leftW;
        Rectangle leftPane = new Rectangle(card.x + 20, bodyY, leftW, bodyH);
        Rectangle rightPane = new Rectangle(leftPane.x + leftPane.width + 12, bodyY, rightW, bodyH);

        UiTheme.drawBox(g2, leftPane, UiTheme.BG_PANE, UiTheme.BORDER_SUBTLE);
        UiTheme.drawBox(g2, rightPane, UiTheme.BG_PANE, UiTheme.BORDER_SUBTLE);

        // Left pane: numbered item list
        g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        g2.setColor(UiTheme.TEXT_SECONDARY);
        UiTheme.drawText(g2, "Items", leftPane.x + 14, leftPane.y + 24);

        if (inv.isEmpty()) {
            g2.setFont(UiTheme.FONT_PIXEL_BODY);
            g2.setColor(UiTheme.TEXT_MUTED);
            UiTheme.drawText(g2, "Pack is empty.", leftPane.x + 14, leftPane.y + 60);
        } else {
            int rowY = leftPane.y + 36;
            int rowH = Math.min(42, Math.max(34, (leftPane.height - 46) / Math.max(1, inv.size())));
            for (int i = 0; i < inv.size(); i++) {
                Item item = inv.get(i);
                Rectangle row = new Rectangle(leftPane.x + 10, rowY + i * (rowH + 5), leftPane.width - 20, rowH);
                if (row.y + row.height > leftPane.y + leftPane.height - 6) {
                    break;
                }
                boolean isSel = (i == selected);
                boolean isHov = isHovered(row, hover);
                Color rowBg = isSel ? UiTheme.BG_BUTTON_ACTIVE : (isHov ? UiTheme.BG_BUTTON_HOVER : new Color(23, 28, 39));
                Color rowBorder = isSel ? itemAccentColor(item) : UiTheme.BORDER_SUBTLE;
                UiTheme.drawBox(g2, row, rowBg, rowBorder);

                final int idx = i;
                hits.add(new HitRegion(
                        row,
                        () -> controller.selectInventoryIndex(idx),
                        () -> controller.useInventorySlot(idx + 1)
                ));

                g2.setFont(UiTheme.FONT_PIXEL_BODY_BOLD);
                FontMetrics rfm = g2.getFontMetrics();
                int baseline = row.y + (row.height - rfm.getHeight()) / 2 + rfm.getAscent();

                g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
                g2.setColor(UiTheme.TEXT_SECONDARY);
                UiTheme.drawText(g2, (i + 1) + ".", row.x + 10, baseline);

                boolean equipped = (p.getEquippedWeapon() == item) || (p.getEquippedArmor() == item);
                int rightReserve = equipped ? 42 : 10;

                g2.setFont(UiTheme.FONT_PIXEL_BODY_BOLD);
                g2.setColor(itemAccentColor(item));
                drawClippedString(g2, item.getName(), row.x + 34, baseline, row.width - 38 - rightReserve);

                if (equipped) {
                    g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
                    String eqTag = "[E]";
                    FontMetrics fm = g2.getFontMetrics();
                    g2.setColor(UiTheme.ACCENT_CYAN);
                    UiTheme.drawText(g2, eqTag, row.x + row.width - UiTheme.textWidth(fm, eqTag) - 10, baseline);
                }
            }
        }

        // Right pane: selected item details & Equip/Use button
        g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        g2.setColor(UiTheme.TEXT_SECONDARY);
        UiTheme.drawText(g2, "Details", rightPane.x + 16, rightPane.y + 24);

        if (!inv.isEmpty() && selected >= 0 && selected < inv.size()) {
            Item item = inv.get(selected);
            Color accent = itemAccentColor(item);

            g2.setFont(UiTheme.FONT_PIXEL_TITLE);
            g2.setColor(accent);
            drawClippedString(g2, item.getName(), rightPane.x + 16, rightPane.y + 62, rightPane.width - 32);

            g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
            g2.setColor(UiTheme.TEXT_SECONDARY);
            drawClippedString(g2, itemCategoryLabel(item) + "  |  " + item.getSummary(),
                    rightPane.x + 16, rightPane.y + 88, rightPane.width - 32);

            g2.setColor(UiTheme.BORDER_SUBTLE);
            g2.drawLine(rightPane.x + 16, rightPane.y + 100, rightPane.x + rightPane.width - 16, rightPane.y + 100);

            g2.setFont(UiTheme.FONT_PIXEL_BODY);
            g2.setColor(UiTheme.TEXT_PRIMARY);
            List<String> descLines = UiTheme.wrapText(
                    controller.describeItemDetails(item),
                    g2.getFontMetrics(),
                    rightPane.width - 32
            );
            int dy = rightPane.y + 128;
            int maxDescY = rightPane.y + rightPane.height - 64;
            for (String line : descLines) {
                if (dy > maxDescY) {
                    break;
                }
                UiTheme.drawText(g2, line, rightPane.x + 16, dy);
                dy += 24;
            }

            String btnLabel = itemActionLabel(item, p, selected + 1);
            Rectangle actionBtn = new Rectangle(
                    rightPane.x + 16,
                    rightPane.y + rightPane.height - 56,
                    rightPane.width - 32,
                    42
            );
            UiTheme.drawFlatButton(g2, actionBtn, btnLabel, isHovered(actionBtn, hover), false, accent, UiTheme.FONT_PIXEL_MED);
            hits.add(new HitRegion(actionBtn, controller::useSelectedInventoryItem, null));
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
        drawClippedString(g2, "Up/Down Select  |  1-9 Use  |  Enter Use  |  0 / Esc Back",
                card.x + 20, card.y + card.height - 14, card.width - 40);
    }

    private static Color itemAccentColor(Item item) {
        if (item instanceof KeyItem) {
            return UiTheme.ACCENT_GOLD;
        }
        if (item instanceof Potion) {
            return UiTheme.ACCENT_GREEN;
        }
        if (item instanceof Weapon) {
            return UiTheme.ACCENT_SILVER;
        }
        if (item instanceof Armor) {
            return UiTheme.ACCENT_CYAN;
        }
        return UiTheme.TEXT_PRIMARY;
    }

    private static String itemCategoryLabel(Item item) {
        if (item instanceof Weapon) {
            return "Weapon";
        }
        if (item instanceof Armor) {
            return "Armor";
        }
        if (item instanceof Potion) {
            return "Potion";
        }
        if (item instanceof KeyItem) {
            return "Key";
        }
        return "Item";
    }

    private static String itemActionLabel(Item item, Player p, int slotNum) {
        if (item instanceof Weapon) {
            return (p.getEquippedWeapon() == item)
                    ? "Equipped [" + slotNum + "]"
                    : "Equip [" + slotNum + "]";
        }
        if (item instanceof Armor) {
            return (p.getEquippedArmor() == item)
                    ? "Equipped [" + slotNum + "]"
                    : "Equip [" + slotNum + "]";
        }
        if (item instanceof Potion) {
            return (p.getHp() >= p.getMaxHp())
                    ? "HP Full [" + slotNum + "]"
                    : "Drink [" + slotNum + "]";
        }
        if (item instanceof KeyItem) {
            return "Inspect [" + slotNum + "]";
        }
        return "Use [" + slotNum + "]";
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

    // ==================== PAUSE OVERLAY (3 OPTIONS: RESUME / RESTART / QUIT) ====================

    private void paintPause(
            Graphics2D g2,
            int w,
            int h,
            GameController controller,
            Point hover,
            List<HitRegion> hits) {
        Rectangle card = modalRect(w, h, 400, 290);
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
        Rectangle card = modalRect(w, h, 620, 412);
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

        Rectangle summary = new Rectangle(card.x + 26, card.y + 108, card.width - 52, 194);
        UiTheme.drawBox(g2, summary, UiTheme.BG_PANE, UiTheme.BORDER_SUBTLE);

        String doorsList = game.getUnlockedDoorOrder().isEmpty()
                ? "None"
                : String.join(", ", game.getUnlockedDoorOrder());

        String[] lines = {
                String.format("Position: (%d, %d)   Level: %d   EXP: %d/%d",
                        p.getX(), p.getY(), p.getLevel(), p.getExp(), p.getExpThreshold()),
                String.format("HP: %d/%d   ATK: %d   DEF: %d",
                        p.getHp(), p.getMaxHp(), p.getAttack(), p.getDefense()),
                String.format("Doors Unlocked (%d/3): %s",
                        game.getUnlockedDoorOrder().size(), doorsList),
                String.format("Goblins Defeated: %d / %d",
                        game.getDefeatedEnemyCoords().size(), m.getEnemies().size()),
                String.format("Discovered: %d   Actions: %d",
                        m.getDiscoveredCount(), game.getCommandCount())
        };

        g2.setFont(UiTheme.FONT_PIXEL_BODY);
        g2.setColor(UiTheme.TEXT_PRIMARY);
        int ly = summary.y + 34;
        for (String line : lines) {
            drawClippedString(g2, line, summary.x + 16, ly, summary.width - 32);
            ly += 33;
        }

        int btnY = card.y + card.height - 72;
        int btnW = (card.width - 68) / 2;
        Rectangle restartBtn = new Rectangle(card.x + 26, btnY, btnW, 44);
        Rectangle quitBtn = new Rectangle(card.x + 42 + btnW, btnY, btnW, 44);

        UiTheme.drawFlatButton(g2, restartBtn, "Restart [R]", isHovered(restartBtn, hover), false, UiTheme.ACCENT_GOLD, UiTheme.FONT_PIXEL_MED);
        UiTheme.drawFlatButton(g2, quitBtn, "Quit [Q]", isHovered(quitBtn, hover), false, UiTheme.ACCENT_RED, UiTheme.FONT_PIXEL_MED);

        hits.add(new HitRegion(restartBtn, controller::restartGame, null));
        hits.add(new HitRegion(quitBtn, controller::requestQuit, null));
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

package dungeon.swing.render;

import dungeon.item.Armor;
import dungeon.item.Item;
import dungeon.item.Weapon;
import dungeon.swing.GameController;

import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;

/** Shows matching inputs and previews the result before committing a fusion. */
final class FusionRenderer {
    void paint(Graphics2D g, int width, int height, GameController controller, Point hover,
               List<OverlayRenderer.HitRegion> hits) {
        int w = Math.min(930, width - 48);
        int h = Math.min(560, height - 104);
        if (w < 400 || h < 325) return;
        Rectangle card = new Rectangle((width - w) / 2, (height - h) / 2, w, h);
        UiTheme.drawRetroFrame(g, card, UiTheme.BG_CARD, UiTheme.ACCENT_CYAN);
        g.setFont(UiTheme.FONT_PIXEL_TITLE);
        g.setColor(UiTheme.TEXT_PRIMARY);
        UiTheme.drawText(g, "Fusion Table", card.x + 22, card.y + 40);
        button(g, new Rectangle(card.x + w - 146, card.y + 18, 124, 33), "[Esc] Leave", hover,
                controller::closeOverlay, hits);
        g.setFont(UiTheme.FONT_PIXEL_BODY);
        g.setColor(UiTheme.TEXT_SECONDARY);
        UiTheme.drawText(g, "Combine two of the same item and rarity.", card.x + 22, card.y + 73);

        var player = controller.getGame().getPlayer();
        List<Item> inventory = player.getInventory();
        List<Integer> rows = controller.getFusionItemIndices();
        int selected = controller.getFusionSelection();
        Item first = controller.getFusionFirst();
        Item preview = controller.getFusionPreview();

        int paneWidth = (w - 58) / 2;
        Rectangle list = new Rectangle(card.x + 22, card.y + 96, paneWidth, h - 190);
        Rectangle result = new Rectangle(list.x + list.width + 14, list.y, paneWidth, list.height);
        UiTheme.drawBox(g, list, UiTheme.BG_PANE, UiTheme.BORDER_SUBTLE);
        if (preview == null) {
            UiTheme.drawBox(g, result, UiTheme.BG_PANE, UiTheme.BORDER_SUBTLE);
        } else {
            var rarity = preview.getRarity();
            UiTheme.drawRetroFrame(g, result, RewardOverlayRenderer.rarityBackgroundColor(rarity),
                    RewardOverlayRenderer.rarityBorderColor(rarity));
            RarityStyle.paintCardCorners(g, result, rarity);
        }
        g.setFont(UiTheme.FONT_PIXEL_BODY_BOLD);
        g.setColor(UiTheme.TEXT_PRIMARY);
        UiTheme.drawText(g, first == null ? "Choose first item" : "Choose matching item", list.x + 13, list.y + 26);
        if (rows.isEmpty()) {
            g.setFont(UiTheme.FONT_PIXEL_SMALL);
            g.setColor(UiTheme.TEXT_MUTED);
            int y = list.y + 55;
            for (String line : UiTheme.wrapText("Bring two of the same item and rarity below Legendary.",
                    g.getFontMetrics(), list.width - 26)) {
                UiTheme.drawText(g, line, list.x + 13, y);
                y += 18;
            }
        } else {
            int rowHeight = 44;
            int visible = Math.max(1, (list.height - 47) / rowHeight);
            int start = Math.max(0, Math.min(selected - visible / 2, rows.size() - visible));
            for (int i = start; i < Math.min(rows.size(), start + visible); i++) {
                Rectangle row = new Rectangle(list.x + 8, list.y + 35 + (i - start) * rowHeight,
                        list.width - 16, rowHeight - 4);
                Item item = inventory.get(rows.get(i));
                RarityStyle.paintRow(g, row, item.getRarity(), i == selected, UiTheme.ACCENT_CYAN);
                boolean equipped = player.isEquipped(item);
                if (equipped) {
                    g.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
                    g.setColor(UiTheme.ACCENT_CYAN);
                    UiTheme.drawText(g, "[E]", row.x + row.width - 33, row.y + 16);
                }
                OverlayRenderer.paintItemName(g, item, new Rectangle(row.x + 8, row.y + 2, row.width - (equipped ? 49 : 16), 20),
                        UiTheme.FONT_PIXEL_BODY);
                int badgeWidth = RarityStyle.badgeWidth(g, item.getRarity());
                RarityStyle.paintBadge(g, row.x + 9, row.y + 20, 17, row.width - 18, item.getRarity());
                g.setColor(UiTheme.TEXT_SECONDARY);
                UiTheme.drawText(g, itemLevel(item), row.x + 18 + badgeWidth, row.y + 34);
                int index = i;
                hits.add(new OverlayRenderer.HitRegion(row, () -> controller.selectFusionRow(index), null));
            }
        }

        g.setFont(UiTheme.FONT_PIXEL_BODY_BOLD);
        g.setColor(UiTheme.TEXT_PRIMARY);
        UiTheme.drawText(g, "Result", result.x + 14, result.y + 26);
        g.setFont(UiTheme.FONT_PIXEL_SMALL);
        if (first == null) {
            g.setColor(UiTheme.TEXT_MUTED);
            UiTheme.drawText(g, "Select a pair to preview its result.", result.x + 14, result.y + 56);
        } else {
            g.setColor(UiTheme.TEXT_SECONDARY);
            UiTheme.drawText(g, "First: " + first.getName(), result.x + 14, result.y + 51);
            if (preview != null) {
                OverlayRenderer.paintItemName(g, preview,
                        new Rectangle(result.x + 14, result.y + 65, result.width - 28, 29), UiTheme.FONT_PIXEL_LARGE);
                int inputWidth = RarityStyle.badgeWidth(g, first.getRarity());
                RarityStyle.paintBadge(g, result.x + 14, result.y + 95, 23, result.width - 28, first.getRarity());
                int outputX = result.x + 44 + inputWidth;
                g.setColor(UiTheme.TEXT_SECONDARY);
                UiTheme.drawText(g, ">", outputX - 19, result.y + 112);
                RarityStyle.paintBadge(g, outputX, result.y + 95, 23,
                        result.x + result.width - outputX - 14, preview.getRarity());
                g.setFont(UiTheme.FONT_PIXEL_BODY);
                g.setColor(UiTheme.TEXT_SECONDARY);
                int y = result.y + 134;
                String summary = preview.getSummary();
                if (preview instanceof dungeon.item.Accessory a) {
                    g.setFont(UiTheme.FONT_PIXEL_SMALL);
                    summary = a.effect();
                }
                String rarityPrefix = preview.getRarity().getLabel() + " | ";
                if (summary.startsWith(rarityPrefix)) summary = summary.substring(rarityPrefix.length());
                for (String line : UiTheme.wrapText(summary, g.getFontMetrics(), result.width - 28)) {
                    UiTheme.drawText(g, line, result.x + 14, y);
                    y += 20;
                }
                Item second = controller.getSelectedFusionPartner();
                if (player.isEquipped(first)
                        || player.isEquipped(second)) {
                    g.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
                    g.setColor(UiTheme.ACCENT_GOLD);
                    UiTheme.drawText(g, "Result is equipped automatically.", result.x + 14, y);
                    y += 20;
                }
                int artHeight = result.y + result.height - y - 9;
                if (artHeight > 34) ItemArtPainter.paint(g, preview.getArtId(),
                        new Rectangle(result.x + 22, y, result.width - 44, artHeight));
            }
        }

        int foot = list.y + list.height + 12;
        if (first != null) button(g, new Rectangle(list.x, foot, list.width, 34),
                "[Left] Change first item", hover, controller::clearFusionFirst, hits);
        if (!rows.isEmpty()) button(g, new Rectangle(result.x, foot, result.width, 34),
                first == null ? "[Enter] Select first" : "[Enter] Fuse 2 into 1", hover,
                controller::confirmFusionSelection, hits);
        g.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        g.setColor(UiTheme.ACCENT_CYAN);
        UiTheme.drawText(g, controller.getLastFusionFeedback(), card.x + 22, card.y + h - 18);
    }

    private static String itemLevel(Item item) {
        if (item instanceof Weapon weapon) return "iLv " + weapon.getItemLevel();
        if (item instanceof Armor armor) return "iLv " + armor.getItemLevel();
        return "";
    }

    private void button(Graphics2D g, Rectangle bounds, String label, Point hover, Runnable action,
                        List<OverlayRenderer.HitRegion> hits) {
        UiTheme.drawFlatButton(g, bounds, label, hover != null && bounds.contains(hover), false,
                UiTheme.ACCENT_CYAN, UiTheme.FONT_PIXEL_SMALL_BOLD);
        hits.add(new OverlayRenderer.HitRegion(bounds, action, null));
    }
}

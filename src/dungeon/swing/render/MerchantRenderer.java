package dungeon.swing.render;

import dungeon.game.Player;
import dungeon.item.Item;
import dungeon.swing.GameController;
import dungeon.trade.Merchant;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;

/** Buy and sell view for the current floor's merchant. */
final class MerchantRenderer {
    void paint(Graphics2D g, int width, int height, GameController controller, Point hover,
               List<OverlayRenderer.HitRegion> hits) {
        Merchant merchant = controller.getGame().getMap().getMerchant();
        if (merchant == null) return;

        Player player = controller.getGame().getPlayer();
        boolean selling = controller.isMerchantSelling();
        List<Integer> indices = controller.getMerchantItemIndices();
        int selected = controller.getMerchantSelection();
        int w = Math.min(940, width - 48);
        int h = Math.min(582, height - 104);
        if (w < 360 || h < 294) return;
        Rectangle card = new Rectangle((width - w) / 2, (height - h) / 2, w, h);
        UiTheme.drawRetroFrame(g, card, UiTheme.BG_CARD, UiTheme.ACCENT_GOLD);

        g.setFont(UiTheme.FONT_PIXEL_TITLE);
        g.setColor(UiTheme.TEXT_PRIMARY);
        UiTheme.drawText(g, "Wandering Merchant", card.x + 24, card.y + 39);
        button(g, new Rectangle(card.x + w - 146, card.y + 17, 122, 32),
                "[Esc] Leave", hover, false, controller::closeOverlay, hits);
        g.setFont(UiTheme.FONT_PIXEL_BODY_BOLD);
        g.setColor(UiTheme.ACCENT_GOLD);
        UiTheme.drawText(g, player.getGold() + " Gold", card.x + 24, card.y + 75);

        int tabs = card.y + 96;
        button(g, new Rectangle(card.x + 24, tabs, 112, 34), "Buy",
                hover, !selling, () -> controller.showMerchantTab(false), hits);
        button(g, new Rectangle(card.x + 144, tabs, 112, 34), "Sell",
                hover, selling, () -> controller.showMerchantTab(true), hits);

        int listWidth = (w - 62) / 2;
        Rectangle list = new Rectangle(card.x + 24, tabs + 46, listWidth, h - 207);
        Rectangle details = new Rectangle(list.x + list.width + 14, list.y, listWidth, list.height);
        UiTheme.drawBox(g, list, UiTheme.BG_PANE, UiTheme.BORDER_SUBTLE);
        UiTheme.drawBox(g, details, UiTheme.BG_PANE, UiTheme.BORDER_SUBTLE);
        if (indices.isEmpty()) {
            g.setFont(UiTheme.FONT_PIXEL_BODY);
            g.setColor(UiTheme.TEXT_MUTED);
            UiTheme.drawText(g, "No unequipped items to sell.", list.x + 14, list.y + 28);
        } else {
            int rowHeight = 39;
            int visible = Math.max(1, (list.height - 12) / rowHeight);
            int first = Math.max(0, Math.min(selected - visible / 2, indices.size() - visible));
            for (int i = first; i < Math.min(indices.size(), first + visible); i++) {
                int index = indices.get(i);
                Item item = selling ? player.getInventory().get(index) : merchant.getOffers().get(index).item();
                boolean sold = !selling && merchant.isSold(index);
                int quantity = selling ? 1 : merchant.getOffers().get(index).quantity();
                String price = (quantity > 1 ? "×" + quantity + "  " : "")
                        + (sold ? "Sold" : (selling ? Merchant.sellPrice(item) : merchant.getOffers().get(index).price()) + " G");
                Rectangle row = new Rectangle(list.x + 7, list.y + 7 + (i - first) * rowHeight, list.width - 14, rowHeight - 4);
                RarityStyle.paintRow(g, row, item.getRarity(), i == selected, UiTheme.ACCENT_GOLD);
                g.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
                int priceWidth = UiTheme.textWidth(g.getFontMetrics(), price);
                g.setColor(sold ? UiTheme.TEXT_MUTED : UiTheme.ACCENT_GOLD);
                UiTheme.drawText(g, price, row.x + row.width - priceWidth - 9, row.y + 23);
                int nameWidth = row.width - priceWidth - 29;
                OverlayRenderer.paintItemName(g, item,
                        new Rectangle(row.x + 9, row.y, nameWidth, 19), UiTheme.FONT_PIXEL_BODY);
                RarityStyle.paintBadge(g, row.x + 10, row.y + 18, 15, nameWidth, item.getRarity());
                int selection = i;
                hits.add(new OverlayRenderer.HitRegion(row, () -> controller.selectMerchantRow(selection), null));
            }

            int index = indices.get(selected);
            Item item = selling ? player.getInventory().get(index) : merchant.getOffers().get(index).item();
            boolean sold = !selling && merchant.isSold(index);
            int price = selling ? Merchant.sellPrice(item) : merchant.getOffers().get(index).price();
            OverlayRenderer.paintItemName(g, item,
                    new Rectangle(details.x + 14, details.y + 10, details.width - 28, 30), UiTheme.FONT_PIXEL_LARGE);
            RarityStyle.paintBadge(g, details.x + 14, details.y + 43, 22, details.width - 28, item.getRarity());
            g.setFont(UiTheme.FONT_PIXEL_BODY);
            g.setColor(UiTheme.TEXT_SECONDARY);
            int baseline = details.y + 81;
            int quantity = selling ? 1 : merchant.getOffers().get(index).quantity();
            String summary = (quantity > 1 ? "Bundle of " + quantity + "  |  " : "") + item.getSummary();
            if (item instanceof dungeon.item.Accessory a) {
                UiTheme.drawText(g, summary, details.x + 14, baseline);
                baseline += 22;
                summary = a.effect();
                g.setColor(UiTheme.TEXT_PRIMARY);
            }
            for (String line : UiTheme.wrapText(summary, g.getFontMetrics(), details.width - 28)) {
                UiTheme.drawText(g, line, details.x + 14, baseline);
                baseline += 21;
            }
            int artTop = baseline + 8;
            int artHeight = details.y + details.height - 60 - artTop;
            if (artHeight >= 40) {
                ItemArtPainter.paint(g, item.getArtId(),
                        new Rectangle(details.x + 18, artTop, details.width - 36, artHeight));
            }
            Rectangle trade = new Rectangle(details.x + 14, details.y + details.height - 46, details.width - 28, 34);
            if (sold) {
                UiTheme.drawFlatButton(g, trade, "Sold", false, false, UiTheme.BORDER_SUBTLE, UiTheme.FONT_PIXEL_SMALL_BOLD);
            } else {
                button(g, trade, "[Enter] " + (selling ? "Sell" : "Buy") + " for " + price + " Gold",
                        hover, false, controller::tradeSelectedMerchantRow, hits);
            }
        }

        g.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        g.setColor(UiTheme.ACCENT_GOLD);
        UiTheme.drawText(g, controller.getLastMerchantFeedback(), card.x + 24, card.y + h - 31);
        g.setFont(UiTheme.FONT_PIXEL_SMALL);
        g.setColor(UiTheme.TEXT_MUTED);
        UiTheme.drawText(g, "Left/Right Buy or Sell  |  Up/Down Select", card.x + 24, card.y + h - 13);
    }

    private void button(Graphics2D g, Rectangle bounds, String label, Point hover, boolean active,
                        Runnable clicked, List<OverlayRenderer.HitRegion> hits) {
        UiTheme.drawFlatButton(g, bounds, label, hover != null && bounds.contains(hover), active,
                UiTheme.ACCENT_GOLD, UiTheme.FONT_PIXEL_SMALL_BOLD);
        hits.add(new OverlayRenderer.HitRegion(bounds, clicked, null));
    }
}

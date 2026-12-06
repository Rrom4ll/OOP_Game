package dungeon.swing.render;

import dungeon.reward.RewardRarity;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.Locale;

/** A shared color and tier marker for visible loot. */
final class RarityStyle {
    private RarityStyle() {}

    static int badgeWidth(Graphics2D g, RewardRarity rarity) {
        g.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        return widthFor(g, rarity, label(rarity));
    }

    static void paintBadge(Graphics2D g, int x, int y, int height, int maxWidth, RewardRarity rarity) {
        Graphics2D badge = (Graphics2D) g.create();
        try {
            badge.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
            String text = label(rarity);
            int width = widthFor(badge, rarity, text);
            if (width > maxWidth) {
                text = "";
                width = widthFor(badge, rarity, text);
            }
            if (width > maxWidth) return;
            Color accent = RewardOverlayRenderer.rarityBorderColor(rarity);
            UiTheme.drawBox(badge, new Rectangle(x, y, width, height),
                    RewardOverlayRenderer.rarityBadgeFill(rarity), accent);
            badge.setColor(accent);
            paintMarks(badge, x + 8, y + height / 2, rarity);
            var metrics = badge.getFontMetrics();
            if (!text.isEmpty()) {
                int baseline = y + (height - metrics.getHeight()) / 2 + metrics.getAscent();
                UiTheme.drawText(badge, text, x + 14 + marksWidth(rarity), baseline);
            }
        } finally {
            badge.dispose();
        }
    }

    static void paintRow(Graphics2D g, Rectangle row, RewardRarity rarity, boolean active, Color selection) {
        Color fill = rarity == RewardRarity.NORMAL ? UiTheme.BG_BUTTON : RewardOverlayRenderer.rarityBackgroundColor(rarity);
        Color accent = RewardOverlayRenderer.rarityBorderColor(rarity);
        UiTheme.drawBox(g, row, active ? fill.brighter() : fill,
                active ? selection : UiTheme.BORDER_SUBTLE);
        g.setColor(accent);
        g.fillRect(row.x + 1, row.y + 1, rarity.ordinal() + 1, row.height - 2);
    }

    static void paintCardCorners(Graphics2D g, Rectangle card, RewardRarity rarity) {
        if (rarity == RewardRarity.NORMAL) return;
        g.setColor(RewardOverlayRenderer.rarityBorderColor(rarity));
        for (int rank = 0; rank < rarity.ordinal(); rank++) {
            int inset = 5 + rank * 4;
            int bottom = card.y + card.height - inset - 1;
            int right = card.x + card.width - inset - 1;
            g.drawLine(card.x + inset, bottom, card.x + inset + 7, bottom);
            g.drawLine(card.x + inset, bottom, card.x + inset, bottom - 7);
            g.drawLine(right, bottom, right - 7, bottom);
            g.drawLine(right, bottom, right, bottom - 7);
        }
    }

    private static void paintMarks(Graphics2D g, int x, int center, RewardRarity rarity) {
        for (int i = 0; i <= rarity.ordinal(); i++) {
            int markX = x + 7 * i;
            g.fillRect(markX + 2, center - 3, 2, 7);
            g.fillRect(markX, center - 1, 6, 3);
        }
    }

    private static int widthFor(Graphics2D g, RewardRarity rarity, String text) {
        return marksWidth(rarity) + (text.isEmpty() ? 16 : 22 + UiTheme.textWidth(g.getFontMetrics(), text));
    }

    private static int marksWidth(RewardRarity rarity) {
        return (rarity.ordinal() + 1) * 7 - 1;
    }

    private static String label(RewardRarity rarity) {
        return rarity.getLabel().toUpperCase(Locale.ROOT);
    }
}

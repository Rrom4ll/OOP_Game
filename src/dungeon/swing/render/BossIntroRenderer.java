package dungeon.swing.render;

import dungeon.enemy.Enemy;
import dungeon.swing.GameController;
import dungeon.world.DungeonMap;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;

/** Renders the history and practical advice shown before the first turn of a boss encounter. */
final class BossIntroRenderer {
    private record Tactic(String title, String text) {}

    private record Briefing(String title, Color accent, List<String> history, List<Tactic> tactics) {}

    private static final Briefing WARDEN = new Briefing("Gate Warden", UiTheme.ACCENT_SILVER, List.of(
            "The Warden once commanded the royal knights. He was sworn to guard the iron gate between "
                    + "the human world and a cursed land consumed by plague and darkness.",
            "When the kingdom's army fell and its king fled, the knights performed a forbidden rite. "
                    + "They fused their commander's body and soul with the great iron gate, making him "
                    + "the last barrier that would never break."
    ), List.of());

    private static final Briefing DRAGON = new Briefing("The Cinder-Gorged Wyrm", UiTheme.ACCENT_AMBER, List.of(
            "This accursed beast of the depths once guarded the royal family. It fought beside the commander "
                    + "who would become the Gate Warden.",
            "As plague and darkness swallowed the kingdom, the king used forbidden magic to force his loyal "
                    + "dragon to swallow the essence of the curse and delay the city's fall. He fled and left "
                    + "the dragon to suffer alone behind the sealed gate."
    ), List.of(
            new Tactic("Dodge the fire breath", "Within 5 tiles and in sight, the Dragon marks your tile. "
                    + "Step off the center on your next turn. A hit deals 8 damage before armor and Burn deals "
                    + "1 HP each turn for 5 turns through armor."),
            new Tactic("Avoid red lava", "The marked tile and its four neighbors become lava even if you dodge. "
                    + "Entering it deals 2 HP through armor. It cools when the Dragon dies."),
            new Tactic("Counter after a dodge", "A missed breath gives you an action to counter. The first hit during recovery "
                    + "keeps the Dragon in place. Outside recovery it retreats up to 2 tiles, or 3 on every third damaging hit.")
    ));

    private static final Briefing TREANT = new Briefing("Hollow Treant", UiTheme.ACCENT_GREEN, List.of(
            "The grove grew around an ancient heartwood. Its guardian roots reach every path through the forest."
    ), List.of(
            new Tactic("Counter the sweep", "Dodge the full sweep sequence to bypass the bark with one hit within two turns."),
            new Tactic("Bait the slam", "A slam goes through part of your armor. If it catches a tree trunk, the bark opens for four turns.")
    ));

    private static final int WIDTH = 880;
    private static final int PADDING = 24;
    private static final int GAP = 16;
    private static final int PANE_WIDTH = (WIDTH - PADDING * 2 - GAP) / 2;
    private static final int INSET = 16;
    private static final int HEADER_HEIGHT = 78;
    private static final int FOOTER_HEIGHT = 90;

    void paint(Graphics2D g, int width, int height, GameController controller, Point hover,
               List<OverlayRenderer.HitRegion> hits) {
        DungeonMap map = controller.getGame().getMap();
        Enemy boss = map.getBoss();
        if (boss == null || width <= 36 || height <= 72) return;
        Briefing briefing = map.getTreantArena() != null ? TREANT : map.getDragonArena() != null ? DRAGON : WARDEN;

        FontMetrics body = g.getFontMetrics(UiTheme.FONT_PIXEL_BODY);
        boolean showTactics = !briefing.tactics().isEmpty();
        int historyWidth = showTactics ? PANE_WIDTH : WIDTH - PADDING * 2;
        int textWidth = PANE_WIDTH - INSET * 2;
        List<List<String>> history = briefing.history().stream()
                .map(text -> UiTheme.wrapText(text, body, historyWidth - INSET * 2)).toList();
        List<List<String>> tactics = briefing.tactics().stream()
                .map(tactic -> UiTheme.wrapText(tactic.text(), body, textWidth)).toList();
        int lineHeight = body.getHeight() + 2;
        int historyHeight = history.stream().mapToInt(lines -> lines.size() * lineHeight + 12).sum();
        int tacticsHeight = tactics.stream().mapToInt(lines -> lines.size() * lineHeight + 36).sum();
        int paneHeight = 44 + Math.max(historyHeight, tacticsHeight);
        int dialogHeight = HEADER_HEIGHT + paneHeight + FOOTER_HEIGHT;
        int top = 48;
        int availableHeight = height - top - 18;
        double scale = Math.min(1.0, Math.min((width - 36) / (double) WIDTH, availableHeight / (double) dialogHeight));
        int x = (int) ((width - WIDTH * scale) / 2);
        int y = top + (int) ((availableHeight - dialogHeight * scale) / 2);

        Rectangle close = new Rectangle(WIDTH - PADDING - 152, dialogHeight - 65, 152, 41);
        Rectangle clickBounds = new Rectangle(x + (int) (close.x * scale), y + (int) (close.y * scale),
                (int) Math.ceil(close.width * scale), (int) Math.ceil(close.height * scale));
        Graphics2D dialog = (Graphics2D) g.create();
        try {
            dialog.translate(x, y);
            dialog.scale(scale, scale);
            UiTheme.drawRetroFrame(dialog, new Rectangle(0, 0, WIDTH, dialogHeight), UiTheme.BG_CARD, briefing.accent());
            dialog.setFont(UiTheme.FONT_PIXEL_HERO);
            dialog.setColor(briefing.accent());
            UiTheme.drawText(dialog, briefing.title(), PADDING, 46);
            dialog.setFont(UiTheme.FONT_PIXEL_BODY_BOLD);
            String stats = boss.getMaxHp() + " HP";
            dialog.setColor(UiTheme.TEXT_PRIMARY);
            UiTheme.drawText(dialog, stats, WIDTH - PADDING - UiTheme.textWidth(dialog.getFontMetrics(), stats), 45);

            int historyX = pane(dialog, PADDING, historyWidth, paneHeight, "History");
            paintHistory(dialog, history, historyX, lineHeight);
            if (showTactics) {
                int tacticsX = pane(dialog, PADDING + PANE_WIDTH + GAP, PANE_WIDTH, paneHeight, "Combat");
                paintTactics(dialog, briefing, tactics, tacticsX, lineHeight);
            }

            dialog.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
            dialog.setColor(UiTheme.TEXT_PRIMARY);
            UiTheme.drawText(dialog, "[A / D] Turn    [W] Forward or attack    [S] Step back    [M] Map", PADDING, dialogHeight - 54);
            dialog.setFont(UiTheme.FONT_PIXEL_SMALL);
            dialog.setColor(UiTheme.TEXT_SECONDARY);
            UiTheme.drawText(dialog, "Turning and moving advance turns. Defeat the boss to open the stairs.",
                    PADDING, dialogHeight - 29);
            UiTheme.drawFlatButton(dialog, close, "Close [Enter]", hover != null && clickBounds.contains(hover),
                    false, briefing.accent(), UiTheme.FONT_PIXEL_MED);
        } finally {
            dialog.dispose();
        }
        hits.add(new OverlayRenderer.HitRegion(clickBounds, controller::closeBossIntro, null));
    }

    private static int pane(Graphics2D g, int x, int width, int height, String title) {
        UiTheme.drawBox(g, new Rectangle(x, HEADER_HEIGHT, width, height), UiTheme.BG_PANE, UiTheme.BORDER_SUBTLE);
        g.setFont(UiTheme.FONT_PIXEL_LARGE);
        g.setColor(UiTheme.TEXT_PRIMARY);
        UiTheme.drawText(g, title, x + INSET, HEADER_HEIGHT + 29);
        return x + INSET;
    }

    private static void paintHistory(Graphics2D g, List<List<String>> history, int x, int lineHeight) {
        int y = HEADER_HEIGHT + 60;
        for (List<String> paragraph : history) {
            y = paintLines(g, paragraph, x, y, lineHeight) + 12;
        }
    }

    private static void paintTactics(Graphics2D g, Briefing briefing, List<List<String>> tactics, int x, int lineHeight) {
        int y = HEADER_HEIGHT + 59;
        for (int i = 0; i < tactics.size(); i++) {
            g.setFont(UiTheme.FONT_PIXEL_BODY_BOLD);
            g.setColor(briefing.accent());
            UiTheme.drawText(g, briefing.tactics().get(i).title(), x, y);
            y = paintLines(g, tactics.get(i), x, y + 23, lineHeight) + 13;
        }
    }

    private static int paintLines(Graphics2D g, List<String> lines, int x, int y, int lineHeight) {
        g.setFont(UiTheme.FONT_PIXEL_BODY);
        g.setColor(UiTheme.TEXT_SECONDARY);
        for (String line : lines) {
            UiTheme.drawText(g, line, x, y);
            y += lineHeight;
        }
        return y;
    }
}

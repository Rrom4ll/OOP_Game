package dungeon.swing.render;

import dungeon.swing.MessageFeed;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Retro pixel visual palette, bundled Pixelify Sans font (loaded once from classpath),
 * and flat square-edged Java2D drawing helpers.
 */
public final class UiTheme {

    public static final String PIXEL_FONT_RESOURCE = "/fonts/PixelifySans.ttf";
    public static final String PIXEL_LICENSE_RESOURCE = "/fonts/OFL-PixelifySans.txt";

    private static final String NUMBER_FAMILY = resolveNumberFamily();
    private static final ConcurrentHashMap<Integer, Font> NUMBER_FONTS = new ConcurrentHashMap<>();

    // Retro dark flat surfaces
    public static final Color BG_BAR = new Color(11, 13, 18);
    public static final Color BG_BAR_ALT = new Color(16, 20, 28);
    public static final Color BG_CARD = new Color(13, 16, 23);
    public static final Color BG_PANE = new Color(18, 22, 31);
    public static final Color BG_PILL = new Color(10, 12, 18, 235);
    public static final Color BG_BUTTON = new Color(24, 29, 41);
    public static final Color BG_BUTTON_HOVER = new Color(36, 45, 64);
    public static final Color BG_BUTTON_ACTIVE = new Color(30, 52, 74);
    public static final Color BG_SCRIM = new Color(5, 7, 11, 210);

    // Crisp pixel borders
    public static final Color BORDER_SUBTLE = new Color(52, 62, 82);
    public static final Color BORDER_STRONG = new Color(102, 120, 152);

    // Text
    public static final Color TEXT_PRIMARY = new Color(236, 240, 248);
    public static final Color TEXT_SECONDARY = new Color(172, 182, 202);
    public static final Color TEXT_MUTED = new Color(122, 134, 156);

    // Semantic accents (HP red, EXP cyan, heal green, keys/important gold)
    public static final Color ACCENT_RED = new Color(228, 66, 70);
    public static final Color ACCENT_RED_DARK = new Color(48, 16, 20);
    public static final Color ACCENT_GREEN = new Color(74, 212, 120);
    public static final Color ACCENT_CYAN = new Color(58, 208, 228);
    public static final Color ACCENT_CYAN_DARK = new Color(14, 38, 48);
    public static final Color ACCENT_GOLD = new Color(240, 196, 78);
    public static final Color ACCENT_AMBER = new Color(224, 148, 60);
    public static final Color THORN_WARNING = new Color(0xF3A3AE);
    public static final Color ACCENT_SILVER = new Color(168, 204, 240);
    public static final Color MANA_WHITE = new Color(248, 249, 252);
    public static final Color MANA_TRACK = new Color(30, 50, 70);

    // Reward rarity accents (strictly applied ONLY AFTER a card face is revealed)
    public static final Color RARITY_NORMAL = new Color(234, 238, 246);
    public static final Color RARITY_NORMAL_BG = new Color(30, 34, 46);
    public static final Color RARITY_RARE = new Color(78, 168, 255);
    public static final Color RARITY_RARE_BG = new Color(18, 32, 54);
    public static final Color RARITY_EPIC = new Color(188, 110, 255);
    public static final Color RARITY_EPIC_BG = new Color(36, 20, 54);
    public static final Color RARITY_LEGENDARY = new Color(255, 58, 58);
    public static final Color RARITY_LEGENDARY_BRIGHT = new Color(255, 134, 94);
    public static final Color RARITY_LEGENDARY_BG = new Color(52, 16, 20);

    // Neutral face-down card back colors (identical across all rarities)
    public static final Color CARD_BACK_BG = new Color(20, 25, 36);
    public static final Color CARD_BACK_PATTERN = new Color(31, 39, 54);
    public static final Color CARD_BACK_BORDER = new Color(96, 112, 142);
    public static final Color CARD_BACK_BORDER_HOVER = new Color(176, 190, 214);

    // Chest opening burst & modal header accents (independent from card rarity borders)
    public static final Color CHEST_EQUIPMENT_RED = new Color(236, 68, 68);
    public static final Color CHEST_STATUS_GREEN = new Color(68, 218, 122);
    public static final Color CHEST_SKILL_BLUE = new Color(72, 168, 248);

    // Optional risk/reward accents (distinct from Equipment Red / Status Green / Skill Blue & rarity borders)
    public static final Color RISK_CURSE_ACCENT = new Color(242, 168, 56);
    public static final Color RISK_CURSE_BG = new Color(34, 24, 18);
    public static final Color ELITE_GOLD = new Color(248, 202, 74);

    private static final Font BASE_PIXEL_FONT;
    private static final boolean BUNDLED_PIXEL_LOADED;

    static {
        Font loaded = loadFontResource(PIXEL_FONT_RESOURCE);
        BUNDLED_PIXEL_LOADED = (loaded != null);
        BASE_PIXEL_FONT = loaded != null ? loaded : new Font(Font.MONOSPACED, Font.PLAIN, 18);
    }

    // Readable Pixelify Sans scale (minimum 16px for HUD/menus/footers, 18px body, 24px titles)
    public static final Font FONT_PIXEL_HERO = pixelFontBold(28f);
    public static final Font FONT_PIXEL_TITLE = pixelFontBold(24f);
    public static final Font FONT_PIXEL_LARGE = pixelFontBold(20f);
    public static final Font FONT_PIXEL_MED = pixelFontBold(18f);
    public static final Font FONT_PIXEL_BODY = pixelFont(18f);
    public static final Font FONT_PIXEL_BODY_BOLD = pixelFontBold(18f);
    public static final Font FONT_PIXEL_SMALL = pixelFont(16f);
    public static final Font FONT_PIXEL_SMALL_BOLD = pixelFontBold(16f);

    private UiTheme() {
    }

    private static Font loadFontResource(String resourcePath) {
        try (InputStream is = UiTheme.class.getResourceAsStream(resourcePath)) {
            if (is == null) {
                return null;
            }
            return Font.createFont(Font.TRUETYPE_FONT, is);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static boolean isBundledPixelFontLoaded() {
        return BUNDLED_PIXEL_LOADED;
    }

    public static String getPixelFontFamily() {
        return BASE_PIXEL_FONT.getFamily();
    }

    public static Font pixelFont(float size) {
        return BASE_PIXEL_FONT.deriveFont(Font.PLAIN, size);
    }

    public static Font pixelFontBold(float size) {
        return BASE_PIXEL_FONT.deriveFont(Font.BOLD, size);
    }

    private static String resolveNumberFamily() {
        Set<String> available = new HashSet<>();
        for (String family : GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()) {
            available.add(family.toLowerCase(Locale.ROOT));
        }
        for (String family : new String[]{"Consolas", "Cascadia Mono", "DejaVu Sans Mono"}) {
            if (available.contains(family.toLowerCase(Locale.ROOT))) return family;
        }
        return Font.MONOSPACED;
    }

    /** Numeric values use distinct conventional digits; surrounding pixel lettering stays unchanged. */
    public static Font numberFont(Font textFont) {
        int size = Math.max(17, Math.round(textFont.getSize2D()) + 1);
        return NUMBER_FONTS.computeIfAbsent(size, s -> new Font(NUMBER_FAMILY, Font.BOLD, s));
    }

    private static boolean isNumberPart(String text, int index) {
        char c = text.charAt(index);
        if (c >= '0' && c <= '9') return true;
        if (c != '/' && c != '+' && c != '-' && c != '.' && c != '%') return false;
        return (index > 0 && Character.isDigit(text.charAt(index - 1)))
                || (index + 1 < text.length() && Character.isDigit(text.charAt(index + 1)));
    }

    private static int runEnd(String text, int start) {
        boolean number = isNumberPart(text, start);
        int end = start + 1;
        while (end < text.length() && isNumberPart(text, end) == number) end++;
        return end;
    }

    public static int textWidth(FontMetrics metrics, String text) {
        if (text == null || text.isEmpty()) return 0;
        double width = 0;
        for (int start = 0; start < text.length();) {
            int end = runEnd(text, start);
            Font font = isNumberPart(text, start) ? numberFont(metrics.getFont()) : metrics.getFont();
            width += Math.round(font.getStringBounds(text.substring(start, end), metrics.getFontRenderContext()).getWidth());
            start = end;
        }
        return (int) Math.round(width);
    }

    public static void drawText(Graphics2D g, String text, int x, int baseline) {
        if (text == null || text.isEmpty()) return;
        Font original = g.getFont();
        FontMetrics metrics = g.getFontMetrics(original);
        int cursor = x;
        try {
            for (int start = 0; start < text.length();) {
                int end = runEnd(text, start);
                Font font = isNumberPart(text, start) ? numberFont(original) : original;
                String run = text.substring(start, end);
                g.setFont(font);
                g.drawString(run, cursor, baseline);
                cursor += (int) Math.round(font.getStringBounds(run, metrics.getFontRenderContext()).getWidth());
                start = end;
            }
        } finally {
            g.setFont(original);
        }
    }

    /**
     * Enables grayscale text antialiasing for smooth unbroken Pixelify Sans letterforms
     * while keeping shape geometry crisp and hard-edged (shape AA OFF).
     */
    public static void enablePixelRendering(Graphics2D g2) {
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
    }

    public static Color colorForFeedKind(MessageFeed.Kind kind) {
        switch (kind) {
            case COMBAT_HIT:
                return new Color(255, 134, 102);
            case COMBAT_HURT:
            case GAME_OVER:
                return ACCENT_RED;
            case HEAL:
                return ACCENT_GREEN;
            case EXP:
                return ACCENT_CYAN;
            case KEY_GOLD:
            case VICTORY:
                return ACCENT_GOLD;
            case WARNING:
                return ACCENT_AMBER;
            case EQUIP:
                return ACCENT_SILVER;
            case INFO:
            default:
                return TEXT_PRIMARY;
        }
    }

    public static Color withAlpha(Color c, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(c.getAlpha() * Math.max(0.0f, Math.min(1.0f, alpha)))));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
    }

    /**
     * Draws a flat, hard-edged square box with a 1px solid border.
     */
    public static void drawBox(Graphics2D g2, Rectangle r, Color fill, Color border) {
        g2.setColor(fill);
        g2.fillRect(r.x, r.y, r.width, r.height);
        if (border != null) {
            g2.setColor(border);
            g2.drawRect(r.x, r.y, r.width - 1, r.height - 1);
        }
    }

    /**
     * Draws a crisp double-pixel retro modal frame (flat fill, 2px square outer border).
     */
    public static void drawRetroFrame(Graphics2D g2, Rectangle r, Color fill, Color border) {
        g2.setColor(fill);
        g2.fillRect(r.x, r.y, r.width, r.height);
        if (border != null) {
            g2.setColor(border);
            g2.drawRect(r.x, r.y, r.width - 1, r.height - 1);
            g2.drawRect(r.x + 1, r.y + 1, r.width - 3, r.height - 3);
        }
    }

    /**
     * Draws a flat square retro button with crisp highlight border when hovered or selected.
     */
    public static void drawFlatButton(
            Graphics2D g2,
            Rectangle r,
            String label,
            boolean hovered,
            boolean active,
            Color accentBorder,
            Font font) {
        Color bg = active ? BG_BUTTON_ACTIVE : (hovered ? BG_BUTTON_HOVER : BG_BUTTON);
        Color border = active || hovered
                ? (accentBorder != null ? accentBorder : BORDER_STRONG)
                : BORDER_SUBTLE;
        drawBox(g2, r, bg, border);
        if (active || hovered) {
            g2.setColor(border);
            g2.drawRect(r.x + 1, r.y + 1, r.width - 3, r.height - 3);
        }
        g2.setFont(font);
        FontMetrics fm = g2.getFontMetrics();
        int tx = r.x + (r.width - textWidth(fm, label)) / 2;
        int ty = r.y + (r.height - fm.getHeight()) / 2 + fm.getAscent();
        g2.setColor(active || hovered ? TEXT_PRIMARY : new Color(216, 224, 238));
        drawText(g2, label, tx, ty);
    }

    public static List<String> wrapText(String text, FontMetrics fm, int maxWidth) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty() || maxWidth <= 20) {
            return lines;
        }
        String[] words = text.split("\\s+");
        StringBuilder current = new StringBuilder();
        for (String word : words) {
            if (current.length() == 0) {
                if (textWidth(fm, word) <= maxWidth) {
                    current.append(word);
                } else {
                    splitLongToken(word, fm, maxWidth, lines, current);
                }
            } else {
                String candidate = current + " " + word;
                if (textWidth(fm, candidate) <= maxWidth) {
                    current.append(' ').append(word);
                } else {
                    lines.add(current.toString());
                    current.setLength(0);
                    if (textWidth(fm, word) <= maxWidth) {
                        current.append(word);
                    } else {
                        splitLongToken(word, fm, maxWidth, lines, current);
                    }
                }
            }
        }
        if (current.length() > 0) {
            lines.add(current.toString());
        }
        return lines;
    }

    private static void splitLongToken(String word, FontMetrics fm, int maxWidth, List<String> lines, StringBuilder current) {
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            if (current.length() > 0 && textWidth(fm, current.toString() + c) > maxWidth) {
                lines.add(current.toString());
                current.setLength(0);
            }
            current.append(c);
        }
    }
}

package dungeon.swing.render;

import dungeon.item.Ammunition;
import dungeon.item.Firearm;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** First-person ASCII poses for the held firearms and their loaded chambers. */
final class FirearmView {
    private record Pose(String[] rows, int sight) {}

    private static final Pose REVOLVER_READY = new Pose(load("revolver-ready"), 7);
    private static final Pose REVOLVER_AIM = new Pose(load("revolver-aim"), 11);
    private static final Pose REVOLVER_OPEN = new Pose(load("revolver-open"), 23);
    private static final Pose RIFLE_READY = new Pose(load("rifle-ready"), 7);
    private static final Pose RIFLE_AIM = new Pose(load("rifle-aim"), 11);
    private static final Pose RIFLE_OPEN = new Pose(load("rifle-open"), 20);
    private static final Color SILHOUETTE = new Color(0x111721);
    private static final Color EMPTY = new Color(0x8596A4);
    private static final Color BRASS = new Color(0xF4D080);
    private static final Color STEEL = new Color(0xBCCBDA);
    private static final Color STEEL_FACE = new Color(0x293444);
    private static final Color CHAMBER = new Color(0x080C12);
    private static final Color WOOD_FACE = new Color(0x35241C);
    private static final Color EDGE = new Color(0xECF3F9);
    private static final Color LEATHER = new Color(0xD9A978);
    private static final Color SHADE = new Color(0x8297A8);
    private static final Color OUTLINE = new Color(0xC4CFD8);
    private static final Color FLASH_CORE = new Color(0xFFFAE4);

    private FirearmView() {}

    static void paint(Graphics2D target, Rectangle viewport, Presentation pose, Firearm gun) {
        boolean open = gun.isOpen();
        boolean shooting = !open && pose.projectile != null && pose.projectile.firearm() == gun.model();
        boolean aiming = shooting && pose.projectileProgress < 0.71;
        Pose sprite = switch (gun.model()) {
            case REVOLVER -> open ? REVOLVER_OPEN : aiming ? REVOLVER_AIM : REVOLVER_READY;
            case SNIPER_RIFLE -> open ? RIFLE_OPEN : aiming ? RIFLE_AIM : RIFLE_READY;
        };
        String[] glyphs = sprite.rows();
        Graphics2D g = (Graphics2D) target.create();
        try {
            g.clip(viewport);
            int size = Math.clamp(viewport.height / 43, 9, 20);
            g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, size));
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
            var fm = g.getFontMetrics();
            int cell = fm.charWidth('M'), line = fm.getHeight();
            int center = viewport.x + viewport.width / 2;
            double swing = pose.swordSwing;
            double thrust = swing >= 0 && swing <= 1 ? Math.sin(swing * Math.PI) : 0;
            int sway = (int) Math.round((Math.sin(pose.walkBob * Math.PI * 2) - 3 * thrust) * cell);
            double settle = aiming ? Math.clamp((pose.projectileProgress - 0.35) / 0.36, 0, 1) : 1;
            int side = viewport.width / (open ? 6 : 11);
            int sightX = center + (int) Math.round((side + sway) * settle * settle);
            int x = sightX - sprite.sight() * cell;
            int lift = aiming ? (int) Math.round(line * 1.3 * pose.gunKick) : 0;
            int y = viewport.y + viewport.height - glyphs.length * line + fm.getAscent() - 3 - lift;

            List<Ammunition.Effect> loaded = open ? gun.loadedRounds() : List.of();
            int chamber = 0;
            for (int row = 0; row < glyphs.length; row++) {
                String text = glyphs[row];
                int first = 0;
                while (first < text.length() && text.charAt(first) == ' ') first++;
                int baseline = y + row * line;
                g.setColor(SILHOUETTE);
                g.fillRect(x + first * cell, baseline - fm.getAscent(), (text.length() - first) * cell, line);
                for (int col = first; col < text.length(); col++) {
                    char glyph = text.charAt(col);
                    if (glyph == ' ') continue;
                    int glyphX = x + col * cell;
                    Color surface = switch (glyph) {
                        case '#', '=' -> STEEL_FACE;
                        case '%' -> WOOD_FACE;
                        case '?', '~' -> CHAMBER;
                        default -> SILHOUETTE;
                    };
                    if (surface != SILHOUETTE) {
                        g.setColor(surface);
                        g.fillRect(glyphX, baseline - fm.getAscent(), glyph == '~' ? 3 * cell : cell, line);
                    }
                    if (glyph == '~') {
                        g.setColor(BRASS);
                        g.drawString(loaded.size() + "/" + gun.model().capacity(), glyphX, baseline);
                        continue;
                    }
                    if (glyph == '?') {
                        if (chamber < loaded.size()) {
                            g.setColor(roundColor(loaded.get(chamber)));
                            glyph = '@';
                        } else {
                            g.setColor(EMPTY);
                            glyph = 'o';
                        }
                        chamber++;
                    } else {
                        g.setColor(material(glyph));
                    }
                    g.drawString(String.valueOf(glyph), glyphX, baseline);
                }
            }
            if (aiming && pose.projectileProgress < 0.28) {
                drawFlash(g, sightX, y, cell, line, pose.projectile.effect());
            }
        } finally {
            g.dispose();
        }
    }

    private static void drawFlash(Graphics2D g, int x, int y, int cell, int line, Ammunition.Effect effect) {
        g.setColor(roundColor(effect));
        g.drawString("\\|/", x - cell, y - line);
        g.drawString("-*-", x - cell, y);
        g.setColor(FLASH_CORE);
        g.drawString("+", x, y);
    }

    private static Color material(char glyph) {
        return switch (glyph) {
            case '#' -> STEEL;
            case '=' -> EDGE;
            case '%' -> LEATHER;
            case ':' -> SHADE;
            default -> OUTLINE;
        };
    }

    private static Color roundColor(Ammunition.Effect effect) {
        return switch (effect) {
            case STANDARD -> BRASS;
            case PIERCING -> new Color(0xA8DFFF);
            case SCATTER -> new Color(0xF5E2BC);
            case FIRE -> new Color(0xFF9050);
            case POISON -> new Color(0x9BE182);
        };
    }

    private static String[] load(String id) {
        try (var stream = FirearmView.class.getResourceAsStream("/art/held/" + id + ".txt")) {
            if (stream == null) throw new IOException("Missing firearm view " + id);
            return new String(stream.readAllBytes(), StandardCharsets.US_ASCII).stripTrailing().split("\\R");
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }
}

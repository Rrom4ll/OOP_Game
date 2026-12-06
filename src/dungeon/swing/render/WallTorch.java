package dungeon.swing.render;

/** Original ASCII wall torch, sampled in wall UV space so every part shares its perspective. */
final class WallTorch {
    private WallTorch() {}

    static final int WIDTH = 11;
    static final int HEIGHT = 16;
    static final int FLAME_ROWS = 6;
    private static final String[][] FLAMES = {
        {"     ^     ", "    /\\     ", "   /  )    ", "  ( /\\ )   ", "  ( %% )   ", "   \\##/    "},
        {"      ^    ", "     /)    ", "   /( )    ", "  ( /\\ )   ", "  ( %% )   ", "   \\##/    "},
        {"    ^      ", "   (/\\     ", "   (  \\    ", "  ( /\\ )   ", "  ( %% )   ", "   \\##/    "},
        {"     ^     ", "    / )    ", "   ( /)    ", "  ( /\\ )   ", "  ( %% )   ", "   \\##/    "}
    };
    private static final String[] BODY = {
        "   [==]    ", // cloth-wrapped burning head
        "   |##|    ",
        "   |==|    ",
        "    ||     ", // wooden handle
        "    ||==]  ", // short iron arm and wall plate
        "    || /]  ",
        "    ||/ ]  ",
        "    ||  ]  ",
        "    ||     ",
        "    \\/     "
    };

    static int columnAt(double u) {
        int col = (int) Math.floor((u - 0.42) / 0.16 * WIDTH);
        return col >= 0 && col < WIDTH ? col : -1;
    }

    static int rowAt(double v) {
        int row = (int) Math.floor((v - 0.39) / 0.28 * HEIGHT);
        return row >= 0 && row < HEIGHT ? row : -1;
    }

    static char bodyGlyph(int col, int row) {
        return BODY[row - FLAME_ROWS].charAt(col);
    }

    static char flameGlyph(int col, int row, double timeSeconds, int seed) {
        int phase = (int) Math.floor(timeSeconds * 6 + seed * 0.7) & 3;
        return FLAMES[phase][row].charAt(col);
    }

    static int bodyColor(int col, int row, double distance) {
        int rgb = row <= 8 ? 0xD3B381
                : (col >= 6 ? ScenePalette.TORCH_IRON : 0xAB7040);
        return fog(rgb, distance);
    }

    static int flameColor(char glyph, double distance) {
        int rgb = glyph == '%' ? ScenePalette.TORCH_CORE
                : glyph == '#' || glyph == '^' ? ScenePalette.TORCH_MID : ScenePalette.TORCH_OUTER;
        return fog(rgb, distance);
    }

    private static int fog(int rgb, double distance) {
        return ScenePalette.lerpRgb(rgb, ScenePalette.BG_RGB, Math.max(0, (distance - 1.5) / 9));
    }
}

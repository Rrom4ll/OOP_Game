package dungeon.cli;

import java.util.Locale;

public enum RenderSize {
    // 1 + 22 + 1 + 190 + 1 + 24 + 1 = 240 cols
    // 1 + 60 + 1 + 7 + 1 = 70 rows
    LARGE("240x70", 240, 70, 22, 190, 24, 60, 7, 26),

    // 1 + 20 + 1 + 116 + 1 + 20 + 1 = 160 cols
    // 1 + 40 + 1 + 7 + 1 = 50 rows
    MEDIUM("160x50", 160, 50, 20, 116, 20, 40, 7, 17),

    // 1 + 18 + 1 + 80 + 1 + 18 + 1 = 120 cols
    // 1 + 31 + 1 + 6 + 1 = 40 rows
    COMPACT("120x40", 120, 40, 18, 80, 18, 31, 6, 13);

    private final String label;
    private final int cols;
    private final int rows;
    private final int leftWidth;
    private final int viewportWidth;
    private final int rightWidth;
    private final int viewportHeight;
    private final int logRows;
    private final int horizon;

    RenderSize(String label, int cols, int rows, int leftWidth, int viewportWidth,
               int rightWidth, int viewportHeight, int logRows, int horizon) {
        this.label = label;
        this.cols = cols;
        this.rows = rows;
        this.leftWidth = leftWidth;
        this.viewportWidth = viewportWidth;
        this.rightWidth = rightWidth;
        this.viewportHeight = viewportHeight;
        this.logRows = logRows;
        this.horizon = horizon;
    }

    public String getLabel() {
        return label;
    }

    public int getCols() {
        return cols;
    }

    public int getRows() {
        return rows;
    }

    public int getLeftWidth() {
        return leftWidth;
    }

    public int getViewportWidth() {
        return viewportWidth;
    }

    public int getRightWidth() {
        return rightWidth;
    }

    public int getViewportHeight() {
        return viewportHeight;
    }

    public int getLogRows() {
        return logRows;
    }

    public int getHorizon() {
        return horizon;
    }

    public int getInnerWidth() {
        return cols - 2;
    }

    public static RenderSize parse(String value) {
        if (value == null) {
            return LARGE;
        }
        String v = value.trim().toLowerCase(Locale.ROOT);
        if (v.equals("large") || v.equals("240x70") || v.equals("240")) {
            return LARGE;
        }
        if (v.equals("medium") || v.equals("160x50") || v.equals("160")) {
            return MEDIUM;
        }
        if (v.equals("compact") || v.equals("small") || v.equals("120x40") || v.equals("120")) {
            return COMPACT;
        }
        throw new IllegalArgumentException("Unsupported size: " + value + " (use 240x70, 160x50, or 120x40)");
    }
}

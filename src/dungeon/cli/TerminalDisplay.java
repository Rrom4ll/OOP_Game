package dungeon.cli;

import java.io.PrintStream;

public class TerminalDisplay {
    private static final String ESC = "\u001b[";
    private final PrintStream out;
    private final boolean ansiEnabled;
    private boolean initialized;
    private boolean cleanedUp;
    private int lastRows;

    public TerminalDisplay(PrintStream out, boolean ansiEnabled) {
        this.out = out;
        this.ansiEnabled = ansiEnabled;
        this.initialized = false;
        this.cleanedUp = false;
        this.lastRows = 0;
    }

    public void init() {
        if (ansiEnabled && !initialized) {
            initialized = true;
            // Clear screen, move home, hide cursor while drawing, disable auto-wrap to prevent scrolling.
            out.print(ESC + "2J" + ESC + "H" + ESC + "?25l" + ESC + "?7l");
            out.flush();
        }
    }

    public void drawFrame(String[] frame, RenderSize size) {
        this.lastRows = size.getRows();
        if (ansiEnabled) {
            if (!initialized) {
                init();
            }
            StringBuilder sb = new StringBuilder(size.getRows() * (size.getCols() + 4) + 64);
            sb.append(ESC).append("?25l");
            sb.append(ESC).append("?7l");
            sb.append(ESC).append("H");
            for (int r = 0; r < frame.length; r++) {
                sb.append(frame[r]);
                if (r < frame.length - 1) {
                    sb.append("\r\n");
                }
            }
            // Place cursor right after "|Command > " on row (rows - 1), column 12 (1-based), and show cursor.
            int promptRow = size.getRows() - 1;
            int promptCol = 12;
            sb.append(ESC).append(promptRow).append(';').append(promptCol).append('H');
            sb.append(ESC).append("?25h");
            out.print(sb.toString());
            out.flush();
        } else {
            StringBuilder sb = new StringBuilder(size.getRows() * (size.getCols() + 2));
            for (int r = 0; r < frame.length; r++) {
                sb.append(frame[r]);
                sb.append('\n');
            }
            out.print(sb.toString());
            out.flush();
        }
    }

    public void cleanup() {
        if (cleanedUp) {
            return;
        }
        cleanedUp = true;
        if (ansiEnabled && initialized) {
            // Move to bottom row, restore auto-wrap, reset attributes, show cursor, move cleanly below the frame.
            if (lastRows > 0) {
                out.print(ESC + lastRows + ";1H");
            }
            out.print(ESC + "?7h" + ESC + "0m" + ESC + "?25h" + "\r\n");
            out.flush();
        }
    }
}

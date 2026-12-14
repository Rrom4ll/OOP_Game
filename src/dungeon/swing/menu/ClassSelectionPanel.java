package dungeon.swing.menu;

import dungeon.game.AdventurerClass;
import dungeon.game.Player;
import dungeon.item.Item;
import dungeon.reward.RewardConfig;
import dungeon.skill.SkillCatalog;
import dungeon.swing.render.UiTheme;
import dungeon.world.Direction;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;

public final class ClassSelectionPanel extends JPanel {
    private static final Color BACKGROUND = new Color(12, 15, 22);
    private static final Color VANGUARD = new Color(235, 182, 104);
    private static final Color DUELIST = new Color(124, 211, 182);
    private static final Color ARCANIST = new Color(187, 160, 254);

    private final List<ClassCard> cards = new ArrayList<>();
    private final JButton start;
    private int selected;

    public ClassSelectionPanel(Consumer<AdventurerClass> startRun, Runnable goBack) {
        super(new BorderLayout(0, 16));
        setBackground(BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(18, 24, 18, 24));
        setFocusable(true);

        JLabel title = new JLabel("Choose your adventurer");
        title.setFont(UiTheme.FONT_PIXEL_HERO);
        title.setForeground(UiTheme.TEXT_PRIMARY);
        add(title, BorderLayout.NORTH);

        JPanel row = new JPanel(new GridLayout(1, AdventurerClass.PLAYABLE.size(), 12, 0));
        row.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        for (AdventurerClass adventurer : AdventurerClass.PLAYABLE) {
            int index = cards.size();
            ClassCard card = new ClassCard(adventurer, index);
            cards.add(card);
            group.add(card);
            row.add(card);
            card.addActionListener(event -> select(index));
            bind(Integer.toString(index + 1), () -> select(index));
        }
        add(row, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        JButton back = button("[Esc] Back");
        back.addActionListener(event -> goBack.run());
        footer.add(back, BorderLayout.WEST);
        start = button("[Enter] Start Run");
        start.addActionListener(event -> startRun.accept(AdventurerClass.PLAYABLE.get(selected)));
        footer.add(start, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);

        bind("LEFT", () -> select(Math.floorMod(selected - 1, cards.size())));
        bind("RIGHT", () -> select((selected + 1) % cards.size()));
        bind("ESCAPE", goBack);
        bind("ENTER", start::doClick);
        select(0);
    }

    private JButton button(String title) {
        JButton button = new JButton(title);
        button.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        button.setBackground(UiTheme.BG_BUTTON);
        button.setForeground(UiTheme.TEXT_PRIMARY);
        button.setPreferredSize(new Dimension(196, 38));
        return button;
    }

    private void select(int index) {
        selected = index;
        cards.get(index).setSelected(true);
    }

    private void bind(String key, Runnable action) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), key);
        getActionMap().put(key, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                action.run();
            }
        });
    }

    private static final class ClassCard extends JToggleButton {
        private final AdventurerClass adventurer;
        private final int number;
        private final Color accent;
        private final Player preview;
        private final List<String> startingItems;

        ClassCard(AdventurerClass adventurer, int index) {
            this.adventurer = adventurer;
            this.number = index + 1;
            this.accent = accentFor(adventurer);
            preview = new Player(0, 0, Direction.NORTH, RewardConfig.DEFAULT, SkillCatalog.DEFAULT_REGISTRY,
                    new Random(0), adventurer);
            startingItems = new ArrayList<>();
            for (Item item : preview.getInventory()) {
                boolean equipped = item == preview.getEquippedWeapon() || item == preview.getEquippedArmor();
                startingItems.add(item.getName() + (equipped ? " (equipped)" : ""));
            }
            if (adventurer.starterSkill() != null) {
                startingItems.add(adventurer.starterSkill().getName() + " [1] · "
                        + preview.getSkillManaCost(adventurer.starterSkill()) + " Mana");
            }
            getAccessibleContext().setAccessibleName(adventurer.title());
            getAccessibleContext().setAccessibleDescription(adventurer.strength() + " " + adventurer.drawback()
                    + " Starts with " + String.join(", ", startingItems));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                int w = getWidth(), h = getHeight();
                boolean highlighted = isSelected() || hasFocus();
                UiTheme.drawRetroFrame(g, new Rectangle(0, 0, w, h), UiTheme.BG_CARD,
                        highlighted ? accent : UiTheme.BORDER_SUBTLE);
                g.setColor(accent);
                g.fillRect(2, 2, w - 4, highlighted ? 5 : 2);
                g.setFont(UiTheme.FONT_PIXEL_LARGE);
                center(g, "[" + number + "] " + adventurer.title(), 0, w, 32);

                boolean compact = w < 255 || h < 370;
                int portraitHeight = Math.max(65, Math.min(220, h - (compact ? 253 : 286)));
                int lineHeight = compact ? 15 : 18;
                Font labelFont = compact ? UiTheme.FONT_PIXEL_SMALL_BOLD.deriveFont(14f) : UiTheme.FONT_PIXEL_SMALL_BOLD;
                Font bodyFont = compact ? UiTheme.FONT_PIXEL_SMALL.deriveFont(14f) : UiTheme.FONT_PIXEL_SMALL;
                Rectangle portrait = new Rectangle(12, 42, w - 24, portraitHeight);
                UiTheme.drawBox(g, portrait, BACKGROUND, UiTheme.BORDER_SUBTLE);
                paintPortrait(g, portrait, adventurer, accent);

                int y = portrait.y + portrait.height + 23;
                g.setFont(labelFont);
                g.setColor(UiTheme.TEXT_PRIMARY);
                center(g, "HP " + preview.getMaxHp() + "    Mana " + preview.getMaxMana()
                        + "    ATK " + preview.getAttack() + "    DEF " + preview.getDefense(), 0, w, y);
                y += 25;
                g.setColor(accent);
                UiTheme.drawText(g, "Starting loadout", 14, y);
                g.setFont(bodyFont);
                g.setColor(UiTheme.TEXT_PRIMARY);
                for (String item : startingItems) {
                    y += lineHeight;
                    UiTheme.drawText(g, item, 14, y);
                }
                y = portrait.y + portrait.height + 60 + 3 * lineHeight;
                g.setColor(UiTheme.TEXT_PRIMARY);
                y = paragraph(g, adventurer.strength(), w, y, lineHeight);
                g.setColor(new Color(244, 173, 166));
                y = paragraph(g, adventurer.drawback(), w, y + 3, lineHeight);
                g.setColor(accent);
                String masteries = adventurer.masteries().get(0).title() + " / " + adventurer.masteries().get(1).title();
                paragraph(g, masteries, w, Math.max(y + 2, h - 18), lineHeight);
            } finally {
                g.dispose();
            }
        }
    }

    private static int paragraph(Graphics2D g, String text, int width, int y, int lineHeight) {
        for (String line : UiTheme.wrapText(text, g.getFontMetrics(), width - 28)) {
            UiTheme.drawText(g, line, 14, y);
            y += lineHeight;
        }
        return y;
    }

    private static void center(Graphics2D g, String text, int x, int width, int y) {
        UiTheme.drawText(g, text, x + (width - g.getFontMetrics().stringWidth(text)) / 2, y);
    }

    public static Color accentFor(AdventurerClass hero) {
        return switch (hero) {
            case VANGUARD -> VANGUARD;
            case DUELIST -> DUELIST;
            case ARCANIST -> ARCANIST;
            default -> UiTheme.ACCENT_GOLD;
        };
    }

    public static void paintPortrait(Graphics2D g, Rectangle area, AdventurerClass adventurer, Color accent) {
        String[] art = switch (adventurer) {
            case VANGUARD -> new String[]{
                    "          .-=====~-.        ",
                    "        _/#########\\_      ",
                    "       /##/=======\\##\\    ",
                    "       |#| --===-- |#|  /\\ ",
                    "      /|#|  ::|::  |#|  || ",
                    "  .--/##\\|__#####__|/##\\|| ",
                    " /===][==/#########\\==][++\\",
                    " |###||##/---[#]---\\##||##|",
                    " |===||#|###/===\\###|#||==|",
                    "  \\__||_|___\\===/___|_||_/ ",
                    "      /##\\_________/##\\    "
            };
            case DUELIST -> new String[]{
                    "             .-~-.        /",
                    "          .-~####~-.    // ",
                    "         /##/####\\##\\ //   ",
                    "        /##|  ##  |#//     ",
                    "       |###| >  < |#|      ",
                    "        \\###\\_==_/###\\     ",
                    "    .----\\#####\\##/####\\   ",
                    "  /##--->  \\#####\\---\\##|  ",
                    "  \\____/\\\\  |###\\###\\ \\_/  ",
                    "         \\\\_/###/###\\      ",
                    "         /##\\__/#####\\     "
            };
            case ARCANIST -> new String[]{
                    "   +        .     /\\       ",
                    "     .        .  /##\\   .  ",
                    "   \\|/       ___/####\\_    ",
                    "   -o-      /###########\\  ",
                    "   /|\\     /==[===O===]====\\",
                    "    |        \\|  .  . |/   ",
                    "    |      .--\\  ===  /--. ",
                    "    |     /######\\_/######\\",
                    "   [|]== /###||#####||#####|",
                    "    |   |####||--o--||#####|",
                    "    |   /#####\\_____/######\\"
            };
            default -> new String[]{"     ____", "   .'    '.", "  /  .--.  \\", " |  | .. |  |", "  \\  ----  /", "  /======\\", " /###/\\###\\", " |###||###|"};
        };
        int width = java.util.Arrays.stream(art).mapToInt(String::length).max().orElse(1);
        int size = Math.max(5, Math.min(20, (area.height - 6) / art.length));
        Font font = new Font(Font.MONOSPACED, Font.BOLD, size);
        while (size > 5 && g.getFontMetrics(font).charWidth('M') * width > area.width - 4)
            font = font.deriveFont((float)--size);
        g.setFont(font);
        int advance = g.getFontMetrics().charWidth('M');
        int x = area.x + (area.width - width * advance) / 2;
        int y = area.y + (area.height - size * art.length) / 2 + size - 2;
        for (String line : art) {
            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i);
                if (c == ' ') continue;
                g.setColor(c == '#' ? accent.darker() : "O+=o<>".indexOf(c) >= 0 ? UiTheme.TEXT_PRIMARY : accent);
                g.drawString(String.valueOf(c), x + i * advance, y);
            }
            y += size;
        }
    }
}

package dungeon.swing;

import dungeon.game.Game;
import dungeon.game.Player;
import dungeon.item.Ammunition;
import dungeon.item.ArcheryWeapon;
import dungeon.item.Firearm;
import dungeon.swing.render.OverlayRenderer;
import dungeon.swing.render.Presentation;
import dungeon.swing.render.SceneRenderer;
import dungeon.swing.render.UiTheme;
import dungeon.world.Direction;
import dungeon.world.DungeonMap;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.Timer;

/**
 * Main Swing game surface implementing the retro pixel Layout B:
 * - Slim flat top strip (Floor/zone left, facing indicator center, plain pixel links right:
 *   Skill [E]   [I] Inventory   [M] Map   [F3] Log)
 * - Large first-person ASCII scene viewport delegated to {@link SceneRenderer#paint}
 * - Lower-center contextual target hint and lower-left 4-second toast stack
 * - Flat square bottom HP/EXP HUD and compact equipment summary
 * - Modal overlays (Inventory, Skills, Minimal Map, Log, Reward Cards, Risk Confirm, Pause, Victory, Game Over)
 */
public final class GamePanel extends JPanel {

    private static final int TOP_BAR_HEIGHT = 44;
    private static final int BOTTOM_HUD_HEIGHT = 68;
    private static final int TIMER_DELAY_MS = 33; // ~30 FPS

    private final GameController controller;
    private final SceneRenderer sceneRenderer;
    private final OverlayRenderer overlayRenderer;
    private final List<OverlayRenderer.HitRegion> hitRegions = new ArrayList<>();
    private final Timer frameTimer;

    private Point hoverPoint = null;
    private long lastTickNanos = 0L;

    public GamePanel() {
        this(new GameController());
    }

    public GamePanel(GameController controller) {
        this.controller = controller;
        this.sceneRenderer = new SceneRenderer();
        this.overlayRenderer = new OverlayRenderer();

        setOpaque(true);
        setBackground(Color.BLACK);
        setFocusable(true);
        setFocusTraversalKeysEnabled(false);
        setPreferredSize(new Dimension(1280, 800));
        setMinimumSize(new Dimension(1024, 720));

        installKeyBindings();
        installListeners();

        this.frameTimer = new Timer(TIMER_DELAY_MS, this::onTimerTick);
        this.frameTimer.setCoalesce(true);
    }

    public GameController getController() {
        return controller;
    }

    public Game getGame() {
        return controller.getGame();
    }

    public Presentation getPresentation() {
        return controller.getPresentation();
    }

    public SceneRenderer getSceneRenderer() {
        return sceneRenderer;
    }

    public void startTimer() {
        lastTickNanos = System.nanoTime();
        if (!frameTimer.isRunning()) {
            frameTimer.start();
        }
    }

    public void stopTimer() {
        if (frameTimer.isRunning()) {
            frameTimer.stop();
        }
    }

    public boolean isTimerRunning() {
        return frameTimer.isRunning();
    }

    /**
     * Headless test seam: advances controller/animator/toasts by dtSeconds without relying on Swing Timer.
     */
    public void advanceSimulation(double dtSeconds) {
        controller.tick(dtSeconds);
        repaint();
    }

    /**
     * Headless test seam: runs active animations to completion immediately.
     */
    public void completeAnimations() {
        controller.completeAnimations();
        repaint();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        startTimer();
    }

    @Override
    public void removeNotify() {
        stopTimer();
        controller.clearHeldKeys();
        super.removeNotify();
    }

    private void onTimerTick(ActionEvent e) {
        long now = System.nanoTime();
        double dt = (lastTickNanos == 0L) ? (TIMER_DELAY_MS / 1000.0) : ((now - lastTickNanos) / 1_000_000_000.0);
        lastTickNanos = now;
        if (dt < 0.0 || dt > 0.25) {
            dt = TIMER_DELAY_MS / 1000.0;
        }
        controller.tick(dt);
        repaint();
    }

    private void installKeyBindings() {
        InputMap im = getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = getActionMap();

        bindLetterKey(im, am, KeyEvent.VK_W, "W");
        bindLetterKey(im, am, KeyEvent.VK_S, "S");
        bindLetterKey(im, am, KeyEvent.VK_H, "H");
        bindLetterKey(im, am, KeyEvent.VK_B, "B");
        bindLetterKey(im, am, KeyEvent.VK_G, "G");
        bindLetterKey(im, am, KeyEvent.VK_Z, "Z");
        bindLetterKey(im, am, KeyEvent.VK_C, "C");
        bindLetterKey(im, am, KeyEvent.VK_A, "A");
        bindLetterKey(im, am, KeyEvent.VK_D, "D");
        bindLetterKey(im, am, KeyEvent.VK_E, "E");
        bindLetterKey(im, am, KeyEvent.VK_T, "T");
        bindLetterKey(im, am, KeyEvent.VK_F, "F");
        bindLetterKey(im, am, KeyEvent.VK_I, "I");
        bindLetterKey(im, am, KeyEvent.VK_P, "P");
        bindLetterKey(im, am, KeyEvent.VK_M, "M");
        bindLetterKey(im, am, KeyEvent.VK_R, "R");
        bindLetterKey(im, am, KeyEvent.VK_Y, "Y");
        bindLetterKey(im, am, KeyEvent.VK_N, "N");
        bindLetterKey(im, am, KeyEvent.VK_X, "X");

        for (int d = 0; d <= 9; d++) {
            String keyId = Integer.toString(d);
            bindKey(im, am, KeyEvent.VK_0 + d, 0, keyId);
            bindKey(im, am, KeyEvent.VK_NUMPAD0 + d, 0, keyId);
        }

        bindKey(im, am, KeyEvent.VK_F3, 0, "F3");
        bindKey(im, am, KeyEvent.VK_ESCAPE, 0, "ESCAPE");
        bindKey(im, am, KeyEvent.VK_UP, 0, "UP");
        bindKey(im, am, KeyEvent.VK_DOWN, 0, "DOWN");
        bindKey(im, am, KeyEvent.VK_LEFT, 0, "LEFT");
        bindKey(im, am, KeyEvent.VK_RIGHT, 0, "RIGHT");
        bindKey(im, am, KeyEvent.VK_PAGE_UP, 0, "PAGE_UP");
        bindKey(im, am, KeyEvent.VK_PAGE_DOWN, 0, "PAGE_DOWN");
        bindKey(im, am, KeyEvent.VK_ENTER, 0, "ENTER");
        bindKey(im, am, KeyEvent.VK_SPACE, 0, "SPACE");
    }

    private void bindLetterKey(InputMap im, ActionMap am, int keyCode, String keyId) {
        bindKey(im, am, keyCode, 0, keyId);
        bindKey(im, am, keyCode, InputEvent.SHIFT_DOWN_MASK, keyId);
    }

    private void bindKey(InputMap im, ActionMap am, int keyCode, int modifiers, String keyId) {
        String pressName = "press_" + keyId + "_" + keyCode + "_" + modifiers;
        String releaseName = "release_" + keyId + "_" + keyCode + "_" + modifiers;

        im.put(KeyStroke.getKeyStroke(keyCode, modifiers, false), pressName);
        am.put(pressName, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (controller.onKeyPressed(keyId)) {
                    repaint();
                }
            }
        });

        im.put(KeyStroke.getKeyStroke(keyCode, modifiers, true), releaseName);
        am.put(releaseName, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                controller.onKeyReleased(keyId);
            }
        });
    }

    private void installListeners() {
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                controller.clearHeldKeys();
            }
        });

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                hoverPoint = e.getPoint();
                updateCursor(hoverPoint);
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hoverPoint = null;
                setCursor(Cursor.getDefaultCursor());
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                if (e.getButton() != MouseEvent.BUTTON1) {
                    return;
                }
                handleMouseClick(e.getPoint(), e.getClickCount());
            }

            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                int rot = e.getWheelRotation();
                if (rot == 0) {
                    return;
                }
                OverlayMode ov = controller.getOverlay();
                if (ov == OverlayMode.JOURNAL) {
                    controller.scrollJournal(rot < 0 ? 3 : -3);
                    repaint();
                } else if(ov==OverlayMode.INVENTORY_CHOICE) {
                    controller.selectInventoryReplacement(controller.getInventoryChoiceIndex()+(rot>0?1:-1));repaint();
                } else if (ov == OverlayMode.CHARACTER) {
                    controller.selectGear(controller.gearIndex() + (rot > 0 ? 1 : -1));
                    repaint();
                } else if (ov == OverlayMode.INVENTORY) {
                    controller.moveInventorySelection(rot > 0 ? 1 : -1);
                    repaint();
                } else if (ov == OverlayMode.FUSION) {
                    controller.selectFusionRow(controller.getFusionSelection() + (rot > 0 ? 1 : -1));
                    repaint();
                } else if (ov == OverlayMode.TRADE) {
                    controller.selectMerchantRow(controller.getMerchantSelection() + (rot > 0 ? 1 : -1));
                    repaint();
                } else if (ov == OverlayMode.SKILLS) {
                    controller.moveSkillSelection(rot > 0 ? 1 : -1);
                    repaint();
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addMouseWheelListener(mouse);
    }

    private void updateCursor(Point pt) {
        boolean overInteractive = false;
        for (int i = hitRegions.size() - 1; i >= 0; i--) {
            if (hitRegions.get(i).bounds.contains(pt)) {
                overInteractive = true;
                break;
            }
        }
        setCursor(overInteractive ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
    }

    private void handleMouseClick(Point pt, int clickCount) {
        if (controller.isQuitRequested()) return;
        for (int i = hitRegions.size() - 1; i >= 0; i--) {
            OverlayRenderer.HitRegion region = hitRegions.get(i);
            if (region.bounds.contains(pt)) {
                if (clickCount >= 2 && region.onDoubleClick != null) {
                    region.onDoubleClick.run();
                } else if (region.onClick != null) {
                    region.onClick.run();
                }
                repaint();
                return;
            }
        }
    }

    private int classTechniqueCount() {
        return switch (controller.getGame().getPlayer().getAdventurerClass()) {
            case VANGUARD, ARCANIST -> 1;
            case DUELIST -> 2;
            case WANDERER -> 0;
        };
    }

    private int skillStripHeight() {
        return controller.getGame().getPlayer().getEquippedSkillIds().isEmpty() && classTechniqueCount() == 0 ? 0 : 38;
    }

    public Rectangle computeSceneViewport(int w, int h) {
        int sceneH = Math.max(120, h - TOP_BAR_HEIGHT - BOTTOM_HUD_HEIGHT - skillStripHeight());
        return new Rectangle(0, TOP_BAR_HEIGHT, Math.max(200, w), sceneH);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) {
                return;
            }

            hitRegions.clear();
            OverlayMode activeOverlay = controller.getOverlay();

            // Minimal Map view hides persistent HUD and top bar completely.
            if (activeOverlay == OverlayMode.MAP) {
                UiTheme.enablePixelRendering(g2);
                overlayRenderer.paintOverlay(g2, w, h, controller, hoverPoint, hitRegions);
                return;
            }

            // 1. Live first-person ASCII scene (always painted, even while VICTORY/GAME_OVER animation finishes)
            Rectangle sceneViewport = computeSceneViewport(w, h);
            g2.setColor(Color.BLACK);
            g2.fillRect(0, 0, w, h);
            sceneRenderer.paint(g2, sceneViewport, controller.getGame(), controller.getPresentation());

            // Pixel UI rendering (antialias OFF) for all HUD, toasts, and overlays
            UiTheme.enablePixelRendering(g2);

            // 2. Floating scene HUD affordances (lower-left toasts & lower-center context hint)
            paintToastStack(g2, sceneViewport);
            paintContextHint(g2, sceneViewport);
            paintBossStatus(g2, sceneViewport);
            if (activeOverlay == OverlayMode.NONE) paintThornWarning(g2, sceneViewport);

            // 3. Flat bottom HP/EXP HUD
            paintBottomHud(g2, w, h);

            // 4. Active modal overlay (if any) + top bar
            if (activeOverlay != OverlayMode.NONE) {
                hitRegions.clear();
                overlayRenderer.paintOverlay(g2, w, h, controller, hoverPoint, hitRegions);
                boolean topLinksActive = (activeOverlay != OverlayMode.VICTORY
                        && activeOverlay != OverlayMode.GAME_OVER
                        && activeOverlay != OverlayMode.BOSS_INTRO
                        && activeOverlay != OverlayMode.REWARD
                        && activeOverlay != OverlayMode.TRADE
                        && activeOverlay != OverlayMode.FUSION
                        && activeOverlay != OverlayMode.RISK_CONFIRM);
                paintTopBar(g2, w, topLinksActive);
            } else {
                paintTopBar(g2, w, true);
            }
        } finally {
            g2.dispose();
        }
    }

    private void paintThornWarning(Graphics2D g2, Rectangle scene) {
        Game game = controller.getGame();
        Player player = game.getPlayer();
        DungeonMap map = game.getMap();
        if (!map.isThornWarning(player.getX(), player.getY())) return;
        String text = "THORNS  |  STEP OFF THIS TILE";
        g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        int width = UiTheme.textWidth(g2.getFontMetrics(), text) + 28;
        int x = scene.x + (scene.width - width) / 2;
        int y = scene.y + 12;
        g2.setColor(new Color(38, 17, 26, 240));
        g2.fillRect(x, y, width, 28);
        g2.setColor(UiTheme.THORN_WARNING);
        g2.drawRect(x, y, width, 28);
        UiTheme.drawText(g2, text, x + 14, y + 19);
    }

    private void paintBossStatus(Graphics2D g2, Rectangle scene) {
        DungeonMap map = controller.getGame().getMap();
        var boss = map.getBoss();
        if (boss == null || !boss.isAlive()) return;

        var dragonArena = map.getDragonArena();
        var wardenArena = map.getWardenArena();
        var treantArena = map.getTreantArena();
        String status = treantArena != null ? treantArena.getStatus() : dragonArena != null ? dragonArena.getStatus(boss)
                : wardenArena != null && boss.isWindingUp() ? wardenArena.getStatus(boss) : null;
        String effects = boss.statusSuffix(controller.getGame().getWorldTurn());
        int width = Math.min(effects.isEmpty() ? 344 : 490, scene.width - 16);
        if (width < 180) return;
        int x = scene.x + (scene.width - width) / 2;
        int y = scene.y + 10;
        g2.setColor(new Color(15, 17, 24, 238));
        g2.fillRect(x, y, width, status == null ? 38 : 54);
        g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        FontMetrics fm = g2.getFontMetrics();
        String title = boss.getName().toUpperCase(Locale.ROOT) + "  " + boss.getHp() + "/" + boss.getMaxHp() + effects;
        g2.setColor(UiTheme.TEXT_PRIMARY);
        UiTheme.drawText(g2, title, x + (width - UiTheme.textWidth(fm, title)) / 2, y + 19);
        g2.setColor(new Color(64, 46, 47));
        g2.fillRect(x + 14, y + 26, width - 28, 4);
        boolean enraged = (wardenArena != null && wardenArena.isEnraged(boss)) || (treantArena != null && treantArena.isEnraged(boss));
        g2.setColor(dragonArena != null || enraged ? new Color(246, 84, 68)
                : treantArena != null ? UiTheme.ACCENT_GREEN : new Color(213, 153, 91));
        g2.fillRect(x + 14, y + 26, (width - 28) * boss.getHp() / boss.getMaxHp(), 4);
        if (status != null) {
            g2.setColor(boss.isWindingUp() ? UiTheme.ACCENT_GOLD : UiTheme.TEXT_SECONDARY);
            UiTheme.drawText(g2, status, x + (width - UiTheme.textWidth(fm, status)) / 2, y + 44);
        }
    }

    // ==================== TOP BAR ====================

    private void paintTopBar(Graphics2D g2, int w, boolean registerHits) {
        g2.setColor(UiTheme.BG_BAR);
        g2.fillRect(0, 0, w, TOP_BAR_HEIGHT);
        g2.setColor(UiTheme.BORDER_SUBTLE);
        g2.drawLine(0, TOP_BAR_HEIGHT - 1, w, TOP_BAR_HEIGHT - 1);

        Game game = controller.getGame();
        Player p = game.getPlayer();
        DungeonMap map = game.getMap();

        // Top-left: Floor label + zone name (restrained plain pixel text, no badge box)
        g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        String floorStr = "FLOOR " + game.getFloorNumber();
        FontMetrics flFm = g2.getFontMetrics();
        int topBaseline = (TOP_BAR_HEIGHT - flFm.getHeight()) / 2 + flFm.getAscent();
        g2.setColor(UiTheme.ACCENT_GOLD);
        UiTheme.drawText(g2, floorStr, 16, topBaseline);

        String zoneName = map.getZoneName(p.getX(), p.getY());
        int zoneX = 16 + UiTheme.textWidth(flFm, floorStr) + 16;

        // Reserve the facing indicator before fitting the zone between it and the floor label.
        // Skill [E]   [I] Inventory   [M] Map   [F3] Log
        int linksLeftX = paintTopBarLinks(g2, w, topBaseline, registerHits);
        Direction dir = p.getDirection();
        String curDir = dir.getLabel() + " " + dir.getMarker();
        g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        FontMetrics cfm = g2.getFontMetrics();
        int textW = UiTheme.textWidth(cfm, curDir);
        int zoneWidth = Math.max(0, linksLeftX - zoneX - textW - 40);
        g2.setColor(UiTheme.TEXT_PRIMARY);
        if (zoneWidth > 24) drawFittedText(g2, zoneName, zoneX, topBaseline, zoneWidth);
        int leftEdgeEnd = zoneX + Math.min(UiTheme.textWidth(flFm, zoneName), zoneWidth) + 14;
        int availW = linksLeftX - leftEdgeEnd - 16;
        if (availW < textW + 8) {
            curDir = dir.getLabel().substring(0, 1) + " " + dir.getMarker();
            textW = UiTheme.textWidth(cfm, curDir);
        }
        if (availW >= textW + 8) {
            int idealX = (w - textW) / 2;
            int minX = leftEdgeEnd + 8;
            int maxX = linksLeftX - textW - 8;
            int drawX = Math.max(minX, Math.min(maxX, idealX));
            g2.setColor(UiTheme.ACCENT_CYAN);
            UiTheme.drawText(g2, curDir, drawX, topBaseline);
        }
    }

    private int paintTopBarLinks(Graphics2D g2, int w, int baselineY, boolean registerHits) {
        String[] labels = w < 920 ? new String[]{"[E]", "[I]", "[P] Gear", "[M]", "[F3]"}
                : w < 1160 ? new String[]{"[E] Skill", "[I] Bag", "[P] Gear", "[M] Map", "[F3] Log"}
                : new String[]{"[E] Skill", "[I] Inventory", "[P] Character", "[M] Map", "[F3] Log"};
        OverlayMode[] modes = {OverlayMode.SKILLS, OverlayMode.INVENTORY, OverlayMode.CHARACTER, OverlayMode.MAP, OverlayMode.JOURNAL};

        Font linkFont = UiTheme.FONT_PIXEL_SMALL_BOLD;
        g2.setFont(linkFont);
        FontMetrics fm = g2.getFontMetrics();
        OverlayMode current = controller.getOverlay();

        int linkGap = w < 1150 ? 16 : 22;
        int rightX = w - 16;

        for (int i = labels.length - 1; i >= 0; i--) {
            String label = labels[i];
            int textW = UiTheme.textWidth(fm, label);
            int lx = rightX - textW;
            // Invisible clickable hit region (no visible container, box, or border)
            Rectangle hitBox = new Rectangle(lx - 6, 3, textW + 12, TOP_BAR_HEIGHT - 6);
            boolean active = (current == modes[i]);
            boolean hovered = registerHits && hoverPoint != null && hitBox.contains(hoverPoint);

            if (active) {
                g2.setColor(UiTheme.ACCENT_CYAN);
            } else if (hovered) {
                g2.setColor(Color.WHITE);
            } else {
                g2.setColor(UiTheme.TEXT_SECONDARY);
            }
            UiTheme.drawText(g2, label, lx, baselineY);

            if (registerHits) {
                final OverlayMode target = modes[i];
                hitRegions.add(new OverlayRenderer.HitRegion(hitBox, () -> controller.toggleOverlay(target), null));
            }
            rightX = lx - linkGap;
        }
        return rightX + linkGap;
    }

    // ==================== FLOATING SCENE HUD (CONTEXT HINT + TOASTS) ====================

    private void paintContextHint(Graphics2D g2, Rectangle scene) {
        GameController.ContextHint hint = controller.getFrontContextHint();
        if (hint == null) {
            return;
        }

        g2.setFont(UiTheme.FONT_PIXEL_BODY_BOLD);
        FontMetrics titleFm = g2.getFontMetrics();
        g2.setFont(UiTheme.FONT_PIXEL_SMALL);
        FontMetrics actFm = g2.getFontMetrics();

        int contentW = Math.max(UiTheme.textWidth(titleFm, hint.title), UiTheme.textWidth(actFm, hint.actionText));
        int boxW = Math.min(scene.width - 32, Math.max(240, contentW + 30));
        int boxH = 56;
        int bx = scene.x + (scene.width - boxW) / 2;
        int by = scene.y + scene.height - boxH - 12;
        Rectangle box = new Rectangle(bx, by, boxW, boxH);

        UiTheme.drawBox(g2, box, UiTheme.BG_PILL, hint.accentColor);

        g2.setFont(UiTheme.FONT_PIXEL_BODY_BOLD);
        g2.setColor(UiTheme.TEXT_PRIMARY);
        int tx = box.x + (box.width - UiTheme.textWidth(titleFm, hint.title)) / 2;
        UiTheme.drawText(g2, hint.title, tx, box.y + 24);

        g2.setFont(UiTheme.FONT_PIXEL_SMALL);
        g2.setColor(hint.accentColor);
        int ax = box.x + (box.width - UiTheme.textWidth(actFm, hint.actionText)) / 2;
        UiTheme.drawText(g2, hint.actionText, ax, box.y + 46);
    }

    private void paintToastStack(Graphics2D g2, Rectangle scene) {
        List<MessageFeed.Entry> toasts = controller.getMessageFeed().getActiveToasts();
        if (toasts.isEmpty()) {
            return;
        }
        g2.setFont(UiTheme.FONT_PIXEL_SMALL);
        FontMetrics fm = g2.getFontMetrics();

        int maxToastW = Math.min(500, Math.max(290, scene.width / 2 - 165));
        int x = scene.x + 12;
        int bottomY = scene.y + scene.height - 12;

        for (int i = toasts.size() - 1; i >= 0; i--) {
            MessageFeed.Entry entry = toasts.get(i);
            float alpha = entry.getOpacity();
            if (alpha <= 0.02f) {
                continue;
            }
            List<String> lines = UiTheme.wrapText(entry.text, fm, maxToastW - 24);
            if (lines.isEmpty()) {
                continue;
            }
            int textW = 0;
            for (String l : lines) {
                textW = Math.max(textW, UiTheme.textWidth(fm, l));
            }
            int boxW = Math.min(maxToastW, textW + 24);
            int boxH = lines.size() * 21 + 10;
            int py = bottomY - boxH;
            if (py < scene.y + 10) {
                break;
            }

            Color accent = UiTheme.colorForFeedKind(entry.kind);
            Rectangle box = new Rectangle(x, py, boxW, boxH);
            UiTheme.drawBox(
                    g2,
                    box,
                    UiTheme.withAlpha(UiTheme.BG_PILL, alpha),
                    UiTheme.withAlpha(UiTheme.BORDER_SUBTLE, alpha)
            );

            // Flat left accent bar
            g2.setColor(UiTheme.withAlpha(accent, alpha));
            g2.fillRect(box.x + 1, box.y + 1, 4, box.height - 2);

            g2.setColor(UiTheme.withAlpha(accent, alpha));
            int ly = box.y + 20;
            for (String l : lines) {
                UiTheme.drawText(g2, l, box.x + 12, ly);
                ly += 21;
            }
            bottomY = py - 5;
        }
    }

    // ==================== BOTTOM HUD ====================

    private void paintSkillStrip(Graphics2D g,int w,int top) {
        Player p=controller.getGame().getPlayer();
        List<String> ids=p.getEquippedSkillIds();
        int cells = ids.size() + classTechniqueCount();
        if (cells == 0) return;
        g.setColor(UiTheme.BG_BAR);g.fillRect(0,top,w,38);
        int cellWidth=Math.min(248,(w-24-8*(cells-1))/cells);
        int left=(w-(cellWidth+8)*cells+8)/2;
        int column = 0;
        for (int slot = 0; slot < p.getSkillCapacity(); slot++) {
            dungeon.skill.Skill skill = p.getEquippedSkill(slot);
            if (skill == null) continue;
            SkillStatusView.Status status=SkillStatusView.status(controller.getGame(),skill);
            Color color=SkillStatusView.color(status);
            Rectangle box=new Rectangle(left+column++*(cellWidth+8),top+3,cellWidth,32);
            UiTheme.drawBox(g,box,UiTheme.BG_PANE,color);
            g.setColor(UiTheme.TEXT_PRIMARY);g.setFont(UiTheme.FONT_PIXEL_BODY_BOLD);
            UiTheme.drawText(g,"["+(slot+1)+"]",box.x+7,box.y+22);
            g.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
            int stateW=UiTheme.textWidth(g.getFontMetrics(),status.text());
            drawFittedText(g,skill.getName(),box.x+42,box.y+22,box.width-54-stateW);
            g.setColor(color);UiTheme.drawText(g,status.text(),box.x+box.width-stateW-7,box.y+22);
            final int hotkey = slot;
            if(controller.getOverlay()==OverlayMode.NONE && status.usable()) hitRegions.add(new OverlayRenderer.HitRegion(box,()->controller.activateSkillSlot(hotkey),null));
        }
        int x = left + column * (cellWidth + 8);
        switch (p.getAdventurerClass()) {
            case VANGUARD -> paintClassTechnique(g, new Rectangle(x, top + 3, cellWidth, 32), "G", "Shield Bash",
                    p.hasBraceCounter() ? "Aim" : "Brace");
            case ARCANIST -> paintClassTechnique(g, new Rectangle(x, top + 3, cellWidth, 32), "G", "Attune",
                    p.usedArcaneFocus() ? "Spent" : p.hasArcaneFocus() ? "Full MP" : p.getArcaneFocusProgress() + "/2");
            case DUELIST -> {
                paintClassTechnique(g, new Rectangle(x, top + 3, cellWidth, 32), "Z", "Step Left", p.getMana() < 2 ? "2 Mana" : "Blocked");
                paintClassTechnique(g, new Rectangle(x + cellWidth + 8, top + 3, cellWidth, 32), "C", "Step Right",
                        p.getMana() < 2 ? "2 Mana" : "Blocked");
            }
            case WANDERER -> { }
        }
    }

    private void paintClassTechnique(Graphics2D g, Rectangle box, String key, String name, String unavailable) {
        boolean ready = controller.getGame().canUseClassTechnique(key);
        Color accent = ready ? UiTheme.ACCENT_CYAN : UiTheme.TEXT_MUTED;
        String state = ready ? "Ready" : unavailable;
        UiTheme.drawBox(g, box, UiTheme.BG_PANE, accent);
        g.setColor(UiTheme.TEXT_PRIMARY);
        g.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        int stateWidth = UiTheme.textWidth(g.getFontMetrics(), state);
        drawFittedText(g, "[" + key + "] " + name, box.x + 7, box.y + 22, box.width - stateWidth - 23);
        g.setColor(accent);
        UiTheme.drawText(g, state, box.x + box.width - stateWidth - 7, box.y + 22);
        if (controller.getOverlay() == OverlayMode.NONE && ready) {
            hitRegions.add(new OverlayRenderer.HitRegion(box, () -> controller.dispatchKey(key), null));
        }
    }

    private void paintBottomHud(Graphics2D g2, int w, int h) {
        int y0 = h - BOTTOM_HUD_HEIGHT;
        paintSkillStrip(g2,w,y0-skillStripHeight());
        g2.setColor(UiTheme.BG_BAR);
        g2.fillRect(0, y0, w, BOTTOM_HUD_HEIGHT);
        g2.setColor(UiTheme.BORDER_STRONG);
        g2.drawLine(0, y0, w, y0);

        GameAnimator animator = controller.getAnimator();
        Player p = controller.getGame().getPlayer();

        int hp = animator.getDisplayedHp(p);
        int maxHp = Math.max(1, animator.getDisplayedMaxHp(p));
        int exp = animator.getDisplayedExp(p);
        int expThreshold = Math.max(1, animator.getDisplayedExpThreshold(p));
        int level = animator.getDisplayedLevel(p);
        int mana = animator.getDisplayedMana(p);
        int maxMana = Math.max(1, animator.getDisplayedMaxMana(p));

        int padX = 16;
        int gap = 12;
        int usableW = w - padX * 2;
        int contentW = usableW - gap * 3;
        int hpSectionW = (int) (contentW * 0.25);
        int manaSectionW = (int) (contentW * 0.21);
        int expSectionW = (int) (contentW * 0.24);
        int equipSectionW = contentW - hpSectionW - manaSectionW - expSectionW;

        // ---- HP Section (Left) ----
        int hpX = padX;
        double dmgFlash = animator.getHpDamageFlash();
        double healFlash = animator.getHpHealFlash();

        g2.setFont(UiTheme.FONT_PIXEL_LARGE);
        FontMetrics hpFm = g2.getFontMetrics();
        Color hpLabelColor = dmgFlash > 0.1
                ? Color.WHITE
                : (healFlash > 0.1 ? UiTheme.ACCENT_GREEN : UiTheme.ACCENT_RED);
        g2.setColor(hpLabelColor);
        UiTheme.drawText(g2, "HP", hpX, y0 + 27);

        String hpNumbers = hp + "/" + maxHp;
        g2.setColor((hp <= maxHp * 0.3) ? UiTheme.ACCENT_RED : UiTheme.TEXT_PRIMARY);
        int hpNumX = hpX + UiTheme.textWidth(hpFm, "HP") + 10;
        UiTheme.drawText(g2, hpNumbers, hpNumX, y0 + 27);
        int statusX = hpNumX + UiTheme.textWidth(hpFm, hpNumbers) + 10;
        int hpRight = hpX + hpSectionW;
        g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        FontMetrics statusFm = g2.getFontMetrics();
        if (p.getBurnTurns() > 0) {
            String burn = "BURN " + p.getBurnTurns();
            int burnWidth = UiTheme.textWidth(statusFm, burn);
            if (burnWidth <= hpRight - statusX) {
                g2.setColor(UiTheme.ACCENT_AMBER);
                UiTheme.drawText(g2, burn, statusX, y0 + 27);
                statusX += burnWidth + 8;
            }
        }
        String condition = p.getPoisonTurns() > 0 ? "POISON " + p.getPoisonTurns()
                : p.getBracePower() > 0 ? "BRACE " + p.getBracePower() : "";
        int conditionWidth = UiTheme.textWidth(statusFm, condition);
        if (!condition.isEmpty() && conditionWidth <= hpRight - statusX) {
            g2.setColor(p.getPoisonTurns() > 0 ? UiTheme.ACCENT_GREEN : UiTheme.ACCENT_CYAN);
            UiTheme.drawText(g2, condition, statusX, y0 + 27);
            statusX += conditionWidth + 8;
        }

        String deltaLabel = animator.getHpDeltaLabel();
        if (deltaLabel != null && animator.getHpDeltaOpacity() > 0.02
                && UiTheme.textWidth(statusFm, deltaLabel) <= hpRight - statusX) {
            g2.setColor(UiTheme.withAlpha(animator.getHpDeltaColor(), (float) animator.getHpDeltaOpacity()));
            UiTheme.drawText(g2, deltaLabel, statusX, y0 + 27);
        }

        Rectangle hpBar = new Rectangle(hpX, y0 + 38, hpSectionW, 18);
        paintFlatBar(
                g2,
                hpBar,
                (double) hp / maxHp,
                UiTheme.ACCENT_RED_DARK,
                dmgFlash > 0.1 ? new Color(255, 118, 118)
                        : (healFlash > 0.1 ? UiTheme.ACCENT_GREEN : UiTheme.ACCENT_RED),
                dmgFlash > 0.1 ? Color.WHITE : UiTheme.BORDER_STRONG
        );

        // ---- Mana Section (between HP and Level) ----
        int manaX = hpX + hpSectionW + gap;
        g2.setFont(UiTheme.FONT_PIXEL_LARGE);
        g2.setColor(UiTheme.MANA_WHITE);
        UiTheme.drawText(g2, "Mana " + mana + "/" + maxMana, manaX, y0 + 27);
        paintFlatBar(g2, new Rectangle(manaX, y0 + 38, manaSectionW, 18),
                (double) mana / maxMana, UiTheme.MANA_TRACK, UiTheme.MANA_WHITE, UiTheme.BORDER_STRONG);

        // ---- EXP & Level Section ----
        int expX = manaX + manaSectionW + gap;
        g2.setFont(UiTheme.FONT_PIXEL_LARGE);
        String lvStr = "LV " + level;
        g2.setColor(UiTheme.ACCENT_CYAN);
        UiTheme.drawText(g2, lvStr, expX, y0 + 27);

        int expTextX = expX + UiTheme.textWidth(g2.getFontMetrics(), lvStr) + 12;
        g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        g2.setColor(UiTheme.TEXT_PRIMARY);
        UiTheme.drawText(g2, "EXP " + exp + "/" + expThreshold, expTextX, y0 + 27);

        Rectangle expBar = new Rectangle(expX, y0 + 38, expSectionW, 18);
        paintFlatBar(
                g2,
                expBar,
                Math.min(1.0, (double) exp / expThreshold),
                UiTheme.ACCENT_CYAN_DARK,
                UiTheme.ACCENT_CYAN,
                UiTheme.BORDER_STRONG
        );

        // ---- Equipment / ATK / DEF Summary (Right — no tutorial text) ----
        int eqX = expX + expSectionW + gap;
        Rectangle eqBox = new Rectangle(eqX, y0 + 8, Math.max(160, equipSectionW), BOTTOM_HUD_HEIGHT - 16);
        boolean eqHover = controller.getOverlay() == OverlayMode.NONE && hoverPoint != null && eqBox.contains(hoverPoint);
        UiTheme.drawBox(
                g2,
                eqBox,
                eqHover ? UiTheme.BG_BUTTON : UiTheme.BG_BAR_ALT,
                eqHover ? UiTheme.BORDER_STRONG : UiTheme.BORDER_SUBTLE
        );
        if (controller.getOverlay() == OverlayMode.NONE) {
            hitRegions.add(new OverlayRenderer.HitRegion(eqBox, controller::openInventory, null));
        }

        Firearm gun = p.getEquippedWeapon() instanceof Firearm equipped ? equipped : null;
        if (gun != null && gun.isOpen()) {
            paintReloadSummary(g2, eqBox, p, gun);
            return;
        }
        String weaponShort = p.getEquippedWeapon() != null ? p.getEquippedWeapon().getName() : "Empty Hands";
        String armorShort = p.getEquippedArmor() != null ? p.getEquippedArmor().getName() : "No Armor";

        g2.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        g2.setColor(UiTheme.TEXT_PRIMARY);
        int pendingBonus = animator.getDisplayedPendingAttackBonus(p);
        String attack = p.getAttack() + (pendingBonus > 0 ? " (+" + pendingBonus + ")" : "");
        String line1 = "ATK " + attack + "   DEF " + p.getDefense() + "   Gold " + p.getGold();
        drawFittedText(g2, line1, eqBox.x + 10, eqBox.y + 21, eqBox.width - 20);

        if (gun != null) {
            paintReadyFirearmSummary(g2, eqBox, p, gun);
            return;
        }

        if (p.getEquippedWeapon() instanceof ArcheryWeapon weapon) {
            paintArcherySummary(g2, eqBox, p, weapon);
            return;
        }

        int copper = p.countKeys("copper");
        int silver = p.countKeys("silver");
        int iron = p.countKeys("iron");
        StringBuilder keyStr = new StringBuilder();
        if (copper > 0) {
            keyStr.append("Copper ");
        }
        if (silver > 0) {
            keyStr.append("Silver ");
        }
        if (iron > 0) {
            keyStr.append("Iron ");
        }
        g2.setFont(UiTheme.FONT_PIXEL_SMALL);
        if (keyStr.length() > 0) {
            g2.setColor(UiTheme.ACCENT_GOLD);
            drawFittedText(g2, weaponShort + " | Keys: " + keyStr.toString().trim(),
                    eqBox.x + 10, eqBox.y + 42, eqBox.width - 20);
        } else {
            g2.setColor(UiTheme.TEXT_SECONDARY);
            drawFittedText(g2, weaponShort + " | " + armorShort,
                    eqBox.x + 10, eqBox.y + 42, eqBox.width - 20);
        }
    }

    private void paintArcherySummary(Graphics2D g, Rectangle box, Player player, ArcheryWeapon weapon) {
        Ammunition.Family family = weapon.ammoFamily();
        Ammunition.Effect selected = player.selectedAmmunition(family);
        int spare = player.ammoCount(family, selected);
        boolean loaded = weapon.loadedCount() > 0;
        String label = weapon.requiresReload() ? weapon.getName() + (loaded ? " 1/1" : "") : "Bow";
        String detail;
        if (loaded) {
            detail = weapon.loadedRounds().getFirst().label();
        } else if (spare > 0) {
            detail = weapon.requiresReload() ? "[R] Load " + selected.label() : selected.label() + " ×" + spare;
        } else if (player.hasAmmunition(family)) {
            detail = "[B] Type";
        } else {
            detail = weapon.requiresReload() ? "No bolts" : "No arrows";
        }
        g.setFont(UiTheme.FONT_PIXEL_SMALL);
        g.setColor(loaded || spare > 0 ? UiTheme.TEXT_SECONDARY : UiTheme.ACCENT_AMBER);
        drawFittedText(g, label + " · " + detail, box.x + 10, box.y + 42, box.width - 20);
    }

    private void paintReadyFirearmSummary(Graphics2D g, Rectangle box, Player player, Firearm gun) {
        String detail;
        if (gun.loadedCount() == 0) {
            detail = player.hasAmmunition(Ammunition.Family.ROUND) ? "[R] Reload" : "No rounds";
            g.setColor(UiTheme.ACCENT_AMBER);
        } else {
            detail = gun.loadedRounds().getFirst().label();
            g.setColor(UiTheme.TEXT_SECONDARY);
        }
        g.setFont(UiTheme.FONT_PIXEL_SMALL);
        drawFittedText(g, gun.model().hudLabel() + " " + chamberCount(gun) + " · " + detail,
                box.x + 10, box.y + 42, box.width - 20);
    }

    private void paintReloadSummary(Graphics2D g, Rectangle box, Player player, Firearm gun) {
        Ammunition.Effect selected = player.selectedAmmunition(Ammunition.Family.ROUND);
        int spare = player.ammoCount(Ammunition.Family.ROUND, selected);
        boolean full = gun.loadedCount() == gun.model().capacity();
        boolean hasRounds = player.hasAmmunition(Ammunition.Family.ROUND);
        String status = gun.model().chamberLabel() + " " + chamberCount(gun);
        if (!full && spare > 0) status += " · " + selected.label() + " ×" + spare;
        else if (!full && !hasRounds) status += " · No rounds";

        String controls = !full && hasRounds ? "[R] Load   [C] Close" : "[R/C] Close";

        g.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        g.setColor(UiTheme.ACCENT_AMBER);
        drawFittedText(g, status, box.x + 10, box.y + 21, box.width - 20);
        g.setFont(UiTheme.FONT_PIXEL_SMALL);
        g.setColor(UiTheme.TEXT_SECONDARY);
        drawFittedText(g, controls, box.x + 10, box.y + 42, box.width - 20);
    }

    private static String chamberCount(Firearm gun) {
        return gun.loadedCount() + "/" + gun.model().capacity();
    }

    private static void paintFlatBar(
            Graphics2D g2,
            Rectangle r,
            double fraction,
            Color trough,
            Color fill,
            Color border) {
        double f = Math.max(0.0, Math.min(1.0, fraction));
        g2.setColor(trough);
        g2.fillRect(r.x, r.y, r.width, r.height);

        int fillW = (int) Math.round((r.width - 2) * f);
        if (fillW > 0) {
            g2.setColor(fill);
            g2.fillRect(r.x + 1, r.y + 1, fillW, r.height - 2);
        }

        g2.setColor(border);
        g2.drawRect(r.x, r.y, r.width - 1, r.height - 1);
    }

    private static void drawFittedText(Graphics2D g2, String text, int x, int y, int maxWidth) {
        FontMetrics fm = g2.getFontMetrics();
        if (UiTheme.textWidth(fm, text) <= maxWidth) {
            UiTheme.drawText(g2, text, x, y);
            return;
        }
        String ell = "..";
        int limit = maxWidth - UiTheme.textWidth(fm, ell);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            if (UiTheme.textWidth(fm, sb.toString() + text.charAt(i)) > limit) {
                break;
            }
            sb.append(text.charAt(i));
        }
        UiTheme.drawText(g2, sb.append(ell).toString(), x, y);
    }
}

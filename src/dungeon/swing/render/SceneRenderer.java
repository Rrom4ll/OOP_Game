package dungeon.swing.render;

import dungeon.enemy.Enemy;
import dungeon.game.Game;
import dungeon.game.Player;
import dungeon.item.Armor;
import dungeon.item.Item;
import dungeon.item.KeyItem;
import dungeon.item.Weapon;
import dungeon.world.Chest;
import dungeon.world.ChestType;
import dungeon.world.Door;
import dungeon.world.DungeonBiome;
import dungeon.world.DungeonMap;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * First-person 2.5D colored ASCII dungeon renderer for Swing.
 * Renders the live dungeon map from continuous camera coordinates/angle with:
 *  - Architectural stonework with crisp dark mortar gaps, corner ridges, and slate/indigo depth fog
 *  - Embedded arched doors (Copper / Silver / Iron) with slats, metal bands, and keyholes
 *  - Connected perspective floor flagstones and dark vaulted ceiling
 *  - Subtle flickering environmental wall sconces with warm amber stone illumination
 *  - Depth-clipped original ASCII sprites with continuous distance scaling
 *  - Transient combat snapshot rendering (recoil, lunge, collapse, snapshot HP)
 *  - Lower-right equipped sword with native-crisp multi-frame slash path, or unarmed strike
 *  - Static world caching and same-color horizontal glyph run batching
 */
public final class SceneRenderer {
    private record EnemyGlyphKey(AsciiArt.Sprite art, String variant, Font font, int cellW, int cellH,
                                 int ascent, int fog, int flash, double shimmer) {}
    private final Map<EnemyGlyphKey, BufferedImage> enemyGlyphCache =
            new LinkedHashMap<>(16, 0.75f, true) {
                @Override protected boolean removeEldestEntry(Map.Entry<EnemyGlyphKey, BufferedImage> entry) {
                    return size() > 16;
                }
            };
    private static final double FOV_HALF = 0.66;
    private static final double EYE_HEIGHT = 0.47;
    private static final double WALL_MAX_DIST = 11.0;
    private static final double FLOOR_MAX_DIST = 9.0;
    private static final double CEIL_MAX_DIST = 5.8;

    private static final String MONO_FAMILY = resolveMonoFamily();

    private final HashMap<Integer, Color> colorCache = new HashMap<>(512);
    private final HashMap<Integer, Font> spriteFontCache = new HashMap<>(64);

    // Cached static world image + geometry buffers
    private BufferedImage staticLayer;
    private int cachedW = -1;
    private int cachedH = -1;
    private int cachedCols = 0;
    private int cachedRows = 0;
    private int cachedCellW = 7;
    private int cachedCellH = 14;
    private int cachedAscent = 11;
    private int cachedOriginX = 0;
    private int cachedOriginY = 0;
    private Font cachedGlyphFont;
    private Font cachedEnemyGlyphFont;
    private Font cachedLabelFont;
    private Font cachedFloatFont;

    private double cachedCamX = Double.NaN;
    private double cachedCamY = Double.NaN;
    private double cachedCamAngle = Double.NaN;
    private double cachedWalkBob = Double.NaN;
    private int cachedDoorMask = -1;
    private int cachedSceneRevision = -1;
    private int cachedMapId = 0;
    private DungeonMap.SporeCloud cachedSporeCloud;

    // Reusable primitive working buffers for zero-GC rebuilds
    private char[] rowChars = new char[0];
    private int[] rowColors = new int[0];
    private int[] rowBackgrounds = new int[0];
    private double[] depthBuf = new double[0];
    private char[] spriteRowChars = new char[0];
    private int[] spriteRowColors = new int[0];

    // Only flame cells on the visible wall face animate; occluded walls never contribute cells.
    private record TorchFlameCell(int col, int row, int artCol, int artRow, int seed, double distance) {}
    private final ArrayList<TorchFlameCell> torchFlameCells = new ArrayList<>(128);

    private final ArrayList<WorldSprite> visibleSprites = new ArrayList<>(32);
    private final ArrayList<EnemyLabel> enemyLabels = new ArrayList<>(8);
    private final ArrayList<Rectangle> enemyLabelBounds = new ArrayList<>(8);
    private final HashSet<String> overriddenEnemyIds = new HashSet<>(16);

    public SceneRenderer() {
    }

    /**
     * Paints the live 2.5D ASCII scene into the given viewport rectangle.
     * Clips and restores Graphics2D state; never mutates core Game/Enemy/Player state.
     */
    public void paint(Graphics2D g, Rectangle viewport, Game game, Presentation p) {
        if (g == null || viewport == null || viewport.width <= 0 || viewport.height <= 0) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.clipRect(viewport.x, viewport.y, viewport.width, viewport.height);
            g2.setColor(ScenePalette.BG_COLOR);
            g2.clip(viewport);
            g2.fillRect(viewport.x, viewport.y, viewport.width, viewport.height);

            if (game == null || game.getMap() == null || game.getPlayer() == null || p == null) {
                return;
            }

            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            ensureGridMetrics(g2, viewport.width, viewport.height);
            if (cachedCols < 8 || cachedRows < 6) {
                return;
            }

            DungeonMap map = game.getMap();
            int doorMask = computeDoorMask(map);
            int sceneRevision = map.getBiome() == DungeonBiome.ROOTBOUND_GROVE ? game.getWorldTurn() : 0;
            if (map.getDragonArena() != null) sceneRevision = map.getDragonArena().getSceneRevision();
            if (map.getWardenArena() != null) sceneRevision = map.getWardenArena().getSceneRevision();
            int mapId = System.identityHashCode(map);
            double qCamX = quantizePose(p.cameraX);
            double qCamY = quantizePose(p.cameraY);
            double qAngle = quantizePose(p.cameraAngle);
            double qBob = quantizePose(p.walkBob);

            boolean staticDirty = staticLayer == null
                    || cachedW != viewport.width
                    || cachedH != viewport.height
                    || qCamX != cachedCamX
                    || qCamY != cachedCamY
                    || qAngle != cachedCamAngle
                    || qBob != cachedWalkBob
                    || doorMask != cachedDoorMask
                    || sceneRevision != cachedSceneRevision
                    || !java.util.Objects.equals(cachedSporeCloud, map.getSporeCloud())
                    || mapId != cachedMapId;

            if (staticDirty) {
                rebuildStaticWorld(map, viewport.width, viewport.height, qCamX, qCamY, qAngle, qBob);
                cachedCamX = qCamX;
                cachedCamY = qCamY;
                cachedCamAngle = qAngle;
                cachedWalkBob = qBob;
                cachedDoorMask = doorMask;
                cachedSceneRevision = sceneRevision;
                cachedMapId = mapId;
                cachedSporeCloud = map.getSporeCloud();
            }

            // 1. Blit cached static dungeon walls, doors, ceiling, and floor
            g2.drawImage(staticLayer, viewport.x, viewport.y, null);

            // 2. Subtle animated environmental wall sconce flames
            int originX = viewport.x + cachedOriginX;
            int originY = viewport.y + cachedOriginY;
            g2.setFont(cachedGlyphFont);
            drawAnimatedSconces(g2, originX, originY, p.timeSeconds);

            // 3. Depth-sorted world sprites (enemies, combat snapshot, items, stairs)
            double horizonRow = computeHorizonRow(qBob);
            double zoomRows = computeZoomRows();
            double camDx = Math.cos(qAngle);
            double camDy = Math.sin(qAngle);

            enemyLabels.clear();
            drawWorldSprites(g2, viewport, originX, originY, map, game.getWorldTurn(), p, qCamX, qCamY, camDx, camDy, horizonRow, zoomRows);
            if (p.dragonBreath != null) {
                drawDragonBreath(g2, p.dragonBreath, originX, originY,
                        qCamX, qCamY, camDx, camDy, horizonRow, zoomRows);
            }

            if (p.projectile != null) {
                drawProjectile(g2, p, originX, originY, qCamX, qCamY, camDx, camDy, horizonRow, zoomRows);
            }

            // 4. Foreground equipped sword (or unarmed strike if empty-handed & swinging)
            drawForegroundAction(g2, viewport, originX, originY, game.getPlayer(), p, horizonRow);

            // 5. Crisp near-world enemy nameplates & compact HP bars
            drawEnemyLabels(g2, viewport);

            // 6. Floating combat/status text
            drawFloatingText(g2, viewport, originX, originY, p, qCamX, qCamY, camDx, camDy, horizonRow, zoomRows);

            // 7. Restrained red edge hurt vignette
            if (p.playerHurt > 0.01) {
                drawHurtVignette(g2, viewport, Math.min(1.0, p.playerHurt));
            }
        } finally {
            g2.dispose();
        }
    }

    private void ensureGridMetrics(Graphics2D g2, int vw, int vh) {
        if (cachedW == vw && cachedH == vh && cachedGlyphFont != null) {
            return;
        }
        cachedW = vw;
        cachedH = vh;

        int targetMinCols = vw >= 1280 ? 200 : (vw >= 960 ? 150 : 112);
        int chosenSize = 11;
        Font bestFont = null;
        int bestCellW = 6;
        int bestCellH = 13;
        int bestAscent = 10;

        for (int size = 14; size >= 8; size--) {
            Font f = new Font(MONO_FAMILY, Font.PLAIN, size);
            FontMetrics fm = g2.getFontMetrics(f);
            int cw = Math.max(4, fm.charWidth('M'));
            int ch = Math.max(8, fm.getAscent() + fm.getDescent());
            int cols = vw / cw;
            bestFont = f;
            bestCellW = cw;
            bestCellH = ch;
            bestAscent = fm.getAscent();
            chosenSize = size;
            if (cols >= targetMinCols && cols <= 248) {
                break;
            }
        }

        if (vw / bestCellW > 248) {
            for (int size = chosenSize + 1; size <= 18; size++) {
                Font f = new Font(MONO_FAMILY, Font.PLAIN, size);
                FontMetrics fm = g2.getFontMetrics(f);
                int cw = Math.max(4, fm.charWidth('M'));
                int ch = Math.max(8, fm.getAscent() + fm.getDescent());
                bestFont = f;
                bestCellW = cw;
                bestCellH = ch;
                bestAscent = fm.getAscent();
                if (vw / cw <= 240) {
                    break;
                }
            }
        }

        cachedGlyphFont = bestFont;
        cachedEnemyGlyphFont = cachedGlyphFont.deriveFont(Font.BOLD);
        cachedCellW = bestCellW;
        cachedCellH = bestCellH;
        cachedAscent = bestAscent;
        cachedCols = Math.max(1, vw / cachedCellW);
        cachedRows = Math.max(1, vh / cachedCellH);
        cachedOriginX = (vw - cachedCols * cachedCellW) / 2;
        cachedOriginY = (vh - cachedRows * cachedCellH) / 2;

        float labelSize = vw >= 1280 ? 17f : 16f;
        float floatSize = vw >= 1280 ? 28f : 24f;
        cachedLabelFont = UiTheme.pixelFontBold(labelSize);
        cachedFloatFont = UiTheme.pixelFontBold(floatSize);

        int bufLen = Math.max(cachedCols, 64);
        if (rowChars.length < bufLen) {
            rowChars = new char[bufLen];
            rowColors = new int[bufLen];
            rowBackgrounds = new int[bufLen];
            depthBuf = new double[bufLen];
            spriteRowChars = new char[bufLen];
            spriteRowColors = new int[bufLen];
        }

        if (staticLayer == null || staticLayer.getWidth() != vw || staticLayer.getHeight() != vh) {
            staticLayer = new BufferedImage(vw, vh, BufferedImage.TYPE_INT_RGB);
        }
        // Explicitly invalidate cached static pose so stationary resizes always rebuild staticLayer.
        cachedCamX = Double.NaN;
    }

    private double computeHorizonRow(double walkBob) {
        double bob = Math.sin(Math.max(0.0, Math.min(1.0, walkBob)) * Math.PI) * 0.65;
        return cachedRows * 0.49 + bob;
    }

    private double computeZoomRows() {
        double projScalePx = (cachedCols * cachedCellW * 0.5) / FOV_HALF;
        return projScalePx / cachedCellH;
    }

    private void rebuildStaticWorld(DungeonMap map, int vw, int vh,
                                    double camX, double camY, double camAngle, double walkBob) {
        int cols = cachedCols;
        int rows = cachedRows;
        double horizonRow = computeHorizonRow(walkBob);
        double zoomRows = computeZoomRows();
        double camDx = Math.cos(camAngle);
        double camDy = Math.sin(camAngle);
        double planeX = -camDy * FOV_HALF;
        double planeY = camDx * FOV_HALF;

        double[] colRayX = new double[cols];
        double[] colRayY = new double[cols];
        double[] colU = new double[cols];
        double[] colDu = new double[cols];
        double[] colTop = new double[cols];
        double[] colBottom = new double[cols];
        int[] colSide = new int[cols];
        int[] colMapX = new int[cols];
        int[] colMapY = new int[cols];
        int[] colDoorType = new int[cols];
        boolean[] colHasSconce = new boolean[cols];
        boolean[] colPillar = new boolean[cols];
        boolean[] colCornerEdge = new boolean[cols];

        boolean grove = map.getBiome() == DungeonBiome.ROOTBOUND_GROVE;
        boolean[][] thornMarks = grove ? new boolean[map.getHeight()][map.getWidth()] : null;
        if (thornMarks != null) {
            for (Enemy enemy : map.getEnemies()) {
                if (enemy.hasThornAim() && map.inBounds(enemy.getAimedX(), enemy.getAimedY())) {
                    thornMarks[enemy.getAimedY()][enemy.getAimedX()] = true;
                }
            }
        }
        boolean[][] roots = map.getTreantArena() != null ? new boolean[map.getHeight()][map.getWidth()] : null;
        boolean[][] spores = map.getSporeCloud() != null ? new boolean[map.getHeight()][map.getWidth()] : null;
        if (roots != null || spores != null) {
            for (int y = 0; y < map.getHeight(); y++) for (int x = 0; x < map.getWidth(); x++) {
                if (roots != null) roots[y][x] = map.isTreantWarning(x, y);
                if (spores != null) spores[y][x] = map.isSporeCloud(x, y);
            }
        }
        boolean[] colTrunk = new boolean[cols];
        torchFlameCells.clear();

        for (int c = 0; c < cols; c++) {
            double camScreenX = 2.0 * (c + 0.5) / cols - 1.0;
            double rx = camDx + planeX * camScreenX;
            double ry = camDy + planeY * camScreenX;
            colRayX[c] = rx;
            colRayY[c] = ry;

            int mx = (int) Math.floor(camX);
            int my = (int) Math.floor(camY);
            double distX = Math.abs(1.0 / (Math.abs(rx) < 1e-12 ? 1e-12 : rx));
            double distY = Math.abs(1.0 / (Math.abs(ry) < 1e-12 ? 1e-12 : ry));
            int stepX = rx < 0 ? -1 : 1;
            int stepY = ry < 0 ? -1 : 1;
            double sx = (rx < 0 ? camX - mx : mx + 1.0 - camX) * distX;
            double sy = (ry < 0 ? camY - my : my + 1.0 - camY) * distY;
            int side = 0;

            int maxSteps = Math.max(64, map.getWidth() + map.getHeight() + 8);
            for (int step = 0; step < maxSteps; step++) {
                if (sx < sy) {
                    sx += distX;
                    mx += stepX;
                    side = 0;
                } else {
                    sy += distY;
                    my += stepY;
                    side = 1;
                }
                if (map.isSolidForRay(mx, my)) {
                    break;
                }
            }

            double d = Math.max(0.08, side == 1 ? sy - distY : sx - distX);
            depthBuf[c] = d;
            colSide[c] = side;
            colMapX[c] = mx;
            colMapY[c] = my;

            double hit = side == 1 ? (camX + d * rx) : (camY + d * ry);
            double u = hit - Math.floor(hit);
            if ((side == 0 && rx < 0) || (side == 1 && ry > 0)) {
                u = 1.0 - u;
            }
            colU[c] = u;

            double wallTop = horizonRow - (zoomRows * (1.0 - EYE_HEIGHT)) / d;
            double wallBottom = horizonRow + (zoomRows * EYE_HEIGHT) / d;
            colTop[c] = wallTop;
            colBottom[c] = wallBottom;

            Door hitDoor = map.getDoorAt(mx, my);
            if (hitDoor != null && !hitDoor.isOpen()) {
                String kt = hitDoor.getRequiredKeyType();
                if ("copper".equalsIgnoreCase(kt)) {
                    colDoorType[c] = 1;
                } else if ("silver".equalsIgnoreCase(kt)) {
                    colDoorType[c] = 2;
                } else {
                    colDoorType[c] = 3;
                }
                colHasSconce[c] = false;
            } else {
                colDoorType[c] = 0;
                colPillar[c] = map.isPillar(mx, my);
                colTrunk[c] = grove && map.isGroveTrunk(mx, my);
                boolean sconce = !grove && !colPillar[c] && hasWallSconce(mx, my, side);
                colHasSconce[c] = sconce;
            }
        }

        // Compute horizontal texture step & crisp architectural corner ridges at depth jumps
        for (int c = 0; c < cols; c++) {
            double du = 0.02;
            if (c > 0 && colMapX[c] == colMapX[c - 1] && colMapY[c] == colMapY[c - 1] && colSide[c] == colSide[c - 1]) {
                du = Math.abs(colU[c] - colU[c - 1]);
            } else if (c + 1 < cols && colMapX[c] == colMapX[c + 1] && colMapY[c] == colMapY[c + 1] && colSide[c] == colSide[c + 1]) {
                du = Math.abs(colU[c + 1] - colU[c]);
            }
            colDu[c] = Math.max(0.004, Math.min(0.18, du));

            if (c > 0) {
                double diff = depthBuf[c] - depthBuf[c - 1];
                boolean faceTurn = colSide[c] != colSide[c - 1];
                if (Math.abs(diff) > 0.35 || (faceTurn && Math.abs(diff) < 0.15)) {
                    if (depthBuf[c] <= depthBuf[c - 1]) {
                        colCornerEdge[c] = true;
                    } else {
                        colCornerEdge[c - 1] = true;
                    }
                }
            }
        }

        Graphics2D sg = staticLayer.createGraphics();
        try {
            sg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            sg.setColor(ScenePalette.BG_COLOR);
            sg.fillRect(0, 0, vw, vh);
            sg.setFont(cachedGlyphFont);

            int cellW = cachedCellW;
            int cellH = cachedCellH;
            int originX = cachedOriginX;
            int originY = cachedOriginY;
            int ascent = cachedAscent;

            for (int r = 0; r < rows; r++) {
                double floorDist = (r > horizonRow + 0.15)
                        ? (zoomRows * EYE_HEIGHT) / (r - horizonRow)
                        : -1.0;
                double ceilDist = (r < horizonRow - 0.15)
                        ? (zoomRows * (1.0 - EYE_HEIGHT)) / (horizonRow - r)
                        : -1.0;

                for (int c = 0; c < cols; c++) {
                    rowBackgrounds[c] = ScenePalette.BG_RGB;
                    double top = colTop[c];
                    double bottom = colBottom[c];
                    if (r >= top && r <= bottom) {
                        double d = depthBuf[c];
                        if (d > WALL_MAX_DIST) {
                            rowChars[c] = ' ';
                            rowColors[c] = ScenePalette.BG_RGB;
                        } else {
                            double span = Math.max(1e-6, bottom - top);
                            double v = (r - top) / span;
                            double dv = 1.0 / span;
                            int doorType = colDoorType[c];
                            int depth = ScenePalette.depthIndex(d, WALL_MAX_DIST);
                            if (colPillar[c]) {
                                rowBackgrounds[c] = ScenePalette.WALL_NS_PLANE[depth];
                                double u = colU[c];
                                rowChars[c] = (v < 0.12 || v > 0.88) ? '='
                                        : (u < 0.15 || u > 0.85) ? '|' : ':';
                                rowColors[c] = d < 4 ? 0xB5A38C : 0x796D61;
                            } else if (doorType != 0) {
                                rowBackgrounds[c] = ScenePalette.WALL_EW_PLANE[depth];
                                sampleDoor(c, colU[c], v, colDu[c], dv, d, doorType);
                            } else if (colTrunk[c]) {
                                rowBackgrounds[c] = ScenePalette.GROVE_WOOD[depth];
                                sampleTrunk(c, colU[c], v, d, colSide[c]);
                            } else if (grove) {
                                rowBackgrounds[c] = ScenePalette.GROVE_WALL[depth];
                                sampleRoots(c, colU[c], v, d, colMapX[c], colMapY[c], colSide[c]);
                            } else {
                                sampleWall(c, r, colU[c], v, colDu[c], dv, d, colSide[c],
                                        colMapX[c], colMapY[c], colHasSconce[c], colCornerEdge[c], depth);
                            }
                        }
                    } else if (r > bottom) {
                        if (floorDist <= 0.0 || floorDist > FLOOR_MAX_DIST) {
                            rowChars[c] = ' ';
                            rowColors[c] = ScenePalette.BG_RGB;
                        } else {
                            double fx = camX + colRayX[c] * floorDist;
                            double fy = camY + colRayY[c] * floorDist;
                            int tx = (int) Math.floor(fx), ty = (int) Math.floor(fy);
                            boolean inside = map.inBounds(tx, ty);
                            if (inside && roots != null && roots[ty][tx]) {
                                rowBackgrounds[c] = sampleRootThreat(c, fx, fy, floorDist);
                            } else if (inside && spores != null && spores[ty][tx] && !map.isDragonWarning(tx, ty) && !map.isLava(tx, ty)) {
                                rowBackgrounds[c] = sampleSporeCloud(c, fx, fy, floorDist);
                            } else if (grove) {
                                rowBackgrounds[c] = sampleForestFloor(c, fx, fy, floorDist, inside && thornMarks[ty][tx]);
                            } else {
                                rowBackgrounds[c] = sampleFloor(c, map, fx, fy, floorDist);
                            }
                        }
                    } else {
                        if (ceilDist <= 0.0 || ceilDist > CEIL_MAX_DIST) {
                            rowChars[c] = ' ';
                            rowColors[c] = ScenePalette.BG_RGB;
                        } else {
                            double cx = camX + colRayX[c] * ceilDist;
                            double cy = camY + colRayY[c] * ceilDist;
                            int depth = ScenePalette.depthIndex(ceilDist, CEIL_MAX_DIST);
                            if (grove) {
                                rowBackgrounds[c] = ScenePalette.GROVE_CANOPY[depth];
                                sampleCanopy(c, cx, cy, depth);
                            } else {
                                rowBackgrounds[c] = ScenePalette.CEIL_PLANE[depth];
                                sampleCeiling(c, cx, cy, ceilDist, depth);
                            }
                        }
                    }
                }

                int rowTop = originY + r * cellH;
                int col = 0;
                while (col < cols) {
                    int color = rowBackgrounds[col];
                    int end = col + 1;
                    while (end < cols && rowBackgrounds[end] == color) end++;
                    if (color != ScenePalette.BG_RGB) {
                        sg.setColor(cachedColor(color));
                        sg.fillRect(originX + col * cellW, rowTop, (end - col) * cellW, cellH);
                    }
                    col = end;
                }
                int baselineY = rowTop + ascent;
                flushColorRuns(sg, rowChars, rowColors, cols, originX, baselineY, cellW);
            }
        } finally {
            sg.dispose();
        }
    }

    private void sampleTrunk(int column, double u, double v, double distance, int side) {
        int depth = ScenePalette.depthIndex(distance, WALL_MAX_DIST);
        double grain = frac(u * 15 + Math.sin(v * 15 + side) * 0.22);
        boolean rim = u < 0.10 || u > 0.90;
        rowChars[column] = rim ? '|' : grain < 0.18 ? '/' : grain < 0.32 ? ':' : ' ';
        rowColors[column] = rim ? ScenePalette.GROVE_BARK_LIGHT[depth] : ScenePalette.GROVE_BARK[depth];
    }

    private void sampleRoots(int column, double u, double v, double distance, int x, int y, int side) {
        int seed = mixHash(x, y, side);
        int depth = ScenePalette.depthIndex(distance, WALL_MAX_DIST);
        double skew = (Math.floorMod(seed, 11) - 5) * 0.018;
        double bend = u - 0.5 + skew * (2 * v - 1) + 0.04 * Math.sin(v * 7 + (seed & 3));
        double trunkWidth = 0.19 + 0.15 * v * v + (seed & 3) * 0.029;
        double branch = Math.abs(Math.abs(bend) - (0.12 + (0.67 - v) * 0.48));
        boolean wood = Math.abs(bend) < trunkWidth || (v > 0.12 && v < 0.66 && branch < 0.035);
        if (wood) {
            double groove = frac((bend + 0.5) * 13 + 0.14 * Math.sin(v * 22 + (seed & 7)));
            double knotX = (bend + skew) * 13;
            double knotY = (v - 0.46 - skew) * 15;
            double knot = knotX * knotX + knotY * knotY;
            boolean barkEdge = Math.abs(Math.abs(bend) - trunkWidth) < 0.03 || branch < 0.018;
            rowBackgrounds[column] = ScenePalette.GROVE_WOOD[depth];
            rowChars[column] = knot > 0.52 && knot < 1.25 ? 'o'
                    : barkEdge ? '|' : groove < 0.16 ? '/' : groove < 0.30 ? ':' : ' ';
            rowColors[column] = barkEdge ? ScenePalette.GROVE_BARK_LIGHT[depth] : ScenePalette.GROVE_BARK[depth];
            return;
        }
        int leaf = Math.floorMod(mixHash(x * 19 + (int) (u * 19), y * 23 + (int) (v * 23), seed), 12);
        rowChars[column] = leaf == 0 ? '*' : leaf < 3 ? ')' : leaf < 5 ? '.' : ' ';
        rowColors[column] = leaf == 0 ? ScenePalette.GROVE_LEAF_LIGHT[depth] : ScenePalette.GROVE_LEAF[depth];
    }

    private int sampleRootThreat(int column, double x, double y, double distance) {
        double u = frac(x), v = frac(y);
        rowChars[column] = u < 0.09 || v < 0.09 || u > 0.91 || v > 0.91 ? '+' : frac((x - y) * 5) < 0.25 ? '/' : '.';
        rowColors[column] = ScenePalette.lerpRgb(0xF4AE68, 0x895341, Math.min(1, distance / FLOOR_MAX_DIST));
        return 0x362014;
    }

    private int sampleSporeCloud(int column, double x, double y, double distance) {
        int grain = Math.floorMod(mixHash((int) (x * 13), (int) (y * 13), 29), 11);
        rowChars[column] = grain < 3 ? '*' : grain < 6 ? ':' : '.';
        rowColors[column] = ScenePalette.lerpRgb(0x9AE18E, 0x426749, Math.min(1, distance / FLOOR_MAX_DIST));
        return 0x132F25;
    }

    private int sampleForestFloor(int column, double x, double y, double distance, boolean thornMark) {
        int depth = ScenePalette.depthIndex(distance, FLOOR_MAX_DIST);
        if (thornMark) {
            double localX = frac(x), localY = frac(y);
            boolean edge = localX < 0.08 || localX > 0.92 || localY < 0.08 || localY > 0.92;
            rowChars[column] = edge ? '+' : frac((x + y) * 4) < 0.23 ? '^' : '.';
            rowColors[column] = ScenePalette.lerpRgb(0xF3A3AE, 0x674450, depth / (double) (ScenePalette.DEPTH_LEVELS - 1));
            return 0x2B151C;
        }
        int scatter = Math.floorMod(mixHash((int) (x * 13), (int) (y * 13), 71), 31);
        double root = frac((x - y) * 0.74 + 0.32 * Math.sin(y * 2.1) + 0.18 * Math.sin(x * 4.2));
        rowChars[column] = root < 0.085 ? '/' : scatter == 0 ? '^' : scatter < 9 ? '.' : ' ';
        rowColors[column] = root < 0.085 ? ScenePalette.GROVE_BARK[depth] : ScenePalette.GROVE_LEAF[depth];
        return ScenePalette.GROVE_GROUND[depth];
    }

    private void sampleCanopy(int column, double x, double y, int depth) {
        double branch = frac((x + y) * 0.57 + Math.sin(y * 1.8) * 0.36);
        int leaf = Math.floorMod(mixHash((int) (x * 10), (int) (y * 10), 127), 17);
        rowChars[column] = branch < 0.055 ? '\\' : leaf == 0 ? '*' : leaf < 4 ? ',' : ' ';
        rowColors[column] = branch < 0.055 ? ScenePalette.GROVE_BARK[depth]
                : leaf == 0 ? ScenePalette.GROVE_LEAF_LIGHT[depth] : ScenePalette.GROVE_LEAF[depth];
    }

    /** Keeps masonry quieter than actors, with visible seams and separate wall faces. */
    private void sampleWall(int c, int row, double u, double v, double du, double dv, double d,
                            int side, int mx, int my, boolean hasSconce, boolean isCorner, int depth) {
        boolean litFace = side == 1;
        int edge = litFace ? ScenePalette.WALL_NS_EDGE[depth] : ScenePalette.WALL_EW_EDGE[depth];
        int face = litFace ? ScenePalette.WALL_NS_FACE[depth] : ScenePalette.WALL_EW_FACE[depth];
        int dim = litFace ? ScenePalette.WALL_NS_DIM[depth] : ScenePalette.WALL_EW_DIM[depth];
        int plane = litFace ? ScenePalette.WALL_NS_PLANE[depth] : ScenePalette.WALL_EW_PLANE[depth];

        double torchX = u - 0.50;
        double torchY = (v - 0.44) * 1.15;
        boolean torchWarm = hasSconce && torchX * torchX + torchY * torchY < 0.155;
        if (torchWarm) {
            edge = ScenePalette.WALL_TORCH_EDGE[depth];
            face = ScenePalette.WALL_TORCH_FACE[depth];
            dim = ScenePalette.WALL_TORCH_DIM[depth];
            plane = ScenePalette.WALL_TORCH_PLANE[depth];
        }
        rowBackgrounds[c] = plane;

        double border = Math.max(0.035, dv * 0.84);
        if (v < border || v > 1.0 - border) {
            rowChars[c] = v < border ? '-' : '_';
            rowColors[c] = v < border ? face : edge;
            return;
        }
        if (isCorner && d < 8.5) {
            rowChars[c] = '|';
            rowColors[c] = ScenePalette.WALL_CORNER[depth];
            return;
        }

        if (hasSconce && d < 6.4) {
            int artCol = WallTorch.columnAt(u);
            int artRow = WallTorch.rowAt(v);
            if (artCol >= 0 && artRow >= 0) {
                if (artRow < WallTorch.FLAME_ROWS) {
                    torchFlameCells.add(new TorchFlameCell(c, row, artCol, artRow,
                            mx * 31 + my * 17 + side, d));
                } else {
                    char glyph = WallTorch.bodyGlyph(artCol, artRow);
                    if (glyph != ' ') {
                        rowChars[c] = glyph;
                        rowColors[c] = WallTorch.bodyColor(artCol, artRow, d);
                        return;
                    }
                }
            }
        }

        double vertical = v * 4.0;
        int course = (int) vertical;
        double horizontal = u * 1.5 + (course & 1) * 0.5;
        int block = (int) horizontal;
        double courseY = vertical - course;
        double blockX = horizontal - block;
        int seed = mixHash(mx * 19 + block * 7, my * 23 + course * 11, side);
        int mortar = ScenePalette.lerpRgb(plane, ScenePalette.BG_RGB, 0.68);
        rowBackgrounds[c] = (seed & 3) == 0 ? ScenePalette.lerpRgb(plane, mortar, 0.26) : plane;
        if (courseY < Math.clamp(dv * 3.0, 0.08, 0.22)) {
            rowBackgrounds[c] = mortar;
            rowChars[c] = '-';
            rowColors[c] = dim;
        } else if (blockX < Math.clamp(du * 1.4, 0.035, 0.10) && d < 6.8) {
            rowBackgrounds[c] = mortar;
            rowChars[c] = '|';
            rowColors[c] = dim;
        } else {
            int wear = Math.floorMod(mixHash((int) (u * 19), (int) (v * 19), seed), 41);
            rowChars[c] = wear == 0 && d < 4.0 ? '.' : ' ';
            rowColors[c] = dim;
        }
    }

    private void sampleDoor(int c, double u, double v, double du, double dv, double d, int doorType) {
        int di = ScenePalette.depthIndex(d, WALL_MAX_DIST);
        int frameCol = ScenePalette.DOOR_FRAME[di];
        int woodCol, trimCol, lockCol;
        if (doorType == 1) {
            woodCol = ScenePalette.DOOR_COPPER_WOOD[di];
            trimCol = ScenePalette.DOOR_COPPER_TRIM[di];
            lockCol = ScenePalette.DOOR_COPPER_LOCK[di];
        } else if (doorType == 2) {
            woodCol = ScenePalette.DOOR_SILVER_WOOD[di];
            trimCol = ScenePalette.DOOR_SILVER_TRIM[di];
            lockCol = ScenePalette.DOOR_SILVER_LOCK[di];
        } else {
            woodCol = ScenePalette.DOOR_IRON_WOOD[di];
            trimCol = ScenePalette.DOOR_IRON_TRIM[di];
            lockCol = ScenePalette.DOOR_IRON_LOCK[di];
        }

        double centeredU = (u - 0.5) * 2.0;
        double archCurve = 0.08 + 0.14 * centeredU * centeredU;
        boolean outerJamb = (u < 0.12 || u > 0.88 || v < archCurve);
        boolean recessShadow = !outerJamb && (u < 0.155 || u > 0.845 || v < archCurve + 0.032 || v > 0.96);

        if (outerJamb) {
            if (u < Math.max(0.02, du * 0.9) || u > 1.0 - Math.max(0.02, du * 0.9)
                    || v < Math.max(0.02, dv * 0.8) || v > 1.0 - Math.max(0.02, dv * 0.8)) {
                rowChars[c] = ' ';
                rowColors[c] = ScenePalette.BG_RGB;
                return;
            }
            double distToArch = archCurve - v;
            if (v < archCurve && distToArch < Math.max(0.04, dv * 1.8)) {
                rowChars[c] = centeredU < -0.25 ? '/' : (centeredU > 0.25 ? '\\' : '=');
                rowColors[c] = frameCol;
            } else if ((u > 0.12 - Math.max(0.025, du * 1.2) && u < 0.12)
                    || (u > 0.88 && u < 0.88 + Math.max(0.025, du * 1.2))) {
                rowChars[c] = '|';
                rowColors[c] = frameCol;
            } else {
                double bv = frac(v * 6.0);
                rowChars[c] = bv < 0.18 ? ' ' : (bv < 0.34 ? '=' : '.');
                rowColors[c] = bv < 0.34 ? frameCol : ScenePalette.WALL_EW_DIM[di];
            }
            return;
        }

        if (recessShadow) {
            rowChars[c] = ' ';
            rowColors[c] = ScenePalette.BG_RGB;
            return;
        }

        // Crisp keyhole & forged escutcheon plate on right-center of door
        double lockDu = u - 0.70;
        double lockDv = v - 0.53;
        double plateHalfW = Math.max(0.045, du * 2.2);
        double plateHalfH = Math.max(0.055, dv * 2.2);
        if (Math.abs(lockDu) < plateHalfW && Math.abs(lockDv) < plateHalfH) {
            boolean outerLR = Math.abs(lockDu) > plateHalfW - Math.max(0.012, du * 1.05);
            boolean outerTB = Math.abs(lockDv) > plateHalfH - Math.max(0.014, dv * 1.05);
            if (outerLR) {
                rowChars[c] = lockDu < 0 ? '[' : ']';
                rowColors[c] = lockCol;
            } else if (outerTB) {
                rowChars[c] = '=';
                rowColors[c] = lockCol;
            } else if (Math.abs(lockDu) < Math.max(0.014, du * 0.9) && lockDv > -0.025 && lockDv < 0.008) {
                rowChars[c] = 'O';
                rowColors[c] = lockCol;
            } else if (Math.abs(lockDu) < Math.max(0.009, du * 0.65) && lockDv >= 0.008 && lockDv < 0.036) {
                rowChars[c] = ' ';
                rowColors[c] = ScenePalette.BG_RGB;
            } else {
                rowChars[c] = ':';
                rowColors[c] = trimCol;
            }
            return;
        }

        // Twin horizontal reinforced metal bands (1-2 rows crisp)
        double bandHalf = Math.max(0.022, dv * 1.1);
        boolean upperBand = Math.abs(v - 0.31) < bandHalf;
        boolean lowerBand = Math.abs(v - 0.76) < bandHalf;
        if (upperBand || lowerBand) {
            double stud = frac(u * 8.0);
            boolean isStud = Math.abs(stud - 0.5) < Math.max(0.06, du * 4.2);
            rowChars[c] = isStud ? 'o' : '=';
            rowColors[c] = isStud ? lockCol : trimCol;
            return;
        }

        // Five heavy vertical wooden slats with crisp dark gaps
        double slatPos = (u - 0.155) / (0.845 - 0.155) * 5.0;
        double sf = frac(slatPos);
        double slatGap = Math.max(0.08, Math.min(0.18, du * 7.2));
        if (sf < slatGap) {
            rowChars[c] = ' ';
            rowColors[c] = ScenePalette.BG_RGB;
        } else if (sf < slatGap + Math.max(0.05, du * 5.5)) {
            rowChars[c] = '|';
            rowColors[c] = woodCol;
        } else {
            int grain = mixHash((int) (u * 36.0), (int) (v * 26.0), doorType);
            int gm = Math.floorMod(grain, 12);
            if (gm < 2) {
                rowChars[c] = '|';
                rowColors[c] = woodCol;
            } else if (gm < 6) {
                rowChars[c] = ':';
                rowColors[c] = woodCol;
            } else if (gm == 6) {
                rowChars[c] = '.';
                rowColors[c] = trimCol;
            } else {
                rowChars[c] = ' ';
                rowColors[c] = ScenePalette.BG_RGB;
            }
        }
    }

    /**
     * Connected perspective stone flagstones anchored to wall bases.
     * Deliberately darker than walls & sprites so world objects stay crisp.
     */
    private int sampleFloor(int c, DungeonMap map, double fx, double fy, double fd) {
        int di = ScenePalette.depthIndex(fd, FLOOR_MAX_DIST);
        int tx = (int) Math.floor(fx);
        int ty = (int) Math.floor(fy);

        boolean warning = map.isDragonWarning(tx, ty);
        boolean lava = map.isLava(tx, ty);
        if (warning || lava) return sampleHazardFloor(c, fx, fy, di, warning, lava);

        Door door = map.getDoorAt(tx, ty);
        if (door != null && door.isOpen()) {
            double lx = frac(fx);
            double ly = frac(fy);
            if (Math.abs(lx - 0.5) < 0.12 || Math.abs(ly - 0.5) < 0.12) {
                rowChars[c] = '=';
                rowColors[c] = ScenePalette.FLOOR_EDGE[di];
                return ScenePalette.BG_RGB;
            }
        }

        int slabRow = (int) Math.floor(fy);
        double sy = frac(fy);
        double sx = frac(fx + (slabRow & 1) * 0.5);
        if (sy < 0.135 || (sx < 0.085 && fd < 7.0)) {
            rowChars[c] = sy < 0.135 ? '-' : '.';
            rowColors[c] = ScenePalette.FLOOR_EDGE[di];
            return ScenePalette.FLOOR_JOINT[di];
        }

        int grain = Math.floorMod(mixHash((int) (fx * 12), (int) (fy * 12), 17), 29);
        rowChars[c] = grain < 2 && fd < 5.0 ? '.' : ' ';
        rowColors[c] = ScenePalette.FLOOR_FILL[di];
        return ScenePalette.FLOOR_PLANE[di];
    }

    private int sampleHazardFloor(int c, double fx, double fy, int depth, boolean warning, boolean lava) {
        if (warning) {
            double lx = frac(fx);
            double ly = frac(fy);
            boolean border = lx < 0.08 || lx > 0.92 || ly < 0.08 || ly > 0.92;
            boolean stripe = frac((fx + fy) * 4.0) < 0.22;
            rowChars[c] = border ? '+' : stripe ? '!' : '.';
            rowColors[c] = ScenePalette.FIRE_WARNING_EDGE[depth];
            return lava ? ScenePalette.LAVA_BG[depth] : ScenePalette.FIRE_WARNING_BG[depth];
        }
        double rift = frac(fx * 3.0 + Math.sin(fy * 12.0) * 0.32 + Math.sin(fx * 8.0) * 0.14);
        rowChars[c] = rift < 0.20 ? '~' : rift < 0.55 ? ':' : '.';
        rowColors[c] = rift < 0.20 ? ScenePalette.LAVA_RIFT[depth] : ScenePalette.LAVA_CRUST[depth];
        return ScenePalette.LAVA_BG[depth];
    }

    /**
     * Dark vaulted dungeon ceiling fading cleanly into near-black gloom.
     */
    private void sampleCeiling(int c, double cx, double cy, double cd, int di) {
        int slabRow = (int) Math.floor(cy * 1.5);
        double sy = frac(cy * 1.5);
        double sx = frac(cx * 1.5 + (slabRow & 1) * 0.5);

        if (sx < 0.10 || sy < 0.12) {
            rowChars[c] = ' ';
            rowColors[c] = ScenePalette.BG_RGB;
        } else if (sy < 0.22 && cd < 4.2) {
            rowChars[c] = '-';
            rowColors[c] = ScenePalette.CEIL_EDGE[di];
        } else if (sx < 0.18 && cd < 3.4) {
            rowChars[c] = '.';
            rowColors[c] = ScenePalette.CEIL_EDGE[di];
        } else {
            int h = mixHash((int) Math.floor(cx * 8.0), (int) Math.floor(cy * 8.0), 91);
            if (Math.floorMod(h, 18) == 0 && cd < 3.8) {
                rowChars[c] = '.';
                rowColors[c] = ScenePalette.CEIL_FILL[di];
            } else {
                rowChars[c] = ' ';
                rowColors[c] = ScenePalette.BG_RGB;
            }
        }
    }

    private void drawAnimatedSconces(Graphics2D g2, int originX, int originY, double timeSeconds) {
        for (TorchFlameCell cell : torchFlameCells) {
            char glyph = WallTorch.flameGlyph(cell.artCol(), cell.artRow(), timeSeconds, cell.seed());
            if (glyph != ' ') {
                drawSingleGlyph(g2, originX, originY, cell.col(), cell.row(), glyph,
                        WallTorch.flameColor(glyph, cell.distance()));
            }
        }
    }

    private void drawWorldSprites(Graphics2D g2, Rectangle viewport, int originX, int originY,
                                  DungeonMap map, int turn, Presentation p,
                                  double camX, double camY, double camDx, double camDy,
                                  double horizonRow, double zoomRows) {
        visibleSprites.clear();
        overriddenEnemyIds.clear();
        double projCols = (cachedCols * 0.5) / FOV_HALF;
        Presentation.EnemyVisual combatEnemy = p.combatEnemy;

        // 1. Collect all stable IDs overridden by active transient enemy visuals (including opacity==0).
        for (Presentation.EnemyVisual ev : p.enemyVisuals.values()) {
            if (ev != null && ev.id != null) {
                overriddenEnemyIds.add(ev.id);
            }
        }
        if (combatEnemy != null && combatEnemy.id != null) {
            overriddenEnemyIds.add(combatEnemy.id);
        }

        // 2. Render active transient enemy visuals (smooth interpolated movement / combat / collapse).
        for (Presentation.EnemyVisual ev : p.enemyVisuals.values()) {
            if (ev != null && ev.opacity > 0.01) {
                addEnemySprite(ev.x, ev.y, ev.name, ev.hp, ev.maxHp,
                        ev.opacity, ev.recoil, ev.lunge, ev.windingUp, ev.guard, ev.elite, ev.dormant,
                        camX, camY, camDx, camDy, projCols, p.timeSeconds);
            }
        }
        if (combatEnemy != null && combatEnemy.opacity > 0.01
                && (combatEnemy.id == null || !p.enemyVisuals.containsKey(combatEnemy.id))) {
            addEnemySprite(combatEnemy.x, combatEnemy.y, combatEnemy.name,
                    combatEnemy.hp, combatEnemy.maxHp,
                    combatEnemy.opacity, combatEnemy.recoil, combatEnemy.lunge,
                    combatEnemy.windingUp, combatEnemy.guard, combatEnemy.elite, combatEnemy.dormant,
                    camX, camY, camDx, camDy, projCols, p.timeSeconds);
        }

        // 3. Live enemies (skipping any stable ID overridden above, plus legacy coordinate fallback when id==null).
        List<Enemy> enemies = map.getEnemies();
        for (int i = 0; i < enemies.size(); i++) {
            Enemy e = enemies.get(i);
            if (!e.isAlive()) {
                continue;
            }
            if (overriddenEnemyIds.contains(e.getId())) {
                continue;
            }
            if (combatEnemy != null && combatEnemy.id == null
                    && (int) Math.round(combatEnemy.x) == e.getX()
                    && (int) Math.round(combatEnemy.y) == e.getY()) {
                continue;
            }
            int count = visibleSprites.size();
            addEnemySprite(e.getX(), e.getY(), e.getName(), e.getHp(), e.getMaxHp(),
                    1.0, 0.0, 0.0, e.isWindingUp(), e.isGuard(), e.isElite(), e.isDormant(),
                    camX, camY, camDx, camDy, projCols, p.timeSeconds);
            if (visibleSprites.size() > count && e != map.getBoss())
                visibleSprites.getLast().label += e.statusSuffix(turn);
        }

        // 4. Remaining uncollected floor items
        int mapH = map.getHeight();
        int mapW = map.getWidth();
        for (int iy = 0; iy < mapH; iy++) {
            for (int ix = 0; ix < mapW; ix++) {
                Item item = map.getFloorItemAt(ix, iy);
                if (item == null) {
                    continue;
                }
                addItemSprite(item, ix, iy, camX, camY, camDx, camDy, projCols, p.timeSeconds);
            }
        }

        // 5. World chests (strictly neutral identical closed art; clearly empty open art; burst on opening)
        List<Chest> chests = map.getChests();
        for (int i = 0; i < chests.size(); i++) {
            Chest chest = chests.get(i);
            addChestSprite(chest, p.chestBurst, camX, camY, camDx, camDy, projCols, p.timeSeconds);
        }

        var table = map.getFusionTable();
        if (table != null) {
            addScenerySprite(table.x(), table.y(), AsciiArt.FUSION_TABLE, "fusion",
                    camX, camY, camDx, camDy, projCols, p.timeSeconds);
        }
        var merchant = map.getMerchant();
        if (merchant != null) {
            addScenerySprite(merchant.getX(), merchant.getY(), AsciiArt.MERCHANT_STALL, "merchant",
                    camX, camY, camDx, camDy, projCols, p.timeSeconds);
        }

        // The tall stair sprite would obscure a boss sharing the exit tile.
        Enemy boss = map.getBoss();
        boolean bossOnStairs = boss != null && boss.isAlive() && map.isStairs(boss.getX(), boss.getY());
        if (!bossOnStairs && map.inBounds(map.getStairsX(), map.getStairsY())) {
            addScenerySprite(map.getStairsX(), map.getStairsY(), AsciiArt.STAIRS, "stairs",
                    camX, camY, camDx, camDy, projCols, p.timeSeconds);
        }

        visibleSprites.sort(Comparator.comparingDouble((WorldSprite s) -> s.drawZ).reversed());

        for (int i = 0; i < visibleSprites.size(); i++) {
            WorldSprite ws = visibleSprites.get(i);
            if (ws.isEnemy) {
                renderContinuousEnemySprite(g2, viewport, originX, originY, ws, horizonRow, zoomRows);
            } else {
                renderWorldSprite(g2, originX, originY, ws, horizonRow, zoomRows);
                if (ws.burstType != null) {
                    drawChestOpeningBurst(g2, originX, originY, ws, horizonRow, zoomRows);
                }
            }
        }
    }

    private void addEnemySprite(double wx, double wy, String name, int hp, int maxHp,
                                double opacity, double recoil, double lunge,
                                boolean windingUp, boolean guard, boolean elite, boolean dormant,
                                double camX, double camY, double camDx, double camDy,
                                double projCols, double timeSeconds) {
        double dx = wx + 0.5 - camX;
        double dy = wy + 0.5 - camY;
        double baseZ = dx * camDx + dy * camDy;
        if (baseZ <= 0.18 || baseZ > 10.0) {
            return;
        }
        double side = dx * (-camDy) + dy * camDx;

        double clampedLunge = Math.max(0.0, Math.min(1.0, lunge));
        double clampedRecoil = Math.max(0.0, Math.min(1.0, recoil));
        // Continuous physical depth: exact baseZ during approach, subtle forward lunge / backward recoil in combat
        double drawZ = Math.max(0.70, baseZ - clampedLunge * 0.14 + clampedRecoil * 0.10);
        double sideShift = clampedRecoil * 0.07;

        double screenCol = cachedCols * 0.5 + ((side + sideShift) / drawZ) * projCols;
        if (screenCol < -cachedCols * 0.6 || screenCol > cachedCols * 1.6) {
            return;
        }

        double idleBob = (opacity > 0.95 && clampedRecoil < 0.05 && clampedLunge < 0.05 && !windingUp)
                ? Math.sin(timeSeconds * 2.4 + wx * 1.3 + wy * 0.7) * 0.012
                : 0.0;
        double windupPose = windingUp ? ("Gate Warden".equals(name) ? -0.08 : 0.02) : 0;
        double heightFrac = (elite ? 0.75 : 0.70) + idleBob + clampedLunge * 0.03 + windupPose;
        if (name != null && name.contains("Crawler")) heightFrac *= .55;
        if (name != null && name.contains("Brute")) heightFrac *= 1.12;
        if ("Dragon".equals(name)) heightFrac *= 1.27;

        // Single unified 48x31 canonical goblin pose set across all depths (zero LOD switching jumps)
        AsciiArt.Sprite art;
        if (clampedRecoil > 0.12) {
            art = AsciiArt.GOBLIN_CLOSE_RECOIL;
        } else if (clampedLunge > 0.12) {
            art = AsciiArt.GOBLIN_CLOSE_LUNGE;
        } else if (windingUp) {
            art = AsciiArt.GOBLIN_CLOSE_WINDUP;
        } else {
            double breath = Math.sin(timeSeconds * 2.4 + wx * 1.3 + wy * 0.7);
            art = breath >= 0.0 ? AsciiArt.GOBLIN_CLOSE_IDLE : AsciiArt.GOBLIN_CLOSE_IDLE_B;
        }

        WorldSprite ws = new WorldSprite();
        ws.sprite = RoleAsciiArt.select(name, art);
        ws.variant = RoleAsciiArt.variant(name, elite);
        ws.clipZ = baseZ;
        ws.drawZ = drawZ;
        ws.screenCol = screenCol;
        ws.heightFraction = heightFrac;
        ws.liftFraction = clampedRecoil * 0.02;
        ws.opacity = Math.max(0.0, Math.min(1.0, opacity));
        ws.hitFlash = clampedRecoil > 0.01 ? clampedRecoil : (windingUp ? 0.22 : 0.0);
        ws.shimmer = windingUp ? 0.9 : (elite ? 0.35 : 0.0);
        ws.isEnemy = true;
        ws.snapNearNative = false;
        ws.label = name;
        ws.hp = hp;
        ws.maxHp = maxHp;
        ws.windingUp = windingUp;
        ws.guard = guard;
        ws.elite = elite;
        ws.dormant = dormant;
        visibleSprites.add(ws);
    }

    private void addItemSprite(Item item, int wx, int wy,
                               double camX, double camY, double camDx, double camDy,
                               double projCols, double timeSeconds) {
        double dx = wx + 0.5 - camX;
        double dy = wy + 0.5 - camY;
        double z = dx * camDx + dy * camDy;
        if (z <= 0.18 || z > 9.5) {
            return;
        }
        double side = dx * (-camDy) + dy * camDx;
        double screenCol = cachedCols * 0.5 + (side / z) * projCols;
        if (screenCol < -cachedCols * 0.4 || screenCol > cachedCols * 1.4) {
            return;
        }

        WorldSprite ws = new WorldSprite();
        ws.clipZ = z;
        ws.drawZ = z;
        ws.screenCol = screenCol;
        ws.opacity = 1.0;
        ws.hitFlash = 0.0;
        ws.snapNearNative = true;

        double shimmer = 0.5 + 0.5 * Math.sin(timeSeconds * 3.2 + wx * 1.7 + wy * 2.1);

        String artId=item.getArtId();
        ws.sprite=ItemArtCatalog.get(artId);
        ws.variant=ItemArtCatalog.variant(artId);
        ws.heightFraction=item instanceof Weapon ? 0.54 : item instanceof Armor ? 0.48 : 0.36;
        ws.liftFraction=item instanceof KeyItem ? 0.04 + 0.015*Math.sin(timeSeconds*2.5+wx) : 0.01;
        ws.shimmer=shimmer*0.65;
        visibleSprites.add(ws);
    }

    private void addChestSprite(Chest chest, Presentation.ChestBurstVisual burst,
                                double camX, double camY, double camDx, double camDy,
                                double projCols, double timeSeconds) {
        double dx = chest.getX() + 0.5 - camX;
        double dy = chest.getY() + 0.5 - camY;
        double z = dx * camDx + dy * camDy;
        if (z <= 0.18 || z > 9.8) {
            return;
        }
        double side = dx * (-camDy) + dy * camDx;
        double screenCol = cachedCols * 0.5 + (side / z) * projCols;
        if (screenCol < -cachedCols * 0.5 || screenCol > cachedCols * 1.5) {
            return;
        }

        boolean activeBurst = burst != null && burst.x == chest.getX() && burst.y == chest.getY()
                && burst.chestType != null;

        WorldSprite ws = new WorldSprite();
        ws.clipZ = z;
        ws.drawZ = z;
        ws.screenCol = screenCol;
        ws.opacity = 1.0;
        ws.hitFlash = 0.0;
        ws.liftFraction = 0.0;
        ws.snapNearNative = true;

        if (activeBurst) {
            ws.sprite = AsciiArt.CHEST_OPEN;
            ws.heightFraction = 0.48;
            ws.burstType = burst.chestType;
            ws.burstProgress = Math.max(0.0, Math.min(1.0, burst.progress));
            ws.shimmer = 0.8;
            switch (burst.chestType) {
                case EQUIPMENT:
                    ws.variant = "chest_burst_red";
                    break;
                case SKILL:
                    ws.variant = "chest_burst_blue";
                    break;
                case STATUS:
                default:
                    ws.variant = "chest_burst_green";
                    break;
            }
        } else if (chest.isUnopened()) {
            // Strictly identical closed chest art & neutral palette per risk tier across ALL 3 secret categories (zero leak).
            ws.sprite = AsciiArt.CHEST_CLOSED;
            ws.variant = chest.isCursed()
                    ? "chest_cursed_closed"
                    : chest.isRootboundGuarded() ? "chest_rootbound_closed"
                    : chest.isEliteGuarded() ? "chest_elite_closed" : "chest_closed";
            ws.heightFraction = 0.42;
            ws.shimmer = 0.25 + 0.20 * Math.sin(timeSeconds * 2.0 + chest.getX() * 1.3 + chest.getY() * 0.9);
        } else {
            // Claimed / spent chest: clearly open and empty, zero burst or type glow.
            ws.sprite = AsciiArt.CHEST_OPEN;
            ws.variant = "chest_empty";
            ws.heightFraction = 0.46;
            ws.shimmer = 0.0;
        }
        visibleSprites.add(ws);
    }

    private void drawChestOpeningBurst(Graphics2D g2, int originX, int originY, WorldSprite ws,
                                       double horizonRow, double zoomRows) {
        if (ws.burstType == null) {
            return;
        }
        Color coreColor;
        Color brightColor;
        switch (ws.burstType) {
            case EQUIPMENT:
                coreColor = UiTheme.CHEST_EQUIPMENT_RED;
                brightColor = new Color(255, 168, 134);
                break;
            case SKILL:
                coreColor = UiTheme.CHEST_SKILL_BLUE;
                brightColor = new Color(176, 228, 255);
                break;
            case STATUS:
            default:
                coreColor = UiTheme.CHEST_STATUS_GREEN;
                brightColor = new Color(168, 255, 196);
                break;
        }

        double t = ws.burstProgress;
        double intensity = Math.sin(Math.max(0.05, Math.min(0.98, t)) * Math.PI);
        float alpha = (float) Math.max(0.20, Math.min(0.95, 0.35 + 0.65 * intensity));

        int rawH = Math.max(4, (int) Math.round((zoomRows / ws.drawZ) * ws.heightFraction));
        double footRow = horizonRow + (zoomRows * EYE_HEIGHT) / ws.drawZ;
        int centerCol = (int) Math.round(ws.screenCol);
        int mouthRow = (int) Math.round(footRow - rawH * 0.62);

        int radiusCols = Math.max(4, (int) Math.round((6 + t * 14) / Math.max(0.65, ws.drawZ * 0.75)));
        int radiusRows = Math.max(3, (int) Math.round((4 + t * 10) / Math.max(0.65, ws.drawZ * 0.75)));

        // Clip burst columns against wall/door depth buffer so bursts never bleed through walls.
        int cStart = Math.max(0, centerCol - radiusCols);
        int cEnd = Math.min(cachedCols - 1, centerCol + radiusCols);
        if (cStart > cEnd) {
            return;
        }

        Composite prevComp = g2.getComposite();
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        try {
            // Glowing open chest interior beam
            int beamHalf = Math.max(2, radiusCols / 2);
            for (int col = Math.max(cStart, centerCol - beamHalf); col <= Math.min(cEnd, centerCol + beamHalf); col++) {
                if (ws.clipZ >= depthBuf[col] + 0.04) {
                    continue;
                }
                int px = originX + col * cachedCellW;
                int beamTop = originY + Math.max(0, mouthRow - radiusRows) * cachedCellH;
                int beamH = Math.max(cachedCellH, radiusRows * cachedCellH);
                g2.setColor(UiTheme.withAlpha(coreColor, 0.32f));
                g2.fillRect(px, beamTop, cachedCellW, beamH);
            }

            // Crisp ASCII burst rays radiating from the open chest mouth
            int[] rayDx = {-1, -1, 0, 1, 1, -2, 2, 0};
            int[] rayDy = {-1, 0, -1, -1, 0, -1, -1, -2};
            char[] glyphs = {'\\', '-', '|', '/', '-', '*', '*', '+'};
            g2.setFont(cachedGlyphFont);
            for (int r = 0; r < rayDx.length; r++) {
                for (int step = 1; step <= 3; step++) {
                    double frac = (step / 3.0) * (0.45 + 0.55 * t);
                    int col = centerCol + (int) Math.round(rayDx[r] * radiusCols * 0.55 * frac);
                    int row = mouthRow + (int) Math.round(rayDy[r] * radiusRows * 0.65 * frac);
                    if (col < 0 || col >= cachedCols || row < 0 || row >= cachedRows) {
                        continue;
                    }
                    if (ws.clipZ >= depthBuf[col] + 0.04) {
                        continue;
                    }
                    Color colPaint = (step == 1) ? brightColor : coreColor;
                    g2.setColor(colPaint);
                    char[] ch = { glyphs[r] };
                    g2.drawChars(ch, 0, 1, originX + col * cachedCellW, originY + row * cachedCellH + cachedAscent);
                }
            }
        } finally {
            g2.setComposite(prevComp);
        }
    }

    private void addScenerySprite(int wx, int wy, AsciiArt.Sprite art, String variant,
                                 double camX, double camY, double camDx, double camDy,
                                 double projCols, double timeSeconds) {
        double dx = wx + 0.5 - camX;
        double dy = wy + 0.5 - camY;
        double z = dx * camDx + dy * camDy;
        if (z <= 0.18 || z > 10.5) {
            return;
        }
        double side = dx * (-camDy) + dy * camDx;
        double screenCol = cachedCols * 0.5 + (side / z) * projCols;
        if (screenCol < -cachedCols * 0.6 || screenCol > cachedCols * 1.6) {
            return;
        }

        WorldSprite ws = new WorldSprite();
        ws.sprite = art;
        ws.variant = variant;
        ws.clipZ = z;
        ws.drawZ = z;
        ws.screenCol = screenCol;
        ws.heightFraction = switch (variant) {
            case "merchant" -> 0.66;
            case "fusion" -> 0.58;
            default -> 0.88;
        };
        ws.liftFraction = 0.0;
        ws.opacity = 1.0;
        ws.shimmer = 0.35 + 0.35 * Math.sin(timeSeconds * 1.8);
        visibleSprites.add(ws);
    }

    /** Preserve each ASCII glyph once while continuously projecting the same physical pose. */
    private void renderContinuousEnemySprite(Graphics2D g2, Rectangle viewport,
                                              int originX, int originY, WorldSprite ws,
                                              double horizonRow, double zoomRows) {
        AsciiArt.Sprite art = ws.sprite;
        double collapse = 0.42 + 0.58 * ws.opacity;
        double pixelHeight = zoomRows * cachedCellH * ws.heightFraction * collapse / ws.drawZ;
        double pixelWidth = pixelHeight * art.width * cachedCellW / (art.height * cachedCellH * collapse);
        double foot = originY + cachedCellH * (horizonRow + zoomRows * (EYE_HEIGHT - ws.liftFraction) / ws.drawZ);
        double left = originX + ws.screenCol * cachedCellW - pixelWidth / 2.0;
        double top = foot - pixelHeight;
        if (pixelWidth < 1 || pixelHeight < 1) return;

        int first = Math.max(0, (int) Math.floor((left - originX) / cachedCellW));
        int last = Math.min(cachedCols - 1, (int) Math.ceil((left + pixelWidth - originX) / cachedCellW));
        if (first > last) return;
        Path2D.Double visible = new Path2D.Double();
        int start = -1, min = cachedCols, max = -1, count = 0;
        for (int col = first; col <= last + 1; col++) {
            boolean open = col <= last && ws.clipZ < depthBuf[col] + 0.04;
            if (open) {
                count++;
                min = Math.min(min, col);
                max = Math.max(max, col);
                if (start < 0) start = col;
            } else if (start >= 0) {
                visible.append(new Rectangle(originX + start * cachedCellW, viewport.y,
                        (col - start) * cachedCellW, viewport.height), false);
                start = -1;
            }
        }
        if (count == 0) return;

        Graphics2D sprite = (Graphics2D) g2.create();
        try {
            sprite.clip(visible);
            sprite.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,
                    (float) Math.max(0, Math.min(1, ws.opacity))));
            BufferedImage glyphs = enemyGlyphImage(ws);
            AffineTransform placement = AffineTransform.getTranslateInstance(left, top);
            placement.scale(pixelWidth / glyphs.getWidth(), pixelHeight / glyphs.getHeight());
            sprite.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            sprite.drawImage(glyphs, placement, null);
        } finally {
            sprite.dispose();
        }
        if (ws.sprite != RoleAsciiArt.WARDEN && ws.sprite != RoleAsciiArt.DRAGON
                && ws.clipZ <= 7.8 && count >= Math.max(3, (last - first + 1) / 5)) {
            int center = originX + (min + max + 1) * cachedCellW / 2;
            enemyLabels.add(new EnemyLabel(ws.label, ws.hp, ws.maxHp, center, (int) Math.round(top),
                    ws.opacity, ws.drawZ, ws.windingUp, ws.guard, ws.elite, ws.dormant));
        }
    }

    /** Rasterize native glyphs once; fractional camera motion must not re-hint their strokes. */
    private BufferedImage enemyGlyphImage(WorldSprite ws) {
        AsciiArt.Sprite art = ws.sprite;
        Font font = cachedEnemyGlyphFont;
        int fog = (int) Math.round(ws.drawZ * 8), flash = (int) Math.round(ws.hitFlash * 16);
        EnemyGlyphKey key = new EnemyGlyphKey(art, ws.variant, font, cachedCellW, cachedCellH, cachedAscent, fog, flash, ws.shimmer);
        BufferedImage cached = enemyGlyphCache.get(key);
        if (cached != null) return cached;
        BufferedImage texture = new BufferedImage(art.width * cachedCellW, art.height * cachedCellH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D sprite = texture.createGraphics();
        try {
            sprite.setFont(font);
            sprite.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            double distance = fog / 8.0;
            for (int row = 0; row < art.height; row++) {
                String glyphs = art.glyphs[row], masks = art.masks[row];
                int col = 0;
                while (col < art.width) {
                    char mask = masks.charAt(col);
                    int end = col + 1;
                    while (end < art.width && masks.charAt(end) == mask) end++;
                    if (mask != ' ') {
                        sprite.setColor(cachedColor(ScenePalette.enemySurface(mask, ws.variant, distance)));
                        sprite.fillRect(col * cachedCellW, row * cachedCellH,
                                (end - col) * cachedCellW, cachedCellH);
                        if (mask != 'K') {
                            sprite.setColor(cachedColor(ScenePalette.enemyColor(mask, ws.variant, distance,
                                    flash / 16.0, ws.shimmer)));
                            sprite.drawString(glyphs.substring(col, end), col * cachedCellW,
                                    row * cachedCellH + cachedAscent);
                        }
                    }
                    col = end;
                }
            }
        } finally {
            sprite.dispose();
        }
        enemyGlyphCache.put(key, texture);
        return texture;
    }

    private void renderWorldSprite(Graphics2D g2, int originX, int originY, WorldSprite ws,
                                   double horizonRow, double zoomRows) {
        AsciiArt.Sprite sp = ws.sprite;
        double collapseScale = ws.isEnemy ? (0.42 + 0.58 * ws.opacity) : 1.0;
        int rawH = Math.max(3, (int) Math.round((zoomRows / ws.drawZ) * ws.heightFraction * collapseScale));

        // Snap near-native sizes to exact 1:1 to eliminate doubled eyes/outlines on ASCII art
        int targetH = rawH;
        if (ws.snapNearNative && ws.opacity > 0.95) {
            if (Math.abs(rawH - sp.height) <= 5) {
                targetH = sp.height;
            } else if (ws.isEnemy && rawH > sp.height) {
                targetH = Math.min(rawH, sp.height + 4);
            }
        }
        int targetW = (targetH == sp.height && collapseScale > 0.99)
                ? sp.width
                : Math.max(4, (int) Math.round(targetH * ((double) sp.width / sp.height) * (1.0 / collapseScale)));

        double footRow = horizonRow + (zoomRows * EYE_HEIGHT) / ws.drawZ - (zoomRows / ws.drawZ) * ws.liftFraction;
        int left = (int) Math.round(ws.screenCol - targetW * 0.5);
        int top = (int) Math.round(footRow - targetH);

        int cols = cachedCols;
        int rows = cachedRows;
        int cellW = cachedCellW;
        int cellH = cachedCellH;
        int ascent = cachedAscent;

        int minVisCol = cols;
        int maxVisCol = -1;
        int visibleColCount = 0;

        int cStart = Math.max(0, left);
        int cEnd = Math.min(cols - 1, left + targetW - 1);
        if (cStart > cEnd) {
            return;
        }

        for (int cc = cStart; cc <= cEnd; cc++) {
            if (ws.clipZ < depthBuf[cc] + 0.04) {
                visibleColCount++;
                if (cc < minVisCol) minVisCol = cc;
                if (cc > maxVisCol) maxVisCol = cc;
            }
        }
        if (visibleColCount == 0) {
            return;
        }

        for (int j = 0; j < targetH; j++) {
            int rr = top + j;
            if (rr < 0 || rr >= rows) {
                continue;
            }
            int srcRow = Math.min(sp.height - 1, (int) ((long) j * sp.height / targetH));
            String gRow = sp.glyphs[srcRow];
            String mRow = sp.masks[srcRow];

            int bgSpanStart = -1;
            int runCount = 0;

            for (int cc = cStart; cc <= cEnd; cc++) {
                boolean unoccluded = ws.clipZ < depthBuf[cc] + 0.04;
                char mask = ' ';
                char ch = ' ';
                if (unoccluded) {
                    int i = cc - left;
                    int srcCol = Math.min(sp.width - 1, (int) ((long) i * sp.width / targetW));
                    mask = mRow.charAt(srcCol);
                    ch = gRow.charAt(srcCol);

                    if (ws.opacity < 0.72 && mask != ' ') {
                        int dHash = Math.floorMod(mixHash(srcCol, srcRow, 53), 100);
                        if (dHash > (int) (ws.opacity * 120.0)) {
                            mask = ' ';
                            ch = ' ';
                        }
                    }
                }

                if (mask != ' ') {
                    if (bgSpanStart < 0) {
                        bgSpanStart = cc;
                    }
                } else if (bgSpanStart >= 0) {
                    g2.setColor(ScenePalette.BG_COLOR);
                    g2.fillRect(originX + bgSpanStart * cellW, originY + rr * cellH,
                            (cc - bgSpanStart) * cellW, cellH);
                    bgSpanStart = -1;
                }

                if (mask != ' ' && mask != 'K' && ch != ' ') {
                    spriteRowChars[cc] = ch;
                    spriteRowColors[cc] = ScenePalette.spriteColor(
                            mask, ws.variant, ws.drawZ, ws.hitFlash, ws.opacity, ws.shimmer);
                    runCount++;
                } else {
                    spriteRowChars[cc] = ' ';
                    spriteRowColors[cc] = ScenePalette.BG_RGB;
                }
            }

            if (bgSpanStart >= 0) {
                g2.setColor(ScenePalette.BG_COLOR);
                g2.fillRect(originX + bgSpanStart * cellW, originY + rr * cellH,
                        (cEnd + 1 - bgSpanStart) * cellW, cellH);
            }

            if (runCount > 0) {
                int baselineY = originY + rr * cellH + ascent;
                flushColorRunsRange(g2, spriteRowChars, spriteRowColors, cStart, cEnd + 1, originX, baselineY, cellW);
            }
        }

        if (ws.isEnemy && ws.clipZ <= 7.8 && visibleColCount >= Math.max(3, targetW / 5)) {
            int centerPx = originX + ((minVisCol + maxVisCol) * cellW) / 2;
            int topPx = originY + top * cellH;
            enemyLabels.add(new EnemyLabel(ws.label, ws.hp, ws.maxHp, centerPx, topPx,
                    ws.opacity, ws.drawZ, ws.windingUp, ws.guard, ws.elite, ws.dormant));
        }
    }

    /**
     * Renders the equipped lower-right sword (with native-crisp multi-frame swing arc) OR
     * an unarmed punch strike only while swinging empty-handed.
     */
    private void drawForegroundAction(Graphics2D g2, Rectangle viewport, int originX, int originY,
                                      Player player, Presentation p, double horizonRow) {
        boolean hasWeapon = player.getEquippedWeapon() != null;
        double swing = p.swordSwing;

        if (!hasWeapon) {
            if (swing < 0.0 || swing > 1.0) {
                return;
            }
            drawUnarmedStrike(g2, originX, originY, swing);
            return;
        }

        String id=player.getEquippedWeapon().getArtId();
        if (id.equals("equip_iron_sword")) {
            drawEquippedSword(g2, originX, originY, swing, p.walkBob, p.timeSeconds);
        } else if (player.getEquippedWeapon() instanceof dungeon.item.Firearm gun) {
            FirearmView.paint(g2, viewport, p, gun);
        } else if (player.getEquippedWeapon() instanceof dungeon.item.ArcheryWeapon bow) {
            boolean crossbow = bow.requiresReload();
            boolean releasing = p.projectile != null && p.projectile.family() == bow.ammoFamily();
            boolean nocked = !crossbow && !releasing
                    && player.ammoCount(bow.ammoFamily(), player.selectedAmmunition(bow.ammoFamily())) > 0;
            var sprite = nocked ? ItemArtCatalog.NOCKED_BOW : ItemArtCatalog.get(id);
            drawAimedWeapon(g2, originX, originY, p, horizonRow, id, sprite, crossbow ? 5.5 : 6.5);
        } else {
            // The same item silhouette follows the whole attack, never swapping to sword frames.
            double x = 0.81 + Math.sin(p.walkBob * Math.PI * 2) * 0.014;
            double bottom = 1.02 + Math.sin(p.timeSeconds * 2) * 0.008;
            double angle=0;
            if(swing>=0 && swing<=1) {
                if(swing<0.22) { double t=swing/0.22; x+=0.04*t; bottom-=0.13*t; angle=0.16*t; }
                else if(swing<0.66) { double t=(swing-0.22)/0.44; x=0.85-0.29*t; bottom=0.89+0.12*t; angle=0.16-0.8*t; }
                else { double t=(swing-0.66)/0.34; x=0.56+0.25*t; bottom=1.01+0.01*t; angle=-0.64*(1-t); }
            }
            Graphics2D weapon=(Graphics2D)g2.create();
            try {
                weapon.rotate(angle,originX+x*cachedCols*cachedCellW,originY+bottom*cachedRows*cachedCellH);
                renderForegroundSprite(weapon,originX,originY,ItemArtCatalog.get(id),ItemArtCatalog.variant(id),x,bottom,0.35);
            } finally { weapon.dispose(); }
        }
    }

    private void drawAimedWeapon(Graphics2D g2, int originX, int originY, Presentation p, double horizonRow,
                                 String id, AsciiArt.Sprite sprite, double sightRow) {
        double swing = p.swordSwing;
        double strike = swing >= 0 && swing <= 1 ? Math.sin(swing * Math.PI) : 0;
        double x = 0.775 + Math.sin(p.walkBob * Math.PI * 2) * 0.009 - 0.07 * strike;
        double bottom = 0.90 + Math.sin(p.timeSeconds * 2) * 0.004 - 0.07 * strike;
        int rows = foregroundRows(sprite);
        int cols = foregroundCols(sprite, rows);
        double pivotX = originX + (Math.round(cachedCols * x - cols * 0.5) + cols * 0.5) * cachedCellW;
        double pivotY = originY + (Math.round(cachedRows * bottom) - rows + sightRow * rows / sprite.height) * cachedCellH;
        double aimX = originX + cachedCols * cachedCellW * 0.5;
        double aimY = originY + horizonRow * cachedCellH;
        // Sprites point left along their sight line. Rotate that line toward the view's vanishing point.
        double angle = Math.atan2(pivotY - aimY, pivotX - aimX);

        Graphics2D weapon = (Graphics2D) g2.create();
        try {
            weapon.rotate(angle, pivotX, pivotY);
            renderForegroundSprite(weapon, originX, originY, sprite, ItemArtCatalog.variant(id), x, bottom, 0.35);
        } finally {
            weapon.dispose();
        }
    }

    private void drawEquippedSword(Graphics2D g2, int originX, int originY,
                                   double swing, double walkBob, double timeSeconds) {
        AsciiArt.Sprite sp;
        double anchorColFrac;
        double anchorBottomFrac;
        double shimmer = 0.25 + 0.25 * Math.sin(timeSeconds * 2.2);

        if (swing < 0.0 || swing > 1.0) {
            sp = AsciiArt.SWORD_IDLE;
            double walkSwayX = Math.sin(walkBob * Math.PI * 2.0) * 0.014;
            double walkDipY = Math.sin(walkBob * Math.PI) * 0.032;
            double breathY = Math.sin(timeSeconds * 2.0) * 0.008;
            anchorColFrac = 0.81 + walkSwayX;
            anchorBottomFrac = 1.02 + walkDipY + breathY;
        } else if (swing < 0.22) {
            double t = swing / 0.22;
            sp = AsciiArt.SWORD_WINDUP;
            anchorColFrac = 0.82 + 0.05 * t;
            anchorBottomFrac = 0.96 - 0.14 * t;
            shimmer = 0.55;
        } else if (swing < 0.54) {
            double t = (swing - 0.22) / 0.32;
            sp = AsciiArt.SWORD_SLASH_MID;
            anchorColFrac = 0.66 - 0.16 * t;
            anchorBottomFrac = 0.88 + 0.06 * t;
            shimmer = 1.0;
        } else if (swing < 0.78) {
            double t = (swing - 0.54) / 0.24;
            sp = AsciiArt.SWORD_SLASH_END;
            anchorColFrac = 0.45 - 0.06 * t;
            anchorBottomFrac = 0.94 + 0.05 * t;
            shimmer = 0.85 * (1.0 - t);
        } else {
            double t = (swing - 0.78) / 0.22;
            sp = AsciiArt.SWORD_IDLE;
            anchorColFrac = 0.61 + 0.20 * t;
            anchorBottomFrac = 1.15 - 0.13 * t;
            shimmer = 0.3;
        }

        renderForegroundSprite(g2, originX, originY, sp, "weapon_fg", anchorColFrac, anchorBottomFrac, shimmer);
    }

    private void drawUnarmedStrike(Graphics2D g2, int originX, int originY, double swing) {
        AsciiArt.Sprite sp;
        double anchorColFrac;
        double anchorBottomFrac;
        double shimmer;

        if (swing < 0.24) {
            double t = swing / 0.24;
            sp = AsciiArt.UNARMED_WINDUP;
            anchorColFrac = 0.76 - 0.08 * t;
            anchorBottomFrac = 1.04 - 0.12 * t;
            shimmer = 0.3;
        } else if (swing < 0.64) {
            double t = (swing - 0.24) / 0.40;
            sp = AsciiArt.UNARMED_STRIKE;
            anchorColFrac = 0.66 - 0.05 * Math.sin(t * Math.PI);
            anchorBottomFrac = 0.96 - 0.04 * Math.sin(t * Math.PI);
            shimmer = 1.0;
        } else {
            double t = (swing - 0.64) / 0.36;
            sp = AsciiArt.UNARMED_WINDUP;
            anchorColFrac = 0.64 + 0.16 * t;
            anchorBottomFrac = 0.94 + 0.18 * t;
            shimmer = 0.2;
        }

        renderForegroundSprite(g2, originX, originY, sp, "unarmed_fg", anchorColFrac, anchorBottomFrac, shimmer);
    }

    private int foregroundRows(AsciiArt.Sprite sprite) {
        return Math.min(sprite.height, Math.max(10, (int) Math.round(cachedRows * 0.56)));
    }

    private static int foregroundCols(AsciiArt.Sprite sprite, int rows) {
        return rows == sprite.height ? sprite.width
                : Math.max(10, (int) Math.round(rows * ((double) sprite.width / sprite.height)));
    }

    /**
     * Renders foreground sword/unarmed ASCII art at exact 1:1 native glyph fidelity
     * on standard/large viewports (and clean downscale on very compact viewports)
     * so crossguards, slash trails, and fist outlines never double or smear.
     */
    private void renderForegroundSprite(Graphics2D g2, int originX, int originY,
                                        AsciiArt.Sprite sp, String variant,
                                        double anchorColFrac, double anchorBottomFrac, double shimmer) {
        int cols = cachedCols;
        int rows = cachedRows;
        int cellW = cachedCellW;
        int cellH = cachedCellH;
        int ascent = cachedAscent;

        int targetH = foregroundRows(sp);
        int targetW = foregroundCols(sp, targetH);

        int left = (int) Math.round(cols * anchorColFrac - targetW * 0.5);
        int top = (int) Math.round(rows * anchorBottomFrac - targetH);

        int cStart = Math.max(0, left);
        int cEnd = Math.min(cols - 1, left + targetW - 1);
        if (cStart > cEnd) {
            return;
        }

        for (int j = 0; j < targetH; j++) {
            int rr = top + j;
            if (rr < 0 || rr >= rows) {
                continue;
            }
            int srcRow = (targetH == sp.height) ? j : Math.min(sp.height - 1, (int) ((long) j * sp.height / targetH));
            String gRow = sp.glyphs[srcRow];
            String mRow = sp.masks[srcRow];

            int bgSpanStart = -1;
            int runCount = 0;

            for (int cc = cStart; cc <= cEnd; cc++) {
                int i = cc - left;
                int srcCol = (targetW == sp.width) ? i : Math.min(sp.width - 1, (int) ((long) i * sp.width / targetW));
                char mask = mRow.charAt(srcCol);
                char ch = gRow.charAt(srcCol);

                if (mask != ' ') {
                    if (bgSpanStart < 0) {
                        bgSpanStart = cc;
                    }
                } else if (bgSpanStart >= 0) {
                    g2.setColor(ScenePalette.BG_COLOR);
                    g2.fillRect(originX + bgSpanStart * cellW, originY + rr * cellH,
                            (cc - bgSpanStart) * cellW, cellH);
                    bgSpanStart = -1;
                }

                if (mask != ' ' && mask != 'K' && ch != ' ') {
                    spriteRowChars[cc] = ch;
                    spriteRowColors[cc] = ScenePalette.spriteColor(mask, variant, 0.0, 0.0, 1.0, shimmer);
                    runCount++;
                } else {
                    spriteRowChars[cc] = ' ';
                    spriteRowColors[cc] = ScenePalette.BG_RGB;
                }
            }

            if (bgSpanStart >= 0) {
                g2.setColor(ScenePalette.BG_COLOR);
                g2.fillRect(originX + bgSpanStart * cellW, originY + rr * cellH,
                        (cEnd + 1 - bgSpanStart) * cellW, cellH);
            }

            if (runCount > 0) {
                int baselineY = originY + rr * cellH + ascent;
                flushColorRunsRange(g2, spriteRowChars, spriteRowColors, cStart, cEnd + 1, originX, baselineY, cellW);
            }
        }
    }

    private void drawEnemyLabels(Graphics2D g2, Rectangle viewport) {
        if (enemyLabels.isEmpty()) {
            return;
        }
        g2.setFont(cachedLabelFont);
        FontMetrics fm = g2.getFontMetrics();
        Composite prevComp = g2.getComposite();
        enemyLabels.sort(Comparator.comparing((EnemyLabel label) -> !label.windingUp)
                .thenComparingDouble(label -> label.depth));
        enemyLabelBounds.clear();

        for (int i = 0; i < enemyLabels.size(); i++) {
            EnemyLabel el = enemyLabels.get(i);
            if (el.opacity <= 0.04) {
                continue;
            }
            float alpha = (float) Math.max(0.0, Math.min(1.0, el.opacity));
            if (alpha < 0.99f) {
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            } else {
                g2.setComposite(prevComp);
            }

            String baseName = el.name == null ? "Enemy" : el.name;
            String nameStr = el.dormant ? (baseName + " [ELITE - ATTACK TO ENGAGE]")
                    : (el.elite ? (baseName + " [ELITE]")
                            : (el.guard && !baseName.contains("Guard") ? (baseName + " [Guard]") : baseName));
            String hpStr = Math.max(0, el.hp) + "/" + Math.max(1, el.maxHp);
            int nameW = UiTheme.textWidth(fm, nameStr);
            int hpW = UiTheme.textWidth(fm, hpStr);
            int padX = 10;
            int gap = 12;
            int barW = Math.max(118, nameW + gap + hpW);
            int boxW = barW + padX * 2;
            int barH = 7;
            int boxH = fm.getAscent() + fm.getDescent() + barH + 12;

            String tag = null;
            if (el.windingUp && !baseName.equals("Gate Warden")) {
                tag = baseName.contains("Mage") ? "! MARKED TILE - MOVE TO DODGE"
                        : baseName.contains("Archer") ? "! BOW DRAWN" : "! WINDING UP";
            }
            int tagW = tag == null ? 0 : UiTheme.textWidth(fm, tag) + 18;
            int tagH = tag == null ? 0 : fm.getAscent() + fm.getDescent() + 10;
            int labelW = Math.max(boxW, tagW);
            int center = Math.clamp(el.centerPx, viewport.x + labelW / 2 + 12,
                    Math.max(viewport.x + labelW / 2 + 12, viewport.x + viewport.width - (labelW + 1) / 2 - 12));
            int bx = center - boxW / 2;
            int minY = viewport.y + 8 + tagH;
            int by = Math.max(minY, Math.min(viewport.y + viewport.height - boxH - 12, el.topPx - boxH - 10));
            Rectangle bounds = new Rectangle(center - labelW / 2 - 3, by - tagH - 3, labelW + 6, boxH + tagH + 6);
            if (overlapsEnemyLabel(bounds)) {
                // Give a crowded plate one tier above its normal position.
                int rise = boxH + tagH + 7;
                by -= rise;
                bounds.translate(0, -rise);
                if (by < minY || overlapsEnemyLabel(bounds)) continue;
            }
            enemyLabelBounds.add(bounds);

            Object prevTextAa = g2.getRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING);
            Object prevAa = g2.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
            UiTheme.enablePixelRendering(g2);

            if (tag != null) {
                int tx = center - tagW / 2;
                int ty = by - tagH;
                g2.setColor(ScenePalette.WINDUP_BADGE_BG);
                g2.fillRect(tx, ty, tagW, tagH - 4);
                g2.setColor(ScenePalette.WINDUP_BORDER);
                g2.drawRect(tx, ty, tagW - 1, tagH - 5);
                g2.setColor(ScenePalette.WINDUP_TEXT);
                UiTheme.drawText(g2, tag, tx + 9, ty + 3 + fm.getAscent());
            }

            g2.setColor(ScenePalette.LABEL_BG);
            g2.fillRect(bx, by, boxW, boxH);
            g2.setColor(el.windingUp ? ScenePalette.WINDUP_BORDER
                    : (el.elite ? ScenePalette.ELITE_BORDER : ScenePalette.HP_BORDER));
            g2.drawRect(bx, by, boxW - 1, boxH - 1);

            int textY = by + 5 + fm.getAscent();
            g2.setColor(el.elite ? ScenePalette.ELITE_TEXT
                    : (el.guard ? ScenePalette.GUARD_TEXT : ScenePalette.LABEL_TEXT));
            UiTheme.drawText(g2, nameStr, bx + padX, textY);
            g2.setColor(ScenePalette.LABEL_SUBTEXT);
            UiTheme.drawText(g2, hpStr, bx + boxW - padX - hpW, textY);

            int barX = bx + padX;
            int barY = textY + 5;
            g2.setColor(ScenePalette.HP_TRACK);
            g2.fillRect(barX, barY, barW, barH);

            double ratio = el.maxHp > 0 ? Math.max(0.0, Math.min(1.0, (double) el.hp / el.maxHp)) : 0.0;
            int fillW = (int) Math.round(barW * ratio);
            if (fillW > 0) {
                g2.setColor(ScenePalette.HP_RED);
                g2.fillRect(barX, barY, fillW, barH);
            }

            if (prevTextAa != null) {
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, prevTextAa);
            }
            if (prevAa != null) {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, prevAa);
            }
        }
        g2.setComposite(prevComp);
    }

    private boolean overlapsEnemyLabel(Rectangle bounds) {
        for (Rectangle placed : enemyLabelBounds) {
            if (placed.intersects(bounds)) return true;
        }
        return false;
    }

    private void drawProjectile(Graphics2D g, Presentation p, int originX, int originY,
                                double camX, double camY, double camDx, double camDy,
                                double horizonRow, double zoomRows) {
        var shot = p.projectile;
        Color color = switch (shot.effect()) {
            case STANDARD -> new Color(255, 222, 154);
            case PIERCING -> new Color(187, 229, 255);
            case SCATTER -> new Color(254, 241, 194);
            case FIRE -> new Color(255, 132, 58);
            case POISON -> new Color(142, 255, 128);
        };
        g.setColor(color);
        double head = Math.min(1, 0.16 + 1.52 * p.projectileProgress);
        double tail = Math.max(0.1, head - 0.48);
        double colsPerSide = (cachedCols * 0.5) / FOV_HALF;
        for (var lane : shot.lanes()) {
            for (int i = 0; i <= 12; i++) {
                double progress = tail + (head - tail) * i / 12;
                double dx = shot.fromX() + 0.5 + (lane.x() - shot.fromX()) * progress - camX;
                double dy = shot.fromY() + 0.5 + (lane.y() - shot.fromY()) * progress - camY;
                double depth = dx * camDx + dy * camDy;
                if (depth < 0.32) continue;
                double col = cachedCols * 0.5 + (-dx * camDy + dy * camDx) * colsPerSide / depth;
                int clippedCol = (int) Math.floor(col);
                if (clippedCol < 0 || clippedCol >= cachedCols || depth > depthBuf[clippedCol]) continue;
                double row = horizonRow + zoomRows * (EYE_HEIGHT - 0.55) / depth;
                g.drawString(i == 12 ? "*" : ".", originX + (int) (col * cachedCellW),
                        originY + (int) (row * cachedCellH));
            }
        }
    }

    private void drawDragonBreath(Graphics2D g2, Presentation.DragonBreathVisual breath,
                                  int originX, int originY, double camX, double camY,
                                  double camDx, double camDy, double horizonRow, double zoomRows) {
        double head = breath.progress * 1.45;
        double breathDx = breath.targetX - breath.originX;
        double breathDy = breath.targetY - breath.originY;
        double length = Math.max(1.0, Math.hypot(breathDx, breathDy));
        double projCols = (cachedCols * 0.5) / FOV_HALF;
        g2.setFont(cachedGlyphFont);
        for (int i = 22; i >= 0; i--) {
            double along = head - 0.46 * i / 22.0;
            if (along < 0.0 || along > 1.0) continue;

            double spread = Math.sin(i * 2.3 + head * 14.0) * (0.06 + 0.34 * along);
            double wx = breath.originX + 0.5 + breathDx * along - breathDy * spread / length;
            double wy = breath.originY + 0.5 + breathDy * along + breathDx * spread / length;
            double height = 0.62 - 0.56 * along + Math.abs(spread) * 0.48;
            double dx = wx - camX;
            double dy = wy - camY;
            double depth = dx * camDx + dy * camDy;
            if (depth <= 0.22) continue;

            double side = -dx * camDy + dy * camDx;
            double col = cachedCols * 0.5 + side * projCols / depth;
            int clippedCol = (int) Math.floor(col);
            if (clippedCol < 0 || clippedCol >= cachedCols || depth > depthBuf[clippedCol]) continue;

            double row = horizonRow + zoomRows * (EYE_HEIGHT - height) / depth;
            int rgb = i < 6 ? ScenePalette.TORCH_CORE
                    : i < 15 ? ScenePalette.TORCH_MID : ScenePalette.TORCH_OUTER;
            g2.setColor(cachedColor(rgb));
            g2.drawString(i % 3 == 0 ? "*" : "~", originX + (int) (col * cachedCellW),
                    originY + (int) (row * cachedCellH) + cachedAscent / 2);
        }
    }

    private void drawFloatingText(Graphics2D g2, Rectangle viewport, int originX, int originY,
                                  Presentation p, double camX, double camY, double camDx, double camDy,
                                  double horizonRow, double zoomRows) {
        if (p.floatingText == null || p.floatingText.isEmpty()) {
            return;
        }
        double age = Math.max(0.0, p.floatingAge);
        if (age >= 1.25) {
            return;
        }

        float alpha = age <= 0.45 ? 1.0f : (float) Math.max(0.0, 1.0 - (age - 0.45) / 0.80);
        if (alpha <= 0.02f) {
            return;
        }

        int anchorX = viewport.x + viewport.width / 2;
        int anchorY = viewport.y + (int) (viewport.height * 0.34);

        if (p.floatingWorldX >= 0 && p.floatingWorldY >= 0) {
            double dx = p.floatingWorldX + 0.5 - camX;
            double dy = p.floatingWorldY + 0.5 - camY;
            double z = dx * camDx + dy * camDy;
            if (z > 0.25 && z < 10.0) {
                double side = dx * (-camDy) + dy * camDx;
                double projCols = (cachedCols * 0.5) / FOV_HALF;
                double sCol = cachedCols * 0.5 + (side / z) * projCols;
                double footRow = horizonRow + (zoomRows * EYE_HEIGHT) / Math.max(0.84, z);
                double targetRow = footRow - (zoomRows / Math.max(0.84, z)) * 0.52;
                // Offset slightly to upper-right of target center so damage numbers stand clear
                anchorX = originX + (int) Math.round((sCol + 14.0) * cachedCellW);
                anchorY = originY + (int) Math.round(targetRow * cachedCellH);
            }
        }

        int risePx = (int) Math.round(age * 54.0);
        g2.setFont(cachedFloatFont);
        FontMetrics fm = g2.getFontMetrics();
        int textW = UiTheme.textWidth(fm, p.floatingText);
        int drawX = Math.max(viewport.x + 16, Math.min(viewport.x + viewport.width - textW - 16, anchorX - textW / 2));
        int drawY = Math.max(viewport.y + 28, Math.min(viewport.y + viewport.height - 24, anchorY - risePx));

        Composite prevComp = g2.getComposite();
        Object prevTextAa = g2.getRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING);
        Object prevAa = g2.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        UiTheme.enablePixelRendering(g2);
        try {
            // Crisp dark backing outline for instant legibility
            g2.setColor(Color.BLACK);
            UiTheme.drawText(g2, p.floatingText, drawX - 2, drawY);
            UiTheme.drawText(g2, p.floatingText, drawX + 2, drawY);
            UiTheme.drawText(g2, p.floatingText, drawX, drawY - 2);
            UiTheme.drawText(g2, p.floatingText, drawX, drawY + 2);
            UiTheme.drawText(g2, p.floatingText, drawX - 1, drawY - 1);
            UiTheme.drawText(g2, p.floatingText, drawX + 1, drawY + 1);

            Color fg = p.floatingColor != null ? p.floatingColor : ScenePalette.HP_RED;
            g2.setColor(fg);
            UiTheme.drawText(g2, p.floatingText, drawX, drawY);
        } finally {
            g2.setComposite(prevComp);
            if (prevTextAa != null) {
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, prevTextAa);
            }
            if (prevAa != null) {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, prevAa);
            }
        }
    }

    private void drawHurtVignette(Graphics2D g2, Rectangle viewport, double intensity) {
        int vx = viewport.x;
        int vy = viewport.y;
        int vw = viewport.width;
        int vh = viewport.height;

        int edgeAlpha = (int) Math.round(98.0 * Math.pow(intensity, 0.85));
        if (edgeAlpha <= 2) {
            return;
        }
        Color edge = new Color(
                ScenePalette.HURT_VIGNETTE.getRed(),
                ScenePalette.HURT_VIGNETTE.getGreen(),
                ScenePalette.HURT_VIGNETTE.getBlue(),
                Math.min(110, edgeAlpha));
        Color clear = new Color(
                ScenePalette.HURT_VIGNETTE.getRed(),
                ScenePalette.HURT_VIGNETTE.getGreen(),
                ScenePalette.HURT_VIGNETTE.getBlue(),
                0);

        int bandX = Math.max(24, (int) (vw * 0.13));
        int bandY = Math.max(24, (int) (vh * 0.14));

        g2.setPaint(new GradientPaint(vx, vy, edge, vx + bandX, vy, clear));
        g2.fillRect(vx, vy, bandX, vh);
        g2.setPaint(new GradientPaint(vx + vw, vy, edge, vx + vw - bandX, vy, clear));
        g2.fillRect(vx + vw - bandX, vy, bandX, vh);
        g2.setPaint(new GradientPaint(vx, vy, edge, vx, vy + bandY, clear));
        g2.fillRect(vx, vy, vw, bandY);
        g2.setPaint(new GradientPaint(vx, vy + vh, edge, vx, vy + vh - bandY, clear));
        g2.fillRect(vx, vy + vh - bandY, vw, bandY);
    }

    private void drawSingleGlyph(Graphics2D g2, int originX, int originY, int col, int row, char ch, int rgb) {
        int px = originX + col * cachedCellW;
        int py = originY + row * cachedCellH;
        g2.setColor(ScenePalette.BG_COLOR);
        g2.fillRect(px, py, cachedCellW, cachedCellH);
        g2.setColor(cachedColor(rgb));
        char[] single = { ch };
        g2.drawChars(single, 0, 1, px, py + cachedAscent);
    }

    private void flushColorRuns(Graphics2D g2, char[] chars, int[] colors, int len,
                                int originX, int baselineY, int cellW) {
        flushColorRunsRange(g2, chars, colors, 0, len, originX, baselineY, cellW);
    }

    private void flushColorRunsRange(Graphics2D g2, char[] chars, int[] colors, int start, int end,
                                     int originX, int baselineY, int cellW) {
        int i = start;
        while (i < end) {
            if (chars[i] == ' ') {
                i++;
                continue;
            }
            int runStart = i;
            int runColor = colors[i];
            i++;
            while (i < end && (chars[i] == ' ' || colors[i] == runColor)) {
                if (chars[i] == ' ') {
                    if (i + 1 < end && chars[i + 1] != ' ' && colors[i + 1] == runColor) {
                        i++;
                        continue;
                    }
                    break;
                }
                i++;
            }
            g2.setColor(cachedColor(runColor));
            g2.drawChars(chars, runStart, i - runStart, originX + runStart * cellW, baselineY);
        }
    }

    private Color cachedColor(int rgb) {
        Color col = colorCache.get(rgb);
        if (col == null) {
            col = new Color(rgb);
            if (colorCache.size() < 4096) {
                colorCache.put(rgb, col);
            }
        }
        return col;
    }

    private static boolean hasWallSconce(int mx, int my, int side) {
        return Math.floorMod(mx * 7 + my * 11 + side * 5, 6) == 2 && ((mx + my) & 1) == 0;
    }

    private static int computeDoorMask(DungeonMap map) {
        List<Door> doors = map.getDoors();
        int mask = 0;
        for (int i = 0; i < doors.size() && i < 30; i++) {
            if (doors.get(i).isOpen()) {
                mask |= (1 << i);
            }
        }
        return mask;
    }

    private static double quantizePose(double v) {
        return Math.rint(v * 2000.0) / 2000.0;
    }

    private static double frac(double x) {
        return x - Math.floor(x);
    }

    private static int mixHash(int a, int b, int c) {
        int h = a * 0x27d4eb2d ^ b * 0x165667b1 ^ c * 0x9e3779b9;
        h ^= (h >>> 15);
        h *= 0x85ebca6b;
        h ^= (h >>> 13);
        return h;
    }

    private static String resolveMonoFamily() {
        try {
            String[] names = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
            String[] preferred = { "Consolas", "Cascadia Mono", "DejaVu Sans Mono", "Lucida Console" };
            for (String pref : preferred) {
                for (String n : names) {
                    if (pref.equalsIgnoreCase(n)) {
                        return n;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return Font.MONOSPACED;
    }

    private static final class WorldSprite {
        AsciiArt.Sprite sprite;
        String variant;
        double clipZ;
        double drawZ;
        double screenCol;
        double heightFraction;
        double liftFraction;
        double opacity;
        double hitFlash;
        double shimmer;
        boolean isEnemy;
        boolean snapNearNative;
        String label;
        int hp;
        int maxHp;
        boolean windingUp;
        boolean guard;
        boolean elite;
        boolean dormant;
        ChestType burstType;
        double burstProgress;
    }

    private static final class EnemyLabel {
        final String name;
        final int hp;
        final int maxHp;
        final int centerPx;
        final int topPx;
        final double opacity;
        final double depth;
        final boolean windingUp;
        final boolean guard;
        final boolean elite;
        final boolean dormant;

        EnemyLabel(String name, int hp, int maxHp, int centerPx, int topPx, double opacity, double depth,
                   boolean windingUp, boolean guard, boolean elite, boolean dormant) {
            this.name = name;
            this.hp = hp;
            this.maxHp = maxHp;
            this.centerPx = centerPx;
            this.topPx = topPx;
            this.opacity = opacity;
            this.depth = depth;
            this.windingUp = windingUp;
            this.guard = guard;
            this.elite = elite;
            this.dormant = dormant;
        }
    }
}

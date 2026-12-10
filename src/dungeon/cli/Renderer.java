package dungeon.cli;

import dungeon.enemy.Enemy;
import dungeon.game.Game;
import dungeon.game.GameMode;
import dungeon.game.InventoryDecision;
import dungeon.game.InventoryPolicy;
import dungeon.game.Player;
import dungeon.item.Item;
import dungeon.item.ManaPotion;
import dungeon.reward.CapacityRewardDefinition;
import dungeon.reward.RewardCard;
import dungeon.reward.RewardOffer;
import dungeon.reward.RewardPreview;
import dungeon.reward.SkillRewardCard;
import dungeon.trade.FusionTable;
import dungeon.trade.Merchant;
import dungeon.world.Chest;
import dungeon.world.Direction;
import dungeon.world.Door;
import dungeon.world.DungeonMap;
import dungeon.world.RiskPrompt;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

public class Renderer {
    private static class Billboard {
        final String kind;
        final double z;
        final double screenX;

        Billboard(String kind, double z, double screenX) {
            this.kind = kind;
            this.z = z;
            this.screenX = screenX;
        }
    }

    private void renderInventoryDecision(Game game,char[][] buf,int width,int height) {
        InventoryDecision choice=game.getInventoryDecision();
        writeText(buf,1,2,choice.kind()==InventoryDecision.Kind.DISCARD?"DISCARD PERMANENTLY?":"INVENTORY FULL");
        writeText(buf,3,2,choice.item().getName()+" | "+choice.item().getSummary());
        int line=5;
        if(choice.kind()==InventoryDecision.Kind.DISCARD) {
            writeText(buf,line,2,"CONFIRM to discard; DECLINE to keep.");
        } else {
            for(InventoryPolicy.Row row:InventoryPolicy.replacementRows(game.getPlayer(),choice.item())) {
                if(line>=height-3)break;
                writeText(buf,line++,2,"REPLACE "+(row.inventoryIndex()+1)+" | "+row.item().getName());
            }
            writeText(buf,height-2,2,"DECLINE leaves the reward; replacement discards the selected item.");
        }
    }

    public String[] render(Game game, RenderSize size) {
        int sw = size.getViewportWidth();
        int sh = size.getViewportHeight();
        char[][] viewport = new char[sh][sw];
        for (int r = 0; r < sh; r++) {
            Arrays.fill(viewport[r], ' ');
        }

        if(game.getInventoryDecision()!=null) renderInventoryDecision(game,viewport,sw,sh);
        else switch (game.getMode()) {
            case RISK_CONFIRM:
                renderRiskConfirmViewport(game, viewport, sw, sh);
                break;
            case REWARD:
                renderRewardViewport(game, viewport, sw, sh);
                break;
            case FUSION:
                renderFusionViewport(game, viewport, sh);
                break;
            case TRADE:
                renderTradeViewport(game, viewport, sh);
                break;
            case INVENTORY:
                renderInventoryViewport(game, viewport, sw, sh);
                break;
            case MAP:
                renderMapViewport(game, viewport, sw, sh);
                break;
            case VICTORY:
                renderVictoryViewport(game, viewport, sw, sh);
                break;
            case GAME_OVER:
                renderGameOverViewport(game, viewport, sw, sh);
                break;
            case EXPLORE:
            default:
                renderFirstPersonViewport(game, size, viewport, sw, sh);
                break;
        }

        List<String> leftLines = buildLeftPanel(game, size);
        List<String> rightLines = buildRightPanel(game, size);
        List<String> logLines = buildLogPanel(game, size);

        String[] frame = new String[size.getRows()];
        int rowIdx = 0;

        String topBorder = "+" + repeat('-', size.getLeftWidth())
                + "+" + repeat('-', sw)
                + "+" + repeat('-', size.getRightWidth()) + "+";
        frame[rowIdx++] = topBorder;

        for (int r = 0; r < sh; r++) {
            String left = r < leftLines.size() ? leftLines.get(r) : "";
            String right = r < rightLines.size() ? rightLines.get(r) : "";
            frame[rowIdx++] = "|" + pad(left, size.getLeftWidth())
                    + "|" + new String(viewport[r])
                    + "|" + pad(right, size.getRightWidth()) + "|";
        }

        String fullBorder = "+" + repeat('-', size.getInnerWidth()) + "+";
        frame[rowIdx++] = fullBorder;

        for (int i = 0; i < size.getLogRows(); i++) {
            String line = i < logLines.size() ? logLines.get(i) : "";
            frame[rowIdx++] = "|" + pad(line, size.getInnerWidth()) + "|";
        }

        frame[rowIdx] = fullBorder;
        return frame;
    }

    private void renderFirstPersonViewport(Game game, RenderSize size, char[][] buf, int sw, int sh) {
        DungeonMap map = game.getMap();
        Player player = game.getPlayer();
        int x = player.getX();
        int y = player.getY();
        Direction cam = player.getDirection();

        double camDx = cam.getDx();
        double camDy = cam.getDy();
        double planeX = -camDy * 0.66;
        double planeY = camDx * 0.66;
        double px = x + 0.5;
        double py = y + 0.5;
        int horizon = size.getHorizon();
        double zoom = (size == RenderSize.LARGE)
                ? (sw / (2.0 * 0.66) * 0.5)
                : (sh * 1.2);
        int ceilingCutoff = Math.max(4, (int) Math.round(sh * 12.0 / 60.0));

        double[] depth = new double[sw];

        for (int c = 0; c < sw; c++) {
            double cameraX = 2.0 * (c + 0.5) / sw - 1.0;
            double rx = camDx + planeX * cameraX;
            double ry = camDy + planeY * cameraX;

            int mx = x;
            int my = y;
            double distX = Math.abs(1.0 / (rx == 0.0 ? 1e-12 : rx));
            double distY = Math.abs(1.0 / (ry == 0.0 ? 1e-12 : ry));
            int stepX = rx < 0 ? -1 : 1;
            int stepY = ry < 0 ? -1 : 1;
            double sx = (rx < 0 ? px - mx : mx + 1.0 - px) * distX;
            double sy = (ry < 0 ? py - my : my + 1.0 - py) * distY;
            int side = 0;

            int maxSteps = Math.max(100, map.getWidth() + map.getHeight() + 16);
            for (int k = 0; k < maxSteps; k++) {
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
            depth[c] = d;
            double hit = side == 1 ? px + d * rx : py + d * ry;
            double u = hit - Math.floor(hit);
            double height = zoom / d;
            double top = horizon - height * 0.62;
            double bottom = top + height;

            Door hitDoor = map.getDoorAt(mx, my);
            boolean isLockedDoor = hitDoor != null && !hitDoor.isOpen();

            for (int r = 0; r < sh; r++) {
                if (r >= top && r <= bottom) {
                    double v = (r - top) / height;
                    if (isLockedDoor) {
                        boolean edge = u < 0.08 || u > 0.92 || v < 0.06 || v > 0.96;
                        boolean slat = Math.abs(frac(u * 7.0)) < 0.07;
                        boolean band = Math.abs(v - 0.22) < 0.025 || Math.abs(v - 0.78) < 0.025;
                        boolean lock = Math.abs(u - 0.63) < 0.035 && v > 0.46 && v < 0.59;
                        if (edge) {
                            buf[r][c] = '#';
                        } else if (lock) {
                            buf[r][c] = 'O';
                        } else if (band) {
                            buf[r][c] = '=';
                        } else if (slat) {
                            buf[r][c] = '|';
                        } else {
                            int grain = Math.floorMod((int) Math.floor(v * 45.0) + (int) Math.floor(u * 85.0), 17);
                            buf[r][c] = grain == 0 ? ':' : '.';
                        }
                    } else {
                        int brickRow = (int) Math.floor(v * 8.0);
                        double vv = frac(v * 8.0);
                        double uu = frac(u * 3.0 + (brickRow % 2) * 0.5);
                        boolean mortar = vv < 0.045 || uu < 0.035;
                        int n = Math.floorMod(
                                (int) Math.floor(u * 80.0) * 17
                                        + (int) Math.floor(v * 65.0) * 13
                                        + mx * 5 + my * 11,
                                37);
                        int dark = d > 9.0 ? 0 : d > 5.0 ? 1 : side == 1 ? 2 : 3;
                        if (mortar) {
                            buf[r][c] = d < 7.0 ? (vv < 0.045 ? '-' : '|') : '.';
                        } else if (n < 2 && d < 4.0) {
                            buf[r][c] = '/';
                        } else if (n < 8) {
                            buf[r][c] = ':';
                        } else {
                            buf[r][c] = dark == 0 ? '.' : dark == 1 ? ':' : dark == 2 ? '+' : ':';
                        }
                    }
                } else if (r > bottom) {
                    double fd = zoom * 0.38 / Math.max(0.6, r - horizon);
                    double fx = px + rx * fd;
                    double fy = py + ry * fd;
                    double tx = fx - Math.floor(fx);
                    double ty = fy - Math.floor(fy);
                    boolean seam = tx < 0.025 || ty < 0.025;
                    int scuff = Math.floorMod((int) Math.floor(fx * 28.0) + (int) Math.floor(fy * 34.0) * 3, 79);
                    if (seam) {
                        buf[r][c] = fd < 3.0 ? '-' : '.';
                    } else if (scuff < 2) {
                        buf[r][c] = fd < 4.0 ? ':' : '.';
                    } else {
                        buf[r][c] = ' ';
                    }
                } else {
                    double roof = zoom * 0.62 / Math.max(0.6, horizon - r);
                    double cx = px + rx * roof;
                    double cy = py + ry * roof;
                    int spec = Math.floorMod((int) Math.floor(cx * 3.0) + (int) Math.floor(cy * 3.0), 19);
                    buf[r][c] = (spec == 0 && r < ceilingCutoff) ? '.' : ' ';
                }
            }
        }

        // Gather live world objects (excluding player's current cell, dead enemies, collected items).
        ArrayList<Billboard> visible = new ArrayList<>();
        double projScale = sw / (2.0 * 0.66);

        for (Enemy e : map.getEnemies()) {
            if (!e.isAlive() || (e.getX() == x && e.getY() == y)) {
                continue;
            }
            addBillboardIfInFront(visible, "enemy", e.getX(), e.getY(), px, py, camDx, camDy, sw, projScale);
        }

        int mapH = map.getHeight();
        int mapW = map.getWidth();
        for (int iy = 0; iy < mapH; iy++) {
            for (int ix = 0; ix < mapW; ix++) {
                if (ix == x && iy == y) {
                    continue;
                }
                Item item = map.getFloorItemAt(ix, iy);
                if (item != null) {
                    addBillboardIfInFront(visible, item instanceof ManaPotion ? "potion" : item.getKind(),
                            ix, iy, px, py, camDx, camDy, sw, projScale);
                }
            }
        }

        for (Chest chest : map.getChests()) {
            if (chest.getX() == x && chest.getY() == y) {
                continue;
            }
            addBillboardIfInFront(visible, chest.isUnopened() ? "chest_closed" : "chest_open",
                    chest.getX(), chest.getY(), px, py, camDx, camDy, sw, projScale);
        }

        int stairsX = map.getStairsX();
        int stairsY = map.getStairsY();
        if (map.inBounds(stairsX, stairsY) && !(stairsX == x && stairsY == y)) {
            addBillboardIfInFront(visible, "stairs", stairsX, stairsY,
                    px, py, camDx, camDy, sw, projScale);
        }

        visible.sort(Comparator.comparingDouble((Billboard b) -> b.z).reversed());

        for (Billboard b : visible) {
            String[] sprite = SpriteLibrary.forKind(b.kind);
            if (sprite == null) {
                continue;
            }
            int sourceW = 0;
            for (String line : sprite) {
                if (line.length() > sourceW) {
                    sourceW = line.length();
                }
            }
            int sourceH = sprite.length;
            double fraction = "enemy".equals(b.kind) ? 0.78
                    : "stairs".equals(b.kind) ? 0.90
                    : ("chest_closed".equals(b.kind) || "chest_open".equals(b.kind)) ? 0.44
                    : "key".equals(b.kind) ? 0.34
                    : "potion".equals(b.kind) ? 0.35
                    : 0.53;
            int targetH = Math.max(3, (int) Math.round(zoom / b.z * fraction));
            int targetW = Math.max(3, (int) Math.round(targetH * (double) sourceW / sourceH * 1.65));
            double foot = horizon + zoom / b.z * 0.38;
            int left = (int) Math.round(b.screenX - targetW / 2.0);
            int top = (int) Math.round(foot - targetH);

            for (int j = 0; j < targetH; j++) {
                int rr = top + j;
                if (rr < 0 || rr >= sh) {
                    continue;
                }
                int srcRowIdx = Math.min(sourceH - 1, (int) Math.floor((double) j / targetH * sourceH));
                String row = sprite[srcRowIdx];
                int first = firstNonSpace(row);
                int last = lastNonSpace(row);
                if (first < 0) {
                    continue;
                }
                for (int i = 0; i < targetW; i++) {
                    int cc = left + i;
                    if (cc < 0 || cc >= sw || b.z >= depth[cc] + 0.01) {
                        continue;
                    }
                    int srcCol = (int) Math.floor((double) i / targetW * sourceW);
                    if (srcCol >= first && srcCol <= last) {
                        char ch = srcCol < row.length() ? row.charAt(srcCol) : ' ';
                        buf[rr][cc] = ch;
                    }
                }
            }

            if ("stairs".equals(b.kind) && targetW > 24) {
                String label = "STAIRS TO FLOOR 2";
                int rr = top + (int) Math.round(targetH * 0.15);
                int ll = (int) Math.round(b.screenX - label.length() / 2.0);
                if (rr >= 0 && rr < sh) {
                    for (int i = 0; i < label.length(); i++) {
                        int cc = ll + i;
                        if (cc >= 0 && cc < sw && b.z < depth[cc]) {
                            buf[rr][cc] = label.charAt(i);
                        }
                    }
                }
            }
        }

        // Render equipped sword overlay ONLY when a weapon is actually equipped.
        if (player.getEquippedWeapon() != null) {
            drawEquippedSword(buf, sw, sh, size);
        }
    }

    private void drawEquippedSword(char[][] buf, int sw, int sh, RenderSize size) {
        String[] s = SpriteLibrary.SWORD;
        if (size == RenderSize.LARGE) {
            int l = sw - 43;
            int t = sh - s.length;
            for (int j = 0; j < s.length; j++) {
                int rr = t + j;
                if (rr < 0 || rr >= sh) {
                    continue;
                }
                for (int i = 0; i < s[j].length(); i++) {
                    char ch = s[j].charAt(i);
                    int cc = l + i;
                    if (ch != ' ' && cc >= 0 && cc < sw) {
                        buf[rr][cc] = ch;
                    }
                }
            }
            return;
        }

        int targetH = (size == RenderSize.MEDIUM) ? 15 : 11;
        int sourceH = s.length;
        int sourceW = s[0].length();
        int targetW = Math.max(12, (int) Math.round(targetH * (double) sourceW / sourceH));
        int l = sw - targetW - 3;
        int t = sh - targetH;
        for (int j = 0; j < targetH; j++) {
            int rr = t + j;
            if (rr < 0 || rr >= sh) {
                continue;
            }
            String row = s[Math.min(sourceH - 1, (int) Math.floor((double) j / targetH * sourceH))];
            for (int i = 0; i < targetW; i++) {
                int srcCol = Math.min(row.length() - 1, (int) Math.floor((double) i / targetW * sourceW));
                char ch = row.charAt(srcCol);
                int cc = l + i;
                if (ch != ' ' && cc >= 0 && cc < sw) {
                    buf[rr][cc] = ch;
                }
            }
        }
    }

    private void addBillboardIfInFront(List<Billboard> list, String kind, int ox, int oy,
                                       double px, double py, double camDx, double camDy,
                                       int sw, double projScale) {
        double dx = ox + 0.5 - px;
        double dy = oy + 0.5 - py;
        double z = dx * camDx + dy * camDy;
        if (z <= 0.08) {
            return;
        }
        double cross = dx * (-camDy) + dy * camDx;
        double sx = sw * 0.5 + (cross / z) * projScale;
        if (sx < -sw || sx > sw * 2.0) {
            return;
        }
        list.add(new Billboard(kind, z, sx));
    }

    private void renderRiskConfirmViewport(Game game, char[][] buf, int sw, int sh) {
        RiskPrompt prompt = game.getActiveRiskPrompt();
        Player player = game.getPlayer();
        int col = Math.max(2, (sw - Math.min(sw - 4, 72)) / 2);
        int row = 2;

        String title = prompt != null ? prompt.getTitle() : "CURSED CHEST [RISK]";
        writeText(buf, row++, col, "=== " + title + " ===");
        row++;
        if (prompt == null) {
            writeText(buf, row++, col, "(No active risk choice.)");
            return;
        }
        writeText(buf, row++, col, prompt.getCostLine());
        writeText(buf, row++, col, "Effect: " + prompt.getResourcePreview(player));
        row++;
        writeText(buf, row++, col, prompt.getGuaranteeLine());
        writeText(buf, row++, col, prompt.getCategoryPrivacyLine());
        row++;
        if (prompt.canAfford(player)) {
            writeText(buf, row++, col, "Status: Affordable - confirm to pay ONCE and open.");
        } else {
            writeText(buf, row++, col, "BLOCKED: " + prompt.getCannotAffordReason(player));
        }
        int footerRow = Math.min(sh - 3, row + 2);
        writeText(buf, footerRow, col, "CONFIRM (Y) to pay & open  |  DECLINE (N / 0) to step back (0 cost, 0 turns)");
    }

    private void renderRewardViewport(Game game, char[][] buf, int sw, int sh) {
        RewardOffer offer = game.getActiveRewardOffer();
        Player player = game.getPlayer();
        int col = Math.max(2, (sw - Math.min(sw - 4, 72)) / 2);
        int row = 2;

        String title = offer != null ? offer.getTitle() : "LEVEL UP REWARD";
        writeText(buf, row++, col, "=== " + title + " ===");
        if (game.getPendingRewardCount() > 1) {
            writeText(buf, row++, col, "Pending Rewards in Queue: " + game.getPendingRewardCount());
        }
        row++;
        if (offer == null) {
            writeText(buf, row++, col, "(No active reward offer.)");
            return;
        }
        for (int i = 0; i < offer.getCardCount() && row < sh - 4; i++) {
            if (!offer.isRevealed(i)) {
                writeText(buf, row++, col, "  [" + (i + 1) + "] ??? (Hidden Card - enter " + (i + 1) + " to reveal)");
            } else {
                RewardCard card = offer.getRevealedCard(i);
                RewardPreview preview = card.preview(player);
                String detail = card instanceof SkillRewardCard skill
                        ? skill.getManaLabel(player) + " | " + skill.getDescriptionForPlayer(player)
                        : CapacityRewardDefinition.isCapacityCard(card) ? card.getDescriptionForPlayer(player)
                        : preview.statLabel() + ": " + preview.formatTransition();
                String selectedTag = (offer.getSelectedIndex() == i) ? " << SELECTED" : "";
                writeText(buf, row++, col, "  [" + (i + 1) + "] [" + card.getRarity().getLabel().toUpperCase() + "] "
                        + card.getTitle() + " " + card.getHeadlineDeltaForPlayer(player)
                        + " (" + detail + ")" + selectedTag);
            }
            row++;
        }
        int footerRow = Math.min(sh - 3, row + 1);
        if (!offer.areAllRevealed()) {
            writeText(buf, footerRow, col, "Enter 1-" + offer.getCardCount() + " to reveal each card one at a time.");
        } else if (offer.getSelectedIndex() < 0) {
            writeText(buf, footerRow, col, "All cards revealed. Enter 1-" + offer.getCardCount() + " to select one.");
        } else {
            writeText(buf, footerRow, col, "Enter CONFIRM/ENTER to claim Card " + (offer.getSelectedIndex() + 1)
                    + ", or 1-" + offer.getCardCount() + " to change.");
        }
    }

    private void renderFusionViewport(Game game, char[][] buf, int height) {
        Player player = game.getPlayer();
        writeText(buf, 1, 2, "FUSION TABLE");
        writeText(buf, 3, 2, "Two items of the same type and rarity yield one of the next rarity.");
        int row = 5;
        for (int index : FusionTable.candidates(player, null)) {
            if (row >= height - 2) break;
            Item item = player.getInventory().get(index);
            writeText(buf, row++, 2, (index + 1) + ". " + item.getLootLabel() + " | " + item.getSummary());
        }
        if (row == 5) writeText(buf, row, 2, "No matching items available.");
        writeText(buf, height - 1, 2, "FUSE <#> <#> to combine | F Leave");
    }

    private void renderTradeViewport(Game game, char[][] buf, int height) {
        Merchant merchant = game.getMap().getMerchant();
        Player player = game.getPlayer();
        writeText(buf, 1, 2, "WANDERING MERCHANT | Gold " + player.getGold());
        writeText(buf, 3, 2, "BUY <#>");
        int row = 4;
        for (int i = 0; i < merchant.getOffers().size() && row < height - 4; i++) {
            Merchant.Offer offer = merchant.getOffers().get(i);
            writeText(buf, row++, 2, (i + 1) + ". " + offer.item().getLootLabel()
                    + (merchant.isSold(i) ? " | Sold" : " | " + offer.price() + " Gold"));
        }
        writeText(buf, row++, 2, "SELL <#> (inventory number)");
        List<Item> inventory = player.getInventory();
        for (int i = 0; i < inventory.size() && row < height - 2; i++) {
            Item item = inventory.get(i);
            if (Merchant.canSell(player, item)) {
                writeText(buf, row++, 2, (i + 1) + ". " + item.getLootLabel() + " | " + Merchant.sellPrice(item) + " Gold");
            }
        }
        writeText(buf, height - 1, 2, "T Leave");
    }

    private void renderInventoryViewport(Game game, char[][] buf, int sw, int sh) {
        Player player = game.getPlayer();
        List<Item> items = player.getInventory();
        int col = Math.max(2, (sw - Math.min(sw - 4, 72)) / 2);
        int row = 2;

        writeText(buf, row++, col, "=== INVENTORY ===");
        row++;
        writeText(buf, row++, col, "Equipped Weapon : "
                + (player.getEquippedWeapon() != null ? player.getEquippedWeapon().getName() + " (" + player.getEquippedWeapon().getSummary() + ")" : "None"));
        writeText(buf, row++, col, "Equipped Armor  : "
                + (player.getEquippedArmor() != null ? player.getEquippedArmor().getName() + " (" + player.getEquippedArmor().getSummary() + ")" : "None"));
        writeText(buf, row++, col, "Current HP      : " + player.getHp() + " / " + player.getMaxHp()
                + "   ATK: " + player.getAttackDisplay() + "   DEF: " + player.getDefense());
        writeText(buf, row++, col, "Mana: " + player.getMana() + " / " + player.getMaxMana()
                + "   WP: " + player.getWishdomPoints());
        row++;

        if (items.isEmpty()) {
            writeText(buf, row++, col, "(Your inventory is empty.)");
        } else {
            writeText(buf, row++, col, "Carried Items:");
            for (int i = 0; i < items.size() && row < sh - 4; i++) {
                Item item = items.get(i);
                String tag = "";
                if (item == player.getEquippedWeapon() || item == player.getEquippedArmor()) {
                    tag = " [EQUIPPED]";
                }
                String line = String.format("  %2d. %-16s (%s)%s", i + 1, item.getName(), item.getSummary(), tag);
                writeText(buf, row++, col, line);
            }
        }

        int footerRow = Math.min(sh - 3, row + 2);
        writeText(buf, footerRow, col, "Enter item number to equip/use/inspect | 0: Back | QUIT: Exit");
    }

    private void renderMapViewport(Game game, char[][] buf, int sw, int sh) {
        DungeonMap map = game.getMap();
        Player player = game.getPlayer();
        int mapW = map.getWidth();
        int mapH = map.getHeight();

        boolean doubleWidth = (3 + mapW * 2) <= sw;
        int cellChars = doubleWidth ? 2 : 1;
        int visibleCols = Math.min(mapW, Math.max(1, (sw - 3) / cellChars));
        int xStart = 0;
        if (visibleCols < mapW) {
            xStart = Math.max(0, Math.min(mapW - visibleCols, player.getX() - visibleCols / 2));
        }

        int availRows = Math.max(1, sh - 5);
        int visibleRows = Math.min(mapH, availRows);
        int yStart = 0;
        if (visibleRows < mapH) {
            yStart = Math.max(0, Math.min(mapH - visibleRows, player.getY() - visibleRows / 2));
        }

        int gridWidthChars = 3 + visibleCols * cellChars;
        int startCol = Math.max(1, (sw - gridWidthChars) / 2);
        int startRow = Math.max(0, (sh - (visibleRows + 5)) / 2);

        writeText(buf, startRow, startCol, "EXPLORED MAP (Floor " + game.getFloorNumber() + ", " + mapW + "x" + mapH + ") | Discovered: "
                + map.getDiscoveredCount() + " tiles | Facing: " + player.getDirection().getLabel());

        StringBuilder tens = new StringBuilder("   ");
        StringBuilder ones = new StringBuilder("   ");
        for (int x = xStart; x < xStart + visibleCols; x++) {
            if (doubleWidth) {
                tens.append(' ').append(x >= 10 ? (char) ('0' + (x / 10)) : ' ');
                ones.append(' ').append((char) ('0' + (x % 10)));
            } else {
                tens.append(x >= 10 ? (char) ('0' + (x / 10)) : ' ');
                ones.append((char) ('0' + (x % 10)));
            }
        }
        writeText(buf, startRow + 1, startCol, tens.toString());
        writeText(buf, startRow + 2, startCol, ones.toString());

        for (int rowOff = 0; rowOff < visibleRows; rowOff++) {
            int y = yStart + rowOff;
            int rr = startRow + 3 + rowOff;
            if (rr >= sh - 2) {
                break;
            }
            StringBuilder line = new StringBuilder(gridWidthChars);
            line.append(String.format("%2d ", y));
            for (int x = xStart; x < xStart + visibleCols; x++) {
                if (x == player.getX() && y == player.getY()) {
                    if (doubleWidth) {
                        line.append('@').append(player.getDirection().getMarker());
                    } else {
                        line.append('@');
                    }
                } else if (!map.isBossArena() && !map.isDiscovered(x, y)) {
                    line.append(doubleWidth ? "??" : "?");
                } else if (map.isPillar(x, y)) {
                    line.append(doubleWidth ? "PP" : "P");
                } else if (map.isWall(x, y)) {
                    line.append(doubleWidth ? "##" : "#");
                } else {
                    Enemy enemy = map.getLivingEnemyAt(x, y);
                    Door door = map.getDoorAt(x, y);
                    Chest chest = map.getChestAt(x, y);
                    Item item = map.getFloorItemAt(x, y);
                    char sym;
                    if (enemy != null) {
                        if (enemy == map.getBoss()) sym = map.getTreantArena() != null ? 'T' : enemy == map.getDragon() ? 'D' : 'W';
                        else sym = enemy.isElite() ? 'G' : 'g';
                    } else if (door != null) {
                        sym = door.isOpen() ? '/' : door.getSymbol();
                    } else if (chest != null) {
                        sym = chest.isUnopened() ? 'C' : 'c';
                    } else if (map.isStairs(x, y)) {
                        sym = map.isStairsSealed() ? 'X' : '>';
                    } else if (map.isFusionTableAt(x, y)) {
                        sym = 'F';
                    } else if (map.isMerchantAt(x, y)) {
                        sym = '$';
                    } else if (item != null) {
                        sym = item.getSymbol();
                    } else if (map.isDragonWarning(x, y) || map.isTreantWarning(x, y) || map.isThornWarning(x, y)) {
                        sym = '!';
                    } else if (map.isSporeCloud(x, y)) {
                        sym = '*';
                    } else if (map.isLava(x, y)) {
                        sym = '~';
                    } else {
                        sym = '.';
                    }
                    if (doubleWidth) {
                        line.append(' ').append(sym);
                    } else {
                        line.append(sym);
                    }
                }
            }
            writeText(buf, rr, startCol, line.toString());
        }

        int legendRow = Math.min(sh - 2, startRow + 3 + visibleRows);
        String legend1 = "@^/>/v/< You | ?? Unknown | ## Wall | K/L/M Locked | / Open | g Goblin";
        String legend2;
        if (map.getDragonArena() != null) legend2 = "D Dragon | ! Breath warning | ~ Lava | X Sealed stairs | M/0 Back";
        else if (map.getTreantArena() != null) legend2 = "T Treant | ! Root warning | X Sealed stairs | M/0 Back";
        else if (map.isBossArena()) legend2 = "W Warden | P Pillar | X Sealed stairs | M/0 Back";
        else legend2 = "> Stairs | W Sword | A Armor | ! HP / ? Mana | k/l/m Keys | M/0 Back";
        writeText(buf, legendRow, Math.max(1, (sw - legend1.length()) / 2), legend1);
        if (legendRow + 1 < sh) {
            writeText(buf, legendRow + 1, Math.max(1, (sw - legend2.length()) / 2), legend2);
        }
    }

    private void renderVictoryViewport(Game game, char[][] buf, int sw, int sh) {
        Player p = game.getPlayer();
        DungeonMap m = game.getMap();
        int boxW = Math.min(sw - 4, 68);
        int col = Math.max(2, (sw - boxW) / 2);
        int row = Math.max(2, (sh - 18) / 2);

        writeText(buf, row++, col, "====================================================================");
        writeText(buf, row++, col, "               FLOOR 1 COMPLETE - VICTORY!                          ");
        writeText(buf, row++, col, "====================================================================");
        row++;
        writeText(buf, row++, col, "You descended the stairs at (" + m.getStairsX() + ", " + m.getStairsY() + ") and cleared The Sunken Ward.");
        writeText(buf, row++, col, "Seed: " + game.getSeedCode() + "   |   Map: " + m.getWidth() + "x" + m.getHeight() + " (" + m.getSizeLabel() + ")");
        row++;
        writeText(buf, row++, col, "Final Level       : " + p.getLevel() + " (EXP " + p.getExp() + " / " + p.getExpThreshold() + ")");
        writeText(buf, row++, col, "Final HP          : " + p.getHp() + " / " + p.getMaxHp());
        writeText(buf, row++, col, "Final ATK / DEF   : " + p.getAttackDisplay() + " / " + p.getDefense());
        writeText(buf, row++, col, "Doors Unlocked    : " + game.getUnlockedDoorOrder().size() + " / " + m.getDoors().size());
        writeText(buf, row++, col, "Goblins Defeated  : " + game.getDefeatedEnemyCoords().size() + " / " + m.getEnemies().size());
        writeText(buf, row++, col, "Commands Issued   : " + game.getCommandCount());
        row++;
        writeText(buf, row++, col, "Press R + Enter to play Floor 1 again, or QUIT + Enter to exit.");
    }

    private void renderGameOverViewport(Game game, char[][] buf, int sw, int sh) {
        Player p = game.getPlayer();
        DungeonMap m = game.getMap();
        int boxW = Math.min(sw - 4, 68);
        int col = Math.max(2, (sw - boxW) / 2);
        int row = Math.max(2, (sh - 16) / 2);

        writeText(buf, row++, col, "====================================================================");
        writeText(buf, row++, col, "                           GAME OVER                                ");
        writeText(buf, row++, col, "====================================================================");
        row++;
        writeText(buf, row++, col, "Your HP dropped to 0 in The Sunken Ward.");
        writeText(buf, row++, col, "Seed: " + game.getSeedCode() + "   |   Map: " + m.getWidth() + "x" + m.getHeight() + " (" + m.getSizeLabel() + ")");
        row++;
        writeText(buf, row++, col, "Reached Position  : (" + p.getX() + ", " + p.getY() + ")");
        writeText(buf, row++, col, "Level             : " + p.getLevel() + " (EXP " + p.getExp() + " / " + p.getExpThreshold() + ")");
        writeText(buf, row++, col, "Doors Unlocked    : " + game.getUnlockedDoorOrder().size() + " / " + m.getDoors().size());
        writeText(buf, row++, col, "Goblins Defeated  : " + game.getDefeatedEnemyCoords().size() + " / " + m.getEnemies().size());
        row++;
        writeText(buf, row++, col, "Press R + Enter to start a fresh Floor 1 run, or QUIT + Enter to exit.");
    }

    private List<String> buildLeftPanel(Game game, RenderSize size) {
        Player p = game.getPlayer();
        DungeonMap map = game.getMap();
        ArrayList<String> lines = new ArrayList<>();
        boolean compact = size == RenderSize.COMPACT;

        lines.add("STATUS");
        if (!compact) {
            lines.add("");
        }
        lines.add("Floor: " + game.getFloorNumber());
        lines.add("Level: " + p.getLevel());
        lines.add("HP: " + p.getHp() + " / " + p.getMaxHp()
                + (p.getBurnTurns() > 0 ? " | BURN " + p.getBurnTurns() : ""));
        lines.add("Mana: " + p.getMana() + " / " + p.getMaxMana());
        lines.add("WP: " + p.getWishdomPoints());
        lines.add("EXP: " + p.getExp() + " / " + p.getExpThreshold());
        if (compact) {
            lines.add("ATK:" + p.getAttackDisplay() + "  DEF:" + p.getDefense());
        } else {
            lines.add("ATK: " + p.getAttackDisplay());
            lines.add("DEF: " + p.getDefense());
        }
        lines.add("");
        lines.add("WEAPON");
        lines.add(p.getEquippedWeapon() != null ? p.getEquippedWeapon().getName() : "None");
        lines.add("");
        lines.add("ARMOR");
        lines.add(p.getEquippedArmor() != null ? p.getEquippedArmor().getName() : "None");
        lines.add("");
        lines.add("POSITION");
        lines.add("X: " + p.getX() + "  Y: " + p.getY());
        lines.add(p.getDirection().getLabel());
        lines.add("");
        lines.add("AREA");
        String[] zoneParts = map.getZoneName(p.getX(), p.getY()).split(" / ");
        for (String part : zoneParts) {
            lines.add(part);
        }
        lines.add("");
        lines.add("KEYS");
        lines.add("Copper: " + formatKeyCount(p.countKeys("copper")));
        lines.add("Silver: " + formatKeyCount(p.countKeys("silver")));
        lines.add("Iron: " + formatKeyCount(p.countKeys("iron")));
        return lines;
    }

    private List<String> buildRightPanel(Game game, RenderSize size) {
        Player p = game.getPlayer();
        DungeonMap map = game.getMap();
        int fx = p.getX() + p.getDirection().getDx();
        int fy = p.getY() + p.getDirection().getDy();
        boolean compact = size == RenderSize.COMPACT;

        ArrayList<String> lines = new ArrayList<>();
        lines.add("CONTROLS");
        if (!compact) {
            lines.add("");
        }
        if (game.getMode() == GameMode.RISK_CONFIRM) {
            lines.add("CONFIRM/Y: Pay&Open");
            lines.add("DECLINE/N: Step Back");
            lines.add("QUIT: Exit");
        } else if (game.getMode() == GameMode.REWARD) {
            lines.add("1-3: Reveal/Select");
            lines.add("ENTER: Confirm");
            lines.add("QUIT: Exit");
        } else if (game.getMode() == GameMode.INVENTORY) {
            lines.add("1-N: Use / Equip");
            lines.add("0: Back");
            lines.add("QUIT: Exit");
        } else if (game.getMode() == GameMode.MAP) {
            lines.add("M or 0: Back");
            lines.add("QUIT: Exit");
        } else if (game.getMode() == GameMode.VICTORY || game.getMode() == GameMode.GAME_OVER) {
            lines.add("R: Restart");
            lines.add("QUIT: Exit");
        } else {
            lines.add(compact ? "W: Forward/Atk" : "W: Forward / Attack");
            lines.add("S: Step Back");
            lines.add("A: Turn Left");
            lines.add("D: Turn Right");
            lines.add("E: Skills");
            lines.add("I: Inventory");
            lines.add(compact ? "M: Map" : "M: Explored Map");
            lines.add("QUIT: Exit");
        }
        if (!compact) {
            lines.add("");
        }
        lines.add("Press Enter");
        lines.add("");
        lines.add("MODE");
        lines.add(game.getMode().name());
        lines.add("");
        lines.add("FACING");
        lines.add(p.getDirection().getLabel());
        lines.add("");
        lines.add("AHEAD");
        lines.add(map.describeAhead(fx, fy));

        Enemy enemy = map.getLivingEnemyAt(fx, fy);
        if (enemy != null) {
            lines.add("HP: " + enemy.getHp() + " / " + enemy.getMaxHp());
            lines.add("ATK: " + enemy.getAttack());
            if (enemy.isWindingUp()) {
                lines.add("! STRIKE NEXT TURN");
            }
        }
        Door door = map.getDoorAt(fx, fy);
        if (door != null) {
            lines.add(door.isOpen() ? "Open" : "Locked");
        }
        lines.add("");
        lines.add("BAG: " + p.getInventory().size() + " item(s)");
        lines.add("DOORS: " + game.getUnlockedDoorOrder().size() + "/" + map.getDoors().size());
        return lines;
    }

    private List<String> buildLogPanel(Game game, RenderSize size) {
        Player p = game.getPlayer();
        DungeonMap map = game.getMap();
        int fx = p.getX() + p.getDirection().getDx();
        int fy = p.getY() + p.getDirection().getDy();

        ArrayList<String> lines = new ArrayList<>();
        lines.add("FLOOR " + game.getFloorNumber() + " - THE SUNKEN WARD | Pos (" + p.getX() + ", " + p.getY() + ") | Facing "
                + p.getDirection().getLabel() + " | " + map.getZoneName(p.getX(), p.getY()));

        String contextHint;
        if (game.getMode() == GameMode.VICTORY) {
            contextHint = "VICTORY: Floor 1 complete. Press R to restart or QUIT to exit.";
        } else if (game.getMode() == GameMode.GAME_OVER) {
            contextHint = "GAME OVER: You were defeated. Press R to restart or QUIT to exit.";
        } else if (game.getMode() == GameMode.RISK_CONFIRM) {
            contextHint = "RISK CHOICE: Review exact cost & guarantee. CONFIRM (Y) to pay & open, DECLINE (N/0) to walk away.";
        } else if (game.getMode() == GameMode.REWARD) {
            contextHint = "REWARD: Reveal all 3 cards (1-3), select one, then enter CONFIRM or ENTER.";
        } else if (game.getMode() == GameMode.INVENTORY) {
            contextHint = "INVENTORY: Enter an item number to equip/use/inspect, 0 to return, QUIT to exit.";
        } else if (game.getMode() == GameMode.MAP) {
            contextHint = "MAP: Showing discovered cells only ('?' = unexplored). Press M or 0 to return.";
        } else {
            Enemy enemy = map.getLivingEnemyAt(fx, fy);
            Door door = map.getDoorAt(fx, fy);
            Chest chest = map.getChestAt(fx, fy);
            if (enemy != null) {
                if (enemy.isDormant()) {
                    contextHint = enemy.getName() + " [ELITE - DORMANT] (HP " + enemy.getHp() + "/" + enemy.getMaxHp()
                            + ", ATK " + enemy.getAttack() + "). Optional risk: Attack [W] to engage or walk away.";
                } else {
                    String eliteNote = enemy.isElite() ? " [ELITE]" : "";
                    String windupNote = enemy != map.getBoss() && enemy.isWindingUp() ? " WINDING UP TO STRIKE!" : "";
                    contextHint = enemy.getName() + eliteNote + " blocks the tile ahead (HP " + enemy.getHp() + "/" + enemy.getMaxHp()
                            + ", ATK " + enemy.getAttack() + ")." + windupNote + " W attacks once; you stay in place.";
                }
            } else if (door != null && !door.isOpen()) {
                contextHint = door.getName() + " is locked (needs " + door.getRequiredKeyType()
                        + " key). Unlocking consumes the key and keeps you in place.";
            } else if (chest != null) {
                if (!chest.isUnopened()) {
                    contextHint = "Empty Chest ahead.";
                } else if (map.isChestGuardedByLivingElite(chest)) {
                    contextHint = chest.getDisplayName() + " ahead (defeat the guardian to open it).";
                } else if (chest.isCursed()) {
                    String tag = chest.getCurseSpec().formatShortGuaranteeTag(game.getRewardConfig(), game.getRiskConfig());
                    contextHint = "Cursed Chest [RISK] ahead (" + chest.getCurseSpec().formatCostLabel()
                            + " -> " + tag + "). Press W (or OPEN) to review terms.";
                } else if (chest.isEliteGuarded()) {
                    contextHint = "Elite Chest [IMPROVED] ahead. Press W (or OPEN) to open it.";
                } else {
                    contextHint = "Treasure Chest ahead. Press W (or OPEN) to open it.";
                }
            } else if (map.isStairs(fx, fy)) {
                contextHint = map.isStairsSealed() ? "Defeat " + map.getBoss().getName() + " first." : "Stairs down. You cannot return.";
            } else if (map.isLava(fx, fy)) {
                contextHint = "Lava ahead. Entering this tile deals 2 damage through armor.";
            } else {
                contextHint = "E: Skills | LEARN <id> / CAST <id> / VIEW <id> | Find Copper -> Silver -> Iron keys.";
            }
        }
        lines.add(contextHint);

        // Fill recent message log lines leaving the final log row strictly for the Command > prompt.
        int recentSlots = size.getLogRows() - 3;
        List<String> history = game.getMessageLog();
        int start = Math.max(0, history.size() - recentSlots);
        for (int i = 0; i < recentSlots; i++) {
            int idx = start + i;
            if (idx < history.size()) {
                lines.add("> " + history.get(idx));
            } else {
                lines.add("");
            }
        }

        lines.add("Command > ");
        return lines;
    }

    private static String formatKeyCount(int count) {
        return count > 0 ? String.valueOf(count) : "-";
    }

    private static void writeText(char[][] buf, int row, int col, String text) {
        if (row < 0 || row >= buf.length || text == null) {
            return;
        }
        int width = buf[row].length;
        for (int i = 0; i < text.length(); i++) {
            int cc = col + i;
            if (cc >= 0 && cc < width) {
                char ch = text.charAt(i);
                buf[row][cc] = (ch >= 0x20 && ch <= 0x7E) ? ch : '?';
            }
        }
    }

    private static double frac(double x) {
        return x - Math.floor(x);
    }

    private static int firstNonSpace(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) != ' ') {
                return i;
            }
        }
        return -1;
    }

    private static int lastNonSpace(String s) {
        for (int i = s.length() - 1; i >= 0; i--) {
            if (s.charAt(i) != ' ') {
                return i;
            }
        }
        return -1;
    }

    private static String pad(String s, int width) {
        String clean = sanitizeAscii(s == null ? "" : s);
        if (clean.length() >= width) {
            return clean.substring(0, width);
        }
        StringBuilder sb = new StringBuilder(width);
        sb.append(clean);
        for (int i = clean.length(); i < width; i++) {
            sb.append(' ');
        }
        return sb.toString();
    }

    private static String sanitizeAscii(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            sb.append((c >= 0x20 && c <= 0x7E) ? c : ' ');
        }
        return sb.toString();
    }

    private static String repeat(char ch, int count) {
        char[] arr = new char[count];
        Arrays.fill(arr, ch);
        return new String(arr);
    }
}

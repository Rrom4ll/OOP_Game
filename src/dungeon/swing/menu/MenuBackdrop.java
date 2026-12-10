package dungeon.swing.menu;

import dungeon.game.Game;
import dungeon.review.ReviewScenarios;
import dungeon.swing.SwingMain;
import dungeon.swing.render.Presentation;
import dungeon.swing.render.SceneRenderer;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Shows live dungeon rendering from independent, read-only preview games. */
final class MenuBackdrop {
    private static final double SHOT_SECONDS = 7.0;
    private static final String DUNGEON = "";
    private final Random random = new Random();
    private final List<String> shots = new ArrayList<>(List.of(
            DUNGEON, ReviewScenarios.CHESTS_THREE_TYPES, ReviewScenarios.TACTICAL_LOADOUT,
            ReviewScenarios.MERCHANT_STALL, ReviewScenarios.FUSION_TABLE, ReviewScenarios.WARDEN_ARENA, ReviewScenarios.ROOTBOUND_GROVE));
    private final SceneRenderer renderer = new SceneRenderer();
    private final Presentation view = new Presentation();
    private Game game;
    private int nextShot = shots.size();
    private String previousShot;
    private double shotStart;
    private int panDirection;

    void restart() {
        game = null;
    }

    void paint(Graphics2D g, Rectangle bounds, double time) {
        if (game == null || time - shotStart >= SHOT_SECONDS) changeShot(time);
        double elapsed = time - shotStart;
        double progress = Math.min(1, elapsed / SHOT_SECONDS);
        double eased = progress * progress * (3 - 2 * progress);
        var player = game.getPlayer();
        double facing = switch (player.getDirection()) {
            case EAST -> 0;
            case SOUTH -> Math.PI / 2;
            case WEST -> Math.PI;
            case NORTH -> -Math.PI / 2;
        };
        double distance = -0.27 + eased * 0.64;
        view.cameraX = player.getX() + 0.5 + Math.cos(facing) * distance;
        view.cameraY = player.getY() + 0.5 + Math.sin(facing) * distance;
        view.cameraAngle = facing + panDirection * (eased - 0.5) * 0.47;
        view.timeSeconds = elapsed;
        renderer.paint(g, bounds, game, view);

        double transition = Math.min(elapsed, SHOT_SECONDS - elapsed) / 0.43;
        if (transition < 1) {
            int alpha = (int) (240 * (1 - Math.max(0, transition)));
            g.setColor(new Color(8, 10, 15, alpha));
            g.fill(bounds);
        }
    }

    private void changeShot(double time) {
        if (nextShot >= shots.size()) {
            Collections.shuffle(shots, random);
            if (shots.getFirst().equals(previousShot)) Collections.swap(shots, 0, 1);
            nextShot = 0;
        }
        String shot = shots.get(nextShot++);
        game = shot.equals(DUNGEON)
                ? SwingMain.createGameFromArgs(new String[0])
                : ReviewScenarios.createScenario(shot);
        previousShot = shot;
        shotStart = time;
        panDirection = random.nextBoolean() ? 1 : -1;
    }
}

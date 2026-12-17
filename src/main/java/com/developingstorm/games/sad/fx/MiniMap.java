package com.developingstorm.games.sad.fx;

import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.sad.Board;
import com.developingstorm.games.sad.Continent;
import com.developingstorm.games.sad.Game;
import com.developingstorm.games.sad.Player;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;

/**
 * The whole world in miniature, with a box marking what the map view shows. No units:
 * continents are coloured by who controls their cities (see {@link ContinentControl}) —
 * the owner's colour if they hold every city, a lighter shade if some are still unowned,
 * diagonal bands of the owners' colours if contested. Only explored hexes are shown, unless
 * no human is playing. Clicking or dragging recentres the map view.
 */
public class MiniMap extends Canvas {

    private static final Color WATER = Color.rgb(40, 70, 120);
    private static final Color LAND = Color.rgb(150, 140, 110);
    private static final Color UNEXPLORED = Color.rgb(25, 25, 25);
    private static final Color VIEWPORT = Color.WHITE;
    /** Band width in minimap pixels for contested continents. */
    private static final double BAND = 4;

    private final Game game;
    private final ScrollPane scrollPane;
    private final Region content;
    private final double cell;

    public MiniMap(Game game, ScrollPane scrollPane, Region content, double width) {
        this.game = game;
        this.scrollPane = scrollPane;
        this.content = content;
        Board board = game.getBoard();
        // Odd rows sit half a hex to the right; rows overlap by a quarter hex
        this.cell = width / (board.getWidth() + 0.5);
        setWidth(width);
        setHeight(Math.ceil(cell * (board.getHeight() * 0.75 + 0.25)));

        scrollPane.hvalueProperty().addListener((o, a, b) -> redraw());
        scrollPane.vvalueProperty().addListener((o, a, b) -> redraw());
        scrollPane.viewportBoundsProperty().addListener((o, a, b) -> redraw());
        content.widthProperty().addListener((o, a, b) -> redraw());
        content.heightProperty().addListener((o, a, b) -> redraw());
        setOnMousePressed(this::recentre);
        setOnMouseDragged(this::recentre);
        redraw();
    }

    /** Repaint everything: call when ownership or exploration may have changed. */
    public void redraw() {
        GraphicsContext gc = getGraphicsContext2D();
        gc.setFill(Color.BLACK);
        gc.fillRect(0, 0, getWidth(), getHeight());

        Board board = game.getBoard();
        Player viewer = game.getHumanPlayer();
        Map<Continent, ContinentControl> control = new HashMap<>();
        double rowStep = cell * 0.75;
        for (int y = 0; y < board.getHeight(); y++) {
            double py = y * rowStep;
            double shift = (y % 2 != 0) ? cell / 2 : 0;
            for (int x = 0; x < board.getWidth(); x++) {
                Location loc = Location.get(x, y);
                double px = x * cell + shift;
                gc.setFill(colorOf(board, viewer, loc, control, px, py));
                // A little taller than the row step so rows don't leave gaps
                gc.fillRect(px, py, cell + 0.5, cell + 0.5);
            }
        }
        drawViewport(gc);
    }

    private Color colorOf(Board board, Player viewer, Location loc,
                          Map<Continent, ContinentControl> control, double px, double py) {
        if (viewer != null && !viewer.isExplored(loc)) {
            return UNEXPLORED;
        }
        if (!board.isLand(loc)) {
            return WATER;
        }
        Continent cont = board.getContinent(loc);
        ContinentControl cc = control.computeIfAbsent(cont, ContinentControl::of);
        List<Player> owners = cc.getOwners();
        switch (cc.getState()) {
            case FULL:
                return PlayerColors.of(owners.get(0));
            case PARTIAL:
                return PlayerColors.of(owners.get(0)).interpolate(Color.WHITE, 0.6);
            case CONTESTED: {
                int band = (int) Math.floor((px + py) / BAND);
                return PlayerColors.of(owners.get(Math.floorMod(band, owners.size())));
            }
            default:
                return LAND;
        }
    }

    /** The box showing the part of the world the map view shows. */
    private void drawViewport(GraphicsContext gc) {
        double cw = content.getWidth();
        double ch = content.getHeight();
        if (cw <= 0 || ch <= 0) {
            return;
        }
        double vw = scrollPane.getViewportBounds().getWidth();
        double vh = scrollPane.getViewportBounds().getHeight();
        double left = scrollPane.getHvalue() * Math.max(0, cw - vw);
        double top = scrollPane.getVvalue() * Math.max(0, ch - vh);
        double sx = getWidth() / cw;
        double sy = getHeight() / ch;
        gc.setStroke(VIEWPORT);
        gc.setLineWidth(1.5);
        gc.strokeRect(left * sx, top * sy, Math.min(vw, cw) * sx, Math.min(vh, ch) * sy);
    }

    /** Centre the map view on the clicked point. */
    private void recentre(MouseEvent e) {
        double cw = content.getWidth();
        double ch = content.getHeight();
        double vw = scrollPane.getViewportBounds().getWidth();
        double vh = scrollPane.getViewportBounds().getHeight();
        if (cw <= vw && ch <= vh) {
            return;
        }
        double cx = e.getX() / getWidth() * cw;
        double cy = e.getY() / getHeight() * ch;
        if (cw > vw) {
            scrollPane.setHvalue(clamp((cx - vw / 2) / (cw - vw)));
        }
        if (ch > vh) {
            scrollPane.setVvalue(clamp((cy - vh / 2) / (ch - vh)));
        }
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }
}

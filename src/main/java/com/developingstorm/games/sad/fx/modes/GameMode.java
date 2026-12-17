package com.developingstorm.games.sad.fx.modes;

import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.sad.AirRange;
import com.developingstorm.games.sad.Game;
import com.developingstorm.games.sad.Path;
import com.developingstorm.games.sad.Unit;
import com.developingstorm.games.sad.controller.GameController;
import com.developingstorm.games.sad.controller.GameQueryService;
import com.developingstorm.games.sad.fx.MapCanvas;
import com.developingstorm.games.sad.fx.UIMode;
import com.developingstorm.games.sad.fx.sprites.FxArrowSprite;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;

/**
 * Default game mode for MapCanvas.
 * Handles unit selection, dragging, and movement.
 *
 * Matches Swing's GameModeController behavior.
 */
public class GameMode extends AbstractMapCanvasMode {

    // Mouse interaction state
    private final MouseGesture gesture = new MouseGesture();
    private FxArrowSprite dragArrow;
    // Shift+drag group-select rectangle, in canvas pixels; null when not drawing
    private double[] rect;

    public GameMode(
        MapCanvas canvas,
        Game game,
        GameController controller,
        GameQueryService query
    ) {
        super(canvas, game, controller, query);
        this.dragArrow = new FxArrowSprite(javafx.scene.paint.Color.DARKGRAY);
    }

    @Override
    public UIMode getMode() {
        return UIMode.GAME;
    }

    @Override
    public void onMousePressed(MouseEvent event, Location location) {
        if (!isPrimaryButton(event)) {
            return;
        }
        if (event.isShiftDown()) {
            gesture.reset();
            rect = new double[] { event.getX(), event.getY(), event.getX(), event.getY() };
            return;
        }
        gesture.pressed(location);
    }

    @Override
    public void onMouseReleased(MouseEvent event, Location location) {
        if (!isPrimaryButton(event)) {
            return;
        }

        // Clear drag line
        showDragLine(null, null);

        if (rect != null) {
            double[] r = rect;
            rect = null;
            canvas.refresh();
            canvas.openGroupOrders(canvas.hexesInRect(r[0], r[1], event.getX(), event.getY()));
            return;
        }

        MouseGesture.Result r = gesture.released(location);
        switch (r.kind()) {
            case CLICK:
                canvas.activate(location);
                break;
            case DRAG:
                Unit dragged = MouseGesture.draggedUnit(r, query.getSelectedUnit());
                if (dragged != null && AirRange.canReach(game, dragged, location)) {
                    canvas.moveUnit(dragged, location);
                }
                // A drag that didn't start on the selected unit does nothing (never deselects)
                break;
            default:
                // The press went to another mode (attack, patrol, ...): not ours to act on
                break;
        }

        canvas.refresh();
    }

    @Override
    public void onMouseDragged(MouseEvent event, Location location) {
        if (rect != null) {
            rect[2] = event.getX();
            rect[3] = event.getY();
            canvas.refresh();
            return;
        }
        Location from = gesture.origin();
        Unit selected = query.getSelectedUnit();
        if (from == null || selected == null || !selected.getLocation().equals(from)) {
            return;
        }

        if (!location.equals(from)) {
            // Show line from mouse down location to current drag location
            dragArrow.setColor(arrowColor(AirRange.reach(game, selected, location)));
            dragArrow.setMoveCount(moveCount(selected, location));
            showDragLine(from, location);
            canvas.refresh();
        }
    }

    @Override
    public void onMouseMoved(MouseEvent event, Location location) {
        // Call super to track location
        super.onMouseMoved(event, location);
    }

    @Override
    public boolean onKeyPressed(KeyEvent event) {
        Unit selected = query.getSelectedUnit();

        switch (event.getCode()) {
            case C:
                // Center on selected unit - handled by GameView
                // GameMode doesn't handle centering (viewport concern)
                return false;
            case ESCAPE:
                // Deselect
                controller.selectUnit(null);
                return true;
            default:
                return false;
        }
    }

    @Override
    public void draw(GraphicsContext gc) {
        // Draw drag arrow if active
        if (dragArrow != null && gesture.origin() != null) {
            dragArrow.draw(gc);
        }
        if (rect != null) {
            double x = Math.min(rect[0], rect[2]), y = Math.min(rect[1], rect[3]);
            double w = Math.abs(rect[2] - rect[0]), h = Math.abs(rect[3] - rect[1]);
            gc.save();
            gc.setFill(javafx.scene.paint.Color.web("#7fd6ff", 0.12));
            gc.fillRect(x, y, w, h);
            gc.setStroke(javafx.scene.paint.Color.web("#7fd6ff"));
            gc.setLineWidth(1.5);
            gc.setLineDashes(6, 4);
            gc.strokeRect(x, y, w, h);
            gc.restore();
        }
    }

    @Override
    public void enter() {
        gesture.reset();
        rect = null;
    }

    @Override
    public void exit() {
        // Clear any drag state when leaving mode
        gesture.reset();
        rect = null;
        showDragLine(null, null);
    }

    /** Number of hexes the move to {@code to} would require, or -1 if no path exists. */
    private static int moveCount(Unit unit, Location to) {
        Path path = unit.getPath(to);
        return path == null ? -1 : path.length();
    }

    /** Drag arrow colour: grey, amber past half the fuel left, red where a plane would crash. */
    static Color arrowColor(AirRange.Reach reach) {
        return switch (reach) {
            case OK -> Color.DARKGRAY;
            case FAR -> Color.ORANGE;
            case OUT_OF_RANGE -> Color.RED;
        };
    }

    /**
     * Show or hide the drag line.
     */
    private void showDragLine(Location start, Location end) {
        if (start == null || end == null) {
            // Clear arrow
            dragArrow.setArrow(0, 0, 0, 0);
            dragArrow.setMoveCount(-1);
        } else {
            double[] startCenter = canvas.getHexCenter(start);
            double[] endCenter = canvas.getHexCenter(end);
            dragArrow.setArrow(
                startCenter[0],
                startCenter[1],
                endCenter[0],
                endCenter[1]
            );
        }
    }
}

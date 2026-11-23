package com.developingstorm.games.sad.fx.modes;

import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.sad.AirRange;
import com.developingstorm.games.sad.Game;
import com.developingstorm.games.sad.GroupOrder;
import com.developingstorm.games.sad.Unit;
import com.developingstorm.games.sad.controller.GameController;
import com.developingstorm.games.sad.controller.GameQueryService;
import com.developingstorm.games.sad.fx.MapCanvas;
import com.developingstorm.games.sad.fx.UIMode;
import java.util.ArrayList;
import java.util.List;
import javafx.scene.Cursor;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;

/**
 * Pick where a group goes: crosshair cursor, marching dashed lines from every unit to the hex
 * under the mouse, and a pulsing ring on that hex. Click sends them; Esc or right-click cancels.
 */
public class GroupMoveMode extends AbstractMapCanvasMode {

    private static final Color LINE = Color.web("#7fd6ff");
    private static final double HEX_SIDE = 24;

    private final List<Unit> units = new ArrayList<>();
    private Location hover;

    public GroupMoveMode(MapCanvas canvas, Game game, GameController controller, GameQueryService query) {
        super(canvas, game, controller, query);
    }

    @Override
    public UIMode getMode() {
        return UIMode.GROUP_MOVE;
    }

    /** Call before switching to this mode. */
    public void setUnits(List<Unit> group) {
        this.units.clear();
        this.units.addAll(group);
    }

    @Override
    public void enter() {
        this.hover = null;
        canvas.setCursor(Cursor.CROSSHAIR);
    }

    @Override
    public void exit() {
        this.units.clear();
        this.hover = null;
        canvas.setCursor(Cursor.DEFAULT);
    }

    @Override
    public void onMouseMoved(MouseEvent event, Location location) {
        super.onMouseMoved(event, location);
        this.hover = location;
    }

    @Override
    public void onMousePressed(MouseEvent event, Location location) {
        if (isSecondaryButton(event)) {
            canvas.getModeManager().switchMode(UIMode.GAME);
            return;
        }
        if (!isPrimaryButton(event) || units.isEmpty()) {
            return;
        }
        controller.issueGroupOrder(new ArrayList<>(units), GroupOrder.MOVE, location);
        canvas.getModeManager().switchMode(UIMode.GAME);
    }

    @Override
    public boolean onKeyPressed(KeyEvent event) {
        if (event.getCode() == KeyCode.ESCAPE) {
            canvas.getModeManager().switchMode(UIMode.GAME);
            return true;
        }
        return false;
    }

    @Override
    public void draw(GraphicsContext gc) {
        long now = System.currentTimeMillis();
        gc.save();
        // Mark the group
        gc.setStroke(LINE);
        gc.setLineWidth(2);
        gc.setLineDashes();
        for (Unit u : units) {
            double[] c = canvas.getHexCenter(u.getLocation());
            gc.strokeOval(c[0] - HEX_SIDE * 0.8, c[1] - HEX_SIDE * 0.8, HEX_SIDE * 1.6, HEX_SIDE * 1.6);
        }
        if (hover != null) {
            double[] t = canvas.getHexCenter(hover);
            // Marching dashes toward the target
            gc.setLineCap(StrokeLineCap.ROUND);
            gc.setLineDashes(10, 8);
            gc.setLineDashOffset(-(now / 25.0) % 18);
            for (Unit u : units) {
                AirRange.Reach reach = AirRange.reach(game, u, hover);
                gc.setStroke((reach == AirRange.Reach.OK ? LINE : GameMode.arrowColor(reach))
                    .deriveColor(0, 1, 1, 0.85));
                double[] c = canvas.getHexCenter(u.getLocation());
                gc.strokeLine(c[0], c[1], t[0], t[1]);
            }
            // Pulsing target ring
            gc.setLineDashes();
            double phase = (now % 900) / 900.0;
            double r = HEX_SIDE * (0.5 + 0.6 * phase);
            gc.setStroke(LINE.deriveColor(0, 1, 1, 1 - phase));
            gc.setLineWidth(3);
            gc.strokeOval(t[0] - r, t[1] - r, r * 2, r * 2);
            gc.setStroke(LINE);
            gc.setLineWidth(2);
            gc.strokeLine(t[0] - 6, t[1], t[0] + 6, t[1]);
            gc.strokeLine(t[0], t[1] - 6, t[0], t[1] + 6);
        }
        gc.restore();
    }
}

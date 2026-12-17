package com.developingstorm.games.sad.fx.sprites;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * JavaFX sprite for drawing arrows between two points.
 * Port of ArrowSprite from Swing version with animation support.
 */
public class FxArrowSprite extends FxSprite {

    private double tailX;
    private double tailY;
    private double headX;
    private double headY;
    private Color color;
    private double width;

    // Number of hexes the move would require; -1 hides the label
    private int moveCount = -1;

    // Animation state
    private int currentFrame;
    private int totalFrames;
    private long lastUpdate;
    private long frameRate; // milliseconds per frame

    public FxArrowSprite() {
        this(Color.DARKGRAY);
    }

    public FxArrowSprite(Color color) {
        super();
        this.color = color;
        this.width = 1.0;
        this.tailX = 0;
        this.tailY = 0;
        this.headX = 0;
        this.headY = 0;
        this.currentFrame = 0;
        this.totalFrames = 9; // Match Swing default
        this.frameRate = 200; // Match Swing rate (200ms)
        this.lastUpdate = 0;
        setZPos(2);
    }

    public void setColor(Color color) {
        this.color = color;
    }

    /** Number of hexes the move would require, shown as a badge beside the arrow head. Pass -1 to hide it. */
    public void setMoveCount(int moveCount) {
        this.moveCount = moveCount;
    }

    public void setArrow(
        double tailX,
        double tailY,
        double headX,
        double headY
    ) {
        this.tailX = tailX;
        this.tailY = tailY;
        this.headX = headX;
        this.headY = headY;
    }

    /**
     * Update animation frame based on time.
     * Call this before drawing to advance the animation.
     */
    public void updateAnimation(long currentTime) {
        if (lastUpdate == 0) {
            lastUpdate = currentTime;
        }

        if (currentTime - lastUpdate > frameRate) {
            currentFrame = (currentFrame + 1) % totalFrames;
            lastUpdate = currentTime;
        }
    }

    @Override
    public void draw(GraphicsContext gc) {
        // Save current state
        Color oldStroke = (Color) gc.getStroke();
        Color oldFill = (Color) gc.getFill();
        double oldLineWidth = gc.getLineWidth();

        // Set properties
        gc.setStroke(color);
        gc.setFill(color);
        gc.setLineWidth(width);

        // Set dashed pattern with animated offset (matching Swing: 6px dash, 3px gap, offset by currentFrame)
        gc.setLineDashOffset(currentFrame);
        gc.setLineDashes(6.0, 3.0);

        // Draw arrow line and head
        drawArrow(
            gc,
            (int) tailX,
            (int) tailY,
            (int) headX,
            (int) headY,
            15,
            10,
            0.3
        );

        // Restore state
        gc.setLineDashes(null);
        gc.setLineDashOffset(0);
        gc.setStroke(oldStroke);
        gc.setFill(oldFill);
        gc.setLineWidth(oldLineWidth);

        if (moveCount >= 0) {
            drawMoveCountBadge(gc);
        }
    }

    /** Draws a small badge with the move count, offset to the side of the arrow head. */
    private void drawMoveCountBadge(GraphicsContext gc) {
        double dx = headX - tailX;
        double dy = headY - tailY;
        double len = Math.hypot(dx, dy);
        if (len == 0) {
            return;
        }

        double ux = dx / len;
        double uy = dy / len;
        // Beside the arrow head: back along the line to the head's base, then out to the side
        double px = -uy;
        double py = ux;
        double back = 8;
        double side = 16;
        double midX = headX - ux * back + px * side;
        double midY = headY - uy * back + py * side;

        String text = String.valueOf(moveCount);
        double badgeSize = text.length() == 1 ? 14 : 18;

        gc.setFill(Color.WHITE);
        gc.setStroke(Color.BLACK);
        gc.setLineWidth(1.5);
        gc.fillOval(midX - badgeSize / 2, midY - badgeSize / 2, badgeSize, badgeSize);
        gc.strokeOval(midX - badgeSize / 2, midY - badgeSize / 2, badgeSize, badgeSize);

        gc.setFill(Color.BLACK);
        gc.setFont(
            javafx.scene.text.Font.font(
                "Arial",
                javafx.scene.text.FontWeight.BOLD,
                text.length() == 1 ? 10 : 9
            )
        );
        gc.setTextAlign(javafx.scene.text.TextAlignment.CENTER);
        gc.setTextBaseline(javafx.geometry.VPos.CENTER);
        gc.fillText(text, midX, midY);
        gc.setTextAlign(javafx.scene.text.TextAlignment.LEFT);
        gc.setTextBaseline(javafx.geometry.VPos.BASELINE);
    }

    /**
     * Draw an arrow from tail to head with arrowhead at head position.
     * Matches the algorithm from Swing ArrowSprite.
     */
    private void drawArrow(
        GraphicsContext gc,
        int xCenter,
        int yCenter,
        int x,
        int y,
        int edgeLen,
        int centerLen,
        double headAngle
    ) {
        double aDir = Math.atan2(xCenter - x, yCenter - y);

        // Draw the line
        gc.strokeLine(x, y, xCenter, yCenter);

        // Make arrow head solid
        gc.setLineDashes(null);

        // Build arrow head polygon
        double[] xPoints = new double[5];
        double[] yPoints = new double[5];

        xPoints[0] = x; // arrow tip
        yPoints[0] = y;

        xPoints[1] = x + xCor(edgeLen, aDir + headAngle);
        yPoints[1] = y + yCor(edgeLen, aDir + headAngle);

        xPoints[2] = x + xCor(centerLen, aDir);
        yPoints[2] = y + yCor(centerLen, aDir);

        xPoints[3] = x + xCor(edgeLen, aDir - headAngle);
        yPoints[3] = y + yCor(edgeLen, aDir - headAngle);

        xPoints[4] = x; // arrow tip
        yPoints[4] = y;

        // Draw and fill polygon
        gc.strokePolygon(xPoints, yPoints, 5);
        gc.fillPolygon(xPoints, yPoints, 5);
    }

    private static double yCor(int len, double dir) {
        return len * Math.cos(dir);
    }

    private static double xCor(int len, double dir) {
        return len * Math.sin(dir);
    }
}

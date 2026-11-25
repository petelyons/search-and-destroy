package com.developingstorm.games.sad.fx;

import java.io.File;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/** Launch screen: start a new game, load a saved one, or quit. */
public class SplashScreen extends StackPane {

    private static final Color BACKGROUND = Color.web("#0d1b2a");
    private static final Color HEX_LINE = Color.web("#1b3a5c");
    private static final Color ACCENT = Color.web("#7fd6ff");

    public SplashScreen(Runnable onNewGame, Runnable onLoadGame, Runnable onQuit, boolean canLoad) {
        setStyle("-fx-background-color: #0d1b2a;");

        Pane hexes = new Pane();
        Canvas canvas = new Canvas();
        canvas.widthProperty().bind(widthProperty());
        canvas.heightProperty().bind(heightProperty());
        canvas.widthProperty().addListener(o -> drawHexes(canvas));
        canvas.heightProperty().addListener(o -> drawHexes(canvas));
        hexes.getChildren().add(canvas);

        Label title = new Label("SEARCH AND DESTROY");
        title.setFont(Font.font("System", FontWeight.BOLD, 48));
        title.setTextFill(Color.WHITE);

        Label tagline = new Label("Explore. Capture. Conquer.");
        tagline.setFont(Font.font("System", 18));
        tagline.setTextFill(ACCENT);

        Button newGame = button("New Game", onNewGame);
        newGame.setDefaultButton(true);
        Button load = button("Load Saved Game", onLoadGame);
        load.setDisable(!canLoad);
        Button quit = button("Quit", onQuit);

        VBox buttons = new VBox(12, newGame, load, quit);
        buttons.setAlignment(Pos.CENTER);
        buttons.setPadding(new Insets(30, 0, 0, 0));

        VBox column = new VBox(10, title, tagline, buttons);
        column.setAlignment(Pos.CENTER);

        getChildren().addAll(hexes, column);
    }

    private static Button button(String text, Runnable action) {
        Button b = new Button(text);
        b.setPrefWidth(240);
        b.setPrefHeight(40);
        b.setFont(Font.font("System", FontWeight.SEMI_BOLD, 16));
        b.setOnAction(e -> action.run());
        return b;
    }

    /** A faint hex grid behind the title. */
    private static void drawHexes(Canvas canvas) {
        GraphicsContext gc = canvas.getGraphicsContext2D();
        double w = canvas.getWidth(), h = canvas.getHeight();
        gc.setFill(BACKGROUND);
        gc.fillRect(0, 0, w, h);
        gc.setStroke(HEX_LINE);
        gc.setLineWidth(1);
        double r = 28;
        double dx = Math.sqrt(3) * r, dy = 1.5 * r;
        double[] xs = new double[6], ys = new double[6];
        for (int row = 0; row * dy < h + r; row++) {
            double off = (row % 2) * dx / 2;
            for (int col = 0; col * dx < w + dx; col++) {
                double cx = col * dx + off, cy = row * dy;
                for (int i = 0; i < 6; i++) {
                    double a = Math.toRadians(60 * i - 30);
                    xs[i] = cx + r * Math.cos(a);
                    ys[i] = cy + r * Math.sin(a);
                }
                gc.strokePolygon(xs, ys, 6);
            }
        }
    }

    /** True when the save directory holds at least one save file. */
    static boolean hasSaves(File dir) {
        File[] files = dir.listFiles((d, name) -> name.endsWith(".sav") || name.endsWith(".json"));
        return files != null && files.length > 0;
    }
}

package encell.glidenotes;

import javafx.animation.TranslateTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextArea;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;
import javafx.beans.value.ChangeListener;
import javafx.scene.web.WebView;

public class UIManager extends Application {

    private double xOffset = 0;
    private double yOffset = 0;
    private boolean[] isResizing = {false};
    private boolean[] isDragging = {false};

    private double previousWidth;
    private double previousHeight;
    private double previousX;
    private double previousY;
    private Rectangle clip;

    private boolean[] isFullScreenMode = {false};

    private Stage primaryStage;
    private WebView hiddenWebView;

    @Override
    public void start(Stage primaryStage) {

        this.primaryStage = primaryStage;

        primaryStage.initStyle(StageStyle.TRANSPARENT);
        primaryStage.setMinWidth(800);
        primaryStage.setMinHeight(400);

        AnchorPane root = new AnchorPane();
        root.setStyle("-fx-background-color: #000000;");
        clip = new Rectangle();
        clip.setArcWidth(28);
        clip.setArcHeight(28);
        root.setClip(clip);

        Scene scene = new Scene(root);
        scene.setFill(Color.TRANSPARENT);
        primaryStage.setScene(scene);
        primaryStage.setWidth(1200);
        primaryStage.setHeight(800);

        MarkdownEditor mdEditor = new MarkdownEditor();
        root.getChildren().add(mdEditor);

        new Thread(() -> {
            try {
                Thread.sleep(2000);
                Platform.runLater(() -> {
                    System.out.println("[DEBUG] Checking editor status after 2 seconds...");
                    mdEditor.checkEditorStatus();
                });
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }).start();

        hiddenWebView = new WebView();
        hiddenWebView.setPrefSize(0, 0);
        hiddenWebView.setMinSize(0, 0);
        hiddenWebView.setMaxSize(0, 0);
        hiddenWebView.setVisible(false);
        root.getChildren().add(hiddenWebView);

        ChangeListener<Number> sizeChangeListener = (obs, oldVal, newVal) ->
                updateAnchors(mdEditor, root);
        root.widthProperty().addListener(sizeChangeListener);
        root.heightProperty().addListener(sizeChangeListener);

        updateAnchors(mdEditor, root);

        Rectangle slidingPanel = createSlidingPanel(primaryStage);
        root.getChildren().add(slidingPanel);
        AnchorPane.setLeftAnchor(slidingPanel, 0.0);
        AnchorPane.setTopAnchor(slidingPanel, 0.0);
        AnchorPane.setBottomAnchor(slidingPanel, 0.0);

        HBox controlButtons = createControlButtons(primaryStage, scene);
        root.getChildren().add(controlButtons);
        AnchorPane.setTopAnchor(controlButtons, 10.0);
        AnchorPane.setRightAnchor(controlButtons, 10.0);

        setupDrag(primaryStage, root, scene);

        setupResize(primaryStage, scene, root);

        root.prefWidthProperty().bind(scene.widthProperty());
        root.prefHeightProperty().bind(scene.heightProperty());

        scene.widthProperty().addListener((obs, oldVal, newVal) -> {
            if (clip != null) {
                clip.setWidth(newVal.doubleValue());
                clip.setHeight(primaryStage.getHeight());
            }
        });
        scene.heightProperty().addListener((obs, oldVal, newVal) -> {
            if (clip != null) {
                clip.setHeight(newVal.doubleValue());
                clip.setWidth(primaryStage.getWidth());
            }
        });

        primaryStage.show();
    }

    private void updateAnchors(Node node, AnchorPane container) {
        double width = container.getWidth();
        double height = container.getHeight();

        double topPercent = 0.05;
        double leftPercent = 0.05;
        double rightPercent = 0.05;
        double bottomPercent = 0.003;

        AnchorPane.setTopAnchor(node, topPercent * height);
        AnchorPane.setLeftAnchor(node, leftPercent * width);
        AnchorPane.setRightAnchor(node, rightPercent * width);
        AnchorPane.setBottomAnchor(node, bottomPercent * height);
    }

    public Rectangle createSlidingPanel(Stage primaryStage) {

        Rectangle panel = new Rectangle(240, primaryStage.getHeight());
        panel.setStyle("-fx-background-color: white;-fx-opacity: 0.6;");
        panel.setTranslateX(-220);

        panel.heightProperty().bind(primaryStage.heightProperty());

        TranslateTransition slideIn = new TranslateTransition(Duration.millis(200), panel);
        slideIn.setToX(0);

        TranslateTransition slideOut = new TranslateTransition(Duration.millis(200), panel);
        slideOut.setToX(-220);

        panel.setOnMouseEntered(event -> slideIn.play());
        panel.setOnMouseExited(event -> slideOut.play());

        return panel;
    }

    private void setupDrag(Stage stage, AnchorPane root, Scene scene) {
        double dragThreshold = 5;
        root.setOnMousePressed(event -> {
            if (isResizing[0]) return;
            Bounds bounds = root.getBoundsInParent();
            boolean onResizeArea = event.getX() < dragThreshold ||
                    event.getX() > bounds.getWidth() - dragThreshold ||
                    event.getY() < dragThreshold ||
                    event.getY() > bounds.getHeight() - dragThreshold;
            if (!onResizeArea) {
                xOffset = event.getScreenX() - stage.getX();
                yOffset = event.getScreenY() - stage.getY();
                isDragging[0] = true;
            }
        });

        root.setOnMouseDragged(event -> {
            if (!isDragging[0] || isResizing[0]) return;

            stage.setX(event.getScreenX() - xOffset);
            stage.setY(event.getScreenY() - yOffset);

            if (isFullScreenMode[0]) {
                isFullScreenMode[0] = false;

                clip.setArcWidth(30);
                clip.setArcHeight(30);
                scene.setFill(Color.TRANSPARENT);
            }
        });

        root.setOnMouseReleased(event -> {
            if (isDragging[0]) {
                isDragging[0] = false;
            }
        });
    }


    private void setupResize(Stage stage, Scene scene, AnchorPane root) {
        double resizeThreshold = 5;
        final double[] resizeStartX = new double[1];
        final double[] resizeStartY = new double[1];
        final double[] resizeStartWidth = new double[1];
        final double[] resizeStartHeight = new double[1];
        final String[] resizeDirection = new String[1];

        scene.addEventFilter(MouseEvent.MOUSE_MOVED, e -> {
            Bounds bounds = root.getBoundsInParent();
            double x = e.getX(), y = e.getY();
            Cursor cursor = Cursor.DEFAULT;

            if (Math.abs(x) < resizeThreshold || Math.abs(x - bounds.getWidth()) < resizeThreshold) {
                cursor = Cursor.E_RESIZE;
            } else if (Math.abs(y) < resizeThreshold || Math.abs(y - bounds.getHeight()) < resizeThreshold) {
                cursor = Cursor.N_RESIZE;
            } else if ((Math.abs(x) < resizeThreshold && Math.abs(y) < resizeThreshold) ||
                    (Math.abs(x - bounds.getWidth()) < resizeThreshold && Math.abs(y - bounds.getHeight()) < resizeThreshold)) {
                cursor = Cursor.NW_RESIZE;
            } else if ((Math.abs(x - bounds.getWidth()) < resizeThreshold && Math.abs(y) < resizeThreshold) ||
                    (Math.abs(x) < resizeThreshold && Math.abs(y - bounds.getHeight()) < resizeThreshold)) {
                cursor = Cursor.NE_RESIZE;
            } else if (Math.abs(x) < resizeThreshold && Math.abs(y - bounds.getHeight()) < resizeThreshold) {
                cursor = Cursor.SW_RESIZE;
            } else if (Math.abs(x - bounds.getWidth()) < resizeThreshold && Math.abs(y - bounds.getHeight()) < resizeThreshold) {
                cursor = Cursor.SE_RESIZE;
            }

            scene.setCursor(cursor);
        });

        scene.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
            if (e.getButton() == MouseButton.PRIMARY && !isDragging[0]) {
                Bounds bounds = root.getBoundsInParent();
                double x = e.getX(), y = e.getY();
                boolean isResizeArea =
                        Math.abs(x) < resizeThreshold ||
                                Math.abs(x - bounds.getWidth()) < resizeThreshold ||
                                Math.abs(y) < resizeThreshold ||
                                Math.abs(y - bounds.getHeight()) < resizeThreshold;

                if (isResizeArea) {
                    isResizing[0] = true;
                    resizeStartX[0] = e.getScreenX();
                    resizeStartY[0] = e.getScreenY();
                    resizeStartWidth[0] = stage.getWidth();
                    resizeStartHeight[0] = stage.getHeight();

                    if (Math.abs(x) < resizeThreshold) {
                        resizeDirection[0] = "left";
                    } else if (Math.abs(x - bounds.getWidth()) < resizeThreshold) {
                        resizeDirection[0] = "right";
                    } else if (Math.abs(y) < resizeThreshold) {
                        resizeDirection[0] = "top";
                    } else if (Math.abs(y - bounds.getHeight()) < resizeThreshold) {
                        resizeDirection[0] = "bottom";
                    } else if (Math.abs(x) < resizeThreshold && Math.abs(y) < resizeThreshold) {
                        resizeDirection[0] = "top-left";
                    } else if (Math.abs(x - bounds.getWidth()) < resizeThreshold && Math.abs(y) < resizeThreshold) {
                        resizeDirection[0] = "top-right";
                    } else if (Math.abs(x) < resizeThreshold && Math.abs(y - bounds.getHeight()) < resizeThreshold) {
                        resizeDirection[0] = "bottom-left";
                    } else if (Math.abs(x - bounds.getWidth()) < resizeThreshold && Math.abs(y - bounds.getHeight()) < resizeThreshold) {
                        resizeDirection[0] = "bottom-right";
                    }
                }
            }
        });

        scene.addEventFilter(MouseEvent.MOUSE_DRAGGED, e -> {
            if (isResizing[0] && !isDragging[0]) {
                double dx = e.getScreenX() - resizeStartX[0];
                double dy = e.getScreenY() - resizeStartY[0];
                double newWidth = resizeStartWidth[0];
                double newHeight = resizeStartHeight[0];
                double newX = stage.getX();
                double newY = stage.getY();

                switch (resizeDirection[0]) {
                    case "left":
                        newWidth = Math.max(resizeStartWidth[0] - dx, stage.getMinWidth());
                        newX = resizeStartX[0] + dx;
                        break;
                    case "right":
                        newWidth = Math.max(resizeStartWidth[0] + dx, stage.getMinWidth());
                        break;
                    case "top":
                        newHeight = Math.max(resizeStartHeight[0] - dy, stage.getMinHeight());
                        newY = resizeStartY[0] + dy;
                        break;
                    case "bottom":
                        newHeight = Math.max(resizeStartHeight[0] + dy, stage.getMinHeight());
                        break;
                    case "top-left":
                        newWidth = Math.max(resizeStartWidth[0] + dx, stage.getMinWidth());
                        newHeight = Math.max(resizeStartHeight[0] + dy, stage.getMinHeight());
                        newX = resizeStartX[0] - dx;
                        newY = resizeStartY[0] - dy;
                        break;
                    case "top-right":
                        newWidth = Math.max(resizeStartWidth[0] + dx, stage.getMinWidth());
                        newHeight = Math.max(resizeStartHeight[0] + dy, stage.getMinHeight());
                        newY = resizeStartY[0] - dy;
                        break;
                    case "bottom-left":
                        newWidth = Math.max(resizeStartWidth[0] + dx, stage.getMinWidth());
                        newHeight = Math.max(resizeStartHeight[0] + dy, stage.getMinHeight());
                        newX = resizeStartX[0] - dx;
                        break;
                    case "bottom-right":
                        newWidth = Math.max(resizeStartWidth[0] + dx, stage.getMinWidth());
                        newHeight = Math.max(resizeStartHeight[0] + dy, stage.getMinHeight());
                        break;
                }

                stage.setWidth(newWidth);
                stage.setHeight(newHeight);
                stage.setX(newX);
                stage.setY(newY);
            }
        });

        scene.addEventFilter(MouseEvent.MOUSE_RELEASED, e -> {
            if (isResizing[0]) {
                isResizing[0] = false;
                resizeDirection[0] = null;
            }
        });
    }

    public HBox createControlButtons(Stage stage, Scene scene) {
        HBox controlButtons = new HBox();
        controlButtons.setAlignment(Pos.TOP_RIGHT);
        controlButtons.setPadding(new Insets(0));
        controlButtons.setSpacing(5);

        Button minimizeButton = new Button();
        FontIcon minimizeIcon = FontIcon.of(FontAwesomeSolid.MINUS, Color.color(1, 1, 1));
        minimizeIcon.setIconSize(15);
        minimizeButton.setGraphic(minimizeIcon);
        minimizeButton.setStyle("-fx-background-color: transparent; -fx-border-radius: 90%; -fx-opacity: 0.3;");
        minimizeButton.setOnAction(e -> stage.setIconified(true));
        minimizeButton.setOnMouseEntered(e ->
                minimizeButton.setStyle("-fx-background-color: #9e9e9e; -fx-border-radius: 90%; -fx-opacity: 0.3;"));
        minimizeButton.setOnMouseExited(e ->
                minimizeButton.setStyle("-fx-background-color: transparent; -fx-border-radius: 90%; -fx-opacity: 0.3;"));

        Button closeButton = new Button();
        FontIcon closeIcon = FontIcon.of(FontAwesomeSolid.TIMES, Color.color(1, 1, 1));
        closeIcon.setIconSize(15);
        closeButton.setGraphic(closeIcon);
        closeButton.setId("close-button");
        closeButton.setStyle("-fx-background-color: transparent; -fx-border-radius: 90%; -fx-opacity: 0.3;");
        closeButton.setOnAction(e -> stage.close());
        closeButton.setOnMouseEntered(e ->
                closeButton.setStyle("-fx-background-color: #f00000; -fx-border-radius: 90%; -fx-opacity: 0.4;"));
        closeButton.setOnMouseExited(e ->
                closeButton.setStyle("-fx-background-color: transparent; -fx-border-radius: 90%; -fx-opacity: 0.3;"));

        Button fullScreenButton = new Button();
        FontIcon fullScreenIcon = FontIcon.of(FontAwesomeSolid.EXPAND, Color.color(1, 1, 1));
        fullScreenIcon.setIconSize(15);
        fullScreenButton.setGraphic(fullScreenIcon);
        fullScreenButton.setStyle("-fx-background-color: transparent; -fx-border-radius: 90%; -fx-opacity: 0.3;");

        final boolean[] isFullScreenMode = this.isFullScreenMode;

        fullScreenButton.setOnAction(e -> {
            if (isFullScreenMode[0]) {

                stage.setWidth(previousWidth);
                stage.setHeight(previousHeight);
                stage.setX(previousX);
                stage.setY(previousY);
                clip.setArcWidth(30);
                clip.setArcHeight(30);
                scene.setFill(Color.TRANSPARENT);
            } else {

                Rectangle2D visualBounds = Screen.getPrimary().getVisualBounds();

                previousWidth = stage.getWidth();
                previousHeight = stage.getHeight();
                previousX = stage.getX();
                previousY = stage.getY();

                stage.setWidth(visualBounds.getWidth());
                stage.setHeight(visualBounds.getHeight());
                stage.setX(visualBounds.getMinX());
                stage.setY(visualBounds.getMinY());

                clip.setArcWidth(0);
                clip.setArcHeight(0);
                scene.setFill(Color.BLACK);
            }
            isFullScreenMode[0] = !isFullScreenMode[0];
        });

        fullScreenButton.setOnMouseEntered(e ->
                fullScreenButton.setStyle("-fx-background-color: #9e9e9e; -fx-border-radius: 90%; -fx-opacity: 0.4;"));
        fullScreenButton.setOnMouseExited(e ->
                fullScreenButton.setStyle("-fx-background-color: transparent; -fx-border-radius: 90%; -fx-opacity: 0.3;"));
        fullScreenButton.setPrefSize(20, 20);

        minimizeButton.setPrefSize(20, 20);
        closeButton.setPrefSize(20, 20);
        controlButtons.getChildren().addAll(minimizeButton, fullScreenButton, closeButton);
        return controlButtons;
    }

    public static void main(String[] args) {
        launch(args);
    }
}
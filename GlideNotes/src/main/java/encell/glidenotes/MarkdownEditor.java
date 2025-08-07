package encell.glidenotes;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.scene.layout.BorderPane;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import netscape.javascript.JSObject;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import javafx.scene.text.Font;
import javafx.scene.paint.Color;
import org.kordamp.ikonli.javafx.FontIcon;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.animation.FadeTransition;
import javafx.util.Duration;
import javafx.scene.layout.HBox;
import javafx.scene.control.Label;
import javafx.scene.shape.Rectangle;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.control.Separator;
import javafx.scene.control.Tooltip;

import java.awt.*;
import javafx.scene.robot.Robot;
import javafx.geometry.Rectangle2D;
import javafx.scene.effect.ColorAdjust;
import javafx.geometry.Point2D;
import javafx.scene.image.WritableImage;
import javafx.scene.image.ImageView;

public class MarkdownEditor extends StackPane {
    private static final double MENU_Y_OFFSET = 37;
    private static final double MENU_X_OFFSET = 32;
    private final WebView webView;
    private final JavaBridge bridge;
    private WebEngine engine;
    private final java.util.Map<String, String> titleCache = new java.util.HashMap<>();
    private javafx.scene.control.ContextMenu currentMenu;
    private javafx.stage.Popup acrylicMenuPopup;
    private VBox acrylicMenuBox;

    private double baseWebViewW = -1;
    private double baseWebViewH = -1;
    private double baseOffsetX = 0;
    private double baseOffsetY = 0;

    final double BASE_W = 1200.0;
    final double BASE_H = 800.0;
    final double BASE_OFFSET_X = -375.0;
    final double BASE_OFFSET_Y = -95.0;

    public MarkdownEditor() {
        double radius = 18;
        double width = 900;
        double height = 650;

        Rectangle blurBg = new Rectangle(width, height);
        blurBg.setArcWidth(radius * 2);
        blurBg.setArcHeight(radius * 2);
        blurBg.setFill(Color.rgb(0, 0, 0, 1.0));
        blurBg.setEffect(new GaussianBlur(36));
        Rectangle clip = new Rectangle(width, height);
        clip.setArcWidth(radius * 2);
        clip.setArcHeight(radius * 2);
        blurBg.setClip(clip);

        BorderPane contentPane = new BorderPane();
        contentPane.setPrefSize(width, height);
        contentPane.setStyle("-fx-background-color: #000000;");

        webView = new WebView();
        webView.setStyle("-fx-background-color: transparent;");
        bridge = new JavaBridge();
        engine = webView.getEngine();

        String htmlContent = loadHtmlFromFile("markdown_editor.html");
        engine.setJavaScriptEnabled(true);
        engine.setOnAlert(event -> System.out.println("JS Alert: " + event.getData()));
        engine.getLoadWorker().exceptionProperty().addListener(
                (observable, oldValue, newValue) -> {
                    if (newValue != null) {
                        System.err.println("WebView Error: " + newValue.getMessage());
                        newValue.printStackTrace();
                    }
                }
        );
        engine.getLoadWorker().stateProperty().addListener((obs, oldState, newState) -> {
            if (newState == Worker.State.SUCCEEDED) {
                JSObject window = (JSObject) engine.executeScript("window");
                window.setMember("javaBridge", bridge);
                engine.executeScript("if(window.onJavaBridgeReady) window.onJavaBridgeReady();");
            }
        });
        Platform.runLater(() -> {
            try {
                JSObject window = (JSObject) engine.executeScript("window");
                window.call("onJavaDebugLog", "Проверка связи из Java!");
            } catch (Exception e) {
                System.err.println("Ошибка тестового вызова: " + e.getMessage());
            }
        });
        Font font = Font.loadFont(getClass().getResourceAsStream("/fonts/SFProText-Medium.ttf"), 16);
        if (font == null) {
            System.err.println("SF Pro Text не найден! Проверьте путь к файлу шрифта.");
        }
        engine.loadContent(htmlContent, "text/html");
        contentPane.setCenter(webView);
        webView.setPrefSize(Double.MAX_VALUE, Double.MAX_VALUE);
        setMinSize(0,0);
        webView.prefWidthProperty().bind(contentPane.widthProperty());
        webView.prefHeightProperty().bind(contentPane.heightProperty());

        getChildren().addAll(blurBg, contentPane);

        widthProperty().addListener((obs, oldW, newW) -> {
            blurBg.setWidth(newW.doubleValue());
            clip.setWidth(newW.doubleValue());
        });
        heightProperty().addListener((obs, oldH, newH) -> {
            blurBg.setHeight(newH.doubleValue());
            clip.setHeight(newH.doubleValue());
        });

        sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                newScene.getStylesheets().add(getClass().getResource("/apple-menu.css").toExternalForm());
                newScene.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_PRESSED, event -> {
                    if (acrylicMenuPopup != null && acrylicMenuPopup.isShowing()) {
                        acrylicMenuPopup.hide();
                    }
                });
            }
        });

        PauseTransition pause = new PauseTransition(Duration.seconds(0.5));
        pause.setOnFinished(e -> {
            JSObject window = (JSObject) engine.executeScript("window");
            window.setMember("javaBridge", bridge);
            engine.executeScript("if(window.onJavaBridgeReady) window.onJavaBridgeReady();");
        });
        pause.play();
    }

    public class JavaBridge {
        public void getPageTitleViaWebView(String url, String callback) {
            logToJS("[Java] getPageTitleViaWebView вызван для: " + url);
            Platform.runLater(() -> {
                WebEngine hiddenEngine = webView.getEngine();
                hiddenEngine.getLoadWorker().stateProperty().addListener((obs, oldState, newState) -> {
                    logToJS("[Java] WebView state: " + newState + " для " + url);
                    if (newState == Worker.State.SUCCEEDED) {
                        try {
                            String title = (String) hiddenEngine.executeScript(
                                    "document.querySelector('meta[property=\\'og:title\\']')?.content || " +
                                            "document.querySelector('meta[name=\\'twitter:title\\']')?.content || " +
                                            "document.title || " +
                                            "document.querySelector('h1')?.textContent || ''"
                            );
                            logToJS("[Java] Получен title: " + title);
                            JSObject window = (JSObject) engine.executeScript("window");
                            window.call(callback, title);
                        } catch (Exception e) {
                            logToJS("[Java] Ошибка получения title: " + e.getMessage());
                        }
                    }
                    if (newState == Worker.State.FAILED || newState == Worker.State.CANCELLED) {
                        logToJS("[Java] Ошибка загрузки страницы: " + url);
                        try {
                            JSObject window = (JSObject) engine.executeScript("window");
                            window.call(callback, url);
                        } catch (Exception e) {
                            logToJS("[Java] Ошибка вызова callback при ошибке: " + e.getMessage());
                        }
                    }
                });
                hiddenEngine.load(url);

                new Thread(() -> {
                    try {
                        Thread.sleep(7000);
                        if (hiddenEngine.getLoadWorker().getState() != Worker.State.SUCCEEDED) {
                            logToJS("[Java] Таймаут загрузки: " + url);
                            Platform.runLater(() -> {
                                try {
                                    JSObject window = (JSObject) engine.executeScript("window");
                                    window.call(callback, url);
                                } catch (Exception e) {
                                    logToJS("[Java] Ошибка вызова callback при таймауте: " + e.getMessage());
                                }
                            });
                        }
                    } catch (InterruptedException ignored) {}
                }).start();
            });
        }

        public void logToJS(String msg) {
            System.out.println("[Java->JS] logToJS: " + msg);
            Platform.runLater(() -> {
                try {
                    JSObject window = (JSObject) engine.executeScript("window");
                    window.call("onJavaDebugLog", msg);
                } catch (Exception e) {
                    System.err.println("Ошибка передачи лога в JS: " + e.getMessage());
                }
            });
        }

        public void showContextMenu(double x, double y) {
            javafx.stage.Window window = getScene().getWindow();
            showContextMenu(x, y, window.getWidth(), window.getHeight());
        }

        public void showContextMenu(double x, double y, double windowW, double windowH) {
            Platform.runLater(() -> {
                if (acrylicMenuPopup != null && acrylicMenuPopup.isShowing()) {
                    acrylicMenuPopup.hide();
                }

                if (engine.getLoadWorker().getState() != Worker.State.SUCCEEDED) {
                    System.out.println("WebView not loaded, skipping context menu");
                    return;
                }

                VBox menuBox = new VBox(6);
                menuBox.setStyle("-fx-background-color: transparent; -fx-padding: 8 0 8 0; -fx-background-radius: 12px;");
                menuBox.getChildren().add(createAcrylicMenuItem("fas-heading", "Заголовок 1", () -> engine.executeScript("window.applyEditorCommand('heading1')")));
                menuBox.getChildren().add(createAcrylicMenuItem("fas-heading", "Заголовок 2", () -> engine.executeScript("window.applyEditorCommand('heading2')")));
                menuBox.getChildren().add(createAcrylicMenuItem("fas-heading", "Заголовок 3", () -> engine.executeScript("window.applyEditorCommand('heading3')")));

                menuBox.getChildren().add(createAcrylicMenuItem("fas-bold", "Жирный текст", () -> engine.executeScript("window.applyEditorCommand('bold')")));
                menuBox.getChildren().add(createAcrylicMenuItem("fas-italic", "Курсив", () -> engine.executeScript("window.applyEditorCommand('italic')")));

                menuBox.getChildren().add(createAcrylicMenuItem("fas-list-ul", "Маркированный список",
                        () -> engine.executeScript("window.applyEditorCommand('insertUnorderedList')")));

                menuBox.getChildren().add(createAcrylicMenuItem("fas-list-ol", "Нумерованный список",
                        () -> engine.executeScript("window.applyEditorCommand('insertOrderedList')")));

                menuBox.getChildren().add(createAcrylicMenuItem("fas-quote-right", "Цитата", () -> engine.executeScript("window.applyEditorCommand('blockquote')")));
                menuBox.getChildren().add(createAcrylicMenuItem("fas-code", "Код", () -> engine.executeScript("window.applyEditorCommand('code_block')")));
                menuBox.getChildren().add(createAcrylicMenuItem("fas-minus", "Горизонтальная линия", () -> engine.executeScript("window.applyEditorCommand('hr')")));

                StackPane tempPane = new StackPane(menuBox);
                tempPane.setVisible(false);
                getChildren().add(tempPane);
                tempPane.applyCss();
                tempPane.layout();
                double menuWidth = menuBox.getWidth();
                double menuHeight = menuBox.getHeight();
                getChildren().remove(tempPane);
                if (menuWidth < 1 || menuHeight < 1) {
                    menuWidth = 220;
                    menuHeight = 340;
                }
                double screenW = windowW;
                double screenH = windowH;
                double menuX = Math.max(0, Math.min(x, screenW - menuWidth));
                double menuY = Math.max(0, Math.min(y, screenH - menuHeight));

                Point2D webViewScreen = webView.localToScreen(0, 0);
                double webViewW = webView.getWidth();
                double webViewH = webView.getHeight();

                System.out.println("[DEBUG] webViewScreen: " + webViewScreen + ", webViewW: " + webViewW + ", webViewH: " + webViewH);

                Robot robot = new Robot();
                WritableImage fullShot = robot.getScreenCapture(null, new Rectangle2D(
                        webViewScreen.getX(), webViewScreen.getY(), webViewW, webViewH
                ));
                ImageView blurView = new ImageView(fullShot);
                blurView.setEffect(new GaussianBlur(24));
                blurView.setFitWidth(webViewW);
                blurView.setFitHeight(webViewH);
                WritableImage blurredImage = blurView.snapshot(null, null);

                Point2D menuScreen = webView.localToScreen(x, y);

                int srcX = (int)(menuScreen.getX() - webViewScreen.getX() + MENU_X_OFFSET);
                int srcY = (int)(menuScreen.getY() - webViewScreen.getY() + MENU_Y_OFFSET);
                int cutW = (int)menuWidth;
                int cutH = (int)menuHeight;
                System.out.println("[DEBUG] srcX: " + srcX + ", srcY: " + srcY + ", cutW: " + cutW + ", cutH: " + cutH);

                if (srcX < 0) { cutW += srcX; srcX = 0; }
                if (srcY < 0) { cutH += srcY; srcY = 0; }
                if (srcX + cutW > blurredImage.getWidth()) cutW = (int)blurredImage.getWidth() - srcX;
                if (srcY + cutH > blurredImage.getHeight()) cutH = (int)blurredImage.getHeight() - srcY;
                if (cutW <= 0 || cutH <= 0) {
                    System.out.println("[DEBUG] cutW или cutH <= 0, меню не будет показано");
                    return;
                }
                System.out.println("[DEBUG] Итоговые srcX: " + srcX + ", srcY: " + srcY + ", cutW: " + cutW + ", cutH: " + cutH);

                boolean outOfBounds = (srcX < 0 || srcY < 0 ||
                        srcX + cutW > blurredImage.getWidth() ||
                        srcY + cutH > blurredImage.getHeight() ||
                        cutW < menuWidth * 0.7 || cutH < menuHeight * 0.7);

                ImageView bgView;

                Rectangle clipRect = new Rectangle(menuWidth, menuHeight);
                clipRect.setArcWidth(24);
                clipRect.setArcHeight(24);

                Rectangle overlay = new Rectangle(menuWidth, menuHeight);
                overlay.setFill(Color.rgb(36,36,36,0.78));
                overlay.setArcWidth(24);
                overlay.setArcHeight(24);

                StackPane menuPane;

                if (outOfBounds) {
                    // Чёрный фон
                    Rectangle blackBg = new Rectangle(menuWidth, menuHeight);
                    blackBg.setFill(Color.rgb(0,0,0,0.92));
                    bgView = new ImageView();
                    bgView.setImage(null);
                    bgView.setClip(null);
                    StackPane.setAlignment(blackBg, javafx.geometry.Pos.CENTER);
                    menuPane = new StackPane(blackBg, overlay, menuBox);
                } else {
                    // Обычный размазанный фон
                    WritableImage menuBg = new WritableImage(
                            blurredImage.getPixelReader(),
                            srcX, srcY,
                            cutW, cutH
                    );
                    bgView = new ImageView(menuBg);
                    bgView.setFitWidth(cutW);
                    bgView.setFitHeight(cutH);
                    bgView.setClip(clipRect);
                    menuPane = new StackPane(bgView, overlay, menuBox);
                }
                menuPane.setPrefSize(menuWidth, menuHeight);
                menuPane.setMaxWidth(menuWidth);
                menuPane.setMaxHeight(menuWidth);
                menuPane.setStyle("-fx-background-radius: 16px; " +
                        "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.28), 18, 0.22, 0, 4);" +
                        "-fx-border-color: #222; -fx-border-width: 1.2px; -fx-border-radius: 16px;");

                acrylicMenuPopup = new javafx.stage.Popup();
                acrylicMenuPopup.getContent().clear();
                acrylicMenuPopup.getContent().add(menuPane);
                acrylicMenuPopup.setAutoHide(true);
                acrylicMenuPopup.setHideOnEscape(true);
                acrylicMenuBox = menuBox;
                menuPane.setOpacity(0);
                FadeTransition ft = new FadeTransition(Duration.millis(160), menuPane);
                ft.setFromValue(0);
                ft.setToValue(1);
                ft.play();
                acrylicMenuPopup.show(MarkdownEditor.this.getScene().getWindow(), menuScreen.getX(), menuScreen.getY());
            });
        }

        private HBox createAcrylicMenuItem(String iconLiteral, String text, Runnable action) {
            FontIcon icon = new FontIcon(iconLiteral);
            icon.setIconSize(16);
            icon.setIconColor(Color.web("#ff0077"));
            Label label = new Label(text);
            label.setTextFill(Color.web("#e0e0e0"));
            label.setStyle("-fx-font-size: 15px; -fx-font-family: 'SF Pro Text', 'SF Pro Display', Arial, sans-serif;");
            label.setMaxWidth(160);
            label.setMinWidth(120);
            HBox hbox = new HBox(10, icon, label);
            hbox.setPrefWidth(220);
            hbox.setMinWidth(180);
            hbox.setMaxWidth(220);
            hbox.setStyle("-fx-padding: 6 24 6 24; -fx-alignment: center-left; -fx-background-color: transparent;");
            hbox.getStyleClass().add("apple-menu-item");
            hbox.setOnMouseClicked(e -> {
                if (action != null) action.run();
                if (acrylicMenuPopup != null) acrylicMenuPopup.hide();
            });
            hbox.setOnMouseEntered(e -> hbox.setStyle("-fx-background-color: rgba(255,0,119,0.13); -fx-background-radius: 8px; -fx-padding: 6 24 6 24; -fx-alignment: center-left;"));
            hbox.setOnMouseExited(e -> hbox.setStyle("-fx-background-color: transparent; -fx-padding: 6 24 6 24; -fx-alignment: center-left;"));
            return hbox;
        }
        private Separator createAcrylicSeparator() {
            Separator sep = new Separator();
            sep.setStyle("-fx-background-color: transparent; -fx-padding: 0 12 0 12;" +
                    "-fx-border-color: #222; -fx-border-width: 1.2px; -fx-opacity: 0.7;");
            return sep;
        }
    }

    private String loadHtmlFromFile(String filename) {
        try (InputStream inputStream = getClass().getResourceAsStream(filename)) {
            if (inputStream == null) {
                throw new RuntimeException("Файл не найден: " + filename);
            }
            byte[] bytes = inputStream.readAllBytes();
            String htmlContent = new String(bytes, StandardCharsets.UTF_8);
            return htmlContent;
        } catch (Exception e) {
            throw new RuntimeException("Ошибка чтения файла: " + filename, e);
        }
    }

    public String getMarkdownText() {
        return (String) webView.getEngine().executeScript("window.markdownEditor.getValue();");
    }

    public void checkEditorStatus() {
        Platform.runLater(() -> {
            try {
                JSObject window = (JSObject) engine.executeScript("window");
                if (window != null) {
                    System.out.println("[DEBUG] Editor status check: WebView loaded successfully");
                    Object editorValue = engine.executeScript("window.markdownEditor ? 'Editor ready' : 'Editor not ready'");
                    System.out.println("[DEBUG] Editor value: " + editorValue);
                } else {
                    System.out.println("[DEBUG] Editor status check: WebView not ready yet");
                }
            } catch (Exception e) {
                System.err.println("[DEBUG] Editor status check error: " + e.getMessage());
            }
        });
    }
}

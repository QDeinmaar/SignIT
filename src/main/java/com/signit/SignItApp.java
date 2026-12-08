package com.signit;

import com.signit.ui.AbstractScreenController;
import com.signit.ui.AppContext;
import com.signit.ui.BatchProcessingController;
import com.signit.ui.CyberIcons;
import com.signit.ui.DashboardController;
import com.signit.ui.HistoryController;
import com.signit.ui.KeyManagementController;
import com.signit.ui.ScreenId;
import com.signit.ui.SignDocumentController;
import com.signit.ui.VerifyDocumentController;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.EnumMap;
import java.util.Map;

/**
 * Main JavaFX application shell for SignIt.
 */
public class SignItApp extends Application {

    private final Map<ScreenId, AbstractScreenController> controllers = new EnumMap<>(ScreenId.class);
    private final Map<ScreenId, Button> navButtons = new EnumMap<>(ScreenId.class);
    private final StackPane contentArea = new StackPane();
    private final Label toastLabel = new Label();
    private final HBox toastBox = new HBox(toastLabel);
    private AppContext context;

    @Override
    public void start(Stage primaryStage) {
        context = new AppContext(primaryStage, this::navigateTo, this::showToast);

        controllers.put(ScreenId.DASHBOARD, new DashboardController(context));
        controllers.put(ScreenId.SIGN_DOCUMENT, new SignDocumentController(context));
        controllers.put(ScreenId.VERIFY_DOCUMENT, new VerifyDocumentController(context));
        controllers.put(ScreenId.KEY_MANAGEMENT, new KeyManagementController(context));
        controllers.put(ScreenId.HISTORY, new HistoryController(context));
        controllers.put(ScreenId.BATCH_PROCESSING, new BatchProcessingController(context));

        BorderPane root = new BorderPane();
        root.setLeft(buildSidebar());
        root.setCenter(buildMainArea());

        Scene scene = new Scene(root, 1220, 780);
        scene.getStylesheets().add(getClass().getResource("/styles/cyber-theme.css").toExternalForm());

        primaryStage.setTitle("SignIt — Cryptographic Document Signing & Verification");
        primaryStage.setMinWidth(1024);
        primaryStage.setMinHeight(680);
        primaryStage.setScene(scene);
        primaryStage.setOnCloseRequest(e -> context.getBatchService().shutdown());
        primaryStage.show();

        navigateTo(ScreenId.DASHBOARD);
    }

    private VBox buildSidebar() {
        VBox sidebar = new VBox(8);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(240);
        sidebar.setPadding(new Insets(22, 14, 22, 14));

        HBox brandBox = new HBox(10);
        brandBox.setAlignment(Pos.CENTER_LEFT);
        brandBox.setPadding(new Insets(0, 8, 18, 8));

        Label brandTitle = new Label("SignIt");
        brandTitle.getStyleClass().add("brand-title");
        Label brandSub = new Label("RSA-PSS // SHA-256");
        brandSub.getStyleClass().add("brand-subtitle");
        VBox brandText = new VBox(2, brandTitle, brandSub);
        brandBox.getChildren().addAll(CyberIcons.shield(), brandText);

        sidebar.getChildren().add(brandBox);

        addNavButton(sidebar, ScreenId.DASHBOARD, CyberIcons.dashboard());
        addNavButton(sidebar, ScreenId.SIGN_DOCUMENT, CyberIcons.sign());
        addNavButton(sidebar, ScreenId.VERIFY_DOCUMENT, CyberIcons.verify());
        addNavButton(sidebar, ScreenId.KEY_MANAGEMENT, CyberIcons.key());
        addNavButton(sidebar, ScreenId.HISTORY, CyberIcons.history());
        addNavButton(sidebar, ScreenId.BATCH_PROCESSING, CyberIcons.batch());

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        Label footer = new Label("Zero-Trust Local Keystore\nSQLite Audit Ledger");
        footer.getStyleClass().add("screen-subtitle");
        footer.setPadding(new Insets(8));

        sidebar.getChildren().addAll(spacer, footer);
        return sidebar;
    }

    private void addNavButton(VBox sidebar, ScreenId screenId, Node icon) {
        Button btn = new Button(screenId.getTitle(), icon);
        btn.getStyleClass().add("nav-button");
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setGraphicTextGap(12);
        btn.setOnAction(e -> navigateTo(screenId));
        navButtons.put(screenId, btn);
        sidebar.getChildren().add(btn);
    }

    private StackPane buildMainArea() {
        ScrollPane scrollPane = new ScrollPane(contentArea);
        scrollPane.setFitToWidth(true);
        scrollPane.setFitToHeight(true);

        toastBox.getStyleClass().add("toast-bar");
        toastBox.setMaxWidth(480);
        toastBox.setMaxHeight(44);
        toastBox.setAlignment(Pos.CENTER_LEFT);
        toastBox.setVisible(false);
        toastLabel.setStyle("-fx-text-fill: #F8FAFC; -fx-font-weight: bold;");

        StackPane.setAlignment(toastBox, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(toastBox, new Insets(0, 24, 24, 0));

        return new StackPane(scrollPane, toastBox);
    }

    private void navigateTo(ScreenId screenId) {
        AbstractScreenController controller = controllers.get(screenId);
        if (controller == null) {
            return;
        }
        contentArea.getChildren().setAll(controller.getView());
        navButtons.forEach((id, btn) -> {
            btn.getStyleClass().remove("nav-button-active");
            if (id == screenId) {
                btn.getStyleClass().add("nav-button-active");
            }
        });
        controller.onScreenShown();
    }

    private void showToast(String message, boolean error) {
        toastLabel.setText(message);
        toastBox.setStyle(error
                ? "-fx-border-color: #EF4444; -fx-background-color: #1F1215;"
                : "-fx-border-color: #00E5FF; -fx-background-color: #0F172A;");
        toastBox.setVisible(true);

        PauseTransition pause = new PauseTransition(Duration.seconds(3.5));
        pause.setOnFinished(e -> toastBox.setVisible(false));
        pause.play();
    }

    public static void main(String[] args) {
        launch(args);
    }
}

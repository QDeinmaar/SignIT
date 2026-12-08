package com.signit.ui;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/**
 * Abstract base class for all 6 SignIt screen controllers.
 */
public abstract class AbstractScreenController {

    protected final AppContext context;
    protected final VBox root;

    protected AbstractScreenController(AppContext context) {
        this.context = context;
        this.root = new VBox(18);
        this.root.setPadding(new Insets(24, 28, 24, 28));
    }

    public Node getView() {
        return root;
    }

    /**
     * Lifecycle hook invoked whenever the user navigates to this screen.
     */
    public void onScreenShown() {
        // Subclasses override to refresh data from SQLite
    }

    protected VBox createHeader(String titleText, String subtitleText) {
        Label title = new Label(titleText);
        title.getStyleClass().add("screen-title");

        Label subtitle = new Label(subtitleText);
        subtitle.getStyleClass().add("screen-subtitle");

        VBox header = new VBox(4, title, subtitle);
        return header;
    }

    protected VBox createCard(Node... children) {
        VBox card = new VBox(12, children);
        card.getStyleClass().add("card");
        return card;
    }
}

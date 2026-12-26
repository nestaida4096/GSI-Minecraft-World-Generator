package jp.nestaida.gsiworld;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

public final class App extends Application {
    @Override
    public void start(Stage stage) {
        var root = new BorderPane(new Label("GSI Minecraft World Generator — Phase 1"));
        root.setStyle("-fx-padding: 24; -fx-font-size: 16px;");
        stage.setTitle("GSI Minecraft World Generator");
        stage.setScene(new Scene(root, 900, 600));
        stage.show();
    }

    public static void main(String[] args) { launch(args); }
}

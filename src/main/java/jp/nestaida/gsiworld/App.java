package jp.nestaida.gsiworld;

import jp.nestaida.gsiworld.ui.WorkspacePane;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public final class App extends Application {
    @Override
    public void start(Stage stage) {
        stage.setTitle("GSI Minecraft World Generator");
        stage.setMinWidth(1040);
        stage.setMinHeight(720);
        stage.setScene(new Scene(new WorkspacePane(), 1440, 900));
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}

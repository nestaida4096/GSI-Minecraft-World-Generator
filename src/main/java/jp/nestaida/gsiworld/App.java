package jp.nestaida.gsiworld;

import jp.nestaida.gsiworld.ui.BlockConversionPane;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public final class App extends Application {
    @Override
    public void start(Stage stage) {
        stage.setTitle("GSI Minecraft World Generator");
        stage.setScene(new Scene(new BlockConversionPane(), 1200, 820));
        stage.show();
    }
    public static void main(String[] args) { launch(args); }
}

package jp.nestaida.gsiworld.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Workspace shell. Views are reused so navigation does not discard user state. */
public final class WorkspacePane extends BorderPane {
    private final StackPane content = new StackPane();
    private final BlockConversionPane conversionView = new BlockConversionPane();
    private final LayerStackPane layersView = new LayerStackPane();
    private final WorldObjectSettingsPane objectsView = new WorldObjectSettingsPane();
    private final Button conversionButton = navButton("ブロック変換");
    private final Button layersButton = navButton("レイヤー構成");
    private final Button objectsButton = navButton("地形・オブジェクト");
    private final Button[] navigation = {conversionButton, layersButton, objectsButton};

    public WorkspacePane() {
        setStyle("-fx-background-color: #f4f6fb;");
        var brand = new Label("GSI WORLD");
        brand.setStyle("-fx-text-fill: white; -fx-font-size: 17px; -fx-font-weight: 800;");
        var subtitle = new Label("WORLD GENERATOR");
        subtitle.setStyle("-fx-text-fill: #94a3b8; -fx-font-size: 9px; -fx-letter-spacing: 1.5px;");
        var section = new Label("WORKSPACE");
        section.setStyle("-fx-text-fill: #64748b; -fx-font-size: 10px; -fx-padding: 18 0 4 8;");
        var nav = new VBox(12, brand, subtitle, section, conversionButton, layersButton, objectsButton);
        nav.setPadding(new Insets(26, 16, 20, 16));
        nav.setPrefWidth(220);
        nav.setStyle("-fx-background-color: #111827;");
        setLeft(nav);

        var header = new BorderPane();
        var pageTitle = new Label("プロジェクトワークスペース");
        pageTitle.setStyle("-fx-font-size: 18px; -fx-font-weight: 700; -fx-text-fill: #172033;");
        var status = new Label("準備完了  •  Minecraft Java Edition");
        status.setStyle("-fx-text-fill: #64748b; -fx-font-size: 12px;");
        header.setLeft(pageTitle);
        header.setRight(status);
        header.setPadding(new Insets(18, 26, 18, 26));
        header.setStyle("-fx-background-color: white; -fx-border-color: transparent transparent #e2e8f0 transparent;");
        setTop(header);

        setCenter(content);
        conversionButton.setOnAction(event -> show(conversionView, conversionButton));
        layersButton.setOnAction(event -> show(layersView, layersButton));
        objectsButton.setOnAction(event -> show(objectsView, objectsButton));
        show(conversionView, conversionButton);
    }

    private void show(Node view, Button selected) {
        if (content.getChildren().size() == 1 && content.getChildren().getFirst() == view) return;
        content.getChildren().setAll(view);
        for (var button : navigation) {
            button.setStyle(button == selected
                    ? "-fx-background-color: #334155; -fx-text-fill: white; -fx-background-radius: 9; -fx-alignment: center-left; -fx-padding: 12 14;"
                    : "-fx-background-color: transparent; -fx-text-fill: #cbd5e1; -fx-background-radius: 9; -fx-alignment: center-left; -fx-padding: 12 14;");
        }
    }

    private static Button navButton(String title) {
        var button = new Button(title);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setAlignment(Pos.CENTER_LEFT);
        return button;
    }
}

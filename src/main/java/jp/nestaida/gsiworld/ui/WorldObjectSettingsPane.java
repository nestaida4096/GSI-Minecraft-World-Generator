package jp.nestaida.gsiworld.ui;

import jp.nestaida.gsiworld.feature.WorldVerticalMapping;
import jp.nestaida.gsiworld.feature.WorldObjectSettings;
import jp.nestaida.gsiworld.project.ProjectState;
import javafx.geometry.Insets;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

/** Project controls for optional map objects and one-to-one elevation placement. */
public final class WorldObjectSettingsPane extends VBox {
    private final ProjectState projectState;
    private final CheckBox buildings = new CheckBox("建物（外観のみ・内部空洞）");
    private final CheckBox roads = new CheckBox("道路");
    private final CheckBox railways = new CheckBox("鉄道線");
    private final TextField datumElevation = field("0");
    private final TextField datumY = field("0");
    private final TextField minElevation = field("0");
    private final TextField maxElevation = field("100");
    private final TextField minWorldY = field("-4096");
    private final TextField maxWorldY = field("4096");
    private final Label validation = new Label("標高範囲を入力すると高さ制限を検証します。");

    public WorldObjectSettingsPane() { this(new ProjectState()); }

    public WorldObjectSettingsPane(ProjectState projectState) {
        this.projectState = java.util.Objects.requireNonNull(projectState);
        setSpacing(18);
        setPadding(new Insets(28));
        setStyle("-fx-background-color: #f4f6fb;");
        var heading = new Label("地形・オブジェクト");
        heading.setStyle("-fx-font-size: 25px; -fx-font-weight: 700; -fx-text-fill: #172033;");
        var description = new Label("Y=0を標高0mに固定し、標高値をMinecraft Yへ直接反映します。建物・道路・鉄道は個別に有効化できます。");
        description.setStyle("-fx-text-fill: #64748b; -fx-font-size: 13px;");

        buildings.setSelected(true);
        roads.setSelected(true);
        railways.setSelected(true);
        var objectCard = new VBox(12, sectionTitle("オブジェクト表示"), buildings, roads, railways);
        styleCard(objectCard);

        var grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(12);
        datumElevation.setEditable(false); datumY.setEditable(false);
        addRow(grid, 0, "固定標高基準（m）", datumElevation);
        addRow(grid, 1, "固定 Minecraft Y", datumY);
        addRow(grid, 2, "対象標高 最小（m）", minElevation);
        addRow(grid, 3, "対象標高 最大・未満（m）", maxElevation);
        addRow(grid, 4, "ワールド最小 Y", minWorldY);
        addRow(grid, 5, "ワールド最大 Y・未満", maxWorldY);
        var heightCard = new VBox(14, sectionTitle("垂直スケールと高さ制限"), grid, validation,
                new Label("X:Y:Z = 1:1:1。Y=0は標高0mです。標準高さ範囲外のワールドには高さ制限拡張Modが必須です。"));
        styleCard(heightCard);
        validation.setWrapText(true);
        validation.setStyle("-fx-font-weight: 600; -fx-text-fill: #334155;");
        getChildren().addAll(heading, description, objectCard, heightCard);

        for (var input : new TextField[]{datumElevation, datumY, minElevation, maxElevation, minWorldY, maxWorldY}) {
            input.textProperty().addListener((observable, oldValue, newValue) -> validateHeight());
        }
        validateHeight();
    }

    public WorldObjectSettings objectSettings() {
        return new WorldObjectSettings(buildings.isSelected(), roads.isSelected(), railways.isSelected());
    }

    private void validateHeight() {
        try {
            var mapping = new WorldVerticalMapping(Double.parseDouble(datumElevation.getText()),
                    Integer.parseInt(datumY.getText()));
            projectState.setVerticalMapping(mapping);
            projectState.setObjectSettings(objectSettings());
            var result = mapping.checkRange(Double.parseDouble(minElevation.getText()),
                    Double.parseDouble(maxElevation.getText()),
                    Integer.parseInt(minWorldY.getText()), Integer.parseInt(maxWorldY.getText()));
            if (result.fits()) {
                validation.setText("範囲内: Minecraft Y " + result.minY() + " ～ " + (result.maxYExclusive() - 1));
                validation.setStyle("-fx-font-weight: 600; -fx-text-fill: #15803d;");
            } else {
                if (result.canFitWithOffset()) {
                    validation.setText("高さ制限超過: 下限側 " + result.blocksBelowLimit() + " block / 上限側 "
                            + result.blocksAboveLimit() + " block。Yオフセットは変更しません。高さ制限拡張Modが必要です。");
                } else {
                    validation.setText("垂直範囲がワールド高さを超えています（必要 " + result.requiredHeightBlocks()
                            + " block / 使用可能 " + result.availableHeightBlocks()
                            + " block）。Y オフセットでは解決できません。高さ拡張Modの対応範囲を確認してください。");
                }
                validation.setStyle("-fx-font-weight: 600; -fx-text-fill: #b45309;");
            }
        } catch (RuntimeException ex) {
            validation.setText("入力値を確認してください: " + ex.getMessage());
            validation.setStyle("-fx-font-weight: 600; -fx-text-fill: #b91c1c;");
        }
    }

    private static TextField field(String value) {
        var field = new TextField(value);
        field.setPrefColumnCount(12);
        return field;
    }

    private static Label sectionTitle(String value) {
        var label = new Label(value);
        label.setStyle("-fx-font-size: 16px; -fx-font-weight: 700; -fx-text-fill: #172033;");
        return label;
    }

    private static void addRow(GridPane grid, int row, String label, TextField field) {
        var caption = new Label(label);
        caption.setStyle("-fx-text-fill: #475569;");
        grid.add(caption, 0, row);
        grid.add(field, 1, row);
    }

    private static void styleCard(VBox card) {
        card.setPadding(new Insets(20));
        card.setStyle("-fx-background-color: white; -fx-background-radius: 14; "
                + "-fx-border-color: #e2e8f0; -fx-border-radius: 14;");
    }
}

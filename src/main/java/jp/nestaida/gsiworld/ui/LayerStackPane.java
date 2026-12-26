package jp.nestaida.gsiworld.ui;

import jp.nestaida.gsiworld.layer.*;
import jp.nestaida.gsiworld.palette.MinecraftBlockRegistry;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import java.io.File;
import java.util.UUID;

/** Editable layer stack with validation and a live vertical cross-section preview. */
public final class LayerStackPane extends VBox {
    private final ListView<LayerDefinition> layers = new ListView<>();
    private final TextField name = new TextField();
    private final TextField minY = new TextField();
    private final TextField thickness = new TextField();
    private final TextField blockState = new TextField();
    private final ComboBox<LayerKind> kind = new ComboBox<>();
    private final CheckBox enabled = new CheckBox("有効");
    private final Label validation = new Label();
    private final Canvas crossSection = new Canvas(620, 260);
    private final MinecraftBlockRegistry registry = MinecraftBlockRegistry.java1_21_1Starter();
    private LayerStack stack = new LayerStack(java.util.List.of(
            new LayerDefinition("bedrock", "岩盤", LayerKind.BEDROCK, -64, 1, "minecraft:bedrock", true),
            new LayerDefinition("foundation", "地下基礎", LayerKind.FOUNDATION, -63, 3, "minecraft:stone", true),
            new LayerDefinition("surface", "地図面", LayerKind.MAP_SURFACE, -60, 1, "minecraft:grass_block", true)
    ));

    public LayerStackPane() {
        setSpacing(14);
        setPadding(new Insets(26));
        setStyle("-fx-background-color: #f4f6fb;");
        var heading = new Label("レイヤー構成");
        heading.setStyle("-fx-font-size: 25px; -fx-font-weight: 700; -fx-text-fill: #172033;");
        var description = new Label("Y 座標と厚さを編集し、重複・隙間・高さ制限・ブロック状態を検証します。");
        description.setStyle("-fx-text-fill: #64748b;");

        layers.setItems(FXCollections.observableArrayList(stack.layers()));
        layers.setCellFactory(view -> new ListCell<>() {
            @Override protected void updateItem(LayerDefinition item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.name() + "  ·  Y " + item.minY()
                        + " ～ " + (item.maxYExclusive() - 1) + "  ·  " + item.blockState()
                        + (item.enabled() ? "" : "  (無効)"));
            }
        });
        layers.getSelectionModel().selectedItemProperty().addListener((obs, old, selected) -> loadSelection(selected));
        kind.getItems().setAll(LayerKind.values());
        var editor = new VBox(9, caption("レイヤー名"), name, caption("種類"), kind,
                caption("最小 Y"), minY, caption("厚さ"), thickness,
                caption("ブロック状態"), blockState, enabled);
        var add = new Button("追加");
        var remove = new Button("削除");
        var up = new Button("上へ");
        var down = new Button("下へ");
        var apply = new Button("変更を適用");
        var save = new Button("プリセット保存");
        var load = new Button("プリセット読込");
        add.setOnAction(e -> addLayer());
        remove.setOnAction(e -> removeLayer());
        up.setOnAction(e -> move(-1));
        down.setOnAction(e -> move(1));
        apply.setOnAction(e -> applySelection());
        save.setOnAction(e -> savePreset());
        load.setOnAction(e -> loadPreset());
        var actions = new HBox(8, add, remove, up, down, apply, save, load);
        var editorCard = new VBox(12, new Label("レイヤー一覧"), layers, new Label("選択レイヤー"), editor);
        editorCard.setPrefWidth(360);
        VBox.setVgrow(layers, Priority.ALWAYS);
        styleCard(editorCard);
        var previewCard = new VBox(12, new Label("垂直断面プレビュー"), crossSection,
                new Label("表示範囲: Minecraft 1.21.1 / Y -64 ～ 319"));
        styleCard(previewCard);
        var content = new HBox(16, editorCard, previewCard);
        HBox.setHgrow(previewCard, Priority.ALWAYS);
        validation.setWrapText(true);
        getChildren().addAll(heading, description, actions, content, validation);
        refresh();
        if (!stack.layers().isEmpty()) layers.getSelectionModel().select(0);
    }

    private void addLayer() {
        var layer = new LayerDefinition(UUID.randomUUID().toString(), "新規レイヤー",
                LayerKind.CUSTOM, -59, 1, "minecraft:stone", true);
        stack = stack.add(layer);
        refresh();
        layers.getSelectionModel().select(layer);
    }

    private void removeLayer() {
        var selected = layers.getSelectionModel().getSelectedItem();
        if (selected == null) return;
        stack = stack.remove(selected.id());
        refresh();
    }

    private void move(int direction) {
        var selected = layers.getSelectionModel().getSelectedItem();
        if (selected == null) return;
        int index = stack.layers().indexOf(selected);
        int next = index + direction;
        if (next < 0 || next >= stack.layers().size()) return;
        stack = stack.move(selected.id(), next);
        refresh();
        layers.getSelectionModel().select(next);
    }

    private void applySelection() {
        var selected = layers.getSelectionModel().getSelectedItem();
        if (selected == null) return;
        try {
            var updated = new LayerDefinition(selected.id(), name.getText(), kind.getValue(),
                    Integer.parseInt(minY.getText()), Integer.parseInt(thickness.getText()),
                    blockState.getText(), enabled.isSelected());
            stack = stack.replace(updated);
            refresh();
            layers.getSelectionModel().select(updated);
        } catch (RuntimeException ex) {
            validation.setText("入力エラー: " + ex.getMessage());
        }
    }

    private void refresh() {
        layers.getItems().setAll(stack.layers());
        var issues = stack.validate(new WorldHeightRange(-64, 320), true, registry);
        if (issues.isEmpty()) {
            validation.setText("検証成功: 重複・隙間・高さ制限・ブロック状態に問題はありません。");
            validation.setStyle("-fx-text-fill: #15803d; -fx-font-weight: 600;");
        } else {
            validation.setText(String.join("\n", issues.stream().map(i -> i.code() + ": " + i.message()).toList()));
            validation.setStyle("-fx-text-fill: #b45309; -fx-font-weight: 600;");
        }
        drawCrossSection();
    }

    private void drawCrossSection() {
        GraphicsContext g = crossSection.getGraphicsContext2D();
        g.clearRect(0, 0, crossSection.getWidth(), crossSection.getHeight());
        g.setFill(javafx.scene.paint.Color.web("#e2e8f0"));
        g.fillRect(0, 0, crossSection.getWidth(), crossSection.getHeight());
        int low = -64, high = 320;
        double scale = (crossSection.getHeight() - 24) / (high - low);
        for (var layer : stack.layers()) {
            if (!layer.enabled()) continue;
            double y = 12 + (high - layer.maxYExclusive()) * scale;
            double h = Math.max(3, layer.thickness() * scale);
            g.setFill(switch (layer.kind()) {
                case BEDROCK -> javafx.scene.paint.Color.web("#475569");
                case FOUNDATION -> javafx.scene.paint.Color.web("#a8a29e");
                case MAP_SURFACE -> javafx.scene.paint.Color.web("#65a30d");
                case CUSTOM -> javafx.scene.paint.Color.web("#0ea5e9");
            });
            g.fillRoundRect(28, y, 250, h, 5, 5);
            g.setFill(javafx.scene.paint.Color.web("#172033"));
            g.fillText(layer.name() + "  Y " + layer.minY() + "～" + (layer.maxYExclusive() - 1),
                    292, y + Math.max(12, h / 2));
        }
    }

    private void loadSelection(LayerDefinition selected) {
        if (selected == null) return;
        name.setText(selected.name());
        kind.setValue(selected.kind());
        minY.setText(Integer.toString(selected.minY()));
        thickness.setText(Integer.toString(selected.thickness()));
        blockState.setText(selected.blockState());
        enabled.setSelected(selected.enabled());
    }

    private void savePreset() {
        var chooser = new FileChooser();
        chooser.setInitialFileName("layer-stack-1.21.1.json");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON", "*.json"));
        File file = chooser.showSaveDialog(getScene().getWindow());
        if (file == null) return;
        try {
            LayerStackPresetCodec.writePreset(new LayerStackPreset(registry.minecraftVersion(), stack), file.toPath());
            validation.setText("プリセットを保存しました: " + file.getName());
        } catch (Exception ex) { validation.setText("保存エラー: " + ex.getMessage()); }
    }

    private void loadPreset() {
        var chooser = new FileChooser();
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON", "*.json"));
        File file = chooser.showOpenDialog(getScene().getWindow());
        if (file == null) return;
        try {
            var preset = LayerStackPresetCodec.readPreset(file.toPath());
            if (!registry.minecraftVersion().equals(preset.minecraftVersion())) {
                throw new IllegalArgumentException("対象 Minecraft バージョンが一致しません: " + preset.minecraftVersion());
            }
            stack = preset.stack();
            refresh();
            if (!stack.layers().isEmpty()) layers.getSelectionModel().select(0);
        } catch (Exception ex) { validation.setText("読込エラー: " + ex.getMessage()); }
    }

    private static Label caption(String value) {
        var label = new Label(value);
        label.setStyle("-fx-text-fill: #475569; -fx-font-size: 12px;");
        return label;
    }

    private static void styleCard(VBox card) {
        card.setPadding(new Insets(18));
        card.setStyle("-fx-background-color: white; -fx-background-radius: 14; "
                + "-fx-border-color: #e2e8f0; -fx-border-radius: 14;");
    }
}

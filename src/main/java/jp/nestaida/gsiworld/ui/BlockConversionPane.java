package jp.nestaida.gsiworld.ui;

import jp.nestaida.gsiworld.palette.*;
import jp.nestaida.gsiworld.project.ProjectState;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.stream.Collectors;

/** Interactive image-to-block preview and palette configuration pane. */
public final class BlockConversionPane extends BorderPane {
    private final ProjectState projectState;
    private final ComboBox<BlockConversionSettings.Mode> mode = new ComboBox<>();
    private final ComboBox<BlockPaletteMapper.Dithering> dithering = new ComboBox<>();
    private final ComboBox<String> version = new ComboBox<>();
    private final Label status = new Label("画像を読み込んでください。");
    private final ImageView preview = new ImageView();
    private final Map<String,MinecraftBlockRegistry> registries = new LinkedHashMap<>();
    private BufferedImage source;
    private BlockPalette customPalette = new BlockPalette("custom-default", BlockPalette.naturalStarter().entries());
    private Task<PreviewData> activeTask;

    public BlockConversionPane() { this(new ProjectState()); }

    public BlockConversionPane(ProjectState projectState) {
        this.projectState = java.util.Objects.requireNonNull(projectState);
        mode.getItems().setAll(BlockConversionSettings.Mode.values());
        mode.setValue(projectState.conversion().mode());
        dithering.getItems().setAll(BlockPaletteMapper.Dithering.values());
        dithering.setValue(projectState.conversion().dithering());
        var initialRegistry = MinecraftBlockRegistry.java1_21_1Starter();
        registries.put(initialRegistry.minecraftVersion(), initialRegistry);
        version.getItems().setAll(registries.keySet());
        version.setValue(projectState.conversion().targetMinecraftVersion());
        if (projectState.sourceImage() != null) source = projectState.sourceImage();
        if (projectState.conversion().mode() == BlockConversionSettings.Mode.CUSTOM) customPalette = projectState.conversion().palette();

        var open = new Button("画像を開く");
        open.setOnAction(event -> chooseImage());
        var importPalette = new Button("パレット読込");
        importPalette.setOnAction(event -> importPalette());
        var loadRegistry = new Button("レジストリ読込");
        loadRegistry.setOnAction(event -> importRegistry());
        var exportPalette = new Button("パレット保存");
        exportPalette.setOnAction(event -> exportPalette());
        mode.setOnAction(event -> { persistSettings(); updatePreview(); });
        dithering.setOnAction(event -> { persistSettings(); updatePreview(); });
        version.setOnAction(event -> { persistSettings(); updatePreview(); });

        var controls = new HBox(10, open, new Label("モード"), mode,
                new Label("ディザリング"), dithering, new Label("Minecraft"), version,
                importPalette, exportPalette, loadRegistry);
        controls.setPadding(new Insets(12));
        setTop(controls);
        preview.setPreserveRatio(true);
        preview.setSmooth(false);
        preview.setFitWidth(1100);
        preview.setFitHeight(720);
        var center = new VBox(8, preview, status);
        center.setPadding(new Insets(16));
        setCenter(center);
    }

    private void chooseImage() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("変換する地図画像を選択");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("画像", "*.png", "*.jpg", "*.jpeg"));
        File file = chooser.showOpenDialog(getScene() == null ? null : getScene().getWindow());
        if (file == null) return;
        try {
            BufferedImage loaded = ImageIO.read(file);
            if (loaded == null) throw new IllegalArgumentException("対応していない画像形式です。");
            source = loaded;
            projectState.setSourceImage(loaded, file.getAbsolutePath());
            persistSettings();
            updatePreview();
        } catch (Exception ex) {
            status.setText("画像読込エラー: " + ex.getMessage());
        }
    }

    private void importPalette() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("カスタムパレットJSONを選択");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON", "*.json"));
        File file = chooser.showOpenDialog(getScene() == null ? null : getScene().getWindow());
        if (file == null) return;
        try {
            customPalette = PaletteJsonCodec.read(file.toPath());
            mode.setValue(BlockConversionSettings.Mode.CUSTOM);
            persistSettings();
            updatePreview();
        } catch (Exception ex) {
            status.setText("パレット読込エラー: " + ex.getMessage());
        }
    }

    private void importRegistry() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("MinecraftブロックレジストリJSONを選択");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON", "*.json"));
        File file = chooser.showOpenDialog(getScene() == null ? null : getScene().getWindow());
        if (file == null) return;
        try {
            MinecraftBlockRegistry registry = MinecraftBlockRegistryCodec.read(file.toPath());
            registries.put(registry.minecraftVersion(), registry);
            version.getItems().setAll(registries.keySet());
            version.setValue(registry.minecraftVersion());
            updatePreview();
            status.setText("Minecraft " + registry.minecraftVersion() + " のブロックレジストリを読み込みました。");
        } catch (Exception ex) {
            status.setText("レジストリ読込エラー: " + ex.getMessage());
        }
    }

    private void exportPalette() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("カスタムパレットの保存先");
        chooser.setInitialFileName("block-palette.json");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON", "*.json"));
        File file = chooser.showSaveDialog(getScene() == null ? null : getScene().getWindow());
        if (file == null) return;
        try {
            PaletteJsonCodec.write(currentPalette(), file.toPath());
            status.setText("パレットを保存しました: " + file.getName());
        } catch (Exception ex) {
            status.setText("パレット保存エラー: " + ex.getMessage());
        }
    }

    private void persistSettings() {
        if (mode.getValue()!=null && dithering.getValue()!=null && version.getValue()!=null)
            projectState.setConversion(new BlockConversionSettings(mode.getValue(),currentPalette(),dithering.getValue(),version.getValue()));
    }

    private BlockPalette currentPalette() {
        return mode.getValue() == BlockConversionSettings.Mode.CUSTOM
                ? customPalette : BlockPalette.naturalStarter();
    }

    private void updatePreview() {
        if (source == null) return;
        if (activeTask != null && activeTask.isRunning()) activeTask.cancel();
        BlockPalette palette = currentPalette();
        String target = version.getValue();
        var registry = registries.get(target);
        if (registry == null) {
            status.setText("このバージョン用のブロックレジストリは未登録です: " + target);
            return;
        }
        var validation = BlockPaletteValidator.validate(palette, registry);
        if (!validation.valid()) {
            status.setText("パレット検証エラー: " + String.join(" / ", validation.errors()));
            return;
        }
        var settings = new BlockConversionSettings(mode.getValue(), palette, dithering.getValue(), target);
        projectState.setConversion(settings);
        BufferedImage previewSource = scaledForPreview(source, 1200);
        status.setText("プレビュー変換中...");
        Task<PreviewData> task = new Task<>() {
            @Override protected PreviewData call() {
                int width=previewSource.getWidth(), height=previewSource.getHeight();
                int[] argb=new int[Math.multiplyExact(width,height)];
                Map<String,PaletteEntry> byId=palette.entries().stream()
                        .collect(Collectors.toMap(PaletteEntry::blockState, entry -> entry));
                final int[] rowIndex={0};
                BlockPaletteMapper.mapRows(previewSource,settings.palette(),settings.dithering(),blocks -> {
                    int y=rowIndex[0]++;
                    for(int x=0;x<width;x++) {
                        if("minecraft:air".equals(blocks[x])) argb[y*width+x]=0;
                        else {
                            PaletteEntry entry=byId.get(blocks[x]);
                            argb[y*width+x]=0xff000000|(entry.red()<<16)|(entry.green()<<8)|entry.blue();
                        }
                    }
                }, this::isCancelled);
                return new PreviewData(width,height,argb);
            }
        };
        activeTask = task;
        task.setOnSucceeded(event -> {
            PreviewData data=task.getValue();
            WritableImage image=new WritableImage(data.width(),data.height());
            image.getPixelWriter().setPixels(0,0,data.width(),data.height(),
                    javafx.scene.image.PixelFormat.getIntArgbInstance(),data.argb(),0,data.width());
            preview.setImage(image);
            status.setText("プレビュー完了: "+data.width()+" × "+data.height()+
                    " px（縮小表示。ワールド出力用の実変換とは別処理です）");
        });
        task.setOnFailed(event -> status.setText("変換エラー: "+task.getException().getMessage()));
        Thread worker=new Thread(task,"gsi-block-preview");
        worker.setDaemon(true);
        worker.start();
    }

    private static BufferedImage scaledForPreview(BufferedImage input,int maxDimension) {
        double scale=Math.min(1.0,maxDimension/(double)Math.max(input.getWidth(),input.getHeight()));
        int width=Math.max(1,(int)Math.round(input.getWidth()*scale));
        int height=Math.max(1,(int)Math.round(input.getHeight()*scale));
        if(width==input.getWidth()&&height==input.getHeight()) return input;
        BufferedImage scaled=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics=scaled.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(input,0,0,width,height,null);
        } finally { graphics.dispose(); }
        return scaled;
    }

    private record PreviewData(int width,int height,int[] argb) {}
}

package jp.nestaida.gsiworld.ui;
import jp.nestaida.gsiworld.gsi.GsiDemAcquisitionService;import jp.nestaida.gsiworld.gsi.GsiDemRaster;
import jp.nestaida.gsiworld.project.ProjectState;import jp.nestaida.gsiworld.project.WorldProjectValidator;
import jp.nestaida.gsiworld.world.*;import javafx.concurrent.Task;import javafx.application.Platform;import javafx.geometry.Insets;
import javafx.scene.control.*;import javafx.scene.layout.HBox;import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;import java.nio.file.Path;import java.util.ArrayList;
/** Export workflow from shared project state to an Anvil world directory. */
public final class WorldExportPane extends VBox {
 private final ProjectState project;private final TextField worldName=new TextField("GSI World"),outputDirectory=new TextField();
 private final TextField minY=new TextField("-4096"),maxY=new TextField("4096");
 private final Label status=new Label("地図上で矩形範囲を選択してから生成前検証を実行してください。");
 private final ProgressBar progress=new ProgressBar(0);private final Button acquireDem=new Button("DEM取得・更新"),export=new Button("ワールド生成"),cancel=new Button("キャンセル");
 private Task<Void> activeTask;
 public WorldExportPane(ProjectState project){
  this.project=java.util.Objects.requireNonNull(project);setSpacing(16);setPadding(new Insets(28));setStyle("-fx-background-color:#f4f6fb;");
  var title=new Label("Minecraft ワールド出力");title.setStyle("-fx-font-size:25px;-fx-font-weight:700;-fx-text-fill:#172033;");
  var desc=new Label("選択範囲の地図タイルとDEMを統合し、標高0mをY=0とするAnvilワールドを出力します。");
  var choose=new Button("出力先を選択");choose.setOnAction(e->chooseDirectory());outputDirectory.setEditable(false);
  var location=new HBox(8,outputDirectory,choose);var heights=new HBox(10,new Label("最小Y"),minY,new Label("最大Y（未満）"),maxY);
  var validate=new Button("生成前検証");validate.setOnAction(e->preflight());acquireDem.setOnAction(e->startDemAcquisition());export.setOnAction(e->startExport());
  cancel.setDisable(true);cancel.setOnAction(e->{if(activeTask!=null)activeTask.cancel(true);});
  var actions=new HBox(10,acquireDem,validate,export,cancel);progress.setMaxWidth(Double.MAX_VALUE);status.setWrapText(true);
  var warning=new Label("重要：標準高さ範囲外を含むワールドを使用するには、Minecraft Java 1.21.1に対応した高さ制限拡張Modが必須です。Modなしでのロードは保証されません。DEM取得は国土地理院5A→5B→10Bの順でタイル単位にフォールバックします。");
  warning.setWrapText(true);warning.setStyle("-fx-text-fill:#92400e;-fx-background-color:#fef3c7;-fx-padding:12;-fx-background-radius:8;");
  getChildren().addAll(title,desc,caption("ワールド名"),worldName,caption("出力先フォルダー"),location,heights,actions,progress,status,warning);
  if(project.outputDirectory()!=null)outputDirectory.setText(project.outputDirectory().toString());
  worldName.setText(project.worldName());minY.setText(Integer.toString(project.minY()));maxY.setText(Integer.toString(project.maxYExclusive()));
 }
 private void chooseDirectory(){var c=new DirectoryChooser();c.setTitle("ワールド出力先フォルダー");
  var f=c.showDialog(getScene()==null?null:getScene().getWindow());if(f!=null){Path p=f.toPath().toAbsolutePath();outputDirectory.setText(p.toString());project.setOutputDirectory(p);}}
 private void syncSettings(){project.setWorldName(worldName.getText().trim());project.setHeightRange(Integer.parseInt(minY.getText().trim()),Integer.parseInt(maxY.getText().trim()));
  if(!outputDirectory.getText().isBlank())project.setOutputDirectory(Path.of(outputDirectory.getText()));}
 private void startDemAcquisition(){try{syncSettings();if(project.mapSelection()==null){status.setText("先に地図上で範囲を選択してください。");return;}
  acquireDem.setDisable(true);export.setDisable(true);
  activeTask=new Task<>(){@Override protected Void call() throws Exception{
   updateMessage("国土地理院DEMタイルを取得・復号中...");
   var raster=new GsiDemAcquisitionService(Path.of(System.getProperty("user.home"),".gsi-minecraft-world-generator","cache")).acquire(project.mapSelection());
   if(isCancelled())throw new java.util.concurrent.CancellationException("Cancelled");
   Platform.runLater(()->project.setDemRaster(raster));
   updateProgress(raster.validSampleCount(),(long)raster.width()*raster.height());
   updateMessage("DEM取得完了: "+raster.width()+"×"+raster.height()+" / 有効標高 "+raster.validSampleCount()+" / 5A "+raster.dem5aTiles()+" / 5B "+raster.dem5bTiles()+" / 10B "+raster.dem10bTiles()+" / 欠損タイル "+raster.missingTiles().size());return null;}};
  status.textProperty().bind(activeTask.messageProperty());progress.progressProperty().bind(activeTask.progressProperty());
  activeTask.setOnSucceeded(e->{unbind();acquireDem.setDisable(false);status.setText(activeTask.getMessage());});
  activeTask.setOnFailed(e->{unbind();acquireDem.setDisable(false);status.setText("DEM取得失敗: "+activeTask.getException().getMessage());});
  activeTask.setOnCancelled(e->{unbind();acquireDem.setDisable(false);status.setText("DEM取得をキャンセルしました。");});
  Thread worker=new Thread(activeTask,"gsi-dem-acquisition");worker.setDaemon(true);worker.start();
 }catch(RuntimeException ex){acquireDem.setDisable(false);export.setDisable(false);status.setText("DEM取得設定エラー: "+ex.getMessage());}}
 private void preflight(){try{syncSettings();var e=WorldProjectValidator.validate(project);
  status.setText(e.isEmpty()?"事前検証成功: 地理範囲 "+project.mapSelection().bounds()+" / DEM有効標高 "+project.demRaster().validSampleCount()+" / Y=0=標高0m"
   :"生成できません:\\n• "+String.join("\\n• ",e));}catch(RuntimeException ex){status.setText("設定エラー: "+ex.getMessage());}}
 private void startExport(){try{syncSettings();var errors=WorldProjectValidator.validate(project);
  if(!errors.isEmpty()){status.setText("生成を中止しました:\\n• "+String.join("\\n• ",errors));return;}
  GsiDemRaster dem=project.demRaster();var layers=project.layers();
  Path destination=project.outputDirectory().resolve(safeName(project.worldName()));
  int spawnY=Math.max(project.minY(),Math.min(project.maxYExclusive()-1,0));
  var settings=new WorldExportSettings(project.worldName(),dem.width(),dem.height(),project.minY(),project.maxYExclusive(),3955,"minecraft:plains",dem.width()/2,spawnY,dem.height()/2);
  activeTask=new Task<>(){@Override protected Void call() throws Exception{
   updateMessage("DEM標高を地形ブロックへ変換中...");
   var source=new DemWorldBlockSource(dem,layers,project.minY(),project.maxYExclusive(),"minecraft:grass_block","minecraft:stone");
   if(isCancelled())throw new java.util.concurrent.CancellationException("Cancelled");
   updateMessage("Anvilリージョンを書き出し中...");
   AnvilWorldExporter.export(destination,settings,source,WorldExportMetadata.unspecified(),this::isCancelled,
    (done,total)->{updateProgress(done,total);updateMessage("Anvilリージョンを書き出し中... "+done+"/"+total+" chunks");});
   updateProgress(1,1);updateMessage("生成完了: "+destination);return null;}};
  status.textProperty().bind(activeTask.messageProperty());progress.progressProperty().bind(activeTask.progressProperty());export.setDisable(true);acquireDem.setDisable(true);cancel.setDisable(false);
  activeTask.setOnSucceeded(e->{unbind();acquireDem.setDisable(false);status.setText("生成完了: "+destination);});
  activeTask.setOnFailed(e->{unbind();acquireDem.setDisable(false);Throwable t=activeTask.getException();status.setText("生成失敗: "+(t==null?"原因不明":t.getMessage()));});
  activeTask.setOnCancelled(e->{unbind();acquireDem.setDisable(false);status.setText("生成をキャンセルしました。一時ファイルは削除されます。");});
  Thread worker=new Thread(activeTask,"gsi-world-export");worker.setDaemon(true);worker.start();
 }catch(RuntimeException ex){status.setText("生成設定エラー: "+ex.getMessage());}}
 private void unbind(){status.textProperty().unbind();progress.progressProperty().unbind();export.setDisable(false);cancel.setDisable(true);}
 private static String safeName(String value){StringBuilder b=new StringBuilder();for(char c:value.trim().toCharArray())
  b.append(Character.isISOControl(c)||c=='/'||c=='\\'||c==':'||c=='*'||c=='?'||c=='"'||c=='<'||c=='>'||c=='|'?'_':c);
  String s=b.toString().trim();if(s.isBlank()||s.equals(".")||s.equals(".."))throw new IllegalArgumentException("ワールド名が無効です。");return s;}
 private static Label caption(String v){var l=new Label(v);l.setStyle("-fx-text-fill:#475569;-fx-font-size:12px;");return l;}
}
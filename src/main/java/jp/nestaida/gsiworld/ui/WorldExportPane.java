package jp.nestaida.gsiworld.ui;
import jp.nestaida.gsiworld.palette.BlockRow;import jp.nestaida.gsiworld.palette.BlockPaletteMapper;
import jp.nestaida.gsiworld.project.ProjectState;import jp.nestaida.gsiworld.project.WorldProjectValidator;
import jp.nestaida.gsiworld.world.*;import javafx.concurrent.Task;import javafx.geometry.Insets;
import javafx.scene.control.*;import javafx.scene.layout.HBox;import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;import java.nio.file.Path;import java.util.ArrayList;
/** Export workflow from shared project state to an Anvil world directory. */
public final class WorldExportPane extends VBox {
 private final ProjectState project;private final TextField worldName=new TextField("GSI World"),outputDirectory=new TextField();
 private final TextField minY=new TextField("-64"),maxY=new TextField("320");
 private final Label status=new Label("画像とレイヤーを設定してから生成前検証を実行してください。");
 private final ProgressBar progress=new ProgressBar(0);private final Button export=new Button("ワールド生成"),cancel=new Button("キャンセル");
 private Task<Void> activeTask;
 public WorldExportPane(ProjectState project){
  this.project=java.util.Objects.requireNonNull(project);setSpacing(16);setPadding(new Insets(28));setStyle("-fx-background-color:#f4f6fb;");
  var title=new Label("Minecraft ワールド出力");title.setStyle("-fx-font-size:25px;-fx-font-weight:700;-fx-text-fill:#172033;");
  var desc=new Label("画像変換結果と有効レイヤーをMinecraft Java 1.21.1のAnvil形式へ書き出します。");
  var choose=new Button("出力先を選択");choose.setOnAction(e->chooseDirectory());outputDirectory.setEditable(false);
  var location=new HBox(8,outputDirectory,choose);var heights=new HBox(10,new Label("最小Y"),minY,new Label("最大Y（未満）"),maxY);
  var validate=new Button("生成前検証");validate.setOnAction(e->preflight());export.setOnAction(e->startExport());
  cancel.setDisable(true);cancel.setOnAction(e->{if(activeTask!=null)activeTask.cancel(true);});
  var actions=new HBox(10,validate,export,cancel);progress.setMaxWidth(Double.MAX_VALUE);status.setWrapText(true);
  var warning=new Label("DEM地形、建物、道路、鉄道の実データ統合は未完了です。現在の出力対象は読み込んだ画像とレイヤー構成のみです。");
  warning.setWrapText(true);warning.setStyle("-fx-text-fill:#92400e;-fx-background-color:#fef3c7;-fx-padding:12;-fx-background-radius:8;");
  getChildren().addAll(title,desc,caption("ワールド名"),worldName,caption("出力先フォルダー"),location,heights,actions,progress,status,warning);
  if(project.outputDirectory()!=null)outputDirectory.setText(project.outputDirectory().toString());
  worldName.setText(project.worldName());minY.setText(Integer.toString(project.minY()));maxY.setText(Integer.toString(project.maxYExclusive()));
 }
 private void chooseDirectory(){var c=new DirectoryChooser();c.setTitle("ワールド出力先フォルダー");
  var f=c.showDialog(getScene()==null?null:getScene().getWindow());if(f!=null){Path p=f.toPath().toAbsolutePath();outputDirectory.setText(p.toString());project.setOutputDirectory(p);}}
 private void syncSettings(){project.setWorldName(worldName.getText().trim());project.setHeightRange(Integer.parseInt(minY.getText().trim()),Integer.parseInt(maxY.getText().trim()));
  if(!outputDirectory.getText().isBlank())project.setOutputDirectory(Path.of(outputDirectory.getText()));}
 private void preflight(){try{syncSettings();var e=WorldProjectValidator.validate(project);
  status.setText(e.isEmpty()?"事前検証成功: "+project.sourceImage().getWidth()+" × "+project.sourceImage().getHeight()+" blocks / MAP_SURFACE Y="+project.mapSurfaceY()
   :"生成できません:\n• "+String.join("\n• ",e));}catch(RuntimeException ex){status.setText("設定エラー: "+ex.getMessage());}}
 private void startExport(){try{syncSettings();var errors=WorldProjectValidator.validate(project);
  if(!errors.isEmpty()){status.setText("生成を中止しました:\n• "+String.join("\n• ",errors));return;}
  var image=project.sourceImage();var conversion=project.conversion();var layers=project.layers();int mapY=project.mapSurfaceY();
  Path destination=project.outputDirectory().resolve(safeName(project.worldName()));
  var settings=new WorldExportSettings(project.worldName(),image.getWidth(),image.getHeight(),project.minY(),project.maxYExclusive(),3955,"minecraft:plains",
   image.getWidth()/2,mapY,image.getHeight()/2);
  activeTask=new Task<>(){
   @Override protected Void call() throws Exception{
    var rows=new ArrayList<BlockRow>(image.getHeight());updateMessage("画像をブロックへ変換中...");
    BlockPaletteMapper.mapRows(image,conversion.palette(),conversion.dithering(),states->{
     if(isCancelled())throw new java.util.concurrent.CancellationException("Cancelled");
     rows.add(new BlockRow(rows.size(),states));updateProgress(rows.size(),image.getHeight()*2.0);
    },this::isCancelled);
    if(isCancelled())throw new java.util.concurrent.CancellationException("Cancelled");
    var source=new RasterWorldBlockSource(rows,layers,mapY);updateMessage("Anvilリージョンを書き出し中...");
    AnvilWorldExporter.export(destination,settings,source,WorldExportMetadata.unspecified(),this::isCancelled,
     (done,total)->updateProgress(image.getHeight()+done,image.getHeight()+total));
    updateProgress(1,1);updateMessage("生成完了: "+destination);return null;
   }
  };
  status.textProperty().bind(activeTask.messageProperty());progress.progressProperty().bind(activeTask.progressProperty());export.setDisable(true);cancel.setDisable(false);
  activeTask.setOnSucceeded(e->{unbind();status.setText("生成完了: "+destination);});
  activeTask.setOnFailed(e->{unbind();Throwable t=activeTask.getException();status.setText("生成失敗: "+(t==null?"原因不明":t.getMessage()));});
  activeTask.setOnCancelled(e->{unbind();status.setText("生成をキャンセルしました。一時ファイルは削除されます。");});
  Thread worker=new Thread(activeTask,"gsi-world-export");worker.setDaemon(true);worker.start();
 }catch(RuntimeException ex){status.setText("生成設定エラー: "+ex.getMessage());}}
 private void unbind(){status.textProperty().unbind();progress.progressProperty().unbind();export.setDisable(false);cancel.setDisable(true);}
 private static String safeName(String value){StringBuilder b=new StringBuilder();for(char c:value.trim().toCharArray())
  b.append(Character.isISOControl(c)||c=='/'||c=='\\'||c==':'||c=='*'||c=='?'||c=='"'||c=='<'||c=='>'||c=='|'?'_':c);
  String s=b.toString().trim();if(s.isBlank()||s.equals(".")||s.equals(".."))throw new IllegalArgumentException("ワールド名が無効です。");return s;}
 private static Label caption(String v){var l=new Label(v);l.setStyle("-fx-text-fill:#475569;-fx-font-size:12px;");return l;}
}
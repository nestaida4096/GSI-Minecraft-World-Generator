package jp.nestaida.gsiworld.ui;

import jp.nestaida.gsiworld.project.ProjectState;
import javafx.geometry.Insets;import javafx.geometry.Pos;import javafx.scene.Node;
import javafx.scene.control.Button;import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;import javafx.scene.layout.StackPane;import javafx.scene.layout.VBox;

/** All views share one project model and are retained between tabs. */
public final class WorkspacePane extends BorderPane {
 private final ProjectState projectState=new ProjectState();private final StackPane content=new StackPane();
 private final MapSelectionPane mapView=new MapSelectionPane(projectState);
 private final BlockConversionPane conversionView=new BlockConversionPane(projectState);
 private final LayerStackPane layersView=new LayerStackPane(projectState);
 private final WorldObjectSettingsPane objectsView=new WorldObjectSettingsPane(projectState);
 private final WorldExportPane exportView=new WorldExportPane(projectState);
 private final Button mapButton=navButton("地図範囲選択"),conversionButton=navButton("ブロック変換"),
  layersButton=navButton("レイヤー構成"),objectsButton=navButton("地形・オブジェクト"),exportButton=navButton("ワールド出力");
 private final Button[] navigation={mapButton,conversionButton,layersButton,objectsButton,exportButton};
 public WorkspacePane(){
  setStyle("-fx-background-color:#f4f6fb;");
  var brand=new Label("GSI WORLD");brand.setStyle("-fx-text-fill:white;-fx-font-size:17px;-fx-font-weight:800;");
  var subtitle=new Label("WORLD GENERATOR");subtitle.setStyle("-fx-text-fill:#94a3b8;-fx-font-size:9px;");
  var section=new Label("WORKSPACE");section.setStyle("-fx-text-fill:#64748b;-fx-font-size:10px;-fx-padding:18 0 4 8;");
  var nav=new VBox(12,brand,subtitle,section,mapButton,conversionButton,layersButton,objectsButton,exportButton);
  nav.setPadding(new Insets(26,16,20,16));nav.setPrefWidth(220);nav.setStyle("-fx-background-color:#111827;");setLeft(nav);
  var header=new BorderPane();var pageTitle=new Label("プロジェクトワークスペース");
  pageTitle.setStyle("-fx-font-size:18px;-fx-font-weight:700;-fx-text-fill:#172033;");
  var status=new Label("Minecraft Java Edition 1.21.1");status.setStyle("-fx-text-fill:#64748b;-fx-font-size:12px;");
  header.setLeft(pageTitle);header.setRight(status);header.setPadding(new Insets(18,26,18,26));
  header.setStyle("-fx-background-color:white;-fx-border-color:transparent transparent #e2e8f0 transparent;");
  setTop(header);setCenter(content);
  mapButton.setOnAction(e->show(mapView,mapButton));
  conversionButton.setOnAction(e->show(conversionView,conversionButton));
  layersButton.setOnAction(e->show(layersView,layersButton));
  objectsButton.setOnAction(e->show(objectsView,objectsButton));
  exportButton.setOnAction(e->show(exportView,exportButton));show(mapView,mapButton);
 }
 private void show(Node view,Button selected){
  if(content.getChildren().size()==1&&content.getChildren().getFirst()==view)return;
  content.getChildren().setAll(view);
  for(var b:navigation)b.setStyle(b==selected
   ?"-fx-background-color:#334155;-fx-text-fill:white;-fx-background-radius:9;-fx-alignment:center-left;-fx-padding:12 14;"
   :"-fx-background-color:transparent;-fx-text-fill:#cbd5e1;-fx-background-radius:9;-fx-alignment:center-left;-fx-padding:12 14;");
 }
 private static Button navButton(String title){var b=new Button(title);b.setMaxWidth(Double.MAX_VALUE);b.setAlignment(Pos.CENTER_LEFT);return b;}
}

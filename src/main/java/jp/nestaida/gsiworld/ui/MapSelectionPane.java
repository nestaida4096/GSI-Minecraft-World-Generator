package jp.nestaida.gsiworld.ui;

import jp.nestaida.gsiworld.geo.GeoBounds;
import jp.nestaida.gsiworld.gsi.MapSelection;
import jp.nestaida.gsiworld.project.ProjectState;
import javafx.concurrent.Worker;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.scene.web.WebView;
import netscape.javascript.JSObject;

/** Interactive GSI map with Shift-drag rectangular area selection. */
public final class MapSelectionPane extends BorderPane {
    private final ProjectState project;
    private final Label selectionLabel = new Label("地図上で Shift キーを押しながらドラッグして範囲を選択してください。");
    private final Label tileStatusLabel = new Label("地図タイルを読み込んでいます…");
    private final WebView map = new WebView();

    public MapSelectionPane(ProjectState project) {
        this.project = java.util.Objects.requireNonNull(project);
        setPadding(new Insets(18));
        var title = new Label("地図範囲の選択");
        title.setStyle("-fx-font-size:24px;-fx-font-weight:700;-fx-text-fill:#172033;");
        var hint = new Label("地理院地図上で Shift + ドラッグすると矩形範囲を選択できます。選択範囲の地図タイルと標高データを取得してワールドを生成します。");
        hint.setWrapText(true);
        selectionLabel.setWrapText(true);
        selectionLabel.setStyle("-fx-padding:10;-fx-background-color:white;-fx-background-radius:8;");
        tileStatusLabel.setWrapText(true);
        tileStatusLabel.setStyle("-fx-text-fill:#475569;-fx-font-size:11px;");
        var header = new VBox(8, title, hint, selectionLabel, tileStatusLabel);
        header.setPadding(new Insets(0, 0, 12, 0));
        setTop(header);
        map.setMinHeight(500);
        map.setContextMenuEnabled(false);
        setCenter(map);
        map.getEngine().getLoadWorker().stateProperty().addListener((o, old, state) -> {
            if (state == Worker.State.SUCCEEDED) {
                JSObject window = (JSObject) map.getEngine().executeScript("window");
                window.setMember("javaBridge", new SelectionBridge());
                map.getEngine().executeScript("if(window.attachJavaBridge)window.attachJavaBridge();");
            } else if (state == Worker.State.FAILED) {
                tileStatusLabel.setText("地図画面の初期化に失敗しました。JavaFX WebView のネットワーク接続と JavaScript 実行環境を確認してください。");
            }
        });
        map.getEngine().loadContent(html());
    }

    public final class SelectionBridge {
        public void selectionChanged(double west, double south, double east, double north, int zoom) {
            try {
                var selection = new MapSelection(new GeoBounds(west, south, east, north), zoom);
                project.setMapSelection(selection);
                selectionLabel.setText(String.format(java.util.Locale.ROOT,
                        "選択済み: W %.6f°, S %.6f°, E %.6f°, N %.6f° / zoom %d / 地図タイル概算 %d 枚",
                        west, south, east, north, zoom, selection.mapTileCount()));
            } catch (RuntimeException ex) {
                selectionLabel.setText("範囲選択エラー: " + ex.getMessage());
            }
        }

        public void tileStatus(int loaded, int failed, int pending) {
            tileStatusLabel.setText(String.format(java.util.Locale.ROOT,
                    "地図タイル: 読込成功 %d / 読込失敗 %d / 読込中 %d（失敗タイルは自動再試行します）",
                    loaded, failed, pending));
        }
    }

    private static String html() {
        return """
                <!doctype html><html><head><meta charset="utf-8">
                <meta name="viewport" content="width=device-width,initial-scale=1">
                <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css">
                <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
                <style>
                  html,body,#map{height:100%;width:100%;margin:0;overflow:hidden}
                  .leaflet-container{font:13px sans-serif;background:#e2e8f0}
                  .leaflet-tile{background:#e2e8f0}
                  .leaflet-control-attribution{font-size:10px}
                </style>
                </head><body><div id="map"></div><script>
                const map=L.map('map',{preferCanvas:true}).setView([36.0,138.0],6);
                const tileLayer=L.tileLayer('https://cyberjapandata.gsi.go.jp/xyz/std/{z}/{x}/{y}.png',{
                  minZoom:5,maxZoom:18,attribution:'<a href="https://www.gsi.go.jp/">国土地理院</a>',
                  keepBuffer:4,updateWhenIdle:true,updateWhenZooming:false
                }).addTo(map);
                let loaded=0,failed=0,pending=0;
                const pendingTiles=new Set();
                function publishTileStatus(){
                  if(window.javaBridge&&window.javaBridge.tileStatus)
                    window.javaBridge.tileStatus(loaded,failed,pending);
                }
                tileLayer.on('tileloadstart',e=>{pendingTiles.add(e.tile);pending=pendingTiles.size;publishTileStatus();});
                tileLayer.on('tileload',e=>{
                  pendingTiles.delete(e.tile);pending=pendingTiles.size;loaded++;publishTileStatus();
                });
                tileLayer.on('tileerror',e=>{
                  const tile=e.tile;
                  const retries=Number(tile.dataset.gsiRetries||'0');
                  if(retries<2){
                    tile.dataset.gsiRetries=String(retries+1);
                    setTimeout(()=>{
                      const url=new URL(tile.src);
                      url.searchParams.set('_retry',String(retries+1));
                      tile.src=url.toString();
                    },500*(retries+1));
                  }else{
                    pendingTiles.delete(tile);pending=pendingTiles.size;failed++;publishTileStatus();
                  }
                });
                let start=null,rect=null,selecting=false;
                map.on('mousedown',e=>{
                  if(!e.originalEvent.shiftKey)return;
                  selecting=true;start=e.latlng;map.dragging.disable();
                  if(rect)map.removeLayer(rect);
                  rect=L.rectangle([start,start],{
                    color:'#e11d48',weight:2,dashArray:'6 4',
                    fillColor:'#fb7185',fillOpacity:0.035,interactive:false
                  }).addTo(map);
                });
                map.on('mousemove',e=>{
                  if(selecting&&rect)rect.setBounds(L.latLngBounds(start,e.latlng));
                });
                map.on('mouseup',e=>{
                  if(!selecting||!rect)return;
                  selecting=false;map.dragging.enable();
                  const b=rect.getBounds();
                  if(Math.abs(b.getEast()-b.getWest())<0.00001||Math.abs(b.getNorth()-b.getSouth())<0.00001)return;
                  if(window.javaBridge)window.javaBridge.selectionChanged(
                    b.getWest(),b.getSouth(),b.getEast(),b.getNorth(),map.getZoom());
                });
                map.on('mouseout',()=>{if(selecting){selecting=false;map.dragging.enable();}});
                let resizeTimer=null;
                const refreshMapSize=()=>{
                  clearTimeout(resizeTimer);
                  resizeTimer=setTimeout(()=>map.invalidateSize({pan:false,animate:false}),120);
                };
                if(window.ResizeObserver){
                  new ResizeObserver(refreshMapSize).observe(document.getElementById('map'));
                }
                window.addEventListener('resize',refreshMapSize);
                window.attachJavaBridge=()=>{
                  refreshMapSize();
                  setTimeout(()=>{map.invalidateSize({pan:false});publishTileStatus();},350);
                };
                requestAnimationFrame(()=>requestAnimationFrame(refreshMapSize));
                </script></body></html>
                """;
    }
}

package jp.nestaida.gsiworld.ui;

import jp.nestaida.gsiworld.geo.GeoBounds;
import jp.nestaida.gsiworld.gsi.MapSelection;
import jp.nestaida.gsiworld.gsi.TileCoordinate;
import jp.nestaida.gsiworld.project.ProjectState;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.image.Image;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Native JavaFX GSI tile map. No WebView, JavaScript engine, Leaflet or external CDN.
 * Tiles are fetched asynchronously and painted on a Canvas; selection and navigation
 * are handled by JavaFX mouse events.
 */
public final class MapSelectionPane extends BorderPane {
    private static final int TILE_SIZE = 256;
    private static final double MAX_LAT = TileCoordinate.MAX_MERCATOR_LAT;
    private static final String TILE_URL =
            "https://cyberjapandata.gsi.go.jp/xyz/std/%d/%d/%d.png";

    private final ProjectState project;
    private final Label selectionLabel = new Label(
            "地図上で Shift キーを押しながらドラッグして範囲を選択してください。");
    private final Label tileStatusLabel = new Label("地図タイルを読み込んでいます…");
    private final Label inputStatusLabel = new Label("入力診断: 未操作");
    private long pressEvents, dragEvents, releaseEvents, scrollEvents;
    private final Canvas canvas = new Canvas();
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL).build();
    private final ExecutorService fetchPool = Executors.newFixedThreadPool(6, r -> {
        Thread t = new Thread(r, "gsi-map-tile-fetch");
        t.setDaemon(true);
        return t;
    });
    private final Map<TileCoordinate, Image> tileCache = new ConcurrentHashMap<>();
    private final Set<TileCoordinate> loading = ConcurrentHashMap.newKeySet();
    private final Set<TileCoordinate> failed = ConcurrentHashMap.newKeySet();
    private final Map<TileCoordinate, Integer> attempts = new ConcurrentHashMap<>();

    private int zoom = 6;
    private double centerX = worldSize(zoom) * (138.0 + 180.0) / 360.0;
    private double centerY = latitudeToWorldY(36.0, zoom);
    private double pressX, pressY, lastX, lastY;
    private boolean dragging, selecting;
    private double selectionStartX, selectionStartY, selectionEndX, selectionEndY;

    public MapSelectionPane(ProjectState project) {
        this.project = java.util.Objects.requireNonNull(project);
        setPadding(new Insets(18));
        var title = new Label("地図範囲の選択");
        title.setStyle("-fx-font-size:24px;-fx-font-weight:700;-fx-text-fill:#172033;");
        var hint = new Label("地理院地図上で Shift + ドラッグすると矩形範囲を選択できます。地図上のドラッグで移動、マウスホイールまたは +/- で拡大縮小します。");
        hint.setWrapText(true);
        selectionLabel.setWrapText(true);
        selectionLabel.setStyle("-fx-padding:10;-fx-background-color:white;-fx-background-radius:8;");
        tileStatusLabel.setWrapText(true);
        tileStatusLabel.setStyle("-fx-text-fill:#475569;-fx-font-size:11px;");
        inputStatusLabel.setStyle("-fx-text-fill:#0f766e;-fx-font-size:11px;");
        var header = new VBox(8, title, hint, selectionLabel, tileStatusLabel, inputStatusLabel);
        header.setPadding(new Insets(0, 0, 12, 0));
        setTop(header);

        var mapSurface = new MapSurface(canvas);
        mapSurface.setPickOnBounds(true);
        mapSurface.setFocusTraversable(true);
        var surface = new StackPane(mapSurface);
        surface.setMinHeight(500);
        surface.setStyle("-fx-background-color:#e2e8f0;");
        canvas.setMouseTransparent(true);
        canvas.widthProperty().addListener((o,a,b)->drawMap());
        canvas.heightProperty().addListener((o,a,b)->drawMap());

        var zoomIn = new Button("+");
        var zoomOut = new Button("−");
        zoomIn.setOnAction(e -> zoomAt(zoom + 1, canvas.getWidth()/2, canvas.getHeight()/2));
        zoomOut.setOnAction(e -> zoomAt(zoom - 1, canvas.getWidth()/2, canvas.getHeight()/2));
        var zoomControls = new VBox(4, zoomIn, zoomOut);
        zoomControls.setPadding(new Insets(10));
        zoomControls.setAlignment(Pos.TOP_LEFT);
        StackPane.setAlignment(zoomControls, Pos.TOP_LEFT);
        surface.getChildren().add(zoomControls);
        setCenter(surface);

        // Capture input at the viewport parent. This also receives events when JavaFX
        // hit-testing selects an empty StackPane area instead of the inner Region.
        // Zoom buttons are excluded so their clicks never start a map drag.
        surface.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
            if (isInside(e.getTarget(), zoomControls) || e.getButton() != MouseButton.PRIMARY) return;
            pressEvents++;
            var p = canvas.sceneToLocal(e.getSceneX(), e.getSceneY());
            pressX = lastX = p.getX();
            pressY = lastY = p.getY();
            selecting = e.isShiftDown();
            dragging = true;
            if (selecting) {
                selectionStartX = selectionEndX = p.getX();
                selectionStartY = selectionEndY = p.getY();
            }
            mapSurface.requestFocus();
            updateInputStatus("PRESS", p.getX(), p.getY());
        });
        surface.addEventFilter(MouseEvent.MOUSE_DRAGGED, e -> {
            if (!dragging) return;
            dragEvents++;
            var p = canvas.sceneToLocal(e.getSceneX(), e.getSceneY());
            if (selecting) {
                selectionEndX = p.getX();
                selectionEndY = p.getY();
            } else {
                centerX -= p.getX() - lastX;
                centerY -= p.getY() - lastY;
                clampCenter();
            }
            lastX = p.getX();
            lastY = p.getY();
            updateInputStatus("DRAG", p.getX(), p.getY());
            drawMap();
            e.consume();
        });
        surface.addEventFilter(MouseEvent.MOUSE_RELEASED, e -> {
            if (!dragging) return;
            releaseEvents++;
            var p = canvas.sceneToLocal(e.getSceneX(), e.getSceneY());
            dragging = false;
            if (selecting) commitSelection();
            selecting = false;
            updateInputStatus("RELEASE", p.getX(), p.getY());
            drawMap();
        });
        surface.addEventFilter(ScrollEvent.SCROLL, e -> {
            if (isInside(e.getTarget(), zoomControls)) return;
            scrollEvents++;
            var p = canvas.sceneToLocal(e.getSceneX(), e.getSceneY());
            if (e.getDeltaY() != 0) zoomAt(zoom + (e.getDeltaY() > 0 ? 1 : -1), p.getX(), p.getY());
            updateInputStatus("SCROLL", p.getX(), p.getY());
            e.consume();
        });
        drawMap();
            e.consume();
        });
        mapSurface.addEventFilter(MouseEvent.MOUSE_RELEASED, e -> {
            if (!dragging) return;
            dragging = false;
            if (selecting) commitSelection();
            selecting = false;
            drawMap();
            e.consume();
        });
        mapSurface.addEventFilter(ScrollEvent.SCROLL, e -> {
            var p = canvas.sceneToLocal(e.getSceneX(), e.getSceneY());
            if (e.getDeltaY() != 0) zoomAt(zoom + (e.getDeltaY() > 0 ? 1 : -1), p.getX(), p.getY());
            e.consume();
        });
        drawMap();
    }


    private static boolean isInside(Object target, javafx.scene.Node ancestor) {
        if (!(target instanceof javafx.scene.Node node)) return false;
        for (javafx.scene.Node current = node; current != null; current = current.getParent()) {
            if (current == ancestor) return true;
        }
        return false;
    }

    private void updateInputStatus(String event, double x, double y) {
        inputStatusLabel.setText(String.format(java.util.Locale.ROOT,
                "入力診断: %s / press=%d drag=%d release=%d scroll=%d / pointer=(%.1f, %.1f) / center=(%.1f, %.1f) / zoom=%d",
                event, pressEvents, dragEvents, releaseEvents, scrollEvents, x, y, centerX, centerY, zoom));
    }

    /** Gives the non-resizable Canvas a real, independently managed viewport. */
    private static final class MapSurface extends Region {
        private final Canvas canvas;
        private MapSurface(Canvas canvas) {
            this.canvas = canvas;
            getChildren().add(canvas);
            setMinSize(320, 320);
            setPrefSize(900, 600);
        }
        @Override protected void layoutChildren() {
            double w = Math.max(0, getWidth());
            double h = Math.max(0, getHeight());
            canvas.setWidth(w);
            canvas.setHeight(h);
        }
    }

    private void zoomAt(int nextZoom, double anchorX, double anchorY) {
        nextZoom = Math.max(5, Math.min(18, nextZoom));
        if (nextZoom == zoom) return;
        double factor = Math.pow(2, nextZoom - zoom);
        double width = canvas.getWidth(), height = canvas.getHeight();
        double worldX = centerX + anchorX - width / 2;
        double worldY = centerY + anchorY - height / 2;
        centerX = worldX * factor - anchorX + width / 2;
        centerY = worldY * factor - anchorY + height / 2;
        zoom = nextZoom;
        clampCenter();
        drawMap();
    }

    private void commitSelection() {
        double minX = Math.min(selectionStartX, selectionEndX);
        double maxX = Math.max(selectionStartX, selectionEndX);
        double minY = Math.min(selectionStartY, selectionEndY);
        double maxY = Math.max(selectionStartY, selectionEndY);
        if (maxX-minX < 3 || maxY-minY < 3) return;
        double left = centerX + minX - canvas.getWidth()/2;
        double right = centerX + maxX - canvas.getWidth()/2;
        double top = centerY + minY - canvas.getHeight()/2;
        double bottom = centerY + maxY - canvas.getHeight()/2;
        double west = worldXToLongitude(left, zoom);
        double east = worldXToLongitude(right, zoom);
        double north = worldYToLatitude(top, zoom);
        double south = worldYToLatitude(bottom, zoom);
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

    private void drawMap() {
        if (!Platform.isFxApplicationThread()) {
            Platform.runLater(this::drawMap);
            return;
        }
        double width = canvas.getWidth(), height = canvas.getHeight();
        if (width <= 0 || height <= 0) return;
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.setFill(Color.rgb(226,232,240));
        g.fillRect(0,0,width,height);
        int n = 1 << zoom;
        int minTileX = (int)Math.floor((centerX-width/2)/TILE_SIZE);
        int maxTileX = (int)Math.floor((centerX+width/2)/TILE_SIZE);
        int minTileY = Math.max(0,(int)Math.floor((centerY-height/2)/TILE_SIZE));
        int maxTileY = Math.min(n-1,(int)Math.floor((centerY+height/2)/TILE_SIZE));
        for (int ty=minTileY; ty<=maxTileY; ty++) {
            for (int tx=minTileX; tx<=maxTileX; tx++) {
                if (tx<0 || tx>=n) continue;
                var key = new TileCoordinate(zoom,tx,ty);
                double x = tx*TILE_SIZE-centerX+width/2;
                double y = ty*TILE_SIZE-centerY+height/2;
                Image image = tileCache.get(key);
                if (image != null) g.drawImage(image,x,y,TILE_SIZE,TILE_SIZE);
                else {
                    g.setFill(Color.rgb(203,213,225));
                    g.fillRect(x,y,TILE_SIZE,TILE_SIZE);
                    if (!failed.contains(key)) requestTile(key);
                }
            }
        }
        if (selecting) {
            double x=Math.min(selectionStartX,selectionEndX), y=Math.min(selectionStartY,selectionEndY);
            double w=Math.abs(selectionEndX-selectionStartX), h=Math.abs(selectionEndY-selectionStartY);
            g.setStroke(Color.web("#e11d48")); g.setLineWidth(2); g.setLineDashes(6,4);
            g.strokeRect(x,y,w,h); g.setLineDashes();
            g.setFill(Color.rgb(251,113,133,0.035)); g.fillRect(x,y,w,h);
        }
        updateTileStatus();
    }

    private void requestTile(TileCoordinate tile) {
        if (!loading.add(tile)) return;
        fetchPool.submit(() -> {
            try {
                URI uri=URI.create(TILE_URL.formatted(tile.zoom(),tile.x(),tile.y()));
                HttpRequest request=HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20))
                        .header("User-Agent","GSI-Minecraft-World-Generator/0.1")
                        .GET().build();
                HttpResponse<byte[]> response=http.send(request,HttpResponse.BodyHandlers.ofByteArray());
                if (response.statusCode()<200 || response.statusCode()>=300)
                    throw new java.io.IOException("HTTP "+response.statusCode());
                Image image=new Image(new ByteArrayInputStream(response.body()));
                if (image.isError() || image.getWidth()<=0) throw new java.io.IOException("Invalid tile image");
                Platform.runLater(() -> { tileCache.put(tile,image); loading.remove(tile); failed.remove(tile); attempts.remove(tile); drawMap(); });
            } catch (Exception ex) {
                int attempt = attempts.merge(tile, 1, Integer::sum);
                Platform.runLater(() -> { loading.remove(tile); if (attempt >= 3) failed.add(tile); updateTileStatus(); });
                if (attempt < 3) {
                    try { Thread.sleep(500L * attempt); } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); return; }
                    Platform.runLater(() -> { if (!tileCache.containsKey(tile)) requestTile(tile); });
                }
            }
        });
    }

    private void updateTileStatus() {
        tileStatusLabel.setText(String.format(java.util.Locale.ROOT,
                "地図タイル: キャッシュ %d / 読込中 %d / 取得失敗 %d / ズーム %d",
                tileCache.size(),loading.size(),failed.size(),zoom));
    }

    private void clampCenter() {
        double size=worldSize(zoom);
        centerX=Math.max(0,Math.min(size,centerX));
        centerY=Math.max(0,Math.min(size,centerY));
    }
    private static double worldSize(int z) { return TILE_SIZE * (double)(1<<z); }
    private static double latitudeToWorldY(double lat,int z) {
        lat=Math.max(-MAX_LAT,Math.min(MAX_LAT,lat));
        double sin=Math.sin(Math.toRadians(lat));
        return (0.5-Math.log((1+sin)/(1-sin))/(4*Math.PI))*worldSize(z);
    }
    private static double worldXToLongitude(double x,int z) { return x/worldSize(z)*360.0-180.0; }
    private static double worldYToLatitude(double y,int z) {
        double n=Math.PI-2*Math.PI*y/worldSize(z);
        return Math.toDegrees(Math.atan(Math.sinh(n)));
    }
}

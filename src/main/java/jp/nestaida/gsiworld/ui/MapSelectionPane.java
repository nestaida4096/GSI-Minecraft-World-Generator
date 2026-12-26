package jp.nestaida.gsiworld.ui;

import jp.nestaida.gsiworld.geo.GeoBounds;
import jp.nestaida.gsiworld.gsi.MapSelection;
import jp.nestaida.gsiworld.gsi.TileCoordinate;
import jp.nestaida.gsiworld.project.ProjectState;
import javafx.application.Platform;
import javafx.embed.swing.SwingNode;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import javax.imageio.ImageIO;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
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
 * GSI map viewport rendered and controlled by Swing/AWT.
 * Mouse navigation is handled by AWT MouseAdapter on the actual JPanel,
 * not JavaFX scene-graph event filters or Canvas hit-testing.
 */
public final class MapSelectionPane extends BorderPane {
    private static final int TILE_SIZE = 256;
    private static final double MAX_LAT = TileCoordinate.MAX_MERCATOR_LAT;
    private static final String TILE_URL =
            "https://cyberjapandata.gsi.go.jp/xyz/std/%d/%d/%d.png";

    private final ProjectState project;
    private final Label selectionLabel = new Label(
            "地図上でドラッグして移動、Shift + ドラッグで矩形範囲を選択できます。");
    private final Label tileStatusLabel = new Label("地図タイルを読み込んでいます…");
    private final SwingNode swingNode = new SwingNode();
    private final MapPanel mapPanel = new MapPanel();
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL).build();
    private final ExecutorService fetchPool = Executors.newFixedThreadPool(6, r -> {
        Thread t = new Thread(r, "gsi-map-tile-fetch");
        t.setDaemon(true);
        return t;
    });
    private final Map<TileCoordinate, BufferedImage> tileCache = new ConcurrentHashMap<>();
    private final Set<TileCoordinate> loading = ConcurrentHashMap.newKeySet();
    private final Set<TileCoordinate> failed = ConcurrentHashMap.newKeySet();
    private final Map<TileCoordinate, Integer> attempts = new ConcurrentHashMap<>();

    private int zoom = 6;
    private double centerX = worldSize(zoom) * (138.0 + 180.0) / 360.0;
    private double centerY = latitudeToWorldY(36.0, zoom);
    private boolean dragging;
    private boolean selecting;
    private int pressX, pressY, lastX, lastY;
    private int selectionStartX, selectionStartY, selectionEndX, selectionEndY;

    public MapSelectionPane(ProjectState project) {
        this.project = java.util.Objects.requireNonNull(project);
        setPadding(new Insets(18));
        var title = new Label("地図範囲の選択");
        title.setStyle("-fx-font-size:24px;-fx-font-weight:700;-fx-text-fill:#172033;");
        var hint = new Label("地理院地図を表示します。通常のドラッグで移動、Shift + ドラッグで範囲選択、ホイールまたは +/- で拡大縮小します。");
        hint.setWrapText(true);
        selectionLabel.setWrapText(true);
        selectionLabel.setStyle("-fx-padding:10;-fx-background-color:white;-fx-background-radius:8;");
        tileStatusLabel.setWrapText(true);
        tileStatusLabel.setStyle("-fx-text-fill:#475569;-fx-font-size:11px;");
        var header = new VBox(8, title, hint, selectionLabel, tileStatusLabel);
        header.setPadding(new Insets(0, 0, 12, 0));
        setTop(header);

        swingNode.setContent(mapPanel);
        var zoomIn = new Button("+");
        var zoomOut = new Button("−");
        zoomIn.setOnAction(e -> changeZoom(1));
        zoomOut.setOnAction(e -> changeZoom(-1));
        var zoomControls = new VBox(4, zoomIn, zoomOut);
        zoomControls.setPadding(new Insets(10));
        zoomControls.setAlignment(Pos.TOP_LEFT);
        var viewport = new StackPane(swingNode, zoomControls);
        viewport.setMinHeight(500);
        viewport.setStyle("-fx-background-color:#e2e8f0;");
        StackPane.setAlignment(zoomControls, Pos.TOP_LEFT);
        setCenter(viewport);

        SwingUtilities.invokeLater(() -> {
            mapPanel.setPreferredSize(new Dimension(900, 600));
            mapPanel.setFocusable(true);
            mapPanel.addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    if (!SwingUtilities.isLeftMouseButton(e)) return;
                    dragging = true;
                    selecting = e.isShiftDown();
                    pressX = lastX = e.getX();
                    pressY = lastY = e.getY();
                    if (selecting) {
                        selectionStartX = selectionEndX = e.getX();
                        selectionStartY = selectionEndY = e.getY();
                    }
                    mapPanel.requestFocusInWindow();
                }
                @Override public void mouseReleased(MouseEvent e) {
                    if (!dragging) return;
                    dragging = false;
                    if (selecting) commitSelection();
                    selecting = false;
                    mapPanel.repaint();
                }
            });
            mapPanel.addMouseMotionListener(new MouseAdapter() {
                @Override public void mouseDragged(MouseEvent e) {
                    if (!dragging) return;
                    if (selecting) {
                        selectionEndX = e.getX();
                        selectionEndY = e.getY();
                    } else {
                        centerX -= e.getX() - lastX;
                        centerY -= e.getY() - lastY;
                        clampCenter();
                    }
                    lastX = e.getX();
                    lastY = e.getY();
                    mapPanel.repaint();
                }
            });
            mapPanel.addMouseWheelListener(this::handleWheel);
            mapPanel.repaint();
        });
    }

    private void handleWheel(MouseWheelEvent e) {
        int direction = e.getWheelRotation() < 0 ? 1 : -1;
        zoomAt(zoom + direction, e.getX(), e.getY());
    }

    private void changeZoom(int delta) {
        SwingUtilities.invokeLater(() ->
                zoomAt(zoom + delta, mapPanel.getWidth() / 2, mapPanel.getHeight() / 2));
    }

    private void zoomAt(int nextZoom, int anchorX, int anchorY) {
        nextZoom = Math.max(5, Math.min(18, nextZoom));
        if (nextZoom == zoom) return;
        double factor = Math.pow(2, nextZoom - zoom);
        double width = mapPanel.getWidth(), height = mapPanel.getHeight();
        double worldX = centerX + anchorX - width / 2;
        double worldY = centerY + anchorY - height / 2;
        centerX = worldX * factor - anchorX + width / 2;
        centerY = worldY * factor - anchorY + height / 2;
        zoom = nextZoom;
        clampCenter();
        mapPanel.repaint();
    }

    private void commitSelection() {
        double minX = Math.min(selectionStartX, selectionEndX);
        double maxX = Math.max(selectionStartX, selectionEndX);
        double minY = Math.min(selectionStartY, selectionEndY);
        double maxY = Math.max(selectionStartY, selectionEndY);
        if (maxX - minX < 3 || maxY - minY < 3) return;
        double left = centerX + minX - mapPanel.getWidth() / 2.0;
        double right = centerX + maxX - mapPanel.getWidth() / 2.0;
        double top = centerY + minY - mapPanel.getHeight() / 2.0;
        double bottom = centerY + maxY - mapPanel.getHeight() / 2.0;
        double west = worldXToLongitude(left, zoom);
        double east = worldXToLongitude(right, zoom);
        double north = worldYToLatitude(top, zoom);
        double south = worldYToLatitude(bottom, zoom);
        try {
            var selection = new MapSelection(new GeoBounds(west, south, east, north), zoom);
            project.setMapSelection(selection);
            Platform.runLater(() -> selectionLabel.setText(String.format(java.util.Locale.ROOT,
                    "選択済み: W %.6f°, S %.6f°, E %.6f°, N %.6f° / zoom %d / 地図タイル概算 %d 枚",
                    west, south, east, north, zoom, selection.mapTileCount())));
        } catch (RuntimeException ex) {
            Platform.runLater(() -> selectionLabel.setText("範囲選択エラー: " + ex.getMessage()));
        }
    }

    private final class MapPanel extends JPanel {
        private MapPanel() {
            setOpaque(true);
            setBackground(new Color(226, 232, 240));
        }

        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                int width = getWidth(), height = getHeight();
                int n = 1 << zoom;
                int minTileX = (int) Math.floor((centerX - width / 2.0) / TILE_SIZE);
                int maxTileX = (int) Math.floor((centerX + width / 2.0) / TILE_SIZE);
                int minTileY = Math.max(0, (int) Math.floor((centerY - height / 2.0) / TILE_SIZE));
                int maxTileY = Math.min(n - 1, (int) Math.floor((centerY + height / 2.0) / TILE_SIZE));
                for (int ty = minTileY; ty <= maxTileY; ty++) {
                    for (int tx = minTileX; tx <= maxTileX; tx++) {
                        if (tx < 0 || tx >= n) continue;
                        var key = new TileCoordinate(zoom, tx, ty);
                        int x = (int) Math.round(tx * TILE_SIZE - centerX + width / 2.0);
                        int y = (int) Math.round(ty * TILE_SIZE - centerY + height / 2.0);
                        BufferedImage image = tileCache.get(key);
                        if (image != null) g.drawImage(image, x, y, TILE_SIZE, TILE_SIZE, null);
                        else {
                            g.setColor(new Color(203, 213, 225));
                            g.fillRect(x, y, TILE_SIZE, TILE_SIZE);
                            if (!failed.contains(key)) requestTile(key);
                        }
                    }
                }
                if (selecting) {
                    int x = Math.min(selectionStartX, selectionEndX);
                    int y = Math.min(selectionStartY, selectionEndY);
                    int w = Math.abs(selectionEndX - selectionStartX);
                    int h = Math.abs(selectionEndY - selectionStartY);
                    g.setColor(new Color(225, 29, 72));
                    g.setStroke(new BasicStroke(2, BasicStroke.CAP_BUTT,
                            BasicStroke.JOIN_MITER, 10, new float[]{6, 4}, 0));
                    g.drawRect(x, y, w, h);
                    g.setColor(new Color(251, 113, 133, 35));
                    g.fillRect(x, y, w, h);
                }
            } finally {
                g.dispose();
            }
        }
    }

    private void requestTile(TileCoordinate tile) {
        if (!loading.add(tile)) return;
        fetchPool.submit(() -> {
            try {
                URI uri = URI.create(TILE_URL.formatted(tile.zoom(), tile.x(), tile.y()));
                HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20))
                        .header("User-Agent", "GSI-Minecraft-World-Generator/0.1").GET().build();
                HttpResponse<byte[]> response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
                if (response.statusCode() < 200 || response.statusCode() >= 300)
                    throw new java.io.IOException("HTTP " + response.statusCode());
                BufferedImage image = ImageIO.read(new ByteArrayInputStream(response.body()));
                if (image == null) throw new java.io.IOException("Invalid tile image");
                tileCache.put(tile, image);
                loading.remove(tile);
                failed.remove(tile);
                attempts.remove(tile);
                SwingUtilities.invokeLater(mapPanel::repaint);
                updateTileStatus();
            } catch (Exception ex) {
                int attempt = attempts.merge(tile, 1, Integer::sum);
                loading.remove(tile);
                if (attempt >= 3) failed.add(tile);
                updateTileStatus();
                if (attempt < 3) {
                    try { Thread.sleep(500L * attempt); }
                    catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                    if (!tileCache.containsKey(tile)) requestTile(tile);
                }
            }
        });
    }

    private void updateTileStatus() {
        Platform.runLater(() -> tileStatusLabel.setText(String.format(java.util.Locale.ROOT,
                "地図タイル: キャッシュ %d / 読込中 %d / 取得失敗 %d / ズーム %d",
                tileCache.size(), loading.size(), failed.size(), zoom)));
    }

    private void clampCenter() {
        double size = worldSize(zoom);
        centerX = Math.max(0, Math.min(size, centerX));
        centerY = Math.max(0, Math.min(size, centerY));
    }

    private static double worldSize(int z) { return TILE_SIZE * (double) (1 << z); }

    private static double latitudeToWorldY(double lat, int z) {
        lat = Math.max(-MAX_LAT, Math.min(MAX_LAT, lat));
        double sin = Math.sin(Math.toRadians(lat));
        return (0.5 - Math.log((1 + sin) / (1 - sin)) / (4 * Math.PI)) * worldSize(z);
    }

    private static double worldXToLongitude(double x, int z) {
        return x / worldSize(z) * 360.0 - 180.0;
    }

    private static double worldYToLatitude(double y, int z) {
        double n = Math.PI - 2 * Math.PI * y / worldSize(z);
        return Math.toDegrees(Math.atan(Math.sinh(n)));
    }
}

package jp.nestaida.gsiworld.world;

import jp.nestaida.gsiworld.layer.LayerKind;
import jp.nestaida.gsiworld.layer.LayerStack;
import jp.nestaida.gsiworld.palette.BlockRow;
import java.util.Comparator;
import java.util.List;

/**
 * Bridges streamed raster block rows and the vertical layer stack to the
 * Anvil block-source API. Raster row index is Minecraft Z; column index is X.
 */
public final class RasterWorldBlockSource implements WorldBlockSource {
    private final List<BlockRow> rows;
    private final LayerStack layers;
    private final int mapY;
    private final int width;

    public RasterWorldBlockSource(List<BlockRow> rows, LayerStack layers, int mapY) {
        if (rows == null || rows.isEmpty() || layers == null)
            throw new IllegalArgumentException("Raster rows and layer stack are required");
        this.rows = List.copyOf(rows);
        this.layers = layers;
        this.mapY = mapY;
        this.width = this.rows.getFirst().blockStates().length;
        if (width < 1) throw new IllegalArgumentException("Raster width must be positive");
        for (int z = 0; z < this.rows.size(); z++) {
            BlockRow row = this.rows.get(z);
            if (row.y() != z || row.blockStates().length != width)
                throw new IllegalArgumentException("Raster rows must be contiguous, zero-based and equal width");
        }
        validateVerticalContract();
    }

    private void validateVerticalContract() {
        var enabled = layers.layers().stream().filter(layer -> layer.enabled())
                .sorted(Comparator.comparingInt(layer -> layer.minY())).toList();
        var mapLayers = enabled.stream().filter(layer -> layer.kind() == LayerKind.MAP_SURFACE).toList();
        if (mapLayers.size() != 1) {
            throw new IllegalArgumentException("Exactly one enabled MAP_SURFACE layer is required for raster export");
        }
        var surface = mapLayers.getFirst();
        if (surface.minY() != mapY || surface.thickness() != 1) {
            throw new IllegalArgumentException("Raster mapY (" + mapY
                    + ") must equal the one-block MAP_SURFACE layer Y (" + surface.minY()
                    + "); map surface thickness must be 1");
        }
        if (enabled.getLast() != surface) {
            throw new IllegalArgumentException("MAP_SURFACE must be the highest enabled layer");
        }
        for (int i = 1; i < enabled.size(); i++) {
            var previous = enabled.get(i - 1);
            var current = enabled.get(i);
            if (current.minY() < previous.maxYExclusive()) {
                throw new IllegalArgumentException("Enabled layers overlap: " + previous.name() + " / " + current.name());
            }
            if (current.minY() > previous.maxYExclusive()) {
                throw new IllegalArgumentException("Enabled layer gap: " + previous.name() + " / " + current.name());
            }
        }
        long bedrockCount = enabled.stream().filter(layer -> layer.kind() == LayerKind.BEDROCK).count();
        if (bedrockCount != 1 || enabled.getFirst().kind() != LayerKind.BEDROCK) {
            throw new IllegalArgumentException("Exactly one BEDROCK layer must be the lowest enabled layer");
        }
    }

    public int width() { return width; }
    public int depth() { return rows.size(); }
    public int mapY() { return mapY; }

    @Override
    public String blockStateAt(int x, int y, int z) {
        if (x < 0 || x >= width || z < 0 || z >= rows.size()) return null;
        if (y == mapY) return rows.get(z).blockStates()[x];
        if (y < mapY) return layers.blockStateAt(y).orElse(null);
        return null;
    }
}

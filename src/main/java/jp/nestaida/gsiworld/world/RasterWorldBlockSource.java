package jp.nestaida.gsiworld.world;

import jp.nestaida.gsiworld.layer.LayerStack;
import jp.nestaida.gsiworld.palette.BlockRow;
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

package jp.nestaida.gsiworld.gsi;

import jp.nestaida.gsiworld.geo.GeoBounds;

/** A user-selected geographic rectangle on the GSI map. */
public record MapSelection(GeoBounds bounds, int zoom) {
    public MapSelection {
        if (bounds == null) throw new IllegalArgumentException("Geographic bounds are required");
        if (zoom < GsiTileSource.STANDARD_MAP.minZoom()
                || zoom > GsiTileSource.STANDARD_MAP.maxZoom()) {
            throw new IllegalArgumentException("GSI standard map zoom must be between "
                    + GsiTileSource.STANDARD_MAP.minZoom() + " and "
                    + GsiTileSource.STANDARD_MAP.maxZoom());
        }
    }

    public TileRange mapTiles() {
        return TileRange.covering(bounds, zoom);
    }

    public int mapTileCount() {
        return Math.multiplyExact(mapTiles().maxX() - mapTiles().minX() + 1,
                mapTiles().maxY() - mapTiles().minY() + 1);
    }
}

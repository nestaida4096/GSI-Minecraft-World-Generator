package jp.nestaida.gsiworld.gsi;

import jp.nestaida.gsiworld.geo.GeoBounds;
import java.util.List;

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
        TileRange range = mapTiles();
        return Math.multiplyExact(range.maxX() - range.minX() + 1,
                range.maxY() - range.minY() + 1);
    }

    /** Preferred DEM sources; availability must be checked per tile before fallback. */
    public List<DemTilePlan> demTilePlans() {
        int zoom5m = Math.min(zoom, GsiTileSource.DEM_5A.maxZoom());
        int zoom10m = Math.min(zoom, GsiTileSource.DEM_10B.maxZoom());
        return List.of(
                new DemTilePlan(GsiTileSource.DEM_5A, TileRange.covering(bounds, zoom5m)),
                new DemTilePlan(GsiTileSource.DEM_5B, TileRange.covering(bounds, zoom5m)),
                new DemTilePlan(GsiTileSource.DEM_10B, TileRange.covering(bounds, zoom10m)));
    }

    public record DemTilePlan(GsiTileSource source, TileRange tiles) { }
}

package jp.nestaida.gsiworld.gsi;

import com.fasterxml.jackson.databind.ObjectMapper;
import jp.nestaida.gsiworld.geo.ProjectedRasterResult;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

/**
 * Reproducibility and attribution manifest for one GSI tile mosaic.
 * CRS and metric pixel size remain explicitly unknown until a projection/resampling
 * stage supplies them; XYZ tile pixels must not be misrepresented as metres.
 */
public record AcquisitionManifest(
        int schemaVersion,
        String application,
        String sourceId,
        String sourceName,
        String attribution,
        String termsStatus,
        String termsNote,
        String sourceUrlTemplate,
        Instant generatedAt,
        int zoom,
        int minTileX,
        int minTileY,
        int maxTileX,
        int maxTileY,
        String mosaicFile,
        int mosaicWidthPixels,
        int mosaicHeightPixels,
        int tileWidthPixels,
        int tileHeightPixels,
        String imageCrs,
        String metricCrs,
        String pixelGroundSizeMetres,
        String originConvention,
        String axisConvention,
        List<TileRecord> tiles) {

    public AcquisitionManifest {
        if (schemaVersion != 1) throw new IllegalArgumentException("Unsupported manifest schema version");
        if (sourceId == null || sourceId.isBlank()) throw new IllegalArgumentException("sourceId is required");
        if (generatedAt == null) throw new IllegalArgumentException("generatedAt is required");
        if (mosaicWidthPixels < 0 || mosaicHeightPixels < 0 || tileWidthPixels < 0 || tileHeightPixels < 0)
            throw new IllegalArgumentException("Image dimensions cannot be negative");
        tiles = List.copyOf(tiles);
    }

    public static AcquisitionManifest from(GsiTileSource source, TileRange range,
                                           MosaicResult mosaic, List<TileFetchResult> fetchResults,
                                           String mosaicFile) throws IOException {
        var records = fetchResults.stream().map(result -> {
            String checksum = null;
            if (result.file() != null && java.nio.file.Files.isRegularFile(result.file())) {
                try { checksum = GsiTileClient.sha256(result.file()); }
                catch (IOException ex) { throw new java.io.UncheckedIOException(ex); }
            }
            return new TileRecord(result.coordinate().zoom(), result.coordinate().x(), result.coordinate().y(),
                    result.status().name(), result.retrievedAt(), result.detail(),
                    result.file() == null ? null : result.file().getFileName().toString(), checksum);
        }).toList();
        try {
            return new AcquisitionManifest(1, "GSI-Minecraft-World-Generator", source.id(), source.name(),
                    source.attribution(), "UNVERIFIED",
                    "Dataset-specific terms must be reviewed before redistribution.",
                    source.urlTemplate(), Instant.now(), range.zoom(), range.minX(), range.minY(),
                    range.maxX(), range.maxY(), mosaicFile, mosaic.image().getWidth(),
                    mosaic.image().getHeight(), mosaic.tileWidth(), mosaic.tileHeight(),
                    "EPSG:3857 (XYZ tile scheme)", "UNSPECIFIED",
                    "UNKNOWN: XYZ source pixel is not assumed to equal 1 metre",
                    "north-west mosaic origin; pixel coordinates increase east and south",
                    "Minecraft X/Z mapping not assigned at acquisition stage", records);
        } catch (java.io.UncheckedIOException ex) {
            throw ex.getCause();
        }
    }

    /** Returns a manifest enriched with the actual projected grid parameters. */
    public AcquisitionManifest withProjectedRaster(ProjectedRasterResult raster) {
        if (raster == null) throw new IllegalArgumentException("Projected raster is required");
        if (raster.sourceZoom() != zoom) throw new IllegalArgumentException("Projected raster source zoom does not match acquisition");
        return new AcquisitionManifest(schemaVersion, application, sourceId, sourceName, attribution,
                termsStatus, termsNote, sourceUrlTemplate, generatedAt, zoom, minTileX, minTileY,
                maxTileX, maxTileY, mosaicFile, mosaicWidthPixels, mosaicHeightPixels,
                tileWidthPixels, tileHeightPixels, imageCrs, "EPSG:" + raster.epsg(),
                Double.toString(raster.pixelSizeMetres()),
                "projected raster north-west cell edge; minEasting=" + raster.minEastingMetres()
                        + " m; maxNorthing=" + raster.maxNorthingMetres() + " m",
                "east-positive columns; north-positive coordinates; rows increase southward", tiles);
    }
    public void writeJson(Path output) throws IOException {
        var mapper = new ObjectMapper().findAndRegisterModules()
                .enable(SerializationFeature.INDENT_OUTPUT);
        mapper.writeValue(output.toFile(), this);
    }

    public record TileRecord(int zoom, int x, int y, String status, Instant retrievedAt,
                             String detail, String cacheFile, String sha256) {}
}

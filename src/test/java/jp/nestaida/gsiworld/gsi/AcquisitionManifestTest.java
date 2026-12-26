package jp.nestaida.gsiworld.gsi;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.time.Instant;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class AcquisitionManifestTest {
    @Test void writesExplicitUnknownProjectionAndDatasetTerms() throws Exception {
        var dir = Files.createTempDirectory("gsi-manifest-test");
        var tile = new TileCoordinate(2, 1, 1);
        var image = new java.awt.image.BufferedImage(2, 2, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var mosaic = new MosaicResult(image, 2, 2, 1, 1, List.of());
        var result = new TileFetchResult(tile, TileFetchResult.Status.CACHE_HIT, null, Instant.parse("2026-01-01T00:00:00Z"), "cache");
        var manifest = AcquisitionManifest.from(GsiTileSource.STANDARD_MAP,
                new TileRange(2, 1, 1, 1, 1), mosaic, List.of(result), "map.png");
        var output = dir.resolve("manifest.json");
        manifest.writeJson(output);
        var json = Files.readString(output);
        assertTrue(json.contains("\"termsStatus\" : \"BASIC_SURVEY_PRODUCT\""));
        assertTrue(json.contains("\"metricCrs\" : \"UNSPECIFIED\""));
        assertTrue(json.contains("UNKNOWN: XYZ source pixel is not assumed to equal 1 metre"));
        assertTrue(json.contains("\"status\" : \"CACHE_HIT\""));
    }

    @Test void projectedGridMetadataReplacesUnknownCrsAndPixelSize() throws Exception {
        var tile = new TileCoordinate(2, 1, 1);
        var image = new java.awt.image.BufferedImage(2, 2, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var mosaic = new MosaicResult(image, 2, 2, 1, 1, List.of());
        var result = new TileFetchResult(tile, TileFetchResult.Status.CACHE_HIT, null,
                Instant.parse("2026-01-01T00:00:00Z"), "cache");
        var base = AcquisitionManifest.from(GsiTileSource.STANDARD_MAP,
                new TileRange(2, 1, 1, 1, 1), mosaic, List.of(result), "map.png");
        var projected = new jp.nestaida.gsiworld.geo.ProjectedRasterResult(
                new java.awt.image.BufferedImage(10, 12, java.awt.image.BufferedImage.TYPE_INT_ARGB),
                123.5, 456.5, 1.0, 6677, 2);
        var enriched = base.withProjectedRaster(projected);
        assertEquals("EPSG:6677", enriched.metricCrs());
        assertEquals("1.0", enriched.pixelGroundSizeMetres());
        assertTrue(enriched.originConvention().contains("minEasting=123.5"));
        assertThrows(IllegalArgumentException.class, () -> base.withProjectedRaster(
                new jp.nestaida.gsiworld.geo.ProjectedRasterResult(
                        new java.awt.image.BufferedImage(1,1,2), 0, 0, 1, 6677, 3)));
    }
}

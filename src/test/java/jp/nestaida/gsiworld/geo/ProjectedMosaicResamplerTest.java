package jp.nestaida.gsiworld.geo;

import jp.nestaida.gsiworld.gsi.*;
import org.junit.jupiter.api.Test;
import java.awt.image.BufferedImage;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ProjectedMosaicResamplerTest {
    @Test
    void resamplesTokyoXyzTileToMetricGridWithKnownPixelSize() {
        var coordinate = TileCoordinate.fromLatLon(35.681236, 139.767125, 15);
        var range = new TileRange(15, coordinate.x(), coordinate.y(), coordinate.x(), coordinate.y());
        var image = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
        for (int y=0; y<256; y++) for (int x=0; x<256; x++) image.setRGB(x,y,0xff336699);
        var mosaic = new MosaicResult(image, 256, 256, coordinate.x(), coordinate.y(), List.of());
        var projection = new JapanPlaneProjection(JapanPlaneProjection.Zone.IX);

        var result = ProjectedMosaicResampler.resample(mosaic, range, projection, 10.0);

        assertEquals(6677, result.epsg());
        assertEquals(10.0, result.groundPixelSizeMetres());
        assertTrue(result.image().getWidth() > 1);
        assertTrue(result.image().getHeight() > 1);
        assertTrue(result.image().getWidth() < 200);
        assertTrue(result.image().getHeight() < 200);
        assertNotEquals(0, result.image().getRGB(result.image().getWidth()/2, result.image().getHeight()/2));
        assertTrue(Double.isFinite(result.eastingAtPixelCenter(0)));
        assertTrue(Double.isFinite(result.northingAtPixelCenter(0)));
    }

    @Test
    void rejectsInvalidResolutionAndMismatchedMosaic() {
        var tile = TileCoordinate.fromLatLon(35.681236,139.767125,15);
        var range = new TileRange(15,tile.x(),tile.y(),tile.x(),tile.y());
        var image = new BufferedImage(10,10,BufferedImage.TYPE_INT_ARGB);
        var mosaic = new MosaicResult(image,256,256,tile.x(),tile.y(),List.of());
        var projection = new JapanPlaneProjection(JapanPlaneProjection.Zone.IX);
        assertThrows(IllegalArgumentException.class,
                () -> ProjectedMosaicResampler.resample(mosaic,range,projection,1));
        assertThrows(IllegalArgumentException.class,
                () -> ProjectedMosaicResampler.resample(
                        new MosaicResult(new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB),256,256,tile.x(),tile.y(),List.of()),
                        range,projection,0));
    }

    @Test
    void rowStreamingMatchesInMemoryRasterAndEmitsSequentialRows() throws Exception {
        var coordinate = TileCoordinate.fromLatLon(35.681236, 139.767125, 15);
        var range = new TileRange(15, coordinate.x(), coordinate.y(), coordinate.x(), coordinate.y());
        var image = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
        for (int y=0;y<256;y++) for(int x=0;x<256;x++) image.setRGB(x,y,0xff336699);
        var mosaic = new MosaicResult(image,256,256,coordinate.x(),coordinate.y(),List.of());
        var projection = new JapanPlaneProjection(JapanPlaneProjection.Zone.IX);
        var expected = ProjectedMosaicResampler.resample(mosaic,range,projection,10.0);
        var rows = new java.util.ArrayList<ProjectedRasterRow>();
        var descriptor = ProjectedMosaicResampler.resampleRows(mosaic,range,projection,10.0,rows::add);
        assertEquals(expected.image().getWidth(),descriptor.width());
        assertEquals(expected.image().getHeight(),rows.size());
        for(int y=0;y<rows.size();y++) {
            assertEquals(y,rows.get(y).y());
            for(int x=0;x<descriptor.width();x++)
                assertEquals(expected.image().getRGB(x,y),rows.get(y).argb()[x]);
        }
    }

    @Test
    void rowStreamingPropagatesConsumerFailure() {
        var coordinate = TileCoordinate.fromLatLon(35.681236,139.767125,15);
        var range = new TileRange(15,coordinate.x(),coordinate.y(),coordinate.x(),coordinate.y());
        var image = new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB);
        var mosaic = new MosaicResult(image,256,256,coordinate.x(),coordinate.y(),List.of());
        var projection = new JapanPlaneProjection(JapanPlaneProjection.Zone.IX);
        assertThrows(java.io.IOException.class,()->ProjectedMosaicResampler.resampleRows(
                mosaic,range,projection,10.0,row->{throw new java.io.IOException("sink failed");}));
    }
}

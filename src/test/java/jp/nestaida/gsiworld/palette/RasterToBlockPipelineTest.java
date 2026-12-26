package jp.nestaida.gsiworld.palette;

import jp.nestaida.gsiworld.geo.JapanPlaneProjection;
import jp.nestaida.gsiworld.gsi.*;
import org.junit.jupiter.api.Test;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class RasterToBlockPipelineTest {
    @Test void convertsProjectedRowsDirectlyToBlockRows() throws Exception {
        var tile=TileCoordinate.fromLatLon(35.681236,139.767125,15);
        var range=new TileRange(15,tile.x(),tile.y(),tile.x(),tile.y());
        var image=new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<256;y++)for(int x=0;x<256;x++)image.setRGB(x,y,0xff777777);
        var mosaic=new MosaicResult(image,256,256,tile.x(),tile.y(),List.of());
        var settings=BlockConversionSettings.natural1211();
        var rows=new ArrayList<BlockRow>();
        var descriptor=RasterToBlockPipeline.convert(mosaic,range,
                new JapanPlaneProjection(JapanPlaneProjection.Zone.IX),10.0,settings,
                MinecraftBlockRegistry.java1_21_1Starter(),rows::add);
        assertEquals(descriptor.height(),rows.size());
        assertEquals(descriptor.width(),rows.get(0).blockStates().length);
        assertTrue(rows.stream().flatMap(row->java.util.Arrays.stream(row.blockStates()))
                .allMatch(state->"minecraft:air".equals(state) ||
                        settings.palette().entries().stream().anyMatch(e->e.blockState().equals(state))));
    }

    @Test void propagatesBlockRowSinkIOException() {
        var tile=TileCoordinate.fromLatLon(35.681236,139.767125,15);
        var range=new TileRange(15,tile.x(),tile.y(),tile.x(),tile.y());
        var mosaic=new MosaicResult(new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB),
                256,256,tile.x(),tile.y(),List.of());
        assertThrows(IOException.class,()->RasterToBlockPipeline.convert(mosaic,range,
                new JapanPlaneProjection(JapanPlaneProjection.Zone.IX),10.0,
                BlockConversionSettings.natural1211(),MinecraftBlockRegistry.java1_21_1Starter(),
                row->{throw new IOException("disk full");}));
    }
}

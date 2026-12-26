package jp.nestaida.gsiworld.palette;

import org.junit.jupiter.api.Test;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;

class BlockPaletteMapperTest {
    @Test void mapsColorsDeterministicallyToNearestPerceptualEntry() {
        var palette = new BlockPalette("test", java.util.List.of(
                new PaletteEntry("minecraft:white_wool",255,255,255),
                new PaletteEntry("minecraft:black_wool",0,0,0)));
        assertEquals("minecraft:white_wool",
                BlockPaletteMapper.nearest(245,245,245,palette).blockState());
        assertEquals("minecraft:black_wool",
                BlockPaletteMapper.nearest(8,8,8,palette).blockState());
    }

    @Test void streamsRowsAndPreservesTransparentPixelsAsAir() {
        var image = new BufferedImage(3,2,BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0,0,0x00ffffff);
        image.setRGB(1,0,0xffff0000);
        image.setRGB(2,0,0xff00ff00);
        var rows = new ArrayList<String[]>();
        BlockPaletteMapper.mapRows(image, BlockPalette.naturalStarter(),
                BlockPaletteMapper.Dithering.NONE, rows::add);
        assertEquals(2,rows.size());
        assertEquals(3,rows.get(0).length);
        assertEquals("minecraft:air",rows.get(0)[0]);
        assertNotNull(rows.get(0)[1]);
    }

    @Test void errorDiffusionIsDeterministic() {
        var image = new BufferedImage(16,8,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<8;y++) for(int x=0;x<16;x++)
            image.setRGB(x,y,((x*16)<<16)|((y*32)<<8)|((x+y)*8));
        var first = new ArrayList<String[]>();
        var second = new ArrayList<String[]>();
        var palette=BlockPalette.naturalStarter();
        BlockPaletteMapper.mapRows(image,palette,BlockPaletteMapper.Dithering.FLOYD_STEINBERG,first::add);
        BlockPaletteMapper.mapRows(image,palette,BlockPaletteMapper.Dithering.FLOYD_STEINBERG,second::add);
        assertEquals(first.size(),second.size());
        for(int y=0;y<first.size();y++) assertArrayEquals(first.get(y),second.get(y));
    }

    @Test void rejectsInvalidBlockStateAndDuplicateEntries() {
        assertThrows(IllegalArgumentException.class,()->new PaletteEntry("stone",1,2,3));
        var entry=new PaletteEntry("minecraft:stone",1,2,3);
        assertThrows(IllegalArgumentException.class,()->new BlockPalette("bad",java.util.List.of(entry,entry)));
    }

    @Test void stopsRowMappingWhenCancellationIsRequested() {
        var image=new BufferedImage(8,8,BufferedImage.TYPE_INT_RGB);
        assertThrows(java.util.concurrent.CancellationException.class,()->BlockPaletteMapper.mapRows(
                image,BlockPalette.naturalStarter(),BlockPaletteMapper.Dithering.NONE,row->{},()->true));
    }
}

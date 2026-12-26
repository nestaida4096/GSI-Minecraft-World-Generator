package jp.nestaida.gsiworld.gsi;

import org.junit.jupiter.api.Test;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class GsiMosaicBuilderTest {
    @Test void placesTilesInXyzOrderAndReportsMissingCells() throws Exception {
        var dir=Files.createTempDirectory("gsi-mosaic-test");
        var west=dir.resolve("west.png");
        var east=dir.resolve("east.png");
        var imageA=new BufferedImage(2,2,BufferedImage.TYPE_INT_ARGB);
        var imageB=new BufferedImage(2,2,BufferedImage.TYPE_INT_ARGB);
        imageA.setRGB(0,0,0xffff0000); imageB.setRGB(0,0,0xff0000ff);
        ImageIO.write(imageA,"png",west.toFile()); ImageIO.write(imageB,"png",east.toFile());
        var a=new TileCoordinate(2,1,1); var b=new TileCoordinate(2,2,1); var missing=new TileCoordinate(2,1,2);
        var range=new TileRange(2,1,1,2,2);
        var result=new GsiMosaicBuilder().build(range,Map.of(a,west,b,east));
        assertEquals(4,result.image().getWidth()); assertEquals(4,result.image().getHeight());
        assertEquals(0xffff0000,result.image().getRGB(0,0));
        assertEquals(0xff0000ff,result.image().getRGB(2,0));
        assertEquals(java.util.List.of(missing, new TileCoordinate(2,2,2)),result.missingTiles());
        assertEquals(0,result.image().getRGB(0,2));
    }
}

package jp.nestaida.gsiworld.gsi;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;

/** A north-west-origin mosaic; missing cells remain transparent and are listed explicitly. */
public record MosaicResult(BufferedImage image, int tileWidth, int tileHeight,
                           int minTileX, int minTileY, List<TileCoordinate> missingTiles) {
    public MosaicResult { missingTiles = List.copyOf(missingTiles); }
    public void writePng(Path output) throws java.io.IOException {
        if (!javax.imageio.ImageIO.write(image, "png", output.toFile())) throw new java.io.IOException("PNG writer unavailable");
    }
}

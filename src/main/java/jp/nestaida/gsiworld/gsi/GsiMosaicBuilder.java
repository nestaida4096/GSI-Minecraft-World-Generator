package jp.nestaida.gsiworld.gsi;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Map;

/** Combines available tile files in XYZ order without disguising missing tiles as real imagery. */
public final class GsiMosaicBuilder {
    public MosaicResult build(TileRange range, Map<TileCoordinate, Path> tileFiles) throws IOException {
        int tileWidth = -1, tileHeight = -1;
        var decoded = new java.util.HashMap<TileCoordinate, BufferedImage>();
        var missing = new ArrayList<TileCoordinate>();
        for (TileCoordinate tile : range.tiles()) {
            Path file = tileFiles.get(tile);
            BufferedImage image = null;
            if (file != null && Files.isRegularFile(file)) image = ImageIO.read(file.toFile());
            if (image == null) { missing.add(tile); continue; }
            if (tileWidth < 0) { tileWidth = image.getWidth(); tileHeight = image.getHeight(); }
            if (image.getWidth() != tileWidth || image.getHeight() != tileHeight)
                throw new IOException("Inconsistent tile dimensions at " + tile);
            decoded.put(tile, image);
        }
        if (tileWidth < 0) throw new IOException("Cannot determine tile dimensions: no valid tiles were supplied");
        int columns = range.maxX()-range.minX()+1, rows = range.maxY()-range.minY()+1;
        var mosaic = new BufferedImage(Math.multiplyExact(columns,tileWidth), Math.multiplyExact(rows,tileHeight), BufferedImage.TYPE_INT_ARGB);
        var graphics = mosaic.createGraphics();
        try {
            for (var entry : decoded.entrySet()) {
                var tile = entry.getKey();
                graphics.drawImage(entry.getValue(), (tile.x()-range.minX())*tileWidth,
                        (tile.y()-range.minY())*tileHeight, null);
            }
        } finally { graphics.dispose(); }
        return new MosaicResult(mosaic,tileWidth,tileHeight,range.minX(),range.minY(),missing);
    }
}

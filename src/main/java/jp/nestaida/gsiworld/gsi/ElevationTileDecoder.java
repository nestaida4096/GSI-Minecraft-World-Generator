package jp.nestaida.gsiworld.gsi;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

/** Decodes GSI 24-bit RGB elevation PNG tiles to metres; missing samples are NaN. */
public final class ElevationTileDecoder {
    public static final int TILE_SIZE = 256;
    private static final int NO_DATA = 0x800000;
    private static final int VALUE_MASK = 0xFFFFFF;

    private ElevationTileDecoder() { }

    public static double[][] decode(InputStream input) throws IOException {
        if (input == null) throw new IllegalArgumentException("PNG input is required");
        BufferedImage image = ImageIO.read(input);
        if (image == null || image.getWidth() != TILE_SIZE || image.getHeight() != TILE_SIZE)
            throw new IOException("GSI elevation tile must be a decodable 256x256 PNG");
        double[][] elevations = new double[TILE_SIZE][TILE_SIZE];
        for (int y = 0; y < TILE_SIZE; y++) {
            for (int x = 0; x < TILE_SIZE; x++) {
                int rgb = image.getRGB(x, y) & VALUE_MASK;
                elevations[y][x] = decodeRgb((rgb >>> 16) & 255, (rgb >>> 8) & 255, rgb & 255);
            }
        }
        return elevations;
    }

    public static double decodeRgb(int red, int green, int blue) {
        if (red < 0 || red > 255 || green < 0 || green > 255 || blue < 0 || blue > 255)
            throw new IllegalArgumentException("RGB channels must be in [0,255]");
        int encoded = (red << 16) | (green << 8) | blue;
        if (encoded == NO_DATA) return Double.NaN;
        int signed = encoded < NO_DATA ? encoded : encoded - 0x1000000;
        return signed * 0.01;
    }
}

package jp.nestaida.gsiworld.geo;

import java.awt.image.BufferedImage;

/** A north-up raster in a selected metric CRS. Pixel (0,0) is the north-west cell. */
public record ProjectedRasterResult(BufferedImage image, double minEastingMetres,
                                    double maxNorthingMetres, double pixelSizeMetres,
                                    int epsg, int sourceZoom) {
    public ProjectedRasterResult {
        if (image == null || !Double.isFinite(minEastingMetres) || !Double.isFinite(maxNorthingMetres)
                || !Double.isFinite(pixelSizeMetres) || pixelSizeMetres <= 0)
            throw new IllegalArgumentException("Invalid projected raster");
    }
    public double eastingAtPixelCenter(int x) {
        if (x < 0 || x >= image.getWidth()) throw new IndexOutOfBoundsException(x);
        return minEastingMetres + (x + 0.5) * pixelSizeMetres;
    }
    public double northingAtPixelCenter(int y) {
        if (y < 0 || y >= image.getHeight()) throw new IndexOutOfBoundsException(y);
        return maxNorthingMetres - (y + 0.5) * pixelSizeMetres;
    }
    public double groundPixelSizeMetres() { return pixelSizeMetres; }
}

package jp.nestaida.gsiworld.geo;

/** Dimensions and georeferencing for a projected north-up raster. */
public record ProjectedRasterDescriptor(int width, int height, double minEastingMetres,
                                        double maxNorthingMetres, double pixelSizeMetres,
                                        int epsg, int sourceZoom) {
    public ProjectedRasterDescriptor {
        if(width<1||height<1||!Double.isFinite(minEastingMetres)||!Double.isFinite(maxNorthingMetres)
                ||!Double.isFinite(pixelSizeMetres)||pixelSizeMetres<=0)
            throw new IllegalArgumentException("Invalid projected raster descriptor");
    }
}

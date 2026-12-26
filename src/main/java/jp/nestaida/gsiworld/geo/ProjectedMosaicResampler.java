package jp.nestaida.gsiworld.geo;

import jp.nestaida.gsiworld.gsi.MosaicResult;
import jp.nestaida.gsiworld.gsi.TileRange;
import org.locationtech.proj4j.ProjCoordinate;
import java.awt.image.BufferedImage;

/**
 * Reprojects a Web-Mercator XYZ mosaic onto a north-up metric grid.
 * Sampling is bilinear; transparent pixels remain transparent. This resamples
 * source information and does not claim to create detail absent from the source.
 */
public final class ProjectedMosaicResampler {
    private static final double MAX_LAT = 85.0511287798066;
    private ProjectedMosaicResampler() {}

    public static ProjectedRasterResult resample(MosaicResult mosaic, TileRange range,
                                                  JapanPlaneProjection projection,
                                                  double pixelSizeMetres) {
        if (mosaic == null || range == null || projection == null)
            throw new IllegalArgumentException("Mosaic, tile range and projection are required");
        if (!Double.isFinite(pixelSizeMetres) || pixelSizeMetres <= 0)
            throw new IllegalArgumentException("Pixel size must be positive and finite");
        if (mosaic.tileWidth() <= 0 || mosaic.tileHeight() <= 0)
            throw new IllegalArgumentException("Source tile dimensions must be positive");
        int expectedWidth = Math.multiplyExact(range.maxX() - range.minX() + 1, mosaic.tileWidth());
        int expectedHeight = Math.multiplyExact(range.maxY() - range.minY() + 1, mosaic.tileHeight());
        if (mosaic.image().getWidth() != expectedWidth || mosaic.image().getHeight() != expectedHeight)
            throw new IllegalArgumentException("Mosaic dimensions do not match tile range");

        double[][] corners = {
                project(projection, lon(range.minX() * (double)mosaic.tileWidth(), range.zoom(), mosaic.tileWidth()),
                        lat(range.minY() * (double)mosaic.tileHeight(), range.zoom(), mosaic.tileHeight())),
                project(projection, lon((range.maxX()+1.0)*mosaic.tileWidth(), range.zoom(), mosaic.tileWidth()),
                        lat(range.minY() * (double)mosaic.tileHeight(), range.zoom(), mosaic.tileHeight())),
                project(projection, lon(range.minX() * (double)mosaic.tileWidth(), range.zoom(), mosaic.tileWidth()),
                        lat((range.maxY()+1.0)*mosaic.tileHeight(), range.zoom(), mosaic.tileHeight())),
                project(projection, lon((range.maxX()+1.0)*mosaic.tileWidth(), range.zoom(), mosaic.tileWidth()),
                        lat((range.maxY()+1.0)*mosaic.tileHeight(), range.zoom(), mosaic.tileHeight()))
        };
        double minE = Double.POSITIVE_INFINITY, maxE = Double.NEGATIVE_INFINITY;
        double minN = Double.POSITIVE_INFINITY, maxN = Double.NEGATIVE_INFINITY;
        for (double[] c : corners) {
            minE = Math.min(minE, c[0]); maxE = Math.max(maxE, c[0]);
            minN = Math.min(minN, c[1]); maxN = Math.max(maxN, c[1]);
        }
        int width = checkedDimension(Math.ceil((maxE - minE) / pixelSizeMetres));
        int height = checkedDimension(Math.ceil((maxN - minN) / pixelSizeMetres));
        BufferedImage output = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        BufferedImage input = mosaic.image();
        for (int y = 0; y < height; y++) {
            double northing = maxN - (y + 0.5) * pixelSizeMetres;
            for (int x = 0; x < width; x++) {
                double easting = minE + (x + 0.5) * pixelSizeMetres;
                ProjCoordinate geographic = projection.toWgs84(
                        new JapanPlaneProjection.MetricPoint(easting, northing, projection.epsg()));
                double sx = (geographic.x + 180.0) / 360.0 * (1L << range.zoom(), mosaic.tileWidth()) * mosaic.tileWidth()
                        - range.minX() * (double)mosaic.tileWidth() - 0.5;
                double sy = mercatorY(geographic.y, range.zoom(), mosaic.tileWidth()) * mosaic.tileHeight()
                        - range.minY() * (double)mosaic.tileHeight() - 0.5;
                output.setRGB(x, y, bilinear(input, sx, sy));
            }
        }
        return new ProjectedRasterResult(output, minE, maxN, pixelSizeMetres, projection.epsg(), range.zoom(), mosaic.tileWidth());
    }

    private static double[] project(JapanPlaneProjection projection, double lon, double lat) {
        var p = projection.toMetric(lon, lat);
        return new double[]{p.eastingMetres(), p.northingMetres()};
    }
    private static int checkedDimension(double value) {
        if (!Double.isFinite(value) || value < 1 || value > 100_000)
            throw new IllegalArgumentException("Projected raster dimension outside safe range: " + value);
        return (int)value;
    }
    private static double lon(double globalPixelX, int zoom, int tileSize) {
        return globalPixelX / (tileSize * (double)(1L << zoom)) * 360.0 - 180.0;
    }
    private static double lat(double globalPixelY, int zoom, int tileSize) {
        double n = Math.PI - 2.0 * Math.PI * globalPixelY / (tileSize * (double)(1L << zoom));
        return Math.toDegrees(Math.atan(Math.sinh(n)));
    }
    private static double mercatorY(double latitude, int zoom) {
        double clamped = Math.max(-MAX_LAT, Math.min(MAX_LAT, latitude));
        double rad = Math.toRadians(clamped);
        return (1.0 - Math.log(Math.tan(rad) + 1.0 / Math.cos(rad)) / Math.PI) / 2.0
                * (1L << zoom);
    }
    private static int bilinear(BufferedImage image, double x, double y) {
        if (x < -0.5 || y < -0.5 || x > image.getWidth()-0.5 || y > image.getHeight()-0.5) return 0;
        int x0 = (int)Math.floor(x), y0 = (int)Math.floor(y);
        double fx = x - x0, fy = y - y0;
        int c00 = pixel(image,x0,y0), c10 = pixel(image,x0+1,y0);
        int c01 = pixel(image,x0,y0+1), c11 = pixel(image,x0+1,y0+1);
        int a=0,r=0,g=0,b=0;
        for (int shift : new int[]{24,16,8,0}) {
            double v = channel(c00,shift)*(1-fx)*(1-fy) + channel(c10,shift)*fx*(1-fy)
                    + channel(c01,shift)*(1-fx)*fy + channel(c11,shift)*fx*fy;
            int q=(int)Math.round(v);
            if (shift==24) a=q; else if (shift==16) r=q; else if (shift==8) g=q; else b=q;
        }
        return (a<<24)|(r<<16)|(g<<8)|b;
    }
    private static int pixel(BufferedImage image,int x,int y) {
        return x<0||y<0||x>=image.getWidth()||y>=image.getHeight()?0:image.getRGB(x,y);
    }
    private static int channel(int color,int shift) { return (color>>>shift)&255; }
}

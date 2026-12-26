package jp.nestaida.gsiworld.geo;

import jp.nestaida.gsiworld.gsi.MosaicResult;
import jp.nestaida.gsiworld.gsi.TileRange;
import org.locationtech.proj4j.ProjCoordinate;
import java.awt.image.BufferedImage;

/** Reprojects XYZ mosaics to a north-up metric grid using bilinear sampling. */
public final class ProjectedMosaicResampler {
    private static final double MAX_LAT = 85.0511287798066;
    private static final long MAX_IN_MEMORY_PIXELS = 16_000_000L;
    private ProjectedMosaicResampler() {}

    /** Convenience API for small rasters. Large rasters should use resampleRows. */
    public static ProjectedRasterResult resample(MosaicResult mosaic, TileRange range,
                                                  JapanPlaneProjection projection, double pixelSizeMetres) {
        ProjectedRasterDescriptor descriptor = describe(mosaic, range, projection, pixelSizeMetres);
        long pixels = (long) descriptor.width() * descriptor.height();
        if (pixels > MAX_IN_MEMORY_PIXELS)
            throw new IllegalArgumentException("Raster is too large for in-memory output; use resampleRows (" + pixels + " pixels)");
        BufferedImage output = new BufferedImage(descriptor.width(), descriptor.height(), BufferedImage.TYPE_INT_ARGB);
        try {
            streamRows(mosaic, range, projection, descriptor, row ->
                    output.setRGB(0, row.y(), descriptor.width(), 1, row.argb(), 0, descriptor.width()));
        } catch (java.io.IOException impossible) {
            throw new IllegalStateException("In-memory row consumer failed", impossible);
        }
        return new ProjectedRasterResult(output, descriptor.minEastingMetres(), descriptor.maxNorthingMetres(),
                descriptor.pixelSizeMetres(), descriptor.epsg(), descriptor.sourceZoom());
    }

    /** Calculates dimensions and georeferencing without allocating the output raster. */
    public static ProjectedRasterDescriptor describe(MosaicResult mosaic, TileRange range,
                                                       JapanPlaneProjection projection, double pixelSizeMetres) {
        validate(mosaic, range, projection, pixelSizeMetres);
        int tileWidth=mosaic.tileWidth(), tileHeight=mosaic.tileHeight(), zoom=range.zoom();
        double minE=Double.POSITIVE_INFINITY,maxE=Double.NEGATIVE_INFINITY;
        double minN=Double.POSITIVE_INFINITY,maxN=Double.NEGATIVE_INFINITY;
        final int segments=32;
        for(int i=0;i<=segments;i++) {
            double t=i/(double)segments;
            double gx0=range.minX()*(double)tileWidth;
            double gx1=(range.maxX()+1.0)*tileWidth;
            double gy0=range.minY()*(double)tileHeight;
            double gy1=(range.maxY()+1.0)*tileHeight;
            double[][] edge={{gx0+(gx1-gx0)*t,gy0},{gx0+(gx1-gx0)*t,gy1},
                    {gx0,gy0+(gy1-gy0)*t},{gx1,gy0+(gy1-gy0)*t}};
            for(double[] point:edge) {
                double longitude=lon(point[0],zoom,tileWidth);
                double latitude=lat(point[1],zoom,tileHeight);
                var projected=projection.toMetric(longitude,latitude);
                minE=Math.min(minE,projected.eastingMetres());
                maxE=Math.max(maxE,projected.eastingMetres());
                minN=Math.min(minN,projected.northingMetres());
                maxN=Math.max(maxN,projected.northingMetres());
            }
        }
        int width=checkedDimension(Math.ceil((maxE-minE)/pixelSizeMetres));
        int height=checkedDimension(Math.ceil((maxN-minN)/pixelSizeMetres));
        return new ProjectedRasterDescriptor(width,height,minE,maxN,pixelSizeMetres,projection.epsg(),zoom);
    }

    /** Emits one complete row at a time; the caller controls persistence and memory use. */
    public static ProjectedRasterDescriptor resampleRows(MosaicResult mosaic, TileRange range,
            JapanPlaneProjection projection, double pixelSizeMetres, ProjectedRasterRowConsumer consumer)
            throws java.io.IOException {
        if(consumer==null) throw new IllegalArgumentException("Row consumer is required");
        ProjectedRasterDescriptor descriptor=describe(mosaic,range,projection,pixelSizeMetres);
        streamRows(mosaic,range,projection,descriptor,consumer);
        return descriptor;
    }

    private static void streamRows(MosaicResult mosaic,TileRange range,JapanPlaneProjection projection,
            ProjectedRasterDescriptor descriptor,ProjectedRasterRowConsumer consumer) throws java.io.IOException {
        BufferedImage input=mosaic.image();
        int tileWidth=mosaic.tileWidth(),tileHeight=mosaic.tileHeight();
        for(int y=0;y<descriptor.height();y++) {
            int[] pixels=new int[descriptor.width()];
            double northing=descriptor.maxNorthingMetres()-(y+0.5)*descriptor.pixelSizeMetres();
            for(int x=0;x<descriptor.width();x++) {
                double easting=descriptor.minEastingMetres()+(x+0.5)*descriptor.pixelSizeMetres();
                ProjCoordinate geographic=projection.toWgs84(new JapanPlaneProjection.MetricPoint(
                        easting,northing,projection.epsg()));
                double sx=(geographic.x+180.0)/360.0*(1L<<range.zoom())*tileWidth
                        -range.minX()*(double)tileWidth-0.5;
                double sy=mercatorY(geographic.y,range.zoom())*tileHeight
                        -range.minY()*(double)tileHeight-0.5;
                pixels[x]=bilinear(input,sx,sy);
            }
            consumer.accept(new ProjectedRasterRow(y,pixels));
        }
    }

    private static void validate(MosaicResult mosaic,TileRange range,JapanPlaneProjection projection,double pixelSize) {
        if(mosaic==null||range==null||projection==null)
            throw new IllegalArgumentException("Mosaic, tile range and projection are required");
        if(!Double.isFinite(pixelSize)||pixelSize<=0)
            throw new IllegalArgumentException("Pixel size must be positive and finite");
        if(mosaic.tileWidth()<=0||mosaic.tileHeight()<=0)
            throw new IllegalArgumentException("Source tile dimensions must be positive");
        int expectedWidth=Math.multiplyExact(range.maxX()-range.minX()+1,mosaic.tileWidth());
        int expectedHeight=Math.multiplyExact(range.maxY()-range.minY()+1,mosaic.tileHeight());
        if(mosaic.image().getWidth()!=expectedWidth||mosaic.image().getHeight()!=expectedHeight)
            throw new IllegalArgumentException("Mosaic dimensions do not match tile range");
    }
    private static int checkedDimension(double value) {
        if(!Double.isFinite(value)||value<1||value>100_000)
            throw new IllegalArgumentException("Projected raster dimension outside safe range: "+value);
        return (int)value;
    }
    private static double lon(double globalX,int zoom,int tileSize) {
        return globalX/(tileSize*(double)(1L<<zoom))*360.0-180.0;
    }
    private static double lat(double globalY,int zoom,int tileSize) {
        double n=Math.PI-2.0*Math.PI*globalY/(tileSize*(double)(1L<<zoom));
        return Math.toDegrees(Math.atan(Math.sinh(n)));
    }
    private static double mercatorY(double latitude,int zoom) {
        double clamped=Math.max(-MAX_LAT,Math.min(MAX_LAT,latitude));
        double rad=Math.toRadians(clamped);
        return (1.0-Math.log(Math.tan(rad)+1.0/Math.cos(rad))/Math.PI)/2.0*(1L<<zoom);
    }
    private static int bilinear(BufferedImage image,double x,double y) {
        if(x< -0.5||y< -0.5||x>image.getWidth()-0.5||y>image.getHeight()-0.5)return 0;
        int x0=(int)Math.floor(x),y0=(int)Math.floor(y);
        double fx=x-x0,fy=y-y0;
        int c00=pixel(image,x0,y0),c10=pixel(image,x0+1,y0);
        int c01=pixel(image,x0,y0+1),c11=pixel(image,x0+1,y0+1);
        int a=0,r=0,g=0,b=0;
        for(int shift:new int[]{24,16,8,0}) {
            double v=channel(c00,shift)*(1-fx)*(1-fy)+channel(c10,shift)*fx*(1-fy)
                    +channel(c01,shift)*(1-fx)*fy+channel(c11,shift)*fx*fy;
            int q=(int)Math.round(v);
            if(shift==24)a=q;else if(shift==16)r=q;else if(shift==8)g=q;else b=q;
        }
        return(a<<24)|(r<<16)|(g<<8)|b;
    }
    private static int pixel(BufferedImage image,int x,int y) {
        return x<0||y<0||x>=image.getWidth()||y>=image.getHeight()?0:image.getRGB(x,y);
    }
    private static int channel(int color,int shift){return(color>>>shift)&255;}
}

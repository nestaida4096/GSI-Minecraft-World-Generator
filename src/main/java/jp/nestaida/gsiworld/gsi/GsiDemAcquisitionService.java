package jp.nestaida.gsiworld.gsi;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;

/** Fetches DEM tiles with per-tile 5A -> 5B -> 10B fallback and decodes RGB elevations. */
public final class GsiDemAcquisitionService {
    public static final int MAX_TILES = 64;
    private final GsiTileClient client;

    public GsiDemAcquisitionService(Path cacheDirectory) {
        this(new GsiTileClient(cacheDirectory));
    }
    public GsiDemAcquisitionService(GsiTileClient client) {
        this.client = java.util.Objects.requireNonNull(client);
    }

    public GsiDemRaster acquire(MapSelection selection) throws IOException, InterruptedException {
        if(selection==null) throw new IllegalArgumentException("Map selection is required");
        // DEM 10B supports through zoom 14; using a common XYZ zoom allows
        // exact per-tile fallback between all three datasets.
        int zoom=Math.min(selection.zoom(),GsiTileSource.DEM_10B.maxZoom());
        TileRange range=TileRange.covering(selection.bounds(),zoom);
        long tileCount=(long)(range.maxX()-range.minX()+1)*(range.maxY()-range.minY()+1);
        if(tileCount>MAX_TILES) throw new IOException("DEM area contains "+tileCount+
                " tiles; current safe acquisition limit is "+MAX_TILES+". Reduce the selected area or zoom.");
        int width=Math.multiplyExact(range.maxX()-range.minX()+1,ElevationTileDecoder.TILE_SIZE);
        int height=Math.multiplyExact(range.maxY()-range.minY()+1,ElevationTileDecoder.TILE_SIZE);
        if((long)width*height>4_194_304L) throw new IOException("DEM raster exceeds 4,194,304 samples");
        double[][] raster=new double[height][width];
        for(double[] row:raster) Arrays.fill(row,Double.NaN);
        var missing=new ArrayList<TileCoordinate>();
        int count5a=0,count5b=0,count10b=0;
        for(TileCoordinate tile:range.tiles()) {
            boolean decoded=false;
            for(GsiTileSource source:new GsiTileSource[]{GsiTileSource.DEM_5A,GsiTileSource.DEM_5B,GsiTileSource.DEM_10B}) {
                TileFetchResult fetched=client.fetch(source,tile);
                if(fetched.status()==TileFetchResult.Status.MISSING) continue;
                if(fetched.status()==TileFetchResult.Status.FAILED) continue;
                try(var input=java.nio.file.Files.newInputStream(fetched.file())) {
                    double[][] values=ElevationTileDecoder.decode(input);
                    boolean hasData=false;
                    for(double[] row:values) for(double value:row) if(Double.isFinite(value)){hasData=true;break;}
                    if(!hasData) continue;
                    int offsetX=(tile.x()-range.minX())*ElevationTileDecoder.TILE_SIZE;
                    int offsetY=(tile.y()-range.minY())*ElevationTileDecoder.TILE_SIZE;
                    for(int y=0;y<ElevationTileDecoder.TILE_SIZE;y++)
                        System.arraycopy(values[y],0,raster[offsetY+y],offsetX,ElevationTileDecoder.TILE_SIZE);
                }
                if(source==GsiTileSource.DEM_5A)count5a++;
                else if(source==GsiTileSource.DEM_5B)count5b++;
                else count10b++;
                decoded=true;
                break;
            }
            if(!decoded) missing.add(tile);
        }
        GsiDemRaster result=new GsiDemRaster(zoom,range.minX(),range.minY(),width,height,raster,missing,count5a,count5b,count10b);
        if(result.validSampleCount()==0) throw new IOException("No valid DEM samples were returned for the selected area");
        return result;
    }
}

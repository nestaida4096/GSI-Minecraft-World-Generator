package jp.nestaida.gsiworld.gsi;

import java.util.List;

/** DEM pixels in XYZ tile order. Missing elevations are represented by NaN. */
public record GsiDemRaster(int zoom, int minTileX, int minTileY, int width, int height,
                           double[][] elevations, List<TileCoordinate> missingTiles,
                           int dem5aTiles, int dem5bTiles, int dem10bTiles) {
    public GsiDemRaster {
        if (zoom < 0 || width < 1 || height < 1 || elevations == null || elevations.length != height)
            throw new IllegalArgumentException("Invalid DEM raster dimensions");
        double[][] copy = new double[height][];
        for (int y=0;y<height;y++) {
            if (elevations[y] == null || elevations[y].length != width)
                throw new IllegalArgumentException("DEM rows must have equal width");
            copy[y] = elevations[y].clone();
        }
        elevations = copy;
        missingTiles = List.copyOf(missingTiles);
    }
    @Override public double[][] elevations() {
        double[][] copy = new double[height][];
        for(int y=0;y<height;y++) copy[y]=elevations[y].clone();
        return copy;
    }
    public double elevationAt(int x,int z) {
        if(x<0||x>=width||z<0||z>=height) return Double.NaN;
        return elevations[z][x];
    }
    public long validSampleCount() {
        long count=0;
        for(double[] row:elevations) for(double v:row) if(Double.isFinite(v)) count++;
        return count;
    }
}

package jp.nestaida.gsiworld.gsi;

import jp.nestaida.gsiworld.geo.GeoBounds;
import java.util.ArrayList;
import java.util.List;

/** Inclusive XYZ tile rectangle. */
public record TileRange(int zoom, int minX, int minY, int maxX, int maxY) {
    public TileRange {
        if (minX > maxX || minY > maxY) throw new IllegalArgumentException("Empty tile range");
        new TileCoordinate(zoom, minX, minY);
        new TileCoordinate(zoom, maxX, maxY);
    }
    public static TileRange covering(GeoBounds bounds, int zoom) {
        var northwest = TileCoordinate.fromLatLon(bounds.north(), bounds.west(), zoom);
        var southeast = TileCoordinate.fromLatLon(bounds.south(), bounds.east(), zoom);
        return new TileRange(zoom, northwest.x(), northwest.y(), southeast.x(), southeast.y());
    }
    public List<TileCoordinate> tiles() {
        var result = new ArrayList<TileCoordinate>((maxX-minX+1)*(maxY-minY+1));
        for (int y=minY; y<=maxY; y++) for (int x=minX; x<=maxX; x++) result.add(new TileCoordinate(zoom,x,y));
        return List.copyOf(result);
    }
}

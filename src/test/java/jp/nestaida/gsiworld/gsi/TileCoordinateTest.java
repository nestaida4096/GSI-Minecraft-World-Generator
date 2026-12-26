package jp.nestaida.gsiworld.gsi;

import jp.nestaida.gsiworld.geo.GeoBounds;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TileCoordinateTest {
    @Test void zoomZeroHasSingleTile() {
        assertEquals(new TileCoordinate(0,0,0), TileCoordinate.fromLatLon(35.0, 135.0, 0));
    }
    @Test void knownCoordinateMapsToExpectedTile() {
        var tile = TileCoordinate.fromLatLon(35.681236, 139.767125, 15);
        assertEquals(29105, tile.x());
        assertEquals(12903, tile.y());
    }
    @Test void tileBoundsRoundTripAtCenter() {
        var tile = TileCoordinate.fromLatLon(35.0, 135.0, 12);
        double lat = (tile.northLatitude()+tile.southLatitude())/2;
        double lon = (tile.westLongitude()+tile.eastLongitude())/2;
        assertEquals(tile, TileCoordinate.fromLatLon(lat,lon,tile.zoom()));
    }
    @Test void rangeUsesInclusiveTileEdges() {
        var range = TileRange.covering(new GeoBounds(139.7,35.6,139.8,35.7), 12);
        assertTrue(range.maxX() >= range.minX());
        assertTrue(range.maxY() >= range.minY());
        assertEquals((range.maxX()-range.minX()+1)*(range.maxY()-range.minY()+1), range.tiles().size());
    }
    @Test void rejectsInvalidInputs() {
        assertThrows(IllegalArgumentException.class, () -> TileCoordinate.fromLatLon(91,0,5));
        assertThrows(IllegalArgumentException.class, () -> new TileCoordinate(3,8,0));
    }
}

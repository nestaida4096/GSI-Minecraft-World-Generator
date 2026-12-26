package jp.nestaida.gsiworld.gsi;

import jp.nestaida.gsiworld.geo.GeoBounds;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MapSelectionTest {
    @Test void derivesMapAndDemTileRangesFromRectangle() {
        var selection = new MapSelection(new GeoBounds(136.9, 35.0, 137.0, 35.1), 14);
        assertTrue(selection.mapTileCount() > 0);
        assertEquals(3, selection.demTilePlans().size());
        assertEquals(GsiTileSource.DEM_5A, selection.demTilePlans().getFirst().source());
        assertEquals(14, selection.demTilePlans().getLast().tiles().zoom());
    }

    @Test void rejectsUnsupportedMapZoom() {
        assertThrows(IllegalArgumentException.class,
                () -> new MapSelection(new GeoBounds(136.9, 35.0, 137.0, 35.1), 19));
    }
}

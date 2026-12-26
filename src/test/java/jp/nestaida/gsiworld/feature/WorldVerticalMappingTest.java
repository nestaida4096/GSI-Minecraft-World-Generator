package jp.nestaida.gsiworld.feature;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorldVerticalMappingTest {
    @Test void preservesOneMetrePerBlockAndChecksWorldHeight() {
        var mapping = new WorldVerticalMapping(100.0, 64);
        assertEquals(64, mapping.toMinecraftY(100.0));
        assertEquals(164, mapping.toMinecraftY(200.0));
        var fits = mapping.checkRange(90.0, 200.0, -64, 320);
        assertTrue(fits.fits());
        var overflow = mapping.checkRange(90.0, 300.0, -64, 256);
        assertFalse(overflow.fits());
        assertEquals(8, overflow.blocksAboveLimit());
    }

    @Test void detectsWhenElevationSpanCannotFitEvenAfterOffsetAdjustment() {
        var mapping = new WorldVerticalMapping(0, 0);
        var result = mapping.checkRange(-100, 400, -64, 320);
        assertFalse(result.fits());
        assertFalse(result.canFitWithOffset());
        assertEquals(500, result.requiredHeightBlocks());
        assertEquals(384, result.availableHeightBlocks());
    }

    @Test void rejectsInvalidElevationRanges() {
        var mapping = new WorldVerticalMapping(0, 0);
        assertThrows(IllegalArgumentException.class,
                () -> mapping.checkRange(10, 10, -64, 320));
    }
}

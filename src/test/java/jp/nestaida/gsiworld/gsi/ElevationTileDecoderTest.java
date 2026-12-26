package jp.nestaida.gsiworld.gsi;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ElevationTileDecoderTest {
    @Test void decodesPositiveNegativeAndNoDataValues() {
        assertEquals(3746.95, ElevationTileDecoder.decodeRgb(5, 183, 167), 0.0001);
        assertEquals(-1.0, ElevationTileDecoder.decodeRgb(255, 255, 156), 0.0001);
        assertTrue(Double.isNaN(ElevationTileDecoder.decodeRgb(128, 0, 0)));
    }
}

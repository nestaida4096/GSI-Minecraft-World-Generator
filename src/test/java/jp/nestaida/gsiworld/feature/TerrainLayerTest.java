package jp.nestaida.gsiworld.feature;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;

class TerrainLayerTest {
    @Test void mapsElevationToSolidColumnAtOneToOneScale() {
        var sample = new ElevationSample(12, 34, 72.0, true);
        var mapping = new WorldVerticalMapping(0, 0);
        var output = new ArrayList<BlockPlacement>();
        assertTrue(TerrainLayer.emitColumn(sample, 68, mapping,
                "minecraft:stone", "minecraft:grass_block", output::add));
        assertEquals(5, output.size());
        assertEquals(new BlockPlacement(12, 68, 34, "minecraft:stone"), output.get(0));
        assertEquals(new BlockPlacement(12, 72, 34, "minecraft:grass_block"), output.get(4));
    }

    @Test void missingElevationIsSkippedRatherThanConvertedToZero() {
        var sample = new ElevationSample(1, 2, 0, false);
        var output = new ArrayList<BlockPlacement>();
        assertFalse(TerrainLayer.emitColumn(sample, -64, new WorldVerticalMapping(0, 0),
                "minecraft:stone", "minecraft:grass_block", output::add));
        assertTrue(output.isEmpty());
    }
}

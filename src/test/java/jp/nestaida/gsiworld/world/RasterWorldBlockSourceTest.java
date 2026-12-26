package jp.nestaida.gsiworld.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import jp.nestaida.gsiworld.layer.LayerDefinition;
import jp.nestaida.gsiworld.layer.LayerKind;
import jp.nestaida.gsiworld.layer.LayerStack;
import jp.nestaida.gsiworld.palette.BlockRow;
import org.junit.jupiter.api.Test;

class RasterWorldBlockSourceTest {
    @Test
    void combinesRasterSurfaceAndConfiguredSubsurfaceLayers() {
        var layers = new LayerStack(List.of(
                new LayerDefinition("bedrock", "Bedrock", LayerKind.BEDROCK, -64, 1, "minecraft:bedrock", true),
                new LayerDefinition("foundation", "Foundation", LayerKind.FOUNDATION, -63, 127, "minecraft:stone", true),
                new LayerDefinition("surface", "Map", LayerKind.MAP_SURFACE, 64, 1, "minecraft:grass_block", true)));
        var source = new RasterWorldBlockSource(List.of(
                new BlockRow(0, new String[]{"minecraft:oak_planks", "minecraft:glass"}),
                new BlockRow(1, new String[]{"minecraft:stone", "minecraft:air"})), layers, 64);

        assertEquals("minecraft:oak_planks", source.blockStateAt(0, 64, 0));
        assertEquals("minecraft:glass", source.blockStateAt(1, 64, 0));
        assertEquals("minecraft:bedrock", source.blockStateAt(1, -64, 1));
        assertEquals("minecraft:stone", source.blockStateAt(0, -63, 1));
        assertNull(source.blockStateAt(0, 65, 0));
        assertNull(source.blockStateAt(2, 64, 0));
        assertEquals(2, source.width());
        assertEquals(2, source.depth());
    }

    @Test
    void rejectsNonContiguousRows() {
        assertThrows(IllegalArgumentException.class, () -> new RasterWorldBlockSource(
                List.of(new BlockRow(1, new String[]{"minecraft:stone"})),
                new LayerStack(List.of()), 64));
    }

    @Test
    void rejectsMapYThatDisagreesWithConfiguredSurfaceLayer() {
        var layers = new LayerStack(List.of(
                new LayerDefinition("bedrock", "Bedrock", LayerKind.BEDROCK, -64, 1, "minecraft:bedrock", true),
                new LayerDefinition("foundation", "Foundation", LayerKind.FOUNDATION, -63, 126, "minecraft:stone", true),
                new LayerDefinition("surface", "Map", LayerKind.MAP_SURFACE, 63, 1, "minecraft:grass_block", true)));
        var rows = List.of(new BlockRow(0, new String[]{"minecraft:stone"}));
        var error = assertThrows(IllegalArgumentException.class,
                () -> new RasterWorldBlockSource(rows, layers, 64));
        assertTrue(error.getMessage().contains("must equal"));
    }

    @Test
    void rejectsLayerOverlapBeforeWorldExport() {
        var layers = new LayerStack(List.of(
                new LayerDefinition("bedrock", "Bedrock", LayerKind.BEDROCK, -64, 2, "minecraft:bedrock", true),
                new LayerDefinition("foundation", "Foundation", LayerKind.FOUNDATION, -63, 127, "minecraft:stone", true),
                new LayerDefinition("surface", "Map", LayerKind.MAP_SURFACE, 64, 1, "minecraft:grass_block", true)));
        var rows = List.of(new BlockRow(0, new String[]{"minecraft:stone"}));
        assertThrows(IllegalArgumentException.class,
                () -> new RasterWorldBlockSource(rows, layers, 64));
    }
}

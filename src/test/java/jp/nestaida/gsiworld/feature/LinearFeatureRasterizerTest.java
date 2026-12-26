package jp.nestaida.gsiworld.feature;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;

class LinearFeatureRasterizerTest {
    @Test void roadAndRailwayCanBeToggledIndependently() {
        var road = new LinearMapFeature(LinearFeatureKind.ROAD,
                java.util.List.of(new GridPoint(0, 0), new GridPoint(3, 0)),
                70, 1, "minecraft:gravel");
        var rail = new LinearMapFeature(LinearFeatureKind.RAILWAY,
                java.util.List.of(new GridPoint(0, 2), new GridPoint(3, 2)),
                70, 1, "minecraft:rail");
        var output = new ArrayList<BlockPlacement>();
        var settings = new WorldObjectSettings(true, false, true);
        LinearFeatureRasterizer.emit(road, settings, output::add);
        LinearFeatureRasterizer.emit(rail, settings, output::add);
        assertEquals(4, output.size());
        assertTrue(output.stream().allMatch(p -> p.z() == 2));
    }

    @Test void respectsConfiguredWidth() {
        var road = new LinearMapFeature(LinearFeatureKind.ROAD,
                java.util.List.of(new GridPoint(0, 0), new GridPoint(2, 0)),
                70, 3, "minecraft:gravel");
        var output = new ArrayList<BlockPlacement>();
        LinearFeatureRasterizer.emit(road, WorldObjectSettings.defaults(), output::add);
        assertEquals(15, output.size());
    }
}

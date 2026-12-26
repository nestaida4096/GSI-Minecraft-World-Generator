package jp.nestaida.gsiworld.feature;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;

class BuildingShellRasterizerTest {
    @Test void emitsPerimeterWallsAndRoofButLeavesInteriorHollow() {
        var building = new BuildingFootprint(
                java.util.List.of(new GridPoint(0,0), new GridPoint(4,0),
                        new GridPoint(4,4), new GridPoint(0,4)),
                10, 3, "minecraft:bricks", "minecraft:stone");
        var placements = new ArrayList<BlockPlacement>();
        BuildingShellRasterizer.emit(building, placements::add);

        assertTrue(placements.contains(new BlockPlacement(0, 11, 0, "minecraft:bricks")));
        assertTrue(placements.contains(new BlockPlacement(2, 13, 2, "minecraft:stone")));
        assertFalse(placements.contains(new BlockPlacement(2, 11, 2, "minecraft:bricks")));
        assertFalse(placements.contains(new BlockPlacement(2, 12, 2, "minecraft:bricks")));
    }

    @Test void buildingVisibilitySwitchSuppressesAllPlacements() {
        var building = new BuildingFootprint(
                java.util.List.of(new GridPoint(0,0), new GridPoint(2,0), new GridPoint(2,2), new GridPoint(0,2)),
                10, 2, "minecraft:bricks", "minecraft:stone");
        var placements = new ArrayList<BlockPlacement>();
        BuildingShellRasterizer.emit(building, new WorldObjectSettings(false, true, true), placements::add);
        assertTrue(placements.isEmpty());
    }

    @Test void rejectsInvalidFootprints() {
        assertThrows(IllegalArgumentException.class, () ->
                new BuildingFootprint(java.util.List.of(new GridPoint(0,0), new GridPoint(1,1)),
                        0, 3, "minecraft:bricks", "minecraft:stone"));
    }
}

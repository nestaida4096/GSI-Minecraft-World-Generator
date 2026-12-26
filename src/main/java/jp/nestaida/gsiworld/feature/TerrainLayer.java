package jp.nestaida.gsiworld.feature;

import java.util.function.Consumer;

/** Converts valid DEM samples into streamed solid terrain columns without changing vertical scale. */
public final class TerrainLayer {
    private TerrainLayer() { }

    public static boolean emitColumn(ElevationSample sample, int baseY,
                                     WorldVerticalMapping verticalMapping,
                                     String fillBlock, String surfaceBlock,
                                     Consumer<BlockPlacement> sink) {
        if (sample == null || verticalMapping == null || sink == null) {
            throw new IllegalArgumentException("Sample, vertical mapping and sink are required");
        }
        if (!sample.valid()) return false;
        validateBlock(fillBlock);
        validateBlock(surfaceBlock);
        int surfaceY = verticalMapping.toMinecraftY(sample.elevationMeters());
        if (surfaceY < baseY) {
            throw new IllegalArgumentException("Mapped terrain surface is below configured terrain base Y");
        }
        for (int y = baseY; y < surfaceY; y++) {
            sink.accept(new BlockPlacement(sample.x(), y, sample.z(), fillBlock));
        }
        sink.accept(new BlockPlacement(sample.x(), surfaceY, sample.z(), surfaceBlock));
        return true;
    }

    private static void validateBlock(String block) {
        if (block == null || !block.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
            throw new IllegalArgumentException("Invalid block ID: " + block);
        }
    }
}

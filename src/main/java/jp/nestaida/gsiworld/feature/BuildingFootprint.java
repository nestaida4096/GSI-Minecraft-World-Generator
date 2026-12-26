package jp.nestaida.gsiworld.feature;

import java.util.List;

/** Polygon footprint and exterior materials for a hollow building shell. */
public record BuildingFootprint(List<GridPoint> outline, int baseY, int height,
                                String wallBlock, String roofBlock) {
    public BuildingFootprint {
        outline = List.copyOf(outline);
        if (outline.size() < 3) throw new IllegalArgumentException("A building footprint needs at least three points");
        if (height < 1) throw new IllegalArgumentException("Building height must be positive");
        Math.addExact(baseY, height);
        validateBlock(wallBlock);
        validateBlock(roofBlock);
    }

    private static void validateBlock(String block) {
        if (block == null || !block.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
            throw new IllegalArgumentException("Invalid block ID: " + block);
        }
    }
}

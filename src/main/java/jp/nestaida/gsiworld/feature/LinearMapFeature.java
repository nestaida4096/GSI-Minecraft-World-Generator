package jp.nestaida.gsiworld.feature;

import java.util.List;

/** Projected centerline feature with explicit width and block representation. */
public record LinearMapFeature(LinearFeatureKind kind, List<GridPoint> centerline,
                              int y, int width, String blockState) {
    public LinearMapFeature {
        if (kind == null) throw new IllegalArgumentException("Feature kind is required");
        centerline = List.copyOf(centerline);
        if (centerline.size() < 2) throw new IllegalArgumentException("A linear feature needs at least two points");
        if (width < 1) throw new IllegalArgumentException("Feature width must be positive");
        if (blockState == null || !blockState.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
            throw new IllegalArgumentException("Invalid block ID: " + blockState);
        }
    }
}

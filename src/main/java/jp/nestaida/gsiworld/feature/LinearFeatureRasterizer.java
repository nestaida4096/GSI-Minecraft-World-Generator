package jp.nestaida.gsiworld.feature;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

/** Rasterizes a road or railway centerline to a configurable-width block strip. */
public final class LinearFeatureRasterizer {
    private LinearFeatureRasterizer() { }

    public static void emit(LinearMapFeature feature, WorldObjectSettings settings,
                            Consumer<BlockPlacement> sink) {
        if (feature == null || settings == null || sink == null) {
            throw new IllegalArgumentException("Feature, settings and sink are required");
        }
        if (feature.kind() == LinearFeatureKind.ROAD && !settings.roadsEnabled()) return;
        if (feature.kind() == LinearFeatureKind.RAILWAY && !settings.railwaysEnabled()) return;

        var centerline = feature.centerline();
        var cells = new HashSet<GridPoint>();
        for (int i = 0; i < centerline.size() - 1; i++) {
            rasterizeSegment(centerline.get(i), centerline.get(i + 1), cells);
        }
        int lower = -((feature.width() - 1) / 2);
        int upper = feature.width() / 2;
        var expanded = new HashSet<GridPoint>();
        for (var cell : cells) {
            for (int dz = lower; dz <= upper; dz++) {
                for (int dx = lower; dx <= upper; dx++) {
                    expanded.add(new GridPoint(Math.addExact(cell.x(), dx), Math.addExact(cell.z(), dz)));
                }
            }
        }
        for (var cell : expanded) {
            sink.accept(new BlockPlacement(cell.x(), feature.y(), cell.z(), feature.blockState()));
        }
    }

    private static void rasterizeSegment(GridPoint a, GridPoint b, Set<GridPoint> output) {
        int x = a.x(), z = a.z();
        int dx = Math.abs(b.x() - a.x()), dz = Math.abs(b.z() - a.z());
        int sx = Integer.compare(b.x(), a.x()), sz = Integer.compare(b.z(), a.z());
        int error = dx - dz;
        while (true) {
            output.add(new GridPoint(x, z));
            if (x == b.x() && z == b.z()) break;
            int twice = 2 * error;
            if (twice > -dz) { error -= dz; x += sx; }
            if (twice < dx) { error += dx; z += sz; }
        }
    }
}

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

        var cells = new HashSet<GridPoint>();
        var points = feature.centerline();
        for (int i = 0; i < points.size() - 1; i++) {
            rasterizeSegment(points.get(i), points.get(i + 1), feature.width(), cells);
        }
        for (var cell : cells) {
            sink.accept(new BlockPlacement(cell.x(), feature.y(), cell.z(), feature.blockState()));
        }
    }

    private static void rasterizeSegment(GridPoint a, GridPoint b, int width, Set<GridPoint> output) {
        int x = a.x(), z = a.z();
        int dx = b.x() - a.x(), dz = b.z() - a.z();
        int absDx = Math.abs(dx), absDz = Math.abs(dz);
        int sx = Integer.compare(dx, 0), sz = Integer.compare(dz, 0);
        int error = absDx - absDz;
        double length = Math.hypot(dx, dz);
        double normalX = length == 0 ? 0 : -dz / length;
        double normalZ = length == 0 ? 1 : dx / length;
        int lower = -((width - 1) / 2);
        int upper = width / 2;
        while (true) {
            for (int offset = lower; offset <= upper; offset++) {
                int cellX = (int) Math.round(x + normalX * offset);
                int cellZ = (int) Math.round(z + normalZ * offset);
                output.add(new GridPoint(cellX, cellZ));
            }
            if (x == b.x() && z == b.z()) break;
            int twice = 2 * error;
            if (twice > -absDz) { error -= absDz; x += sx; }
            if (twice < absDx) { error += absDx; z += sz; }
        }
    }
}

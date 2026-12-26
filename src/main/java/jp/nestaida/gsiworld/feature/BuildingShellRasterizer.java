package jp.nestaida.gsiworld.feature;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

/** Rasterizes building perimeter walls and a one-block roof; the interior is never filled. */
public final class BuildingShellRasterizer {
    private BuildingShellRasterizer() { }

    public static void emit(BuildingFootprint building, WorldObjectSettings settings, Consumer<BlockPlacement> sink) {
        if (settings == null) throw new IllegalArgumentException("Object settings are required");
        if (settings.buildingsEnabled()) emit(building, sink);
    }

    public static void emit(BuildingFootprint building, Consumer<BlockPlacement> sink) {
        if (building == null || sink == null) throw new IllegalArgumentException("Building and sink are required");
        var perimeter = new HashSet<GridPoint>();
        var points = building.outline();
        for (int i = 0; i < points.size(); i++) {
            rasterizeEdge(points.get(i), points.get((i + 1) % points.size()), perimeter);
        }
        for (var point : perimeter) {
            for (int y = building.baseY(); y < building.baseY() + building.height(); y++) {
                sink.accept(new BlockPlacement(point.x(), y, point.z(), building.wallBlock()));
            }
        }
        int roofY = Math.addExact(building.baseY(), building.height());
        for (int z = minZ(points); z <= maxZ(points); z++) {
            for (int x = minX(points); x <= maxX(points); x++) {
                if (insideOrOnBoundary(x + 0.5, z + 0.5, points)) {
                    sink.accept(new BlockPlacement(x, roofY, z, building.roofBlock()));
                }
            }
        }
    }

    private static void rasterizeEdge(GridPoint a, GridPoint b, Set<GridPoint> output) {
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

    private static boolean insideOrOnBoundary(double x, double z, java.util.List<GridPoint> polygon) {
        boolean inside = false;
        for (int i = 0, j = polygon.size() - 1; i < polygon.size(); j = i++) {
            var a = polygon.get(i); var b = polygon.get(j);
            if ((a.z() > z) != (b.z() > z)
                    && x < (double)(b.x() - a.x()) * (z - a.z()) / (b.z() - a.z()) + a.x()) {
                inside = !inside;
            }
        }
        return inside;
    }

    private static int minX(java.util.List<GridPoint> p) { return p.stream().mapToInt(GridPoint::x).min().orElseThrow(); }
    private static int maxX(java.util.List<GridPoint> p) { return p.stream().mapToInt(GridPoint::x).max().orElseThrow(); }
    private static int minZ(java.util.List<GridPoint> p) { return p.stream().mapToInt(GridPoint::z).min().orElseThrow(); }
    private static int maxZ(java.util.List<GridPoint> p) { return p.stream().mapToInt(GridPoint::z).max().orElseThrow(); }
}

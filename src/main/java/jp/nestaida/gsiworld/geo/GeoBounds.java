package jp.nestaida.gsiworld.geo;

/** Geographic bounds in decimal degrees. North must be >= south. */
public record GeoBounds(double west, double south, double east, double north) {
    public GeoBounds {
        if (!Double.isFinite(west) || !Double.isFinite(south) || !Double.isFinite(east) || !Double.isFinite(north))
            throw new IllegalArgumentException("Bounds must be finite");
        if (west < -180 || east > 180 || west >= east) throw new IllegalArgumentException("Invalid longitude bounds");
        if (south < -90 || north > 90 || south >= north) throw new IllegalArgumentException("Invalid latitude bounds");
    }
}

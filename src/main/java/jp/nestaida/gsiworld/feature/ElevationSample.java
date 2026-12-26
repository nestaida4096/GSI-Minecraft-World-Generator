package jp.nestaida.gsiworld.feature;

/** One projected DEM sample; invalid samples remain explicit and are never treated as zero elevation. */
public record ElevationSample(int x, int z, double elevationMeters, boolean valid) {
    public ElevationSample {
        if (valid && !Double.isFinite(elevationMeters)) {
            throw new IllegalArgumentException("Valid elevation samples must be finite");
        }
    }
}

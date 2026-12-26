package jp.nestaida.gsiworld.feature;

/**
 * Maps elevations to Minecraft Y without vertical scaling.
 * One metre of elevation always maps to one block; datumMinecraftY is the
 * configurable Minecraft Y coordinate assigned to datumElevationMeters.
 */
public record WorldVerticalMapping(double datumElevationMeters, int datumMinecraftY) {
    public WorldVerticalMapping {
        if (!Double.isFinite(datumElevationMeters)) {
            throw new IllegalArgumentException("Vertical datum elevation must be finite");
        }
    }

    public int toMinecraftY(double elevationMeters) {
        if (!Double.isFinite(elevationMeters)) {
            throw new IllegalArgumentException("Elevation must be finite");
        }
        double mapped = datumMinecraftY + (elevationMeters - datumElevationMeters);
        if (mapped < Integer.MIN_VALUE || mapped > Integer.MAX_VALUE) {
            throw new ArithmeticException("Mapped Minecraft Y exceeds integer range");
        }
        return (int) Math.round(mapped);
    }

    public VerticalRangeCheck checkRange(double minElevationMeters,
                                         double maxElevationExclusiveMeters,
                                         int minWorldY,
                                         int maxWorldYExclusive) {
        if (!Double.isFinite(minElevationMeters) || !Double.isFinite(maxElevationExclusiveMeters)
                || minElevationMeters >= maxElevationExclusiveMeters) {
            throw new IllegalArgumentException("Invalid elevation range");
        }
        if (minWorldY >= maxWorldYExclusive) {
            throw new IllegalArgumentException("Invalid Minecraft build-height range");
        }
        int mappedMin = toMinecraftY(minElevationMeters);
        int mappedMaxExclusive = toMinecraftY(maxElevationExclusiveMeters);
        long required = (long) mappedMaxExclusive - mappedMin;
        long available = (long) maxWorldYExclusive - minWorldY;
        long below = Math.max(0L, (long) minWorldY - mappedMin);
        long above = Math.max(0L, (long) mappedMaxExclusive - maxWorldYExclusive);
        boolean canFitWithOffset = required <= available;
        boolean fits = canFitWithOffset && mappedMin >= minWorldY && mappedMaxExclusive <= maxWorldYExclusive;
        return new VerticalRangeCheck(mappedMin, mappedMaxExclusive, fits,
                below, above, required, available, canFitWithOffset);
    }

    public record VerticalRangeCheck(int minY, int maxYExclusive, boolean fits,
                                     long blocksBelowLimit, long blocksAboveLimit,
                                     long requiredHeightBlocks, long availableHeightBlocks,
                                     boolean canFitWithOffset) { }
}

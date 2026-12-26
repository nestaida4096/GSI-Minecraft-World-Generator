package jp.nestaida.gsiworld.world;

/** Geographic and source attribution data copied beside the generated world. */
public record WorldExportMetadata(String sourceName, String sourceUrl, String attribution,
                                  String termsStatus, String coordinateReferenceSystem,
                                  double originEastingMetres, double originNorthingMetres,
                                  double pixelSizeMetres, double datumElevationMetres,
                                  int datumMinecraftY) {
    public WorldExportMetadata {
        if (sourceName == null || sourceName.isBlank()) throw new IllegalArgumentException("Source name is required");
        if (termsStatus == null || termsStatus.isBlank()) throw new IllegalArgumentException("Terms status is required");
        if (!Double.isFinite(originEastingMetres) || !Double.isFinite(originNorthingMetres)
                || !Double.isFinite(pixelSizeMetres) || pixelSizeMetres <= 0
                || !Double.isFinite(datumElevationMetres)) {
            throw new IllegalArgumentException("Invalid geographic metadata values");
        }
    }

    public static WorldExportMetadata unspecified() {
        return new WorldExportMetadata("unspecified", "", "Attribution not supplied",
                "UNVERIFIED", "UNSPECIFIED", 0, 0, 1, 0, 64);
    }
}

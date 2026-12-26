package jp.nestaida.gsiworld.gsi;

/** XYZ slippy-map tile coordinate (origin at north-west). */
public record TileCoordinate(int zoom, int x, int y) {
    public static final double MAX_MERCATOR_LAT = 85.0511287798066;
    public TileCoordinate {
        if (zoom < 0 || zoom > 22) throw new IllegalArgumentException("zoom must be in [0,22]");
        int limit = 1 << zoom;
        if (x < 0 || x >= limit || y < 0 || y >= limit) throw new IllegalArgumentException("tile outside zoom range");
    }

    public static TileCoordinate fromLatLon(double latitude, double longitude, int zoom) {
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude) || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180)
            throw new IllegalArgumentException("Invalid latitude/longitude");
        if (zoom < 0 || zoom > 22) throw new IllegalArgumentException("zoom must be in [0,22]");
        double lat = Math.max(-MAX_MERCATOR_LAT, Math.min(MAX_MERCATOR_LAT, latitude));
        int n = 1 << zoom;
        int x = (int) Math.floor((longitude + 180.0) / 360.0 * n);
        double latRad = Math.toRadians(lat);
        int y = (int) Math.floor((1.0 - Math.log(Math.tan(latRad) + 1.0 / Math.cos(latRad)) / Math.PI) / 2.0 * n);
        return new TileCoordinate(zoom, Math.min(n - 1, x), Math.max(0, Math.min(n - 1, y)));
    }

    public double westLongitude() { return x / (double) (1 << zoom) * 360.0 - 180.0; }
    public double eastLongitude() { return (x + 1.0) / (1 << zoom) * 360.0 - 180.0; }
    public double northLatitude() { return latitudeAt(y); }
    public double southLatitude() { return latitudeAt(y + 1.0); }
    private double latitudeAt(double tileY) {
        double n = Math.PI - 2.0 * Math.PI * tileY / (1 << zoom);
        return Math.toDegrees(Math.atan(Math.sinh(n)));
    }
}

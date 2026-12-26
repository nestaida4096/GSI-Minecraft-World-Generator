package jp.nestaida.gsiworld.geo;

import org.locationtech.proj4j.CRSFactory;
import org.locationtech.proj4j.CoordinateReferenceSystem;
import org.locationtech.proj4j.CoordinateTransform;
import org.locationtech.proj4j.CoordinateTransformFactory;
import org.locationtech.proj4j.ProjCoordinate;

/**
 * Explicit WGS84 longitude/latitude to JGD2011 Japan Plane Rectangular conversion.
 * The zone is deliberately caller-selected; the application never guesses a zone.
 */
public final class JapanPlaneProjection {
    private static final CoordinateReferenceSystem WGS84 =
            new CRSFactory().createFromName("EPSG:4326");

    public enum Zone {
        I(6669), II(6670), III(6671), IV(6672), V(6673), VI(6674), VII(6675),
        VIII(6676), IX(6677), X(6678), XI(6679), XII(6680), XIII(6681),
        XIV(6682), XV(6683), XVI(6684), XVII(6685), XVIII(6686), XIX(6687);

        private final int epsg;
        Zone(int epsg) { this.epsg = epsg; }
        public int epsg() { return epsg; }
    }

    public record MetricPoint(double eastingMetres, double northingMetres, int epsg) {
        public MetricPoint {
            if (!Double.isFinite(eastingMetres) || !Double.isFinite(northingMetres))
                throw new IllegalArgumentException("Projected coordinates must be finite");
        }
    }

    private final Zone zone;
    private final CoordinateReferenceSystem target;
    private final CoordinateTransform forward;
    private final CoordinateTransform inverse;

    public JapanPlaneProjection(Zone zone) {
        if (zone == null) throw new IllegalArgumentException("A Japan plane zone must be selected explicitly");
        this.zone = zone;
        CRSFactory factory = new CRSFactory();
        this.target = factory.createFromName("EPSG:" + zone.epsg());
        CoordinateTransformFactory transforms = new CoordinateTransformFactory();
        this.forward = transforms.createTransform(WGS84, target);
        this.inverse = transforms.createTransform(target, WGS84);
    }

    public Zone zone() { return zone; }
    public int epsg() { return zone.epsg(); }

    public MetricPoint toMetric(double longitudeDegrees, double latitudeDegrees) {
        if (!Double.isFinite(longitudeDegrees) || !Double.isFinite(latitudeDegrees)
                || longitudeDegrees < -180 || longitudeDegrees > 180
                || latitudeDegrees < -90 || latitudeDegrees > 90)
            throw new IllegalArgumentException("Longitude/latitude is outside valid WGS84 bounds");
        ProjCoordinate result = forward.transform(
                new ProjCoordinate(longitudeDegrees, latitudeDegrees), new ProjCoordinate());
        return new MetricPoint(result.x, result.y, epsg());
    }

    public ProjCoordinate toWgs84(MetricPoint point) {
        if (point == null || point.epsg() != epsg())
            throw new IllegalArgumentException("Metric point CRS does not match selected zone EPSG:" + epsg());
        return inverse.transform(new ProjCoordinate(point.eastingMetres(), point.northingMetres()),
                new ProjCoordinate());
    }

    public String metadata() {
        return "EPSG:" + epsg() + "; axis=easting,northing; units=metres; input=EPSG:4326 longitude,latitude";
    }
}

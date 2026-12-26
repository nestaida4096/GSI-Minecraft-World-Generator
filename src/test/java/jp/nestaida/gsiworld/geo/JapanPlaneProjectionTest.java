package jp.nestaida.gsiworld.geo;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JapanPlaneProjectionTest {
    @Test
    void roundTripsTokyoCoordinatesInExplicitZoneNine() {
        var projection = new JapanPlaneProjection(JapanPlaneProjection.Zone.IX);
        var metric = projection.toMetric(139.767125, 35.681236);
        var restored = projection.toWgs84(metric);

        assertEquals(6677, metric.epsg());
        assertEquals(139.767125, restored.x, 1e-7);
        assertEquals(35.681236, restored.y, 1e-7);
        assertTrue(Double.isFinite(metric.eastingMetres()));
        assertTrue(Double.isFinite(metric.northingMetres()));
        assertTrue(projection.metadata().contains("EPSG:6677"));
    }

    @Test
    void rejectsInvalidCoordinatesAndMismatchedCrs() {
        var projection = new JapanPlaneProjection(JapanPlaneProjection.Zone.IX);
        assertThrows(IllegalArgumentException.class, () -> projection.toMetric(200, 35));
        assertThrows(IllegalArgumentException.class,
                () -> projection.toWgs84(new JapanPlaneProjection.MetricPoint(0, 0, 6676)));
    }

    @Test
    void requiresExplicitZone() {
        assertThrows(IllegalArgumentException.class, () -> new JapanPlaneProjection(null));
    }
}

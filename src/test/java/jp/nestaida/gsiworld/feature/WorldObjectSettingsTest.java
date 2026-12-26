package jp.nestaida.gsiworld.feature;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorldObjectSettingsTest {
    @Test void categoriesCanBeEnabledIndependently() {
        var settings = new WorldObjectSettings(true, false, true);
        assertTrue(settings.buildingsEnabled());
        assertFalse(settings.roadsEnabled());
        assertTrue(settings.railwaysEnabled());
    }
}

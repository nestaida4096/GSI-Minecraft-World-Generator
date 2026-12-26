package jp.nestaida.gsiworld.feature;

/** Independent switches for optional map object categories. */
public record WorldObjectSettings(boolean buildingsEnabled,
                                  boolean roadsEnabled,
                                  boolean railwaysEnabled) {
    public static WorldObjectSettings defaults() {
        return new WorldObjectSettings(true, true, true);
    }
}

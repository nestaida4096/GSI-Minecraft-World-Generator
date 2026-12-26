package jp.nestaida.gsiworld.geo;

@FunctionalInterface
public interface ProjectedRasterRowConsumer {
    void accept(ProjectedRasterRow row) throws java.io.IOException;
}

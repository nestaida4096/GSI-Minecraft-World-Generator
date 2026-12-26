package jp.nestaida.gsiworld.palette;

@FunctionalInterface
public interface BlockRowConsumer {
    void accept(BlockRow row) throws java.io.IOException;
}

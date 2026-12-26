package jp.nestaida.gsiworld.world;

/** Supplies a block state at an absolute world coordinate; null means air. */
@FunctionalInterface
public interface WorldBlockSource {
    String blockStateAt(int x, int y, int z);
}

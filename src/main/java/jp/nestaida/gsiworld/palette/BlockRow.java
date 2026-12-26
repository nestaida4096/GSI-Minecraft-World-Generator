package jp.nestaida.gsiworld.palette;

/** A single X row of block states, retaining its projected raster Y index. */
public record BlockRow(int y, String[] blockStates) {
    public BlockRow {
        if (y < 0 || blockStates == null) throw new IllegalArgumentException("Invalid block row");
        blockStates = blockStates.clone();
    }
    @Override public String[] blockStates() { return blockStates.clone(); }
}

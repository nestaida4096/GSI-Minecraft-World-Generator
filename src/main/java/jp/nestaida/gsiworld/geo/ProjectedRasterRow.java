package jp.nestaida.gsiworld.geo;

/** One complete north-to-south row of ARGB samples. */
public record ProjectedRasterRow(int y, int[] argb) {
    public ProjectedRasterRow { argb = argb.clone(); }
    @Override public int[] argb() { return argb.clone(); }
}

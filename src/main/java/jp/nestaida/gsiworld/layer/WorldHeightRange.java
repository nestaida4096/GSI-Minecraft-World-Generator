package jp.nestaida.gsiworld.layer;

/** Inclusive minimum Y and exclusive maximum Y supported by a target world format. */
public record WorldHeightRange(int minY, int maxYExclusive) {
    public WorldHeightRange {
        if (minY >= maxYExclusive) throw new IllegalArgumentException("Invalid world height range");
    }
    public boolean contains(int y) { return y >= minY && y < maxYExclusive; }
}

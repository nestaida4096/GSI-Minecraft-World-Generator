package jp.nestaida.gsiworld.feature;

/** One generated block in world coordinates. */
public record BlockPlacement(int x, int y, int z, String blockState) {
    public BlockPlacement {
        if (blockState == null || !blockState.matches("[a-z0-9_.-]+:[a-z0-9_./-]+(?:\\[[a-zA-Z0-9_.,=\\-]+\\])?")) {
            throw new IllegalArgumentException("Invalid namespaced block state: " + blockState);
        }
    }
}

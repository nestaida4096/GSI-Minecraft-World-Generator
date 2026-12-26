package jp.nestaida.gsiworld.world;

/** Explicit target-version and world-height settings for a generated Java Edition world. */
public record WorldExportSettings(String worldName, int width, int depth,
                                  int minY, int maxYExclusive, int dataVersion,
                                  String defaultBiome, int spawnX, int spawnY, int spawnZ) {
    public WorldExportSettings {
        if (worldName == null || worldName.isBlank()) throw new IllegalArgumentException("World name is required");
        if (width < 1 || depth < 1) throw new IllegalArgumentException("World dimensions must be positive");
        if (minY >= maxYExclusive || Math.floorMod(minY, 16) != 0
                || Math.floorMod(maxYExclusive, 16) != 0) {
            throw new IllegalArgumentException("World Y bounds must be ordered and aligned to 16-block sections");
        }
        if (maxYExclusive - (long) minY > 65536L) throw new IllegalArgumentException("Export height exceeds the application resource-safety ceiling of 65536 blocks; this is not Minecraft vanilla height limit");
        if (dataVersion != 3955) throw new IllegalArgumentException("Only Minecraft Java 1.21.1 (DataVersion 3955) is currently supported");
        if (defaultBiome == null || !defaultBiome.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))
            throw new IllegalArgumentException("Invalid biome resource location");
        if (spawnX < 0 || spawnX >= width || spawnZ < 0 || spawnZ >= depth
                || spawnY < minY || spawnY >= maxYExclusive) {
            throw new IllegalArgumentException("Spawn position is outside the exported volume");
        }
    }

    public static WorldExportSettings java1_21_1(String worldName, int width, int depth,
                                                  int minY, int maxYExclusive) {
        return new WorldExportSettings(worldName, width, depth, minY, maxYExclusive,
                3955, "minecraft:plains", width / 2, Math.max(minY + 1, 64), depth / 2);
    }
}

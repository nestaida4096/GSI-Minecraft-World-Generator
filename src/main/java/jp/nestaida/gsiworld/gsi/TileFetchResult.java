package jp.nestaida.gsiworld.gsi;

import java.nio.file.Path;
import java.time.Instant;

public record TileFetchResult(TileCoordinate coordinate, Status status, Path file, Instant retrievedAt, String detail) {
    public enum Status { DOWNLOADED, CACHE_HIT, MISSING, FAILED }
}

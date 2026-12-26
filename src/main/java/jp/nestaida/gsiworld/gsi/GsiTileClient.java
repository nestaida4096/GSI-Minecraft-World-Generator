package jp.nestaida.gsiworld.gsi;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

/** Conservative synchronous GSI tile client with a content cache and bounded retry policy. */
public final class GsiTileClient {
    private final HttpClient http;
    private final Path cacheRoot;
    private final Duration requestInterval;
    private final int maxAttempts;
    private long nextRequestNanos;

    public GsiTileClient(Path cacheRoot) {
        this(cacheRoot, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build(), Duration.ofMillis(250), 3);
    }
    GsiTileClient(Path cacheRoot, HttpClient http, Duration requestInterval, int maxAttempts) {
        if (maxAttempts < 1) throw new IllegalArgumentException("maxAttempts must be positive");
        this.cacheRoot = cacheRoot; this.http = http; this.requestInterval = requestInterval; this.maxAttempts = maxAttempts;
    }

    public synchronized TileFetchResult fetch(GsiTileSource source, TileCoordinate tile) throws IOException, InterruptedException {
        String url = source.url(tile);
        Path target = cacheRoot.resolve(source.id()).resolve(Integer.toString(tile.zoom())).resolve(Integer.toString(tile.x())).resolve(tile.y()+"."+source.extension());
        if (Files.isRegularFile(target)) {
            if (isImage(target))
                return new TileFetchResult(tile, TileFetchResult.Status.CACHE_HIT, target, Instant.now(), "cache");
            Files.delete(target); // Never preserve a corrupt cache entry as a future cache hit.
        }
        Files.createDirectories(target.getParent());
        for (int attempt=1; attempt<=maxAttempts; attempt++) {
            waitForSlot();
            var request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20))
                    .header("User-Agent", "GSI-Minecraft-World-Generator/0.1 (+https://github.com/nestaida4096/GSI-Minecraft-World-Generator)")
                    .GET().build();
            HttpResponse<byte[]> response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
            int status = response.statusCode();
            if (status == 404 || status == 410) return new TileFetchResult(tile, TileFetchResult.Status.MISSING, null, Instant.now(), "HTTP " + status);
            if (status >= 200 && status < 300) {
                if (!isImage(response.body())) return new TileFetchResult(tile, TileFetchResult.Status.MISSING, null, Instant.now(), "Response is not a decodable image");
                Path temp = target.resolveSibling(target.getFileName()+".part");
                Files.write(temp, response.body());
                try { Files.move(temp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE); }
                catch (java.nio.file.AtomicMoveNotSupportedException ex) { Files.move(temp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING); }
                return new TileFetchResult(tile, TileFetchResult.Status.DOWNLOADED, target, Instant.now(), "HTTP " + status);
            }
            if (status != 429 && status < 500) return new TileFetchResult(tile, TileFetchResult.Status.FAILED, null, Instant.now(), "HTTP " + status);
            if (attempt < maxAttempts) {
                long backoff = Math.min(8000L, 500L << (attempt - 1));
                long retryAfter = retryAfterMillis(response);
                Thread.sleep(Math.max(backoff, retryAfter));
            }
        }
        return new TileFetchResult(tile, TileFetchResult.Status.FAILED, null, Instant.now(), "Retry limit exceeded");
    }

    private static long retryAfterMillis(HttpResponse<?> response) {
        var value = response.headers().firstValue("Retry-After");
        if (value.isEmpty()) return 0L;
        String header = value.get().trim();
        try {
            long seconds = Long.parseLong(header);
            return Math.min(30_000L, Math.max(0L, seconds * 1000L));
        } catch (NumberFormatException ignored) {
            try {
                var retryAt = java.time.ZonedDateTime.parse(header, java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
                return Math.min(30_000L, Math.max(0L, Duration.between(Instant.now(), retryAt).toMillis()));
            } catch (java.time.DateTimeException invalidDate) {
                return 0L;
            }
        }
    }

    private void waitForSlot() throws InterruptedException {
        long now = System.nanoTime();
        long wait = nextRequestNanos - now;
        if (wait > 0) Thread.sleep(wait / 1_000_000L, (int)(wait % 1_000_000L));
        nextRequestNanos = System.nanoTime() + requestInterval.toNanos();
    }
    private static boolean isImage(Path path) {
        try { return ImageIO.read(path.toFile()) != null; } catch (IOException ex) { return false; }
    }
    private static boolean isImage(byte[] bytes) {
        try { return ImageIO.read(new java.io.ByteArrayInputStream(bytes)) != null; } catch (IOException ex) { return false; }
    }
    public static String sha256(Path path) throws IOException {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))); }
        catch (java.security.NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }
}

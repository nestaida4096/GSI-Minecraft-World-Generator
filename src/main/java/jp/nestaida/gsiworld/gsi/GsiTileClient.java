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

/** Conservative synchronous GSI tile client with an injectable transport and bounded retry policy. */
public final class GsiTileClient {
    private final TileHttpTransport transport;
    private final Path cacheRoot;
    private final Duration requestInterval;
    private final int maxAttempts;
    private long nextRequestNanos;

    public GsiTileClient(Path cacheRoot) {
        this(cacheRoot, defaultTransport(), Duration.ofMillis(250), 3);
    }

    GsiTileClient(Path cacheRoot, TileHttpTransport transport, Duration requestInterval, int maxAttempts) {
        if (maxAttempts < 1) throw new IllegalArgumentException("maxAttempts must be positive");
        if (requestInterval == null || requestInterval.isNegative()) throw new IllegalArgumentException("requestInterval must be non-negative");
        this.cacheRoot = cacheRoot;
        this.transport = transport;
        this.requestInterval = requestInterval;
        this.maxAttempts = maxAttempts;
    }

    private static TileHttpTransport defaultTransport() {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL).build();
        return (uri, timeout) -> {
            HttpRequest request = HttpRequest.newBuilder(uri).timeout(timeout)
                    .header("User-Agent", "GSI-Minecraft-World-Generator/0.1 (+https://github.com/nestaida4096/GSI-Minecraft-World-Generator)")
                    .GET().build();
            try {
                HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
                return new TileHttpTransport.Response(response.statusCode(),
                        response.headers().firstValue("Retry-After").orElse(null), response.body());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw ex;
            }
        };
    }

    public synchronized TileFetchResult fetch(GsiTileSource source, TileCoordinate tile) throws IOException, InterruptedException {
        String url = source.url(tile);
        Path target = cacheRoot.resolve(source.id()).resolve(Integer.toString(tile.zoom()))
                .resolve(Integer.toString(tile.x())).resolve(tile.y() + "." + source.extension());
        if (Files.isRegularFile(target)) {
            if (isImage(target))
                return new TileFetchResult(tile, TileFetchResult.Status.CACHE_HIT, target, Instant.now(), "cache");
            Files.delete(target);
        }
        Files.createDirectories(target.getParent());
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            waitForSlot();
            TileHttpTransport.Response response = transport.get(URI.create(url), Duration.ofSeconds(20));
            int status = response.statusCode();
            if (status == 404 || status == 410)
                return new TileFetchResult(tile, TileFetchResult.Status.MISSING, null, Instant.now(), "HTTP " + status);
            if (status >= 200 && status < 300) {
                if (!isImage(response.body()))
                    return new TileFetchResult(tile, TileFetchResult.Status.FAILED, null, Instant.now(), "Response is not a decodable image");
                Path temp = target.resolveSibling(target.getFileName() + ".part");
                try {
                    Files.write(temp, response.body());
                    try { Files.move(temp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE); }
                    catch (java.nio.file.AtomicMoveNotSupportedException ex) {
                        Files.move(temp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    }
                } finally {
                    Files.deleteIfExists(temp);
                }
                return new TileFetchResult(tile, TileFetchResult.Status.DOWNLOADED, target, Instant.now(), "HTTP " + status);
            }
            if (status != 429 && status < 500)
                return new TileFetchResult(tile, TileFetchResult.Status.FAILED, null, Instant.now(), "HTTP " + status);
            if (attempt < maxAttempts) {
                long backoff = Math.min(8_000L, 500L << (attempt - 1));
                Thread.sleep(Math.max(backoff, retryAfterMillis(response.retryAfter())));
            }
        }
        return new TileFetchResult(tile, TileFetchResult.Status.FAILED, null, Instant.now(), "Retry limit exceeded");
    }

    private static long retryAfterMillis(String header) {
        if (header == null || header.isBlank()) return 0L;
        try {
            long seconds = Long.parseLong(header.trim());
            return Math.min(30_000L, Math.max(0L, seconds * 1000L));
        } catch (NumberFormatException ignored) {
            try {
                var retryAt = java.time.ZonedDateTime.parse(header.trim(),
                        java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
                return Math.min(30_000L, Math.max(0L, Duration.between(Instant.now(), retryAt).toMillis()));
            } catch (java.time.DateTimeException invalidDate) {
                return 0L;
            }
        }
    }

    private void waitForSlot() throws InterruptedException {
        long wait = nextRequestNanos - System.nanoTime();
        if (wait > 0) Thread.sleep(wait / 1_000_000L, (int) (wait % 1_000_000L));
        nextRequestNanos = System.nanoTime() + requestInterval.toNanos();
    }

    private static boolean isImage(Path path) {
        try { return ImageIO.read(path.toFile()) != null; }
        catch (IOException ex) { return false; }
    }
    private static boolean isImage(byte[] bytes) {
        try { return ImageIO.read(new java.io.ByteArrayInputStream(bytes)) != null; }
        catch (IOException ex) { return false; }
    }
    public static String sha256(Path path) throws IOException {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))); }
        catch (java.security.NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }
}

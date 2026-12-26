package jp.nestaida.gsiworld.gsi;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.Properties;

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
        if (cacheRoot == null || transport == null) throw new IllegalArgumentException("cacheRoot and transport are required");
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
        return (uri, timeout, headers) -> {
            HttpRequest.Builder builder = HttpRequest.newBuilder(uri).timeout(timeout)
                    .header("User-Agent", "GSI-Minecraft-World-Generator/0.1 (+https://github.com/nestaida4096/GSI-Minecraft-World-Generator)")
                    .GET();
            headers.forEach(builder::header);
            HttpResponse<byte[]> response = client.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
            return new TileHttpTransport.Response(response.statusCode(),
                    Map.of("ETag", response.headers().firstValue("ETag").orElse(""),
                            "Last-Modified", response.headers().firstValue("Last-Modified").orElse(""),
                            "Retry-After", response.headers().firstValue("Retry-After").orElse("")),
                    response.body());
        };
    }

    public synchronized TileFetchResult fetch(GsiTileSource source, TileCoordinate tile)
            throws IOException, InterruptedException {
        return fetch(source, tile, new TileFetchCancellation());
    }

    public synchronized TileFetchResult fetch(GsiTileSource source, TileCoordinate tile,
                                               TileFetchCancellation cancellation)
            throws IOException, InterruptedException {
        if (source == null || tile == null || cancellation == null)
            throw new IllegalArgumentException("source, tile and cancellation are required");
        cancellation.throwIfCancelled();
        Path target = cacheRoot.resolve(source.id()).resolve(Integer.toString(tile.zoom()))
                .resolve(Integer.toString(tile.x())).resolve(tile.y() + "." + source.extension());
        Path metadata = target.resolveSibling(target.getFileName() + ".http.properties");
        Properties cached = loadMetadata(metadata);
        boolean cacheValid = Files.isRegularFile(target) && isImage(target);
        if (Files.exists(target) && !cacheValid) {
            Files.delete(target);
            Files.deleteIfExists(metadata);
            cached.clear();
        }
        if (cacheValid && cached.getProperty("etag") == null && cached.getProperty("lastModified") == null)
            return result(tile, TileFetchResult.Status.CACHE_HIT, target, "cache; no HTTP validators stored");

        Files.createDirectories(target.getParent());
        Map<String, String> conditional = cacheValid ? conditionalHeaders(cached) : Map.of();
        String lastFailure = "Retry limit exceeded";
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            cancellation.throwIfCancelled();
            waitForSlot(cancellation);
            try {
                TileHttpTransport.Response response = transport.get(URI.create(source.url(tile)),
                        Duration.ofSeconds(20), conditional);
                int status = response.statusCode();
                if (status == 304 && cacheValid) {
                    cached.setProperty("validatedAt", Instant.now().toString());
                    writeMetadata(metadata, cached);
                    return result(tile, TileFetchResult.Status.CACHE_HIT, target, "HTTP 304; cached image revalidated");
                }
                if (status == 404 || status == 410)
                    return result(tile, TileFetchResult.Status.MISSING, null, "HTTP " + status);
                if (status >= 200 && status < 300) {
                    byte[] body = response.body();
                    if (!isImage(body))
                        return result(tile, TileFetchResult.Status.FAILED, null, "Response is not a decodable image");
                    Path temp = target.resolveSibling(target.getFileName() + ".part");
                    try {
                        Files.write(temp, body);
                        moveReplace(temp, target);
                    } finally {
                        Files.deleteIfExists(temp);
                    }
                    Properties fresh = new Properties();
                    putIfPresent(fresh, "etag", response.header("ETag"));
                    putIfPresent(fresh, "lastModified", response.header("Last-Modified"));
                    fresh.setProperty("fetchedAt", Instant.now().toString());
                    fresh.setProperty("sha256", sha256(target));
                    fresh.setProperty("sourceUrl", source.url(tile));
                    writeMetadata(metadata, fresh);
                    return result(tile, TileFetchResult.Status.DOWNLOADED, target, "HTTP " + status);
                }
                if (status != 429 && status < 500)
                    return result(tile, TileFetchResult.Status.FAILED, null, "HTTP " + status);
                lastFailure = "HTTP " + status;
                if (attempt < maxAttempts) sleepCancellable(Math.max(
                        Math.min(8_000L, 500L << (attempt - 1)), retryAfterMillis(response.header("Retry-After"))), cancellation);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw interrupted;
            } catch (IOException networkFailure) {
                lastFailure = networkFailure.getClass().getSimpleName() + ": " + networkFailure.getMessage();
                if (attempt == maxAttempts) break;
                sleepCancellable(Math.min(8_000L, 500L << (attempt - 1)), cancellation);
            }
        }
        return result(tile, TileFetchResult.Status.FAILED, null, "Retry limit exceeded; " + lastFailure);
    }

    private static Map<String, String> conditionalHeaders(Properties metadata) {
        var headers = new java.util.HashMap<String, String>();
        putHeader(headers, "If-None-Match", metadata.getProperty("etag"));
        putHeader(headers, "If-Modified-Since", metadata.getProperty("lastModified"));
        return Map.copyOf(headers);
    }

    private static void putHeader(Map<String, String> headers, String key, String value) {
        if (value != null && !value.isBlank()) headers.put(key, value);
    }
    private static void putIfPresent(Properties properties, String key, String value) {
        if (value != null && !value.isBlank()) properties.setProperty(key, value);
    }
    private static Properties loadMetadata(Path path) throws IOException {
        Properties properties = new Properties();
        if (Files.isRegularFile(path)) try (var input = Files.newInputStream(path)) { properties.load(input); }
        return properties;
    }
    private static void writeMetadata(Path path, Properties properties) throws IOException {
        Path temp = path.resolveSibling(path.getFileName() + ".part");
        try (var output = Files.newOutputStream(temp)) { properties.store(output, "GSI tile HTTP cache metadata"); }
        try { moveReplace(temp, path); } finally { Files.deleteIfExists(temp); }
    }
    private static void moveReplace(Path source, Path target) throws IOException {
        try { Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
        catch (java.nio.file.AtomicMoveNotSupportedException ex) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
    private static TileFetchResult result(TileCoordinate tile, TileFetchResult.Status status, Path file, String detail) {
        return new TileFetchResult(tile, status, file, Instant.now(), detail);
    }
    private void waitForSlot(TileFetchCancellation cancellation) throws InterruptedException {
        long wait = nextRequestNanos - System.nanoTime();
        if (wait > 0) sleepCancellable(wait / 1_000_000L, cancellation);
        nextRequestNanos = System.nanoTime() + requestInterval.toNanos();
    }
    private static void sleepCancellable(long millis, TileFetchCancellation cancellation) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofMillis(Math.max(0, millis)).toNanos();
        while (true) {
            cancellation.throwIfCancelled();
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) return;
            long slice = Math.min(remaining, 100_000_000L);
            Thread.sleep(slice / 1_000_000L, (int) (slice % 1_000_000L));
        }
    }
    private static long retryAfterMillis(String header) {
        if (header == null || header.isBlank()) return 0L;
        try { return Math.min(30_000L, Math.max(0L, Long.parseLong(header.trim()) * 1000L)); }
        catch (NumberFormatException ignored) {
            try {
                var date = java.time.ZonedDateTime.parse(header.trim(),
                        java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
                return Math.min(30_000L, Math.max(0L, Duration.between(Instant.now(), date).toMillis()));
            } catch (java.time.DateTimeException invalid) { return 0L; }
        }
    }
    private static boolean isImage(Path path) {
        try { return ImageIO.read(path.toFile()) != null; } catch (IOException ex) { return false; }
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

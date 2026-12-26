package jp.nestaida.gsiworld.gsi;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class GsiTileClientTest {
    @TempDir Path temp;

    @Test
    void retriesRateLimitThenStoresValidImage() throws Exception {
        byte[] png = png();
        AtomicInteger calls = new AtomicInteger();
        TileHttpTransport transport = (uri, timeout, headers) -> calls.getAndIncrement() == 0
                ? response(429, Map.of("Retry-After", "0"), new byte[0])
                : response(200, Map.of("ETag", "\"v1\""), png);
        var client = new GsiTileClient(temp, transport, Duration.ZERO, 3);
        var result = client.fetch(GsiTileSource.STANDARD_MAP, tile());
        assertEquals(TileFetchResult.Status.DOWNLOADED, result.status());
        assertEquals(2, calls.get());
        assertTrue(Files.isRegularFile(result.file()));
        assertEquals("\"v1\"", java.util.Properties.class.cast(loadMeta(result.file())).getProperty("etag"));
    }

    @Test
    void sendsConditionalRequestAndAcceptsNotModified() throws Exception {
        byte[] png = png();
        AtomicInteger calls = new AtomicInteger();
        TileHttpTransport transport = (uri, timeout, headers) -> {
            if (calls.getAndIncrement() == 0) return response(200, Map.of("ETag", "\"stable\""), png);
            assertEquals("\"stable\"", headers.get("If-None-Match"));
            return response(304, Map.of(), new byte[0]);
        };
        var client = new GsiTileClient(temp, transport, Duration.ZERO, 2);
        var first = client.fetch(GsiTileSource.STANDARD_MAP, tile());
        var second = client.fetch(GsiTileSource.STANDARD_MAP, tile());
        assertEquals(TileFetchResult.Status.DOWNLOADED, first.status());
        assertEquals(TileFetchResult.Status.CACHE_HIT, second.status());
        assertTrue(second.detail().contains("304"));
        assertEquals(2, calls.get());
    }

    @Test
    void returnsMissingForNotFoundWithoutRetry() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        var client = new GsiTileClient(temp, (uri, timeout, headers) -> {
            calls.incrementAndGet(); return response(404, Map.of(), new byte[0]);
        }, Duration.ZERO, 3);
        assertEquals(TileFetchResult.Status.MISSING, client.fetch(GsiTileSource.STANDARD_MAP, tile()).status());
        assertEquals(1, calls.get());
    }

    @Test
    void retriesTransientIoFailure() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        byte[] png = png();
        var client = new GsiTileClient(temp, (uri, timeout, headers) -> {
            if (calls.getAndIncrement() == 0) throw new IOException("temporary network failure");
            return response(200, Map.of(), png);
        }, Duration.ZERO, 2);
        assertEquals(TileFetchResult.Status.DOWNLOADED, client.fetch(GsiTileSource.STANDARD_MAP, tile()).status());
        assertEquals(2, calls.get());
    }

    @Test
    void cancellationStopsBeforeNetworkRequest() {
        AtomicInteger calls = new AtomicInteger();
        var client = new GsiTileClient(temp, (uri, timeout, headers) -> {
            calls.incrementAndGet(); return response(200, Map.of(), png());
        }, Duration.ZERO, 1);
        var cancellation = new TileFetchCancellation();
        cancellation.cancel();
        assertThrows(InterruptedException.class,
                () -> client.fetch(GsiTileSource.STANDARD_MAP, tile(), cancellation));
        assertEquals(0, calls.get());
    }

    @Test
    void doesNotCacheUndecodableResponse() throws Exception {
        var client = new GsiTileClient(temp,
                (uri, timeout, headers) -> response(200, Map.of(), "not an image".getBytes()),
                Duration.ZERO, 1);
        var result = client.fetch(GsiTileSource.STANDARD_MAP, tile());
        assertEquals(TileFetchResult.Status.FAILED, result.status());
        assertNull(result.file());
    }

    @Test
    void deletesCorruptCacheBeforeFetchingReplacement() throws Exception {
        Path corrupt = temp.resolve("std/15/1/1.png");
        Files.createDirectories(corrupt.getParent());
        Files.writeString(corrupt, "corrupt");
        var client = new GsiTileClient(temp,
                (uri, timeout, headers) -> response(200, Map.of(), png()), Duration.ZERO, 1);
        var result = client.fetch(GsiTileSource.STANDARD_MAP, tile());
        assertEquals(TileFetchResult.Status.DOWNLOADED, result.status());
        assertNotNull(ImageIO.read(result.file().toFile()));
    }

    private static TileCoordinate tile() { return new TileCoordinate(15, 1, 1); }
    private static TileHttpTransport.Response response(int status, Map<String,String> headers, byte[] body) {
        return new TileHttpTransport.Response(status, headers, body);
    }
    private static java.util.Properties loadMeta(Path image) throws IOException {
        var properties = new java.util.Properties();
        try (var in = Files.newInputStream(image.resolveSibling(image.getFileName() + ".http.properties"))) {
            properties.load(in);
        }
        return properties;
    }
    private static byte[] png() throws IOException {
        var image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
        var output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}

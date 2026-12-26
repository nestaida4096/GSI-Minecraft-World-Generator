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
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class GsiTileClientTest {
    @TempDir Path temp;

    @Test
    void retriesRateLimitThenStoresValidImage() throws Exception {
        byte[] png = png();
        AtomicInteger calls = new AtomicInteger();
        TileHttpTransport transport = (uri, timeout) -> calls.getAndIncrement() == 0
                ? new TileHttpTransport.Response(429, "0", new byte[0])
                : new TileHttpTransport.Response(200, null, png);

        var client = new GsiTileClient(temp, transport, Duration.ZERO, 3);
        var result = client.fetch(GsiTileSource.STANDARD_MAP, new TileCoordinate(2, 1, 1));

        assertEquals(TileFetchResult.Status.DOWNLOADED, result.status());
        assertEquals(2, calls.get());
        assertTrue(Files.isRegularFile(result.file()));
        assertEquals(TileFetchResult.Status.CACHE_HIT,
                client.fetch(GsiTileSource.STANDARD_MAP, new TileCoordinate(2, 1, 1)).status());
        assertEquals(2, calls.get());
    }

    @Test
    void returnsMissingForNotFoundWithoutRetry() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        var client = new GsiTileClient(temp, (uri, timeout) -> {
            calls.incrementAndGet();
            return new TileHttpTransport.Response(404, null, new byte[0]);
        }, Duration.ZERO, 3);

        var result = client.fetch(GsiTileSource.STANDARD_MAP, new TileCoordinate(2, 1, 1));
        assertEquals(TileFetchResult.Status.MISSING, result.status());
        assertEquals(1, calls.get());
    }

    @Test
    void doesNotCacheUndecodableResponse() throws Exception {
        var client = new GsiTileClient(temp,
                (uri, timeout) -> new TileHttpTransport.Response(200, null, "not an image".getBytes()),
                Duration.ZERO, 1);

        var result = client.fetch(GsiTileSource.STANDARD_MAP, new TileCoordinate(2, 1, 1));
        assertEquals(TileFetchResult.Status.FAILED, result.status());
        assertNull(result.file());
    }

    @Test
    void deletesCorruptCacheBeforeFetchingReplacement() throws Exception {
        Path corrupt = temp.resolve("std/2/1/1.png");
        Files.createDirectories(corrupt.getParent());
        Files.writeString(corrupt, "corrupt");
        byte[] png = png();
        var client = new GsiTileClient(temp,
                (uri, timeout) -> new TileHttpTransport.Response(200, null, png),
                Duration.ZERO, 1);

        var result = client.fetch(GsiTileSource.STANDARD_MAP, new TileCoordinate(2, 1, 1));
        assertEquals(TileFetchResult.Status.DOWNLOADED, result.status());
        assertNotEquals("corrupt", Files.readString(result.file()).substring(0, Math.min(7, Files.readString(result.file()).length())));
    }

    private static byte[] png() throws IOException {
        var image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
        var output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}

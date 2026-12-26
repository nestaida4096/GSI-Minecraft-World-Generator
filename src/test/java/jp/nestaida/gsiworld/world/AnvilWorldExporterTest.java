package jp.nestaida.gsiworld.world;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AnvilWorldExporterTest {
    @TempDir Path temporary;

    @Test
    void writesLevelDatMetadataAndReadableAnvilChunk() throws Exception {
        Path world = temporary.resolve("sample-world");
        var settings = WorldExportSettings.java1_21_1("Sample World", 2, 2, -64, 320);
        WorldBlockSource blocks = (x, y, z) -> {
            if (x == 0 && z == 0 && y == 63) return "minecraft:stone";
            if (x == 1 && z == 0 && y == 64) return "minecraft:oak_planks";
            return null;
        };
        AnvilWorldExporter.export(world, settings, blocks, WorldExportMetadata.unspecified());

        assertTrue(Files.isRegularFile(world.resolve("level.dat")));
        assertTrue(Files.isRegularFile(world.resolve("gsi-world.json")));
        assertTrue(Files.isRegularFile(world.resolve("region/r.0.0.mca")));
        try (var gzip = new GZIPInputStream(Files.newInputStream(world.resolve("level.dat")))) {
            assertEquals(10, gzip.read(), "level.dat must start with an NBT root compound");
        }
        byte[] region = Files.readAllBytes(world.resolve("region/r.0.0.mca"));
        assertTrue(region.length >= 8192 + 4096);
        int location = ((region[0] & 0xff) << 24) | ((region[1] & 0xff) << 16)
                | ((region[2] & 0xff) << 8) | (region[3] & 0xff);
        int sectorOffset = location >>> 8;
        assertTrue(sectorOffset >= 2);
        int chunkOffset = sectorOffset * 4096;
        int length = ((region[chunkOffset] & 0xff) << 24)
                | ((region[chunkOffset + 1] & 0xff) << 16)
                | ((region[chunkOffset + 2] & 0xff) << 8) | (region[chunkOffset + 3] & 0xff);
        assertTrue(length > 1);
        assertEquals(2, region[chunkOffset + 4], "chunk compression must be zlib");
        byte[] compressed = java.util.Arrays.copyOfRange(region, chunkOffset + 5, chunkOffset + 4 + length);
        try (var inflater = new InflaterInputStream(new ByteArrayInputStream(compressed));
             var input = new DataInputStream(inflater)) {
            assertEquals(10, input.readUnsignedByte());
            assertEquals("", input.readUTF());
            assertEquals(3, input.readUnsignedByte());
            assertEquals("DataVersion", input.readUTF());
            assertEquals(3955, input.readInt());
        }
        String metadata = Files.readString(world.resolve("gsi-world.json"));
        assertTrue(metadata.contains("\"verticalScale\""));
        assertTrue(metadata.contains("\"termsStatus\""));
    }

    @Test
    void refusesUnalignedBuildHeightAndUnsupportedDataVersion() {
        assertThrows(IllegalArgumentException.class, () ->
                new WorldExportSettings("bad", 1, 1, -63, 320, 3955,
                        "minecraft:plains", 0, 64, 0));
        assertThrows(IllegalArgumentException.class, () ->
                new WorldExportSettings("bad", 1, 1, -64, 320, 9999,
                        "minecraft:plains", 0, 64, 0));
    }

    @Test
    void doesNotOverwriteExistingWorld() throws Exception {
        Path world = temporary.resolve("existing");
        Files.createDirectories(world);
        assertThrows(java.io.IOException.class, () -> AnvilWorldExporter.export(world,
                WorldExportSettings.java1_21_1("existing", 1, 1, -64, 320),
                (x, y, z) -> null, WorldExportMetadata.unspecified()));
    }
}

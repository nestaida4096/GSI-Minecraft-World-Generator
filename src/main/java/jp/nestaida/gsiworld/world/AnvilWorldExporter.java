package jp.nestaida.gsiworld.world;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import java.util.function.BiConsumer;
import java.util.concurrent.CancellationException;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Writes a minimal Java Edition 1.21.1 Anvil world. The caller provides a block
 * source; the exporter never launches Minecraft or silently rescales coordinates.
 */
public final class AnvilWorldExporter {
    private static final String AIR = "minecraft:air";
    private AnvilWorldExporter() { }

    public static void export(Path destination, WorldExportSettings settings,
                              WorldBlockSource blocks, WorldExportMetadata metadata) throws IOException {
        export(destination, settings, blocks, metadata, () -> false, (done, total) -> { });
    }

    public static void export(Path destination, WorldExportSettings settings,
                              WorldBlockSource blocks, WorldExportMetadata metadata,
                              BooleanSupplier cancelled, BiConsumer<Integer, Integer> progress) throws IOException {
        if (destination == null || settings == null || blocks == null || metadata == null
                || cancelled == null || progress == null)
            throw new IllegalArgumentException("Destination, settings, block source and metadata are required");
        Path target = destination.toAbsolutePath().normalize();
        if (Files.exists(target)) throw new IOException("Destination already exists: " + target);
        Path parent = target.getParent();
        if (parent == null) throw new IOException("Destination must have a parent directory");
        Files.createDirectories(parent);
        Path staging = Files.createTempDirectory(parent, target.getFileName() + ".staging-");
        boolean committed = false;
        try {
            writeLevelDat(staging.resolve("level.dat"), settings);
            writeMetadata(staging.resolve("gsi-world.json"), settings, metadata);
            writeRegions(staging.resolve("region"), settings, blocks, cancelled, progress);
            if (cancelled.getAsBoolean()) throw new CancellationException("World export cancelled before commit");
            try {
                Files.move(staging, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(staging, target);
            }
            committed = true;
        } finally {
            if (!committed) deleteTree(staging);
        }
    }

    private static void writeMetadata(Path path, WorldExportSettings settings,
                                      WorldExportMetadata metadata) throws IOException {
        var document = new LinkedHashMap<String, Object>();
        document.put("schemaVersion", 1);
        document.put("application", "GSI-Minecraft-World-Generator");
        document.put("minecraftVersion", "1.21.1");
        document.put("dataVersion", settings.dataVersion());
        document.put("worldName", settings.worldName());
        document.put("widthBlocks", settings.width());
        document.put("depthBlocks", settings.depth());
        document.put("minY", settings.minY());
        document.put("maxYExclusive", settings.maxYExclusive());
        document.put("horizontalScale", "1 block = 1 metre");
        document.put("verticalScale", "1 block = 1 metre");
        document.put("seaLevelMinecraftY", 0);
        document.put("elevationDatum", "Y=0 equals elevation 0 metres");
        document.put("vanillaHeightRange", Map.of("minY", -64, "maxYExclusive", 320));
        document.put("heightExpansionModRequired", settings.minY() < -64 || settings.maxYExclusive() > 320);
        document.put("heightExpansionModNote", "A Minecraft Java 1.21.1-compatible world-height expansion mod is required when the exported Y range exceeds vanilla limits. Loading without a compatible mod is unsupported.");
        document.put("generatedAt", Instant.now().toString());
        document.put("source", metadata);
        var mapper = new ObjectMapper().findAndRegisterModules().enable(SerializationFeature.INDENT_OUTPUT);
        mapper.writeValue(path.toFile(), document);
    }

    private static void writeRegions(Path regionDirectory, WorldExportSettings settings,
                                     WorldBlockSource source, BooleanSupplier cancelled,
                                     BiConsumer<Integer, Integer> progress) throws IOException {
        Files.createDirectories(regionDirectory);
        Map<RegionPos, Map<Integer, byte[]>> regions = new TreeMap<>(Comparator
                .comparingInt(RegionPos::z).thenComparingInt(RegionPos::x));
        int chunksX = (settings.width() + 15) / 16;
        int chunksZ = (settings.depth() + 15) / 16;
        int totalChunks = chunksX * chunksZ;
        int completedChunks = 0;
        for (int cz = 0; cz < chunksZ; cz++) {
            for (int cx = 0; cx < chunksX; cx++) {
                if (cancelled.getAsBoolean()) throw new CancellationException("World export cancelled");
                byte[] chunk = encodeChunk(cx, cz, settings, source, cancelled);
                RegionPos region = new RegionPos(Math.floorDiv(cx, 32), Math.floorDiv(cz, 32));
                int local = Math.floorMod(cx, 32) + Math.floorMod(cz, 32) * 32;
                regions.computeIfAbsent(region, ignored -> new TreeMap<>()).put(local, chunk);
                progress.accept(++completedChunks, totalChunks);
            }
        }
        for (var entry : regions.entrySet()) {
            Path file = regionDirectory.resolve("r." + entry.getKey().x() + "." + entry.getKey().z() + ".mca");
            writeRegion(file, entry.getValue());
        }
    }

    private static byte[] encodeChunk(int chunkX, int chunkZ, WorldExportSettings settings,
                                      WorldBlockSource source, BooleanSupplier cancelled) throws IOException {
        List<NbtWriter.Payload> sections = new ArrayList<>();
        int minSection = Math.floorDiv(settings.minY(), 16);
        int maxSection = Math.floorDiv(settings.maxYExclusive() - 1, 16);
        int[] surfaceHeights = new int[256];
        for (int sectionY = minSection; sectionY <= maxSection; sectionY++) {
            String[] states = new String[4096];
            Arrays.fill(states, AIR);
            boolean nonAir = false;
            for (int ly = 0; ly < 16; ly++) {
                if (cancelled.getAsBoolean()) throw new CancellationException("World export cancelled");
                int worldY = sectionY * 16 + ly;
                if (worldY < settings.minY() || worldY >= settings.maxYExclusive()) continue;
                for (int z = 0; z < 16; z++) {
                    int worldZ = chunkZ * 16 + z;
                    if (worldZ >= settings.depth()) continue;
                    for (int x = 0; x < 16; x++) {
                        int worldX = chunkX * 16 + x;
                        if (worldX >= settings.width()) continue;
                        String state = source.blockStateAt(worldX, worldY, worldZ);
                        if (state == null || state.isBlank()) state = AIR;
                        BlockState.parse(state);
                        int index = ly * 256 + z * 16 + x;
                        states[index] = state;
                        if (!AIR.equals(state)) {
                            nonAir = true;
                            int heightIndex = z * 16 + x;
                            surfaceHeights[heightIndex] = Math.max(surfaceHeights[heightIndex],
                                    worldY + 1 - settings.minY());
                        }
                    }
                }
            }
            if (nonAir) sections.add(sectionPayload(sectionY, states, settings.defaultBiome()));
        }
        long[] heightmap = packHeightmap(surfaceHeights, settings.maxYExclusive() - settings.minY());
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        NbtWriter.rootCompound(raw, root -> {
            NbtWriter.intTag(root, "DataVersion", settings.dataVersion());
            NbtWriter.intTag(root, "xPos", chunkX);
            NbtWriter.intTag(root, "yPos", minSection);
            NbtWriter.intTag(root, "zPos", chunkZ);
            NbtWriter.stringTag(root, "Status", "minecraft:full");
            NbtWriter.longTag(root, "LastUpdate", 0L);
            NbtWriter.longTag(root, "InhabitedTime", 0L);
            NbtWriter.compoundTag(root, "Heightmaps", maps -> {
                NbtWriter.longArrayTag(maps, "WORLD_SURFACE", heightmap);
                NbtWriter.longArrayTag(maps, "MOTION_BLOCKING", heightmap);
            });
            NbtWriter.listTag(root, "sections", 10, sections);
            NbtWriter.listTag(root, "block_entities", 10, List.of());
            NbtWriter.byteTag(root, "isLightOn", 0);
        });
        return raw.toByteArray();
    }

    private static NbtWriter.Payload sectionPayload(int sectionY, String[] states, String biome) {
        LinkedHashMap<String, Integer> paletteIndex = new LinkedHashMap<>();
        int[] indices = new int[4096];
        for (int i = 0; i < states.length; i++) {
            int next = paletteIndex.computeIfAbsent(states[i], ignored -> paletteIndex.size());
            indices[i] = next;
        }
        List<String> palette = new ArrayList<>(paletteIndex.keySet());
        long[] packed = palette.size() == 1 ? new long[0] : packPalette(indices, palette.size());
        return section -> {
            NbtWriter.byteTag(section, "Y", sectionY);
            NbtWriter.compoundTag(section, "block_states", stateContainer -> {
                List<NbtWriter.Payload> entries = palette.stream().map(BlockState::parse).map(parsed ->
                        (NbtWriter.Payload) entry -> {
                            NbtWriter.stringTag(entry, "Name", parsed.name());
                            if (!parsed.properties().isEmpty()) {
                                NbtWriter.compoundTag(entry, "Properties", properties -> {
                                    for (var property : parsed.properties().entrySet())
                                        NbtWriter.stringTag(properties, property.getKey(), property.getValue());
                                });
                            }
                        }).toList();
                NbtWriter.listTag(stateContainer, "palette", 10, entries);
                if (palette.size() > 1) NbtWriter.longArrayTag(stateContainer, "data", packed);
            });
            NbtWriter.compoundTag(section, "biomes", biomeContainer -> {
                NbtWriter.stringList(biomeContainer, "palette", List.of(biome));
            });
        };
    }

    private static long[] packPalette(int[] indices, int paletteSize) {
        int bits = Math.max(4, 32 - Integer.numberOfLeadingZeros(paletteSize - 1));
        int perLong = 64 / bits;
        long[] data = new long[(indices.length + perLong - 1) / perLong];
        for (int i = 0; i < indices.length; i++) {
            int slot = i / perLong;
            int shift = (i % perLong) * bits;
            data[slot] |= ((long) indices[i]) << shift;
        }
        return data;
    }

    private static long[] packHeightmap(int[] values, int maxHeight) {
        int bits = Math.max(1, 32 - Integer.numberOfLeadingZeros(maxHeight));
        int perLong = 64 / bits;
        long[] data = new long[(values.length + perLong - 1) / perLong];
        for (int i = 0; i < values.length; i++) {
            data[i / perLong] |= ((long) values[i]) << ((i % perLong) * bits);
        }
        return data;
    }

    private static void writeRegion(Path path, Map<Integer, byte[]> chunks) throws IOException {
        byte[] header = new byte[8192];
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        int sectorOffset = 2;
        for (var entry : chunks.entrySet()) {
            byte[] compressed = deflate(entry.getValue());
            int length = compressed.length + 1;
            int totalBytes = length + 4;
            int sectors = (totalBytes + 4095) / 4096;
            if (sectors > 255 || sectorOffset > 0xFFFFFF)
                throw new IOException("Chunk exceeds Anvil region sector limits");
            int location = entry.getKey() * 4;
            header[location] = (byte) (sectorOffset >>> 16);
            header[location + 1] = (byte) (sectorOffset >>> 8);
            header[location + 2] = (byte) sectorOffset;
            header[location + 3] = (byte) sectors;
            DataOutputStream out = new DataOutputStream(body);
            out.writeInt(length);
            out.writeByte(2); // zlib
            out.write(compressed);
            int padding = sectors * 4096 - totalBytes;
            if (padding > 0) out.write(new byte[padding]);
            sectorOffset += sectors;
        }
        Path parent = path.getParent();
        Files.createDirectories(parent);
        try (var out = Files.newOutputStream(path)) {
            out.write(header);
            body.writeTo(out);
        }
    }

    private static byte[] deflate(byte[] input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (var deflater = new DeflaterOutputStream(output)) { deflater.write(input); }
        return output.toByteArray();
    }

    private static void writeLevelDat(Path path, WorldExportSettings settings) throws IOException {
        try (var file = Files.newOutputStream(path); var gzip = new GZIPOutputStream(file)) {
            NbtWriter.rootCompound(gzip, root -> NbtWriter.compoundTag(root, "Data", data -> {
                NbtWriter.intTag(data, "DataVersion", settings.dataVersion());
                NbtWriter.stringTag(data, "LevelName", settings.worldName());
                NbtWriter.intTag(data, "GameType", 1);
                NbtWriter.byteTag(data, "allowCommands", 1);
                NbtWriter.intTag(data, "Difficulty", 2);
                NbtWriter.byteTag(data, "initialized", 1);
                NbtWriter.longTag(data, "Time", 0);
                NbtWriter.longTag(data, "DayTime", 0);
                NbtWriter.intTag(data, "SpawnX", settings.spawnX());
                NbtWriter.intTag(data, "SpawnY", settings.spawnY());
                NbtWriter.intTag(data, "SpawnZ", settings.spawnZ());
                NbtWriter.floatTag(data, "SpawnAngle", 0);
                NbtWriter.byteTag(data, "raining", 0);
                NbtWriter.byteTag(data, "thundering", 0);
                NbtWriter.intTag(data, "clearWeatherTime", 0);
                NbtWriter.byteTag(data, "hardcore", 0);
                NbtWriter.byteTag(data, "MapFeatures", 1);
                NbtWriter.compoundTag(data, "Version", version -> {
                    NbtWriter.intTag(version, "Id", settings.dataVersion());
                    NbtWriter.stringTag(version, "Name", "1.21.1");
                    NbtWriter.byteTag(version, "Snapshot", 0);
                });
                NbtWriter.compoundTag(data, "DataPacks", packs -> {
                    NbtWriter.stringList(packs, "Enabled", List.of("vanilla"));
                    NbtWriter.stringList(packs, "Disabled", List.of());
                });
                NbtWriter.compoundTag(data, "GameRules", rules -> {
                    NbtWriter.stringTag(rules, "doDaylightCycle", "false");
                    NbtWriter.stringTag(rules, "doWeatherCycle", "false");
                    NbtWriter.stringTag(rules, "doMobSpawning", "false");
                });
                NbtWriter.compoundTag(data, "WorldGenSettings", worldgen -> {
                    NbtWriter.longTag(worldgen, "seed", 0L);
                    NbtWriter.byteTag(worldgen, "generate_features", 1);
                    NbtWriter.byteTag(worldgen, "bonus_chest", 0);
                    NbtWriter.compoundTag(worldgen, "dimensions", dimensions ->
                            NbtWriter.compoundTag(dimensions, "minecraft:overworld", overworld -> {
                                NbtWriter.stringTag(overworld, "type", "minecraft:overworld");
                                NbtWriter.compoundTag(overworld, "generator", generator -> {
                                    NbtWriter.stringTag(generator, "type", "minecraft:noise");
                                    NbtWriter.stringTag(generator, "settings", "minecraft:overworld");
                                    NbtWriter.compoundTag(generator, "biome_source", biomeSource -> {
                                        NbtWriter.stringTag(biomeSource, "type", "minecraft:multi_noise");
                                        NbtWriter.stringTag(biomeSource, "preset", "minecraft:overworld");
                                    });
                                });
                            }));
                });
            }));
        }
    }

    private static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root)) return;
        try (var paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
        }
    }

    private record RegionPos(int x, int z) { }
    private record BlockState(String name, Map<String, String> properties) {
        private static BlockState parse(String value) {
            if (value == null) throw new IllegalArgumentException("Block state is null");
            int open = value.indexOf('[');
            String name = open < 0 ? value : value.substring(0, open);
            if (!name.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))
                throw new IllegalArgumentException("Invalid block resource location: " + value);
            Map<String, String> properties = new LinkedHashMap<>();
            if (open >= 0) {
                if (!value.endsWith("]")) throw new IllegalArgumentException("Invalid block state properties: " + value);
                String content = value.substring(open + 1, value.length() - 1);
                if (!content.isBlank()) {
                    for (String pair : content.split(",")) {
                        String[] parts = pair.split("=", 2);
                        if (parts.length != 2 || !parts[0].matches("[a-zA-Z0-9_]+")
                                || !parts[1].matches("[a-zA-Z0-9_.-]+")
                                || properties.putIfAbsent(parts[0], parts[1]) != null) {
                            throw new IllegalArgumentException("Invalid block state property: " + pair);
                        }
                    }
                }
            }
            return new BlockState(name, Map.copyOf(properties));
        }
    }
}

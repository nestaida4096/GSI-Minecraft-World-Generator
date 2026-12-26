package jp.nestaida.gsiworld.palette;

import java.util.Map;
import java.util.Set;

/** Explicit allow-list of block IDs and legal property values for one Java Edition data version. */
public record MinecraftBlockRegistry(String minecraftVersion,
                                     Map<String, Map<String, Set<String>>> blocks) {
    public MinecraftBlockRegistry {
        if (minecraftVersion == null || minecraftVersion.isBlank())
            throw new IllegalArgumentException("Minecraft version is required");
        blocks = blocks.entrySet().stream().collect(java.util.stream.Collectors.toUnmodifiableMap(
                Map.Entry::getKey, entry -> entry.getValue().entrySet().stream().collect(
                        java.util.stream.Collectors.toUnmodifiableMap(Map.Entry::getKey,
                                property -> Set.copyOf(property.getValue())))));
        if (blocks.isEmpty()) throw new IllegalArgumentException("Block registry cannot be empty");
        blocks.forEach((id, properties) -> {
            if (id == null || !id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))
                throw new IllegalArgumentException("Invalid block ID: " + id);
            properties.forEach((key, values) -> {
                if (key == null || !key.matches("[a-z0-9_]+") || values == null || values.isEmpty())
                    throw new IllegalArgumentException("Invalid property definition for " + id);
            });
        });
    }

    /** Conservative built-in subset for the project's initial Minecraft Java 1.21.1 target. */
    public static MinecraftBlockRegistry java1_21_1Starter() {
        Set<String> bool = Set.of("true", "false");
        return new MinecraftBlockRegistry("1.21.1", Map.ofEntries(
            Map.entry("minecraft:air", Map.of()),
            Map.entry("minecraft:grass_block", Map.of("snowy", bool)),
            Map.entry("minecraft:dirt", Map.of()),
            Map.entry("minecraft:stone", Map.of()),
            Map.entry("minecraft:water", Map.of("level", java.util.stream.IntStream.rangeClosed(0,15).mapToObj(String::valueOf).collect(java.util.stream.Collectors.toUnmodifiableSet()))),
            Map.entry("minecraft:sand", Map.of()),
            Map.entry("minecraft:oak_leaves", Map.of("persistent", bool, "waterlogged", bool,
                    "distance", java.util.stream.IntStream.rangeClosed(1,7).mapToObj(String::valueOf).collect(java.util.stream.Collectors.toUnmodifiableSet()))),
            Map.entry("minecraft:oak_planks", Map.of()),
            Map.entry("minecraft:snow_block", Map.of()),
            Map.entry("minecraft:gravel", Map.of()),
            Map.entry("minecraft:deepslate", Map.of()),
            Map.entry("minecraft:bedrock", Map.of())
        ));
    }

    public boolean containsBlock(String blockId) { return blocks.containsKey(blockId); }
    public Map<String, Set<String>> propertiesOf(String blockId) { return blocks.get(blockId); }
}

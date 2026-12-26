package jp.nestaida.gsiworld.palette;

import java.util.List;

/** Immutable palette; callers choose the palette explicitly for the target game version. */
public record BlockPalette(String id, List<PaletteEntry> entries) {
    public BlockPalette {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Palette id is required");
        entries = List.copyOf(entries);
        if (entries.isEmpty()) throw new IllegalArgumentException("Palette must contain at least one block");
        if (entries.stream().map(PaletteEntry::blockState).distinct().count() != entries.size())
            throw new IllegalArgumentException("Duplicate block states are not allowed");
    }

    /** Small conservative starter palette; exact colors are representative, not in-game measurements. */
    public static BlockPalette naturalStarter() {
        return new BlockPalette("natural-starter-1", List.of(
                new PaletteEntry("minecraft:grass_block[snowy=false]", 127, 178, 56),
                new PaletteEntry("minecraft:dirt", 134, 96, 67),
                new PaletteEntry("minecraft:stone", 125, 125, 125),
                new PaletteEntry("minecraft:water", 63, 118, 228),
                new PaletteEntry("minecraft:sand", 219, 207, 163),
                new PaletteEntry("minecraft:oak_leaves[persistent=true]", 80, 161, 48),
                new PaletteEntry("minecraft:oak_planks", 162, 130, 78),
                new PaletteEntry("minecraft:snow_block", 249, 254, 254),
                new PaletteEntry("minecraft:gravel", 136,  �� 128, 128),
                new PaletteEntry("minecraft:deepslate", 81, 81, 85)
        ));
    }
}
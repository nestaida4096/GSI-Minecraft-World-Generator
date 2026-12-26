package jp.nestaida.gsiworld.palette;

/** A Minecraft block state and its representative sRGB color. */
public record PaletteEntry(String blockState, int red, int green, int blue) {
    public PaletteEntry {
        if (blockState == null || !blockState.matches("[a-z0-9_.-]+:[a-z0-9_./-]+(?:\\[[a-zA-Z0-9_.,=\\-]+\\])?"))
            throw new IllegalArgumentException("Invalid namespaced Minecraft block state: " + blockState);
        if (red < 0 || red > 255 || green < 0 || green > 255 || blue < 0 || blue > 255)
            throw new IllegalArgumentException("RGB channels must be in [0,255]");
    }
}
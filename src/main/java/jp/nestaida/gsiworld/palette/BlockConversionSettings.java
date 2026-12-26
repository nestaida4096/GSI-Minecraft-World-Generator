package jp.nestaida.gsiworld.palette;

public record BlockConversionSettings(Mode mode, BlockPalette palette,
                                      BlockPaletteMapper.Dithering dithering,
                                      String targetMinecraftVersion) {
    public enum Mode { NATURAL, CUSTOM }
    public BlockConversionSettings {
        if (mode == null || palette == null || dithering == null ||
                targetMinecraftVersion == null || targetMinecraftVersion.isBlank())
            throw new IllegalArgumentException("Conversion settings are incomplete");
        if (mode == Mode.CUSTOM && palette.id().isBlank())
            throw new IllegalArgumentException("Custom palette must have an ID");
    }
    public static BlockConversionSettings natural1211() {
        return new BlockConversionSettings(Mode.NATURAL, BlockPalette.naturalStarter(),
                BlockPaletteMapper.Dithering.NONE, "1.21.1");
    }
}

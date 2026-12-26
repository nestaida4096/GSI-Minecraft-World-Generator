package jp.nestaida.gsiworld.palette;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Path;

/** Version-neutral JSON persistence for explicit block palettes. */
public final class PaletteJsonCodec {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private PaletteJsonCodec() {}
    public static void write(BlockPalette palette, Path path) throws IOException {
        if(palette==null||path==null) throw new IllegalArgumentException("Palette and path are required");
        MAPPER.writerWithDefaultPrettyPrinter().writeValue(path.toFile(),palette);
    }
    public static BlockPalette read(Path path) throws IOException {
        if(path==null) throw new IllegalArgumentException("Path is required");
        BlockPalette palette=MAPPER.readValue(path.toFile(),BlockPalette.class);
        return new BlockPalette(palette.id(),palette.entries());
    }
}

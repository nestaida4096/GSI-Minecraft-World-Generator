package jp.nestaida.gsiworld.palette;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class PaletteJsonCodecTest {
    @TempDir Path temp;
    @Test void roundTripsCustomPalette() throws Exception {
        var palette=new BlockPalette("custom",java.util.List.of(
                new PaletteEntry("minecraft:stone",120,120,120),
                new PaletteEntry("minecraft:oak_planks",160,130,80)));
        Path file=temp.resolve("palette.json");
        PaletteJsonCodec.write(palette,file);
        assertEquals(palette,PaletteJsonCodec.read(file));
    }
}

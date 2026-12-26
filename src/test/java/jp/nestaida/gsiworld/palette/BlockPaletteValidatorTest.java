package jp.nestaida.gsiworld.palette;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BlockPaletteValidatorTest {
    private final MinecraftBlockRegistry registry=MinecraftBlockRegistry.java1_21_1Starter();

    @Test void acceptsBuiltInNaturalPaletteForDeclaredVersion() {
        var result=BlockPaletteValidator.validate(BlockPalette.naturalStarter(),registry);
        assertTrue(result.valid(),String.join("; ",result.errors()));
        assertEquals("1.21.1",result.minecraftVersion());
    }

    @Test void rejectsUnknownBlockAndIllegalStateProperty() {
        var palette=new BlockPalette("invalid",java.util.List.of(
                new PaletteEntry("minecraft:nonexistent_block",1,2,3),
                new PaletteEntry("minecraft:grass_block[snowy=maybe]",4,5,6)));
        var result=BlockPaletteValidator.validate(palette,registry);
        assertFalse(result.valid());
        assertEquals(2,result.errors().size());
    }

    @Test void rejectsUnsupportedTargetRegistryMismatch() {
        var settings=new BlockConversionSettings(BlockConversionSettings.Mode.NATURAL,
                BlockPalette.naturalStarter(),BlockPaletteMapper.Dithering.NONE,"1.20.4");
        var descriptor=new jp.nestaida.gsiworld.geo.ProjectedRasterDescriptor(1,1,0,1,1,6677,15);
        assertThrows(IllegalArgumentException.class,()->new ProjectedBlockConverter(
                descriptor,settings,registry,row->{}));
    }
}

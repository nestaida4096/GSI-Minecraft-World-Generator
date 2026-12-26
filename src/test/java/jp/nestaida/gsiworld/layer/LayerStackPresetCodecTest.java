package jp.nestaida.gsiworld.layer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class LayerStackPresetCodecTest {
    @TempDir Path temp;
    @Test void presetRoundTripRetainsTargetVersion() throws Exception {
        var stack=new LayerStack(java.util.List.of(
                new LayerDefinition("bedrock","bedrock",LayerKind.BEDROCK,-64,1,"minecraft:bedrock",true),
                new LayerDefinition("surface","surface",LayerKind.MAP_SURFACE,-63,1,"minecraft:grass_block",true)));
        var preset=new LayerStackPreset("1.21.1",stack);
        Path path=temp.resolve("world-layers.json");
        LayerStackPresetCodec.writePreset(preset,path);
        assertEquals(preset,LayerStackPresetCodec.readPreset(path));
    }
}

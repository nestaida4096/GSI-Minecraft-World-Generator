package jp.nestaida.gsiworld.palette;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class MinecraftBlockRegistryCodecTest {
    @TempDir Path temp;
    @Test void registryRoundTripPreservesVersionAndStateProperties() throws Exception {
        var registry=MinecraftBlockRegistry.java1_21_1Starter();
        Path path=temp.resolve("registry.json");
        MinecraftBlockRegistryCodec.write(registry,path);
        var restored=MinecraftBlockRegistryCodec.read(path);
        assertEquals(registry.minecraftVersion(),restored.minecraftVersion());
        assertEquals(registry.blocks(),restored.blocks());
        assertEquals("1.21.1",new MinecraftBlockRegistryCatalog(java.util.List.of(restored))
                .require("1.21.1").minecraftVersion());
    }
}

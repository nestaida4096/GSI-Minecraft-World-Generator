package jp.nestaida.gsiworld.palette;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Path;

/** Imports and exports version-tagged block-state registries. */
public final class MinecraftBlockRegistryCodec {
    private static final ObjectMapper MAPPER=new ObjectMapper();
    private MinecraftBlockRegistryCodec(){}
    public static void write(MinecraftBlockRegistry registry,Path path)throws IOException {
        if(registry==null||path==null)throw new IllegalArgumentException("Registry and path are required");
        MAPPER.writerWithDefaultPrettyPrinter().writeValue(path.toFile(),registry);
    }
    public static MinecraftBlockRegistry read(Path path)throws IOException {
        if(path==null)throw new IllegalArgumentException("Path is required");
        var registry=MAPPER.readValue(path.toFile(),MinecraftBlockRegistry.class);
        return new MinecraftBlockRegistry(registry.minecraftVersion(),registry.blocks());
    }
}

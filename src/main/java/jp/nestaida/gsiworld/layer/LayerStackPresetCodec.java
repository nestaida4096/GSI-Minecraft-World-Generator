package jp.nestaida.gsiworld.layer;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Path;

/** JSON persistence for user-editable layer presets. */
public final class LayerStackPresetCodec {
    private static final ObjectMapper MAPPER=new ObjectMapper();
    private LayerStackPresetCodec(){}
    public static void write(LayerStack stack,Path path)throws IOException{
        if(stack==null||path==null)throw new IllegalArgumentException("Stack and path are required");
        MAPPER.writerWithDefaultPrettyPrinter().writeValue(path.toFile(),stack);
    }
    public static void writePreset(LayerStackPreset preset,Path path)throws IOException{
        if(preset==null||path==null)throw new IllegalArgumentException("Preset and path are required");
        MAPPER.writerWithDefaultPrettyPrinter().writeValue(path.toFile(),preset);
    }
    public static LayerStackPreset readPreset(Path path)throws IOException{
        if(path==null)throw new IllegalArgumentException("Path is required");
        return MAPPER.readValue(path.toFile(),LayerStackPreset.class);
    }
    public static LayerStack read(Path path)throws IOException{
        if(path==null)throw new IllegalArgumentException("Path is required");
        LayerStack stack=MAPPER.readValue(path.toFile(),LayerStack.class);
        return new LayerStack(stack.layers());
    }
}

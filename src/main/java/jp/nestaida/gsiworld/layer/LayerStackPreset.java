package jp.nestaida.gsiworld.layer;

/** Layer preset tied to the Minecraft version whose height and block registry it targets. */
public record LayerStackPreset(String minecraftVersion, LayerStack stack) {
    public LayerStackPreset {
        if(minecraftVersion==null||minecraftVersion.isBlank()||stack==null)
            throw new IllegalArgumentException("Minecraft version and layer stack are required");
    }
}

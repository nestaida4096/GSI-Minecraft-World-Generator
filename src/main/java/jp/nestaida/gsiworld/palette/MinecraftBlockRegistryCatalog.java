package jp.nestaida.gsiworld.palette;

import java.util.LinkedHashMap;
import java.util.Map;

/** Registry catalog keyed by exact Minecraft Java Edition version strings. */
public final class MinecraftBlockRegistryCatalog {
    private final Map<String,MinecraftBlockRegistry> registries;
    public MinecraftBlockRegistryCatalog(Iterable<MinecraftBlockRegistry> values) {
        var map=new LinkedHashMap<String,MinecraftBlockRegistry>();
        for(var registry:values) {
            if(map.putIfAbsent(registry.minecraftVersion(),registry)!=null)
                throw new IllegalArgumentException("Duplicate registry version: "+registry.minecraftVersion());
        }
        registries=Map.copyOf(map);
    }
    public static MinecraftBlockRegistryCatalog starter() {
        return new MinecraftBlockRegistryCatalog(java.util.List.of(MinecraftBlockRegistry.java1_21_1Starter()));
    }
    public MinecraftBlockRegistry require(String version) {
        var registry=registries.get(version);
        if(registry==null) throw new IllegalArgumentException("No block-state registry loaded for Minecraft "+version);
        return registry;
    }
    public java.util.Set<String> versions() { return registries.keySet(); }
}

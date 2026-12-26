package jp.nestaida.gsiworld.palette;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

/** Validates palette block IDs and explicitly supplied block-state properties. */
public final class BlockPaletteValidator {
    private BlockPaletteValidator() {}

    public static BlockPaletteValidation validate(BlockPalette palette, MinecraftBlockRegistry registry) {
        if (palette == null || registry == null) throw new IllegalArgumentException("Palette and registry are required");
        var errors = new ArrayList<String>();
        for (PaletteEntry entry : palette.entries()) {
            String state = entry.blockState();
            int open = state.indexOf('[');
            String id = open < 0 ? state : state.substring(0, open);
            if (!registry.containsBlock(id)) {
                errors.add("Unknown block ID: " + id);
                continue;
            }
            if (open < 0) continue;
            String body = state.substring(open + 1, state.length() - 1);
            Set<String> seen = new HashSet<>();
            for (String pair : body.split(",")) {
                String[] kv = pair.split("=", 2);
                if (kv.length != 2 || !seen.add(kv[0])) {
                    errors.add("Malformed or duplicate property in " + state + ": " + pair);
                    continue;
                }
                var allowed = registry.propertiesOf(id).get(kv[0]);
                if (allowed == null) errors.add("Unknown property " + kv[0] + " for " + id);
                else if (!allowed.contains(kv[1])) errors.add("Invalid value " + kv[1] + " for " + id + "[" + kv[0] + "]");
            }
        }
        return new BlockPaletteValidation(registry.minecraftVersion(), errors);
    }
}

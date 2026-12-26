package jp.nestaida.gsiworld.palette;

import java.util.List;

public record BlockPaletteValidation(String minecraftVersion, List<String> errors) {
    public BlockPaletteValidation { errors = List.copyOf(errors); }
    public boolean valid() { return errors.isEmpty(); }
    public void throwIfInvalid() {
        if (!valid()) throw new IllegalArgumentException("Palette is not valid for Minecraft " +
                minecraftVersion + ": " + String.join("; ", errors));
    }
}

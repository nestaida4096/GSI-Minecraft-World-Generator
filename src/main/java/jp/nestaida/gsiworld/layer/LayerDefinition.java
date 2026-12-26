package jp.nestaida.gsiworld.layer;

/** One vertical block layer; [minY, minY + thickness) is its occupied interval. */
public record LayerDefinition(String id, String name, LayerKind kind, int minY,
                              int thickness, String blockState, boolean enabled) {
    public LayerDefinition {
        if (id == null || id.isBlank() || name == null || name.isBlank() || kind == null)
            throw new IllegalArgumentException("Layer identity and kind are required");
        if (thickness < 1 || (long)minY + thickness > Integer.MAX_VALUE)
            throw new IllegalArgumentException("Layer thickness or Y interval is invalid");
        if (blockState == null || !blockState.matches("[a-z0-9_.-]+:[a-z0-9_./-]+(?:\\[[a-zA-Z0-9_.,=\\-]+\\])?"))
            throw new IllegalArgumentException("Invalid namespaced block state: " + blockState);
    }
    public int maxYExclusive() { return Math.toIntExact((long)minY + thickness); }
    public LayerDefinition withEnabled(boolean value) {
        return new LayerDefinition(id,name,kind,minY,thickness,blockState,value);
    }
    public LayerDefinition withVerticalRange(int newMinY,int newThickness) {
        return new LayerDefinition(id,name,kind,newMinY,newThickness,blockState,enabled);
    }
    public LayerDefinition withBlockState(String value) {
        return new LayerDefinition(id,name,kind,minY,thickness,value,enabled);
    }
}

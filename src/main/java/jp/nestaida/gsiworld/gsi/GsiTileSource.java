package jp.nestaida.gsiworld.gsi;

/** Official GSI XYZ tile endpoints. Check each dataset's terms before redistribution. */
public enum GsiTileSource {
    STANDARD_MAP("std", "png", "https://cyberjapandata.gsi.go.jp/xyz/std/%d/%d/%d.png"),
    AERIAL_PHOTO("seamlessphoto", "jpg", "https://cyberjapandata.gsi.go.jp/xyz/seamlessphoto/%d/%d/%d.jpg");

    private final String id, extension, template;
    GsiTileSource(String id, String extension, String template) { this.id = id; this.extension = extension; this.template = template; }
    public String id() { return id; }
    public String extension() { return extension; }
    public String urlTemplate() { return template; }
    public String attribution() { return "出典：国土地理院（" + id + "）"; }
    public String url(TileCoordinate tile) { return template.formatted(tile.zoom(), tile.x(), tile.y()); }
}

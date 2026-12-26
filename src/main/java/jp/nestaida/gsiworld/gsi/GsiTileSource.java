package jp.nestaida.gsiworld.gsi;

/** Official GSI XYZ tile endpoints with dataset-specific coverage and attribution notes. */
public enum GsiTileSource {
    STANDARD_MAP("std", "png", "https://cyberjapandata.gsi.go.jp/xyz/std/%d/%d/%d.png",
            5, 18, "BASIC_SURVEY_PRODUCT",
            "標準地図（日本国内のズーム5～18）。基本測量成果に該当するため、再配布・成果物の扱いは国土地理院の地図利用手続を確認すること。"),
    AERIAL_PHOTO("seamlessphoto", "jpg", "https://cyberjapandata.gsi.go.jp/xyz/seamlessphoto/%d/%d/%d.jpg",
            14, 18, "ATTRIBUTION_AND_SOURCE_REVIEW",
            "全国最新写真（シームレス）。複数機関・複数年代の画像を含む。GRUS画像を含む対象範囲では「GRUS画像（© Axelspace）」の追加出所明示が必要。"),
    DEM_5A("dem5a_png", "png", "https://cyberjapandata.gsi.go.jp/xyz/dem5a_png/%d/%d/%d.png",
            1, 15, "GSI_DEM_ATTRIBUTION", "航空レーザ測量由来の5mメッシュ標高タイル。"),
    DEM_5B("dem5b_png", "png", "https://cyberjapandata.gsi.go.jp/xyz/dem5b_png/%d/%d/%d.png",
            1, 15, "GSI_DEM_ATTRIBUTION", "写真測量由来の5mメッシュ標高タイル。"),
    DEM_10B("dem_png", "png", "https://cyberjapandata.gsi.go.jp/xyz/dem_png/%d/%d/%d.png",
            1, 14, "GSI_DEM_ATTRIBUTION", "地形図等高線等由来の10mメッシュ標高タイル。");

    public static final String ATTRIBUTION_CATALOG =
            "https://maps.gsi.go.jp/development/ichiran.html";
    private final String id, extension, template;
    private final int minZoom, maxZoom;
    private final String termsStatus, usageNotes;

    GsiTileSource(String id, String extension, String template, int minZoom, int maxZoom,
                  String termsStatus, String usageNotes) {
        this.id=id; this.extension=extension; this.template=template;
        this.minZoom=minZoom; this.maxZoom=maxZoom;
        this.termsStatus=termsStatus; this.usageNotes=usageNotes;
    }
    public String id() { return id; }
    public String extension() { return extension; }
    public String urlTemplate() { return template; }
    public int minZoom() { return minZoom; }
    public int maxZoom() { return maxZoom; }
    public String termsStatus() { return termsStatus; }
    public String usageNotes() { return usageNotes; }
    public String attribution() {
        return "出典：国土地理院「地理院タイル（" + id + "）」 " + ATTRIBUTION_CATALOG;
    }
    public String url(TileCoordinate tile) {
        if (tile.zoom() < minZoom || tile.zoom() > maxZoom)
            throw new IllegalArgumentException(id + " supports zoom " + minZoom + "～" + maxZoom);
        return template.formatted(tile.zoom(), tile.x(), tile.y());
    }
}

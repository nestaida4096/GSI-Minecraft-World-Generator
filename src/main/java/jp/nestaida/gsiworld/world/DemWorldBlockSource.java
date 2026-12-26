package jp.nestaida.gsiworld.world;

import jp.nestaida.gsiworld.gsi.GsiDemRaster;
import jp.nestaida.gsiworld.layer.LayerKind;
import jp.nestaida.gsiworld.layer.LayerStack;
import java.util.Comparator;
import java.util.List;

/** Converts DEM elevations directly to terrain columns using Y=0 == 0 metres. */
public final class DemWorldBlockSource implements WorldBlockSource {
    private final GsiDemRaster dem;
    private final LayerStack layers;
    private final int minY,maxYExclusive;
    private final String surfaceBlock,fillBlock;

    public DemWorldBlockSource(GsiDemRaster dem,LayerStack layers,int minY,int maxYExclusive,
                               String surfaceBlock,String fillBlock) {
        if(dem==null||layers==null||minY>=maxYExclusive) throw new IllegalArgumentException("DEM, layers and valid Y bounds are required");
        this.dem=dem;this.layers=layers;this.minY=minY;this.maxYExclusive=maxYExclusive;
        this.surfaceBlock=surfaceBlock;this.fillBlock=fillBlock;
        validateBlock(surfaceBlock);validateBlock(fillBlock);
        List<jp.nestaida.gsiworld.layer.LayerDefinition> enabled=layers.layers().stream()
                .filter(jp.nestaida.gsiworld.layer.LayerDefinition::enabled)
                .sorted(Comparator.comparingInt(jp.nestaida.gsiworld.layer.LayerDefinition::minY)).toList();
        if(enabled.isEmpty()||enabled.getFirst().kind()!=LayerKind.BEDROCK)
            throw new IllegalArgumentException("An enabled bedrock layer is required");
    }
    @Override public String blockStateAt(int x,int y,int z) {
        double elevation=dem.elevationAt(x,z);
        if(!Double.isFinite(elevation)) return null;
        int top=(int)Math.round(elevation);
        if(top<minY||top>=maxYExclusive) return null;
        if(y>top||y<minY||y>=maxYExclusive) return null;
        if(y==top) return surfaceBlock;
        // Preserve the configured absolute foundation and bedrock layers;
        // terrain fill occupies the volume between base layers and DEM surface.
        var configured=layers.layers().stream().filter(layer->layer.enabled() && layer.kind()!=LayerKind.MAP_SURFACE)
                .filter(layer->y>=layer.minY() && y<layer.maxYExclusive())
                .map(jp.nestaida.gsiworld.layer.LayerDefinition::blockState).findFirst();
        if(configured.isPresent()) return configured.get();
        return fillBlock;
    }
    public int width(){return dem.width();}
    public int depth(){return dem.height();}
    private static void validateBlock(String value){
        if(value==null||!value.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))throw new IllegalArgumentException("Invalid block ID: "+value);
    }
}

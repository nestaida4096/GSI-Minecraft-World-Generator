package jp.nestaida.gsiworld.layer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Immutable editable layer collection with explicit vertical interval semantics. */
public record LayerStack(List<LayerDefinition> layers) {
    public LayerStack { layers = List.copyOf(layers); }

    public LayerStack add(LayerDefinition layer) {
        var copy=new ArrayList<>(layers); copy.add(layer); return new LayerStack(copy);
    }
    public LayerStack remove(String id) {
        return new LayerStack(layers.stream().filter(layer -> !layer.id().equals(id)).toList());
    }
    public LayerStack replace(LayerDefinition replacement) {
        boolean found=false; var copy=new ArrayList<LayerDefinition>();
        for(var layer:layers) {
            if(layer.id().equals(replacement.id())) { copy.add(replacement); found=true; }
            else copy.add(layer);
        }
        if(!found) throw new IllegalArgumentException("Unknown layer ID: "+replacement.id());
        return new LayerStack(copy);
    }
    public LayerStack move(String id,int newIndex) {
        if(newIndex<0||newIndex>=layers.size()) throw new IndexOutOfBoundsException(newIndex);
        var copy=new ArrayList<>(layers);
        int old=-1;
        for(int i=0;i<copy.size();i++) if(copy.get(i).id().equals(id)){old=i;break;}
        if(old<0) throw new IllegalArgumentException("Unknown layer ID: "+id);
        var item=copy.remove(old); copy.add(newIndex,item); return new LayerStack(copy);
    }
    public LayerDefinition duplicate(String id) {
        var original=layers.stream().filter(layer->layer.id().equals(id)).findFirst()
                .orElseThrow(()->new IllegalArgumentException("Unknown layer ID: "+id));
        return new LayerDefinition(UUID.randomUUID().toString(),original.name()+" copy",original.kind(),
                original.minY(),original.thickness(),original.blockState(),false);
    }

    public List<LayerValidationIssue> validate(WorldHeightRange world, boolean requireContiguous) {
        if(world==null) throw new IllegalArgumentException("World height range is required");
        var issues=new ArrayList<LayerValidationIssue>();
        var ids=new HashSet<String>();
        var enabled=layers.stream().filter(LayerDefinition::enabled)
                .sorted(Comparator.comparingInt(LayerDefinition::minY)).toList();
        for(var layer:layers) {
            if(!ids.add(layer.id())) issues.add(error("DUPLICATE_ID","Duplicate layer ID: "+layer.id()));
            if(layer.enabled()&&(layer.minY()<world.minY()||layer.maxYExclusive()>world.maxYExclusive()))
                issues.add(error("OUT_OF_BOUNDS","Layer "+layer.name()+" exceeds world height bounds."));
        }
        long bedrockCount=enabled.stream().filter(l->l.kind()==LayerKind.BEDROCK).count();
        if(bedrockCount==0) issues.add(error("MISSING_BEDROCK","Exactly one enabled bedrock layer is required."));
        if(bedrockCount>1) issues.add(error("MULTIPLE_BEDROCK","Only one enabled bedrock layer is allowed."));
        if(bedrockCount==1 && enabled.stream().filter(l->l.kind()==LayerKind.BEDROCK).findFirst().orElseThrow()!=enabled.get(0))
            issues.add(error("BEDROCK_NOT_BOTTOM","Bedrock must be the lowest enabled layer."));
        long mapCount=enabled.stream().filter(l->l.kind()==LayerKind.MAP_SURFACE).count();
        if(mapCount==0) issues.add(error("MISSING_MAP_SURFACE","Exactly one enabled map surface is required."));
        if(mapCount>1) issues.add(error("MULTIPLE_MAP_SURFACES","Only one enabled map surface is allowed."));
        if(mapCount==1 && enabled.stream().filter(l->l.kind()==LayerKind.MAP_SURFACE).findFirst().orElseThrow()!=enabled.get(enabled.size()-1))
            issues.add(error("MAP_SURFACE_NOT_TOP","Map surface must be the highest enabled layer."));
        for(int i=1;i<enabled.size();i++) {
            var previous=enabled.get(i-1); var current=enabled.get(i);
            if(current.minY()<previous.maxYExclusive())
                issues.add(error("OVERLAP","Layers "+previous.name()+" and "+current.name()+" overlap."));
            else if(requireContiguous&&current.minY()>previous.maxYExclusive())
                issues.add(error("GAP","Gap exists between "+previous.name()+" and "+current.name()+"."));
        }
        return List.copyOf(issues);
    }
    public List<LayerValidationIssue> validate(WorldHeightRange world, boolean requireContiguous,
                                                jp.nestaida.gsiworld.palette.MinecraftBlockRegistry registry) {
        var issues = new ArrayList<>(validate(world, requireContiguous));
        if (registry == null) throw new IllegalArgumentException("Block registry is required");
        for (var layer : layers) {
            var palette = new jp.nestaida.gsiworld.palette.BlockPalette("layer-validation", List.of(
                    new jp.nestaida.gsiworld.palette.PaletteEntry(layer.blockState(), 0, 0, 0)));
            var validation = jp.nestaida.gsiworld.palette.BlockPaletteValidator.validate(palette, registry);
            if (!validation.valid()) issues.add(error("INVALID_BLOCK_STATE", "Layer " + layer.name() + ": " + String.join("; ", validation.errors())));
        }
        return List.copyOf(issues);
    }

    public Optional<String> blockStateAt(int y) {
        return layers.stream().filter(LayerDefinition::enabled)
                .filter(layer->y>=layer.minY()&&y<layer.maxYExclusive())
                .map(LayerDefinition::blockState).findFirst();
    }
    private static LayerValidationIssue error(String code,String message) {
        return new LayerValidationIssue(LayerValidationIssue.Severity.ERROR,code,message);
    }
}

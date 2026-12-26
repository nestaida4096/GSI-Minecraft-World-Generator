package jp.nestaida.gsiworld.project;

import jp.nestaida.gsiworld.feature.WorldObjectSettings;
import jp.nestaida.gsiworld.feature.WorldVerticalMapping;
import jp.nestaida.gsiworld.gsi.MapSelection;
import jp.nestaida.gsiworld.gsi.GsiDemRaster;
import jp.nestaida.gsiworld.layer.*;
import jp.nestaida.gsiworld.palette.BlockConversionSettings;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;

/** Shared mutable project model used by every workspace view and the exporter. */
public final class ProjectState {
 private BufferedImage sourceImage; private String sourceImageName="";
 private MapSelection mapSelection; private GsiDemRaster demRaster;
 private BlockConversionSettings conversion=BlockConversionSettings.natural1211();
 private LayerStack layers=defaultLayers();
 // Sea-level datum is immutable: elevation 0m maps to Minecraft Y=0.
 private WorldVerticalMapping verticalMapping=new WorldVerticalMapping(0.0,0);
 private WorldObjectSettings objectSettings=WorldObjectSettings.defaults();
 private boolean terrainEnabled=true; private String worldName="GSI World";
 private int minY=-4096,maxYExclusive=4096; private Path outputDirectory;
 public synchronized BufferedImage sourceImage(){return sourceImage;}
 public synchronized void setSourceImage(BufferedImage image,String name){sourceImage=image;sourceImageName=name==null?"":name;}
 public synchronized String sourceImageName(){return sourceImageName;}
 public synchronized MapSelection mapSelection(){return mapSelection;}
 public synchronized GsiDemRaster demRaster(){return demRaster;}
 public synchronized void setDemRaster(GsiDemRaster raster){demRaster=java.util.Objects.requireNonNull(raster);}
 public synchronized void setMapSelection(MapSelection selection){mapSelection=java.util.Objects.requireNonNull(selection);demRaster=null;}
 public synchronized BlockConversionSettings conversion(){return conversion;}
 public synchronized void setConversion(BlockConversionSettings v){if(v==null)throw new IllegalArgumentException("Conversion settings required");conversion=v;}
 public synchronized LayerStack layers(){return layers;}
 public synchronized void setLayers(LayerStack v){if(v==null)throw new IllegalArgumentException("Layer stack required");layers=v;}
 public synchronized WorldVerticalMapping verticalMapping(){return verticalMapping;}
 public synchronized void setVerticalMapping(WorldVerticalMapping v){
  if(v==null||v.datumElevationMeters()!=0.0||v.datumMinecraftY()!=0)
   throw new IllegalArgumentException("Y=0 must remain fixed at elevation 0 metres; vertical offset is not supported");
  verticalMapping=v;
 }
 public synchronized WorldObjectSettings objectSettings(){return objectSettings;}
 public synchronized void setObjectSettings(WorldObjectSettings v){if(v==null)throw new IllegalArgumentException("Object settings required");objectSettings=v;}
 public synchronized boolean terrainEnabled(){return terrainEnabled;} public synchronized void setTerrainEnabled(boolean v){terrainEnabled=v;}
 public synchronized String worldName(){return worldName;} public synchronized void setWorldName(String v){worldName=v;}
 public synchronized int minY(){return minY;} public synchronized int maxYExclusive(){return maxYExclusive;}
 public synchronized void setHeightRange(int min,int max){if(min>=max)throw new IllegalArgumentException("Invalid world height range");minY=min;maxYExclusive=max;}
 public synchronized Path outputDirectory(){return outputDirectory;} public synchronized void setOutputDirectory(Path v){outputDirectory=v;}
 public synchronized int mapSurfaceY(){
  List<LayerDefinition> s=layers.layers().stream().filter(LayerDefinition::enabled).filter(l->l.kind()==LayerKind.MAP_SURFACE).toList();
  if(s.size()!=1)throw new IllegalStateException("有効なMAP_SURFACEレイヤーが1つ必要です。"); return s.getFirst().minY();
 }
 public static LayerStack defaultLayers(){return new LayerStack(List.of(
  new LayerDefinition("bedrock","岩盤",LayerKind.BEDROCK,-4096,1,"minecraft:bedrock",true),
  new LayerDefinition("foundation","地下基礎",LayerKind.FOUNDATION,-4095,4095,"minecraft:stone",true),
  new LayerDefinition("surface","地図面",LayerKind.MAP_SURFACE,0,1,"minecraft:grass_block",true)));}
}

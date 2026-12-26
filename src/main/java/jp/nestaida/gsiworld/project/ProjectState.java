package jp.nestaida.gsiworld.project;
import jp.nestaida.gsiworld.feature.WorldObjectSettings;
import jp.nestaida.gsiworld.feature.WorldVerticalMapping;
import jp.nestaida.gsiworld.layer.*;
import jp.nestaida.gsiworld.palette.BlockConversionSettings;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
/** Shared mutable project model used by every workspace view and the exporter. */
public final class ProjectState {
 private BufferedImage sourceImage; private String sourceImageName="";
 private BlockConversionSettings conversion=BlockConversionSettings.natural1211();
 private LayerStack layers=defaultLayers();
 private WorldVerticalMapping verticalMapping=new WorldVerticalMapping(0.0,64);
 private WorldObjectSettings objectSettings=WorldObjectSettings.defaults();
 private boolean terrainEnabled; private String worldName="GSI World";
 private int minY=-64,maxYExclusive=320; private Path outputDirectory;
 public synchronized BufferedImage sourceImage(){return sourceImage;}
 public synchronized void setSourceImage(BufferedImage image,String name){sourceImage=image;sourceImageName=name==null?"":name;}
 public synchronized String sourceImageName(){return sourceImageName;}
 public synchronized BlockConversionSettings conversion(){return conversion;}
 public synchronized void setConversion(BlockConversionSettings v){if(v==null)throw new IllegalArgumentException("Conversion settings required");conversion=v;}
 public synchronized LayerStack layers(){return layers;}
 public synchronized void setLayers(LayerStack v){if(v==null)throw new IllegalArgumentException("Layer stack required");layers=v;}
 public synchronized WorldVerticalMapping verticalMapping(){return verticalMapping;}
 public synchronized void setVerticalMapping(WorldVerticalMapping v){if(v==null)throw new IllegalArgumentException("Vertical mapping required");verticalMapping=v;}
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
  new LayerDefinition("bedrock","岩盤",LayerKind.BEDROCK,-64,1,"minecraft:bedrock",true),
  new LayerDefinition("foundation","地下基礎",LayerKind.FOUNDATION,-63,127,"minecraft:stone",true),
  new LayerDefinition("surface","地図面",LayerKind.MAP_SURFACE,64,1,"minecraft:grass_block",true)));}
}
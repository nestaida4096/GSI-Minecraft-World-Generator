package jp.nestaida.gsiworld.project;
import jp.nestaida.gsiworld.layer.*;
import jp.nestaida.gsiworld.palette.*;
import java.util.ArrayList;
import java.util.List;
/** Single preflight validator shared by the export screen and tests. */
public final class WorldProjectValidator {
 private WorldProjectValidator(){}
 public static List<String> validate(ProjectState p){
  if(p==null)throw new IllegalArgumentException("Project required"); var e=new ArrayList<String>();
  if(p.mapSelection()==null)e.add("地理院地図上で矩形範囲を選択してください。");
  else if(p.mapSelection().mapTileCount()>4096)e.add("選択範囲が大きすぎます（地図タイル4096枚超）。ズームまたは範囲を調整してください。");
  if(p.terrainEnabled() && p.demRaster()==null)e.add("DEMが未取得です。地図範囲選択後にDEM取得を実行してください。");
  if(p.demRaster()!=null && p.demRaster().validSampleCount()==0)e.add("DEMに有効な標高サンプルがありません。");
  if(p.demRaster()!=null && !p.demRaster().missingTiles().isEmpty())e.add("DEMタイルが "+p.demRaster().missingTiles().size()+" 枚欠損しています。欠損範囲を含む地形出力は安全のため停止します。");
  if(!"1.21.1".equals(p.conversion().targetMinecraftVersion()))e.add("出力対象はMinecraft Java 1.21.1のみです。");
  var registry=MinecraftBlockRegistry.java1_21_1Starter();
  var pv=BlockPaletteValidator.validate(p.conversion().palette(),registry); if(!pv.valid())e.addAll(pv.errors());
  try{
   var range=new WorldHeightRange(p.minY(),p.maxYExclusive());
   p.layers().validate(range,true,registry).forEach(i->{if(i.severity()==LayerValidationIssue.Severity.ERROR)e.add(i.code()+": "+i.message());});
   if(p.verticalMapping().datumElevationMeters()!=0.0||p.verticalMapping().datumMinecraftY()!=0)
    e.add("Y=0と標高0mの対応が変更されています。");
   if(p.mapSurfaceY()!=0)
    e.add("地図表面レイヤーは標高0m（Minecraft Y=0）と一致していません。");
  }catch(RuntimeException ex){e.add("高さ・レイヤー設定: "+ex.getMessage());}
  if(p.worldName()==null||p.worldName().isBlank())e.add("ワールド名を入力してください。");
  if(p.outputDirectory()==null)e.add("出力先フォルダーを選択してください。");
  return List.copyOf(e);
 }
}

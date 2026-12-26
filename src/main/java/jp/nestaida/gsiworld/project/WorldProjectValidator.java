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
  if(p.sourceImage()==null)e.add("地図画像が読み込まれていません。");
  if(!"1.21.1".equals(p.conversion().targetMinecraftVersion()))e.add("出力対象はMinecraft Java 1.21.1のみです。");
  var registry=MinecraftBlockRegistry.java1_21_1Starter();
  var pv=BlockPaletteValidator.validate(p.conversion().palette(),registry); if(!pv.valid())e.addAll(pv.errors());
  try{
   var range=new WorldHeightRange(p.minY(),p.maxYExclusive());
   p.layers().validate(range,true,registry).forEach(i->{if(i.severity()==LayerValidationIssue.Severity.ERROR)e.add(i.code()+": "+i.message());});
   int mapY=p.mapSurfaceY(); int datumY=p.verticalMapping().toMinecraftY(p.verticalMapping().datumElevationMeters());
   if(mapY!=datumY)e.add("MAP_SURFACE Y="+mapY+" と標高基準点のMinecraft Y="+datumY+" が一致していません。");
   if(mapY<p.minY()||mapY>=p.maxYExclusive())e.add("地図面がワールド出力高さの範囲外です。");
  }catch(RuntimeException ex){e.add("高さ・レイヤー設定: "+ex.getMessage());}
  if(p.terrainEnabled())e.add("DEMが未読込のため地形生成は実行できません。");
  if(p.worldName()==null||p.worldName().isBlank())e.add("ワールド名を入力してください。");
  if(p.outputDirectory()==null)e.add("出力先フォルダーを選択してください。");
  return List.copyOf(e);
 }
}
package jp.nestaida.gsiworld.project;
import static org.junit.jupiter.api.Assertions.*;
import jp.nestaida.gsiworld.layer.LayerDefinition;
import jp.nestaida.gsiworld.layer.LayerKind;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProjectStateTest {
 @TempDir Path temporary;
 @Test void defaultSurfaceAndElevationDatumShareOneMinecraftY(){
  var project=new ProjectState();
  assertEquals(64,project.mapSurfaceY());
  assertEquals(64,project.verticalMapping().toMinecraftY(project.verticalMapping().datumElevationMeters()));
 }
 @Test void preflightRejectsMissingImageAndOutputFolder(){
  var errors=WorldProjectValidator.validate(new ProjectState());
  assertTrue(errors.stream().anyMatch(s->s.contains("地図画像")));
  assertTrue(errors.stream().anyMatch(s->s.contains("出力先")));
 }
 @Test void preflightAcceptsAValidSmallImageProject(){
  var project=new ProjectState();
  project.setSourceImage(new BufferedImage(2,2,BufferedImage.TYPE_INT_ARGB),"test.png");
  project.setOutputDirectory(temporary);
  assertTrue(WorldProjectValidator.validate(project).isEmpty(),String.join("\n",WorldProjectValidator.validate(project)));
 }
 @Test void preflightRejectsMapSurfaceDatumMismatch(){
  var project=new ProjectState();
  var surface=project.layers().layers().stream().filter(l->l.kind()==LayerKind.MAP_SURFACE).findFirst().orElseThrow();
  project.setLayers(project.layers().replace(surface.withVerticalRange(63,1)));
  var errors=WorldProjectValidator.validate(project);
  assertTrue(errors.stream().anyMatch(s->s.contains("一致していません")));
 }
}
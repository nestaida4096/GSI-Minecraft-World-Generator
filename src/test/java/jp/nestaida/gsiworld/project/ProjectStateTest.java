package jp.nestaida.gsiworld.project;

import static org.junit.jupiter.api.Assertions.*;
import jp.nestaida.gsiworld.layer.LayerKind;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProjectStateTest {
 @TempDir Path temporary;

 @Test void defaultSurfaceAndElevationDatumAreSeaLevelZero(){
  var project=new ProjectState();
  assertEquals(0,project.mapSurfaceY());
  assertEquals(0,project.verticalMapping().toMinecraftY(0.0));
  assertEquals(0,project.verticalMapping().datumMinecraftY());
 }

 @Test void preflightRejectsMissingMapSelectionAndOutputFolder(){
  var errors=WorldProjectValidator.validate(new ProjectState());
  assertTrue(errors.stream().anyMatch(s->s.contains("矩形範囲")),String.join("\n",errors));
  assertTrue(errors.stream().anyMatch(s->s.contains("出力先")),String.join("\n",errors));
 }

 @Test void preflightRejectsExportUntilMapAndDemPipelinesAreReady(){
  var project=new ProjectState();
  project.setOutputDirectory(temporary);
  var errors=WorldProjectValidator.validate(project);
  assertTrue(errors.stream().anyMatch(s->s.contains("矩形範囲")),String.join("\n",errors));
  assertTrue(errors.stream().anyMatch(s->s.contains("DEM")),String.join("\n",errors));
 }

 @Test void preflightRejectsMapSurfaceDatumMismatch(){
  var project=new ProjectState();
  var surface=project.layers().layers().stream().filter(l->l.kind()==LayerKind.MAP_SURFACE).findFirst().orElseThrow();
  project.setLayers(project.layers().replace(surface.withVerticalRange(63,1)));
  var errors=WorldProjectValidator.validate(project);
  assertTrue(errors.stream().anyMatch(s->s.contains("標高0m")),String.join("\n",errors));
 }
}

package jp.nestaida.gsiworld.layer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class LayerStackTest {
    @TempDir Path temp;
    private LayerStack validStack() {
        return new LayerStack(java.util.List.of(
                new LayerDefinition("bedrock","岩盤",LayerKind.BEDROCK,-64,1,"minecraft:bedrock",true),
                new LayerDefinition("foundation","基礎",LayerKind.FOUNDATION,-63,4,"minecraft:stone",true),
                new LayerDefinition("custom","任意層",LayerKind.CUSTOM,-59,1,"minecraft:dirt",true),
                new LayerDefinition("surface","地図面",LayerKind.MAP_SURFACE,-58,1,"minecraft:grass_block",true)));
    }

    @Test void acceptsContiguousStackAndResolvesBlocks() {
        var stack=validStack();
        assertTrue(stack.validate(new WorldHeightRange(-64,320),true).isEmpty());
        assertEquals("minecraft:bedrock",stack.blockStateAt(-64).orElseThrow());
        assertEquals("minecraft:grass_block",stack.blockStateAt(-58).orElseThrow());
        assertTrue(stack.blockStateAt(-57).isEmpty());
    }

    @Test void detectsOverlapGapAndIncorrectBedrockPosition() {
        var stack=new LayerStack(java.util.List.of(
                new LayerDefinition("foundation","基礎",LayerKind.FOUNDATION,-64,4,"minecraft:stone",true),
                new LayerDefinition("bedrock","岩盤",LayerKind.BEDROCK,-62,1,"minecraft:bedrock",true),
                new LayerDefinition("surface","地図面",LayerKind.MAP_SURFACE,-58,1,"minecraft:grass_block",true)));
        var codes=stack.validate(new WorldHeightRange(-64,320),true).stream()
                .map(LayerValidationIssue::code).toList();
        assertTrue(codes.contains("OVERLAP"));
        assertTrue(codes.contains("GAP"));
        assertTrue(codes.contains("BEDROCK_NOT_BOTTOM"));
    }

    @Test void supportsEditDuplicateMoveAndPresetRoundTrip() throws Exception {
        var stack=validStack();
        var duplicate=stack.duplicate("custom");
        assertFalse(duplicate.enabled());
        var edited=stack.replace(stack.layers().get(2).withEnabled(false)).add(duplicate);
        assertEquals(5,edited.layers().size());
        assertEquals("surface",edited.move("surface",0).layers().get(0).id());
        Path path=temp.resolve("layers.json");
        LayerStackPresetCodec.write(edited,path);
        assertEquals(edited,LayerStackPresetCodec.read(path));
    }

    @Test void detectsWorldHeightViolation() {
        var issues=validStack().validate(new WorldHeightRange(-60,100),false);
        assertTrue(issues.stream().anyMatch(issue->issue.code().equals("OUT_OF_BOUNDS")));
    }

    @Test void validatesLayerBlockStatesAgainstTargetMinecraftVersion() {
        var invalid=new LayerStack(java.util.List.of(
                new LayerDefinition("bad","不明ブロック",LayerKind.CUSTOM,0,1,"minecraft:not_a_real_block",true)));
        var issues=invalid.validate(new WorldHeightRange(-64,320),false,
                jp.nestaida.gsiworld.palette.MinecraftBlockRegistry.java1_21_1Starter());
        assertTrue(issues.stream().anyMatch(issue->issue.code().equals("INVALID_BLOCK_STATE")));
    }
}

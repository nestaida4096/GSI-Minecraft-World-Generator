package jp.nestaida.gsiworld.palette;

import jp.nestaida.gsiworld.geo.ProjectedRasterDescriptor;
import jp.nestaida.gsiworld.geo.ProjectedRasterRow;
import java.util.function.Consumer;

/** Stateful row converter; preserves Floyd-Steinberg error across successive raster rows. */
public final class ProjectedBlockConverter {
    private final BlockPalette palette;
    private final BlockPaletteMapper.Dithering dithering;
    private final int expectedWidth;
    private final double[][] current;
    private double[][] next;
    private int expectedY;
    private final Consumer<BlockRow> output;

    public ProjectedBlockConverter(ProjectedRasterDescriptor descriptor, BlockConversionSettings settings,
                                   MinecraftBlockRegistry registry, Consumer<BlockRow> output) {
        if (descriptor == null || settings == null || registry == null || output == null)
            throw new IllegalArgumentException("Descriptor, settings, registry and output are required");
        if (!settings.targetMinecraftVersion().equals(registry.minecraftVersion()))
            throw new IllegalArgumentException("Target Minecraft version does not match block registry");
        BlockPaletteValidator.validate(settings.palette(), registry).throwIfInvalid();
        this.expectedWidth = descriptor.width();
        this.palette = settings.palette();
        this.dithering = settings.dithering();
        this.current = new double[descriptor.width() + 2][3];
        this.next = new double[descriptor.width() + 2][3];
        this.output = output;
    }

    public void accept(ProjectedRasterRow rasterRow) {
        if (rasterRow.y() != expectedY) throw new IllegalArgumentException(
                "Raster rows must be sequential; expected " + expectedY + " but received " + rasterRow.y());
        int[] pixels = rasterRow.argb();
        if (pixels.length != expectedWidth) throw new IllegalArgumentException(
                "Raster row width mismatch: expected " + expectedWidth + " but received " + pixels.length);
        String[] blocks = new String[pixels.length];
        for (int x=0; x<pixels.length; x++) {
            int argb=pixels[x], alpha=(argb >>> 24) & 255;
            if (alpha == 0) { blocks[x]="minecraft:air"; continue; }
            double[] lab=ColorSpace.lab((argb>>>16)&255,(argb>>>8)&255,argb&255);
            if (dithering == BlockPaletteMapper.Dithering.FLOYD_STEINBERG)
                for(int k=0;k<3;k++) lab[k]+=current[x+1][k];
            PaletteEntry chosen=BlockPaletteMapper.nearestLab(lab,palette);
            blocks[x]=chosen.blockState();
            if(dithering == BlockPaletteMapper.Dithering.FLOYD_STEINBERG) {
                double[] chosenLab=ColorSpace.lab(chosen.red(),chosen.green(),chosen.blue());
                for(int k=0;k<3;k++) {
                    double error=lab[k]-chosenLab[k];
                    current[x+2][k]+=error*7.0/16.0;
                    next[x][k]+=error*3.0/16.0;
                    next[x+1][k]+=error*5.0/16.0;
                    next[x+2][k]+=error/16.0;
                }
            }
        }
        output.accept(new BlockRow(expectedY++,blocks));
        if(dithering == BlockPaletteMapper.Dithering.FLOYD_STEINBERG) {
            System.arraycopy(next,0,current,0,next.length);
            next=new double[current.length][3];
        }
    }
}

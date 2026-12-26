package jp.nestaida.gsiworld.palette;

import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import java.util.function.BooleanSupplier;
import java.util.concurrent.CancellationException;

/** Deterministic row-streaming image-to-block mapper using CIE76 color distance. */
public final class BlockPaletteMapper {
    public enum Dithering { NONE, FLOYD_STEINBERG }
    private BlockPaletteMapper() {}

    public static void mapRows(BufferedImage image, BlockPalette palette, Dithering dithering,
                               Consumer<String[]> rowConsumer) {
        mapRows(image,palette,dithering,rowConsumer,()->false);
    }

    public static void mapRows(BufferedImage image, BlockPalette palette, Dithering dithering,
                               Consumer<String[]> rowConsumer, BooleanSupplier cancelled) {
        if (image == null || palette == null || dithering == null || rowConsumer == null || cancelled == null)
            throw new IllegalArgumentException("Image, palette, dithering, row consumer and cancellation probe are required");
        int width=image.getWidth(), height=image.getHeight();
        double[][] current=new double[width+2][3], next=new double[width+2][3];
        for (int y=0;y<height;y++) {
            if(cancelled.getAsBoolean()) throw new CancellationException("Block mapping cancelled");
            String[] row=new String[width];
            for (int x=0;x<width;x++) {
                int argb=image.getRGB(x,y), alpha=(argb>>>24)&255;
                if (alpha==0) { row[x]="minecraft:air"; continue; }
                double[] lab=ColorSpace.lab((argb>>>16)&255,(argb>>>8)&255,argb&255);
                for(int k=0;k<3;k++) lab[k]+=current[x+1][k];
                PaletteEntry best=nearestLab(lab,palette);
                row[x]=best.blockState();
                if(dithering==Dithering.FLOYD_STEINBERG) {
                    double[] chosen=ColorSpace.lab(best.red(),best.green(),best.blue());
                    for(int k=0;k<3;k++) {
                        double error=lab[k]-chosen[k];
                        current[x+2][k]+=error*7.0/16.0;
                        next[x][k]+=error*3.0/16.0;
                        next[x+1][k]+=error*5.0/16.0;
                        next[x+2][k]+=error*1.0/16.0;
                    }
                }
            }
            rowConsumer.accept(row);
            if(dithering==Dithering.FLOYD_STEINBERG) {
                current=next; next=new double[width+2][3];
            }
        }
    }

    public static PaletteEntry nearest(int red,int green,int blue,BlockPalette palette) {
        return nearestLab(ColorSpace.lab(red,green,blue),palette);
    }
    static PaletteEntry nearestLab(double[] lab,BlockPalette palette) {
        PaletteEntry best=null; double bestDistance=Double.POSITIVE_INFINITY;
        for(PaletteEntry entry:palette.entries()) {
            double[] candidate=ColorSpace.lab(entry.red(),entry.green(),entry.blue());
            double dl=lab[0]-candidate[0], da=lab[1]-candidate[1], db=lab[2]-candidate[2];
            double distance=dl*dl+da*da+db*db;
            if(distance<bestDistance) { bestDistance=distance; best=entry; }
        }
        return best;
    }
}
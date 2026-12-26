package jp.nestaida.gsiworld.palette;

import jp.nestaida.gsiworld.geo.JapanPlaneProjection;
import jp.nestaida.gsiworld.geo.ProjectedMosaicResampler;
import jp.nestaida.gsiworld.geo.ProjectedRasterDescriptor;
import jp.nestaida.gsiworld.gsi.MosaicResult;
import jp.nestaida.gsiworld.gsi.TileRange;
import java.io.IOException;

/** End-to-end bounded-output-memory pipeline from an XYZ mosaic to block rows. */
public final class RasterToBlockPipeline {
    private RasterToBlockPipeline() {}
    public static ProjectedRasterDescriptor convert(MosaicResult mosaic, TileRange range,
            JapanPlaneProjection projection, double pixelSizeMetres, BlockConversionSettings settings,
            MinecraftBlockRegistry registry, BlockRowConsumer consumer) throws IOException {
        if (consumer == null) throw new IllegalArgumentException("Block row consumer is required");
        var descriptor = ProjectedMosaicResampler.describe(mosaic,range,projection,pixelSizeMetres);
        var converter = new ProjectedBlockConverter(descriptor,settings,registry,row -> {
            try { consumer.accept(row); }
            catch (IOException e) { throw new RowSinkException(e); }
        });
        try {
            ProjectedMosaicResampler.resampleRows(mosaic,range,projection,pixelSizeMetres,converter::accept);
        } catch (RowSinkException e) {
            throw e.ioException;
        }
        return descriptor;
    }
    private static final class RowSinkException extends RuntimeException {
        private final IOException ioException;
        private RowSinkException(IOException cause) { super(cause); ioException=cause; }
    }
}

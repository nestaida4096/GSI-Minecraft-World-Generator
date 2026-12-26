package jp.nestaida.gsiworld.gsi;

import java.util.concurrent.atomic.AtomicBoolean;

/** Cooperative cancellation handle for a tile acquisition operation. */
public final class TileFetchCancellation {
    private final AtomicBoolean cancelled = new AtomicBoolean();
    public void cancel() { cancelled.set(true); }
    public boolean isCancelled() { return cancelled.get(); }
    void throwIfCancelled() throws InterruptedException {
        if (isCancelled() || Thread.currentThread().isInterrupted())
            throw new InterruptedException("Tile fetch cancelled");
    }
}

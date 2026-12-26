package jp.nestaida.gsiworld.gsi;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;

/** Minimal HTTP boundary so tile acquisition policy can be tested without network access. */
@FunctionalInterface
interface TileHttpTransport {
    Response get(URI uri, Duration timeout) throws IOException, InterruptedException;

    record Response(int statusCode, String retryAfter, byte[] body) {
        public Response {
            body = body == null ? new byte[0] : body.clone();
        }
        @Override public byte[] body() { return body.clone(); }
    }
}

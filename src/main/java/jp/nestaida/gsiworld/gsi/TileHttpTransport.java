package jp.nestaida.gsiworld.gsi;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.Map;

@FunctionalInterface
interface TileHttpTransport {
    Response get(URI uri, Duration timeout, Map<String, String> requestHeaders)
            throws IOException, InterruptedException;

    record Response(int statusCode, Map<String, String> headers, byte[] body) {
        public Response {
            headers = headers == null ? Map.of() : Map.copyOf(headers);
            body = body == null ? new byte[0] : body.clone();
        }
        @Override public byte[] body() { return body.clone(); }
        public String header(String name) {
            return headers.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase(name))
                    .map(Map.Entry::getValue).findFirst().orElse(null);
        }
    }
}

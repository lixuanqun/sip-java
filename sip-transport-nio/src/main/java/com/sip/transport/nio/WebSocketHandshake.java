package com.sip.transport.nio;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * RFC 6455 §4 / RFC 7118 §5 WebSocket upgrade handshake.
 *
 * <p>The server reads the HTTP upgrade request and writes the matching
 * 101 response with the {@code Sec-WebSocket-Accept} hash. RFC 7118
 * additionally requires negotiation of the {@code sip} sub-protocol.</p>
 *
 * <p>Notes:</p>
 * <ul>
 *   <li>HTTP request line + headers are parsed; the body is ignored.</li>
 *   <li>Header names are case-insensitive (HTTP §4.2); we lowercase on
 *       insert.</li>
 *   <li>We don't bother with extensions ({@code Sec-WebSocket-Extensions})
 *       — none are needed for SIP-over-WS.</li>
 * </ul>
 */
public final class WebSocketHandshake {

    public static final String SIP_SUBPROTOCOL = "sip";

    /** Magic GUID per RFC 6455 §4.2.2 step 5. */
    static final String GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";

    private WebSocketHandshake() { }

    /** Reads a client upgrade request off the wire and writes the 101 response. */
    public static void acceptServerHandshake(InputStream in, OutputStream out)
            throws IOException {
        Map<String, String> headers = readHttpHeaders(in);

        String key = headers.get("sec-websocket-key");
        if (key == null) {
            sendError(out, 400, "Bad Request", "missing Sec-WebSocket-Key");
            throw new IOException("missing Sec-WebSocket-Key");
        }
        String upgrade = headers.getOrDefault("upgrade", "");
        if (!upgrade.equalsIgnoreCase("websocket")) {
            sendError(out, 400, "Bad Request", "Upgrade header is not websocket");
            throw new IOException("not a WebSocket upgrade: '" + upgrade + "'");
        }
        String version = headers.getOrDefault("sec-websocket-version", "");
        if (!"13".equals(version)) {
            sendError(out, 426, "Upgrade Required", "Sec-WebSocket-Version 13 required");
            throw new IOException("unsupported version: '" + version + "'");
        }
        String subprotocols = headers.getOrDefault("sec-websocket-protocol", "");
        boolean hasSip = false;
        for (String p : subprotocols.split(",")) {
            if (p.trim().equalsIgnoreCase(SIP_SUBPROTOCOL)) {
                hasSip = true;
                break;
            }
        }

        String accept = encodeAccept(key);
        StringBuilder response = new StringBuilder(256);
        response.append("HTTP/1.1 101 Switching Protocols\r\n");
        response.append("Upgrade: websocket\r\n");
        response.append("Connection: Upgrade\r\n");
        response.append("Sec-WebSocket-Accept: ").append(accept).append("\r\n");
        if (hasSip) {
            response.append("Sec-WebSocket-Protocol: ").append(SIP_SUBPROTOCOL).append("\r\n");
        }
        response.append("\r\n");
        out.write(response.toString().getBytes(StandardCharsets.US_ASCII));
        out.flush();
    }

    /** Writes a client upgrade request and validates the 101 response. */
    public static void initiateClientHandshake(InputStream in, OutputStream out,
                                                String host, String resource)
            throws IOException {
        String key = generateClientKey();
        StringBuilder request = new StringBuilder(256);
        request.append("GET ").append(resource).append(" HTTP/1.1\r\n");
        request.append("Host: ").append(host).append("\r\n");
        request.append("Upgrade: websocket\r\n");
        request.append("Connection: Upgrade\r\n");
        request.append("Sec-WebSocket-Key: ").append(key).append("\r\n");
        request.append("Sec-WebSocket-Version: 13\r\n");
        request.append("Sec-WebSocket-Protocol: ").append(SIP_SUBPROTOCOL).append("\r\n");
        request.append("\r\n");
        out.write(request.toString().getBytes(StandardCharsets.US_ASCII));
        out.flush();

        // Read status line + headers.
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.US_ASCII));
        String statusLine = reader.readLine();
        if (statusLine == null || !statusLine.contains("101")) {
            throw new IOException("server did not switch protocols: '" + statusLine + "'");
        }
        Map<String, String> headers = new HashMap<>();
        String line;
        while ((line = reader.readLine()) != null && !line.isEmpty()) {
            int colon = line.indexOf(':');
            if (colon > 0) {
                headers.put(line.substring(0, colon).trim().toLowerCase(Locale.ROOT),
                        line.substring(colon + 1).trim());
            }
        }
        String expected = encodeAccept(key);
        String actual = headers.get("sec-websocket-accept");
        if (!expected.equals(actual)) {
            throw new IOException(
                    "Sec-WebSocket-Accept mismatch (expected " + expected + ", got " + actual + ")");
        }
    }

    static String encodeAccept(String clientKey) {
        try {
            MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
            return Base64.getEncoder().encodeToString(
                    sha1.digest((clientKey + GUID).getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 unavailable", e);
        }
    }

    static String generateClientKey() {
        byte[] random = new byte[16];
        new java.security.SecureRandom().nextBytes(random);
        return Base64.getEncoder().encodeToString(random);
    }

    private static Map<String, String> readHttpHeaders(InputStream in) throws IOException {
        // Lightweight HTTP request line + headers reader.
        StringBuilder buf = new StringBuilder(512);
        int crlfState = 0;
        while (crlfState != 4) {
            int b = in.read();
            if (b < 0) {
                throw new IOException("EOF reading WebSocket upgrade request");
            }
            buf.append((char) b);
            crlfState = switch (b) {
                case '\r' -> (crlfState == 2) ? 3 : 1;
                case '\n' -> (crlfState == 1) ? 2 : (crlfState == 3) ? 4 : 0;
                default   -> 0;
            };
            if (buf.length() > 64 * 1024) {
                throw new IOException("HTTP request too large");
            }
        }
        String text = buf.toString();
        Map<String, String> out = new HashMap<>();
        int idx = text.indexOf("\r\n");
        idx = text.indexOf("\r\n", idx + 2); // skip request line
        int start = text.indexOf("\r\n") + 2;
        while (start < text.length() - 2) {
            int eol = text.indexOf("\r\n", start);
            if (eol < 0) break;
            String line = text.substring(start, eol);
            int colon = line.indexOf(':');
            if (colon > 0) {
                out.put(line.substring(0, colon).trim().toLowerCase(Locale.ROOT),
                        line.substring(colon + 1).trim());
            }
            start = eol + 2;
        }
        return out;
    }

    private static void sendError(OutputStream out, int code, String reason, String body)
            throws IOException {
        String payload = body + "\r\n";
        StringBuilder resp = new StringBuilder();
        resp.append("HTTP/1.1 ").append(code).append(' ').append(reason).append("\r\n");
        resp.append("Content-Type: text/plain\r\n");
        resp.append("Content-Length: ").append(payload.length()).append("\r\n");
        resp.append("Connection: close\r\n\r\n");
        resp.append(payload);
        out.write(resp.toString().getBytes(StandardCharsets.US_ASCII));
        out.flush();
    }
}

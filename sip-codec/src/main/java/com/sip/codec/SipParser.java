package com.sip.codec;

import com.sip.message.SipMessage;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/**
 * Hand-written SIP wire-format parser.
 *
 * <p>This is the entry point used by transports. The full implementation
 * will be built incrementally and gated by the RFC 4475 / 5118 torture-
 * test suite that lives in the {@code sip-compliance-tests} module.</p>
 *
 * <h2>Roadmap</h2>
 * <ol>
 *   <li>Parse Start-Line (Request-Line / Status-Line).</li>
 *   <li>Parse header block, preserving order and folding (RFC 3261 §7.3.1).</li>
 *   <li>Honor {@code Content-Length} for body framing (mandatory on TCP/TLS,
 *       advisory on UDP).</li>
 *   <li>Typed header parsing (Via, From/To, CSeq, Contact, …) on demand.</li>
 *   <li>Tolerant mode for RFC 5118 IPv6 quirks.</li>
 * </ol>
 *
 * <p>Until each stage lands the parser throws {@link UnsupportedOperationException}.
 * Test fixtures may still feed bytes here to lock in the public surface.</p>
 */
public final class SipParser {

    private SipParser() { }

    /**
     * Parses a complete SIP message from {@code bytes}, assuming the buffer
     * contains exactly one message and the body length is taken from the
     * {@code Content-Length} header.
     */
    public static SipMessage parse(byte[] bytes) {
        return parse(ByteBuffer.wrap(bytes));
    }

    /** UTF-8 / ASCII-friendly variant for tests and tracing. */
    public static SipMessage parse(String text) {
        return parse(text.getBytes(StandardCharsets.UTF_8));
    }

    /** Buffer-based variant; the parser does not retain the buffer. */
    public static SipMessage parse(ByteBuffer buffer) {
        throw new UnsupportedOperationException(
                "SipParser is a scaffold; the parsing pipeline lands in the next iteration.");
    }
}

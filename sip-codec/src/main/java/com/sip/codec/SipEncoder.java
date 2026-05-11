package com.sip.codec;

import com.sip.message.SipMessage;
import com.sip.message.SipRequest;
import com.sip.message.SipResponse;
import com.sip.message.header.HeaderName;
import com.sip.message.header.Headers;
import com.sip.message.header.RawHeader;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Hand-written SIP wire-format encoder.
 *
 * <p>Produces bytes that round-trip through {@link SipParser}. The encoder
 * is deliberately allocation-light: it builds the output in a single
 * pre-grown {@link ByteArrayOutputStream} and writes ASCII bytes directly
 * for the syntactic envelope (start-line and header names), reserving
 * UTF-8 transcoding for header values and reason phrases.</p>
 *
 * <h2>Content-Length handling</h2>
 * <p>The encoder always emits a {@code Content-Length} header whose value
 * matches the actual body length, regardless of any value present in the
 * input message. This keeps wire output internally consistent and avoids
 * a common class of bugs where producer-side code mutates the body but
 * forgets to update the header.</p>
 */
public final class SipEncoder {

    private static final byte[] CRLF = {'\r', '\n'};
    private static final byte[] SP   = {' '};
    private static final byte[] COLON_SP = {':', ' '};
    private static final byte[] CONTENT_LENGTH_PREFIX =
            "Content-Length: ".getBytes(StandardCharsets.US_ASCII);

    private SipEncoder() { }

    /** Encodes {@code message} into a freshly allocated byte array. */
    public static byte[] encode(SipMessage message) {
        Objects.requireNonNull(message, "message");
        ByteArrayOutputStream out = new ByteArrayOutputStream(256);
        try {
            switch (message) {
                case SipRequest r -> writeRequestLine(out, r);
                case SipResponse r -> writeStatusLine(out, r);
            }
            writeHeaders(out, message.headers(), message.body().length);
            out.write(CRLF);
            byte[] body = message.body();
            if (body.length > 0) {
                out.write(body);
            }
        } catch (IOException e) {
            // ByteArrayOutputStream never throws — but the type signature requires this.
            throw new SipCodecException(
                    SipCodecException.Category.ENCODE_FAILURE, -1,
                    "I/O while encoding message (unexpected for in-memory buffer)", e);
        }
        return out.toByteArray();
    }

    private static void writeRequestLine(ByteArrayOutputStream out, SipRequest r)
            throws IOException {
        out.write(asciiBytes(r.method().name()));
        out.write(SP);
        out.write(asciiBytes(r.requestUri().asWire()));
        out.write(SP);
        out.write(asciiBytes(r.version().literal()));
        out.write(CRLF);
    }

    private static void writeStatusLine(ByteArrayOutputStream out, SipResponse r)
            throws IOException {
        out.write(asciiBytes(r.version().literal()));
        out.write(SP);
        // Status-Code is always 3 ASCII digits.
        int s = r.status();
        out.write((s / 100) + '0');
        out.write(((s / 10) % 10) + '0');
        out.write((s % 10) + '0');
        out.write(SP);
        out.write(r.reason().getBytes(StandardCharsets.UTF_8));
        out.write(CRLF);
    }

    private static void writeHeaders(ByteArrayOutputStream out, Headers headers,
                                     int bodyLength) throws IOException {
        boolean contentLengthWritten = false;
        for (RawHeader h : headers.asList()) {
            if (h.name().equals(HeaderName.CONTENT_LENGTH)) {
                writeContentLength(out, bodyLength);
                contentLengthWritten = true;
                continue;
            }
            writeHeader(out, h);
        }
        if (!contentLengthWritten) {
            writeContentLength(out, bodyLength);
        }
    }

    private static void writeHeader(ByteArrayOutputStream out, RawHeader h)
            throws IOException {
        out.write(asciiBytes(h.name().canonical()));
        out.write(COLON_SP);
        out.write(h.value().getBytes(StandardCharsets.UTF_8));
        out.write(CRLF);
    }

    private static void writeContentLength(ByteArrayOutputStream out, int bodyLength)
            throws IOException {
        out.write(CONTENT_LENGTH_PREFIX);
        out.write(Integer.toString(bodyLength).getBytes(StandardCharsets.US_ASCII));
        out.write(CRLF);
    }

    private static byte[] asciiBytes(String s) {
        return s.getBytes(StandardCharsets.US_ASCII);
    }
}

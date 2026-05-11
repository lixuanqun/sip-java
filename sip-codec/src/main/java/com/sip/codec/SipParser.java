package com.sip.codec;

import com.sip.message.SipMessage;
import com.sip.message.SipMethod;
import com.sip.message.SipRequest;
import com.sip.message.SipResponse;
import com.sip.message.SipVersion;
import com.sip.message.header.HeaderName;
import com.sip.message.header.Headers;
import com.sip.message.uri.OpaqueUri;
import com.sip.message.uri.Uri;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Hand-written SIP wire-format parser (RFC 3261 §7, §25 ABNF).
 *
 * <p>The parser is intentionally structural: it produces a
 * {@link SipMessage} whose headers are {@link com.sip.message.header.RawHeader
 * RawHeader} instances. Typed header value parsing (Via params, From/To
 * tags, CSeq method, …) is the responsibility of typed accessors added on
 * top in subsequent iterations.</p>
 *
 * <h2>Parsing pipeline</h2>
 * <ol>
 *   <li>Detect message kind by inspecting the first 4 bytes
 *       ({@code "SIP/"} ⇒ response, otherwise request).</li>
 *   <li>Parse the Start-Line (Request-Line or Status-Line).</li>
 *   <li>Parse the header block, applying RFC 3261 §7.3.1 LWS folding
 *       (continuation lines start with SP or HTAB).</li>
 *   <li>Frame the body using {@code Content-Length} when present;
 *       otherwise the body is the remaining bytes (UDP datagram case).</li>
 * </ol>
 *
 * <h2>Errors</h2>
 * <p>All parse errors surface as {@link SipCodecException} carrying a
 * {@link SipCodecException.Category stable category} and the byte offset
 * of the failure for diagnostics.</p>
 */
public final class SipParser {

    private static final byte CR = '\r';
    private static final byte LF = '\n';
    private static final byte SP = ' ';
    private static final byte HT = '\t';
    private static final byte COLON = ':';

    private SipParser() { }

    /** Parses a SIP message from a byte array. */
    public static SipMessage parse(byte[] bytes) {
        if (bytes == null) {
            throw new SipCodecException(
                    SipCodecException.Category.TRUNCATED, -1,
                    "input is null");
        }
        return new State(bytes).parseMessage();
    }

    /** Parses a SIP message from a string (UTF-8 encoded). */
    public static SipMessage parse(String text) {
        if (text == null) {
            throw new SipCodecException(
                    SipCodecException.Category.TRUNCATED, -1,
                    "input is null");
        }
        return parse(text.getBytes(StandardCharsets.UTF_8));
    }

    /** Parses a SIP message from a {@link ByteBuffer}. The buffer is not retained. */
    public static SipMessage parse(ByteBuffer buffer) {
        if (buffer == null) {
            throw new SipCodecException(
                    SipCodecException.Category.TRUNCATED, -1,
                    "input is null");
        }
        byte[] copy = new byte[buffer.remaining()];
        buffer.duplicate().get(copy);
        return parse(copy);
    }

    /* --------------------------------------------------------------- */
    /* Internal scanner. One short-lived instance per parse() call.    */
    /* --------------------------------------------------------------- */

    private static final class State {
        private final byte[] in;
        private int pos;

        State(byte[] in) {
            this.in = in;
            this.pos = 0;
        }

        SipMessage parseMessage() {
            if (in.length < 4) {
                throw new SipCodecException(
                        SipCodecException.Category.TRUNCATED, pos,
                        "input too short to contain a Start-Line");
            }

            boolean isResponse = startsWith(0, "SIP/");
            if (isResponse) {
                return parseResponse();
            }
            return parseRequest();
        }

        /* -------- Start-Line -------- */

        private SipRequest parseRequest() {
            // Request-Line = Method SP Request-URI SP SIP-Version CRLF
            int methodStart = pos;
            int firstSp = scanToByte(SP, "Request-Line missing SP after Method");
            if (firstSp == methodStart) {
                throw startLineError("empty Method token");
            }
            String methodName = ascii(methodStart, firstSp);
            SipMethod method = parseMethodSafe(methodName, methodStart);

            int uriStart = firstSp + 1;
            int secondSp = indexOf(SP, uriStart);
            int eolCr = indexOfCrlf(uriStart);
            if (secondSp < 0 || (eolCr >= 0 && secondSp > eolCr)) {
                throw startLineError("Request-Line missing SIP-Version token");
            }
            if (secondSp == uriStart) {
                throw startLineError("empty Request-URI");
            }
            String uriText = ascii(uriStart, secondSp);
            Uri requestUri = parseUriBestEffort(uriText, uriStart);

            int versionStart = secondSp + 1;
            int crlf = indexOfCrlf(versionStart);
            if (crlf < 0) {
                throw new SipCodecException(
                        SipCodecException.Category.TRUNCATED, versionStart,
                        "Request-Line not terminated by CRLF");
            }
            String versionText = ascii(versionStart, crlf);
            SipVersion version = parseVersion(versionText, versionStart);

            pos = crlf + 2;

            Headers headers = parseHeaderBlock();
            byte[] body = parseBody(headers);

            return new SipRequest(method, requestUri, version, headers, body);
        }

        private SipResponse parseResponse() {
            // Status-Line = SIP-Version SP Status-Code SP Reason-Phrase CRLF
            int versionStart = pos;
            int firstSp = scanToByte(SP, "Status-Line missing SP after SIP-Version");
            String versionText = ascii(versionStart, firstSp);
            SipVersion version = parseVersion(versionText, versionStart);

            int statusStart = firstSp + 1;
            int secondSp = indexOf(SP, statusStart);
            int crlf = indexOfCrlf(statusStart);
            if (secondSp < 0 || (crlf >= 0 && secondSp > crlf)) {
                throw startLineError("Status-Line missing Reason-Phrase");
            }
            String statusText = ascii(statusStart, secondSp);
            int status = parseStatusCode(statusText, statusStart);

            int reasonStart = secondSp + 1;
            int reasonEnd = indexOfCrlf(reasonStart);
            if (reasonEnd < 0) {
                throw new SipCodecException(
                        SipCodecException.Category.TRUNCATED, reasonStart,
                        "Status-Line not terminated by CRLF");
            }
            String reason = utf8(reasonStart, reasonEnd);

            pos = reasonEnd + 2;

            Headers headers = parseHeaderBlock();
            byte[] body = parseBody(headers);

            return new SipResponse(version, status, reason, headers, body);
        }

        /* -------- Headers -------- */

        private Headers parseHeaderBlock() {
            Headers.Builder builder = Headers.builder();
            StringBuilder valueBuf = new StringBuilder(64);
            String pendingName = null;
            int pendingNameStart = -1;

            while (pos < in.length) {
                if (startsWith(pos, "\r\n")) {
                    // End of header block — empty line.
                    if (pendingName != null) {
                        builder.add(HeaderName.of(pendingName), valueBuf.toString().trim());
                        pendingName = null;
                    }
                    pos += 2;
                    return builder.build();
                }

                byte first = in[pos];
                if ((first == SP || first == HT) && pendingName != null) {
                    // RFC 3261 §7.3.1 — continuation line; replace LWS with a single SP.
                    int crlf = indexOfCrlf(pos);
                    if (crlf < 0) {
                        throw new SipCodecException(
                                SipCodecException.Category.TRUNCATED, pos,
                                "folded header line missing CRLF");
                    }
                    int contentStart = pos;
                    while (contentStart < crlf
                            && (in[contentStart] == SP || in[contentStart] == HT)) {
                        contentStart++;
                    }
                    valueBuf.append(' ').append(utf8(contentStart, crlf));
                    pos = crlf + 2;
                    continue;
                }

                if (pendingName != null) {
                    builder.add(HeaderName.of(pendingName), valueBuf.toString().trim());
                    pendingName = null;
                    valueBuf.setLength(0);
                }

                pendingNameStart = pos;
                int colon = indexOf(COLON, pos);
                int crlf = indexOfCrlf(pos);
                if (colon < 0 || (crlf >= 0 && colon > crlf)) {
                    throw new SipCodecException(
                            SipCodecException.Category.MALFORMED_HEADER, pendingNameStart,
                            "header line missing ':' separator");
                }
                int nameEnd = colon;
                while (nameEnd > pendingNameStart
                        && (in[nameEnd - 1] == SP || in[nameEnd - 1] == HT)) {
                    nameEnd--;
                }
                if (nameEnd == pendingNameStart) {
                    throw new SipCodecException(
                            SipCodecException.Category.MALFORMED_HEADER, pendingNameStart,
                            "header line has empty name");
                }
                pendingName = ascii(pendingNameStart, nameEnd);

                int valueStart = colon + 1;
                while (valueStart < crlf
                        && (in[valueStart] == SP || in[valueStart] == HT)) {
                    valueStart++;
                }
                if (crlf < 0) {
                    throw new SipCodecException(
                            SipCodecException.Category.TRUNCATED, valueStart,
                            "header line missing CRLF");
                }
                valueBuf.setLength(0);
                valueBuf.append(utf8(valueStart, crlf));
                pos = crlf + 2;
            }

            throw new SipCodecException(
                    SipCodecException.Category.TRUNCATED, pos,
                    "header block not terminated by CRLFCRLF");
        }

        /* -------- Body -------- */

        private byte[] parseBody(Headers headers) {
            int remaining = in.length - pos;
            int declared = headers.first(HeaderName.CONTENT_LENGTH)
                    .map(h -> parseContentLength(h.value()))
                    .orElse(-1);

            if (declared < 0) {
                if (remaining == 0) {
                    return new byte[0];
                }
                byte[] body = new byte[remaining];
                System.arraycopy(in, pos, body, 0, remaining);
                pos += remaining;
                return body;
            }

            if (declared > remaining) {
                throw new SipCodecException(
                        SipCodecException.Category.BAD_CONTENT_LENGTH, pos,
                        "Content-Length " + declared + " exceeds available body bytes "
                                + remaining);
            }
            byte[] body = new byte[declared];
            System.arraycopy(in, pos, body, 0, declared);
            pos += declared;
            return body;
        }

        private int parseContentLength(String text) {
            String trimmed = text.trim();
            try {
                int v = Integer.parseInt(trimmed);
                if (v < 0) {
                    throw new SipCodecException(
                            SipCodecException.Category.BAD_CONTENT_LENGTH, -1,
                            "Content-Length is negative: " + v);
                }
                return v;
            } catch (NumberFormatException e) {
                throw new SipCodecException(
                        SipCodecException.Category.BAD_CONTENT_LENGTH, -1,
                        "Content-Length is not an integer: '" + trimmed + "'", e);
            }
        }

        /* -------- Token parsers -------- */

        private SipMethod parseMethodSafe(String token, int offset) {
            try {
                return SipMethod.of(token);
            } catch (IllegalArgumentException e) {
                throw new SipCodecException(
                        SipCodecException.Category.MALFORMED_START_LINE, offset,
                        "invalid Method token '" + token + "': " + e.getMessage(), e);
            }
        }

        private SipVersion parseVersion(String token, int offset) {
            if ("SIP/2.0".equals(token)) {
                return SipVersion.SIP_2_0;
            }
            throw new SipCodecException(
                    SipCodecException.Category.UNKNOWN_VERSION, offset,
                    "unsupported SIP version '" + token + "'");
        }

        private int parseStatusCode(String token, int offset) {
            if (token.length() != 3) {
                throw new SipCodecException(
                        SipCodecException.Category.MALFORMED_START_LINE, offset,
                        "Status-Code must be exactly 3 digits, got '" + token + "'");
            }
            int v = 0;
            for (int i = 0; i < 3; i++) {
                char c = token.charAt(i);
                if (c < '0' || c > '9') {
                    throw new SipCodecException(
                            SipCodecException.Category.MALFORMED_START_LINE, offset + i,
                            "Status-Code contains non-digit '" + c + "'");
                }
                v = v * 10 + (c - '0');
            }
            if (v < 100 || v > 699) {
                throw new SipCodecException(
                        SipCodecException.Category.MALFORMED_START_LINE, offset,
                        "Status-Code out of range [100,699]: " + v);
            }
            return v;
        }

        private Uri parseUriBestEffort(String text, int offset) {
            int colon = text.indexOf(':');
            if (colon <= 0) {
                throw new SipCodecException(
                        SipCodecException.Category.UNSUPPORTED_URI_SCHEME, offset,
                        "Request-URI missing scheme");
            }
            String scheme = text.substring(0, colon);
            String rest = text.substring(colon + 1);
            return new OpaqueUri(scheme, rest);
        }

        /* -------- Scanning helpers -------- */

        private SipCodecException startLineError(String message) {
            return new SipCodecException(
                    SipCodecException.Category.MALFORMED_START_LINE, pos, message);
        }

        private boolean startsWith(int at, String token) {
            byte[] needle = token.getBytes(StandardCharsets.US_ASCII);
            if (at + needle.length > in.length) {
                return false;
            }
            return Arrays.equals(in, at, at + needle.length, needle, 0, needle.length);
        }

        private int indexOf(byte b, int from) {
            for (int i = from; i < in.length; i++) {
                if (in[i] == b) {
                    return i;
                }
                if (in[i] == CR || in[i] == LF) {
                    return -1;
                }
            }
            return -1;
        }

        /** Returns the offset of CR in the next CRLF after {@code from}, or -1. */
        private int indexOfCrlf(int from) {
            for (int i = from; i + 1 < in.length; i++) {
                if (in[i] == CR && in[i + 1] == LF) {
                    return i;
                }
            }
            return -1;
        }

        private int scanToByte(byte b, String onTruncated) {
            int idx = indexOf(b, pos);
            if (idx < 0) {
                throw startLineError(onTruncated);
            }
            return idx;
        }

        private String ascii(int start, int end) {
            return new String(in, start, end - start, StandardCharsets.US_ASCII);
        }

        private String utf8(int start, int end) {
            return new String(in, start, end - start, StandardCharsets.UTF_8);
        }
    }
}

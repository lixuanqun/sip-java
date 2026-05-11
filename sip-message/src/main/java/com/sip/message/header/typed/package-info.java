/**
 * Typed views of common SIP header field values.
 *
 * <p>These types are immutable records / value objects that wrap parsed
 * structures (host:port, name-addr, parameters). They live in
 * {@code sip-message} so that callers can construct outbound messages
 * without depending on {@code sip-codec}. Actual parsing from
 * {@link com.sip.message.header.RawHeader RawHeader} text values lives in
 * {@code com.sip.codec.typed} inside the {@code sip-codec} module.</p>
 */
package com.sip.message.header.typed;

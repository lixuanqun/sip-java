/**
 * GB/T 28181-2016 application-layer messages.
 *
 * <p>GB28181 carries device control and event data inside SIP MESSAGE /
 * NOTIFY bodies using MANSCDP XML. This module provides:</p>
 *
 * <ul>
 *   <li>{@link com.sip.gb28181.GbCommand} — the canonical command vocabulary
 *       (Catalog, Keepalive, DeviceInfo, Alarm, …)</li>
 *   <li>{@link com.sip.gb28181.GbXmlBuilder} / {@link com.sip.gb28181.GbXmlParser}
 *       — minimal XML support tuned to the patterns GB28181 actually uses</li>
 *   <li>High-level message DTOs and assemblers for the common cases.</li>
 * </ul>
 *
 * <p>For SIP framing, devices use the normal {@code MESSAGE} method with
 * {@code Content-Type: Application/MANSCDP+xml}.</p>
 */
module com.sip.gb28181 {
    requires transitive com.sip.message;
    requires transitive com.sip.ua;
    requires com.sip.codec;
    requires org.slf4j;

    exports com.sip.gb28181;
}

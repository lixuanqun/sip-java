/**
 * Default transport implementation built on JDK 21 NIO and virtual threads.
 *
 * <ul>
 *   <li>UDP: a single NIO {@code DatagramChannel} per bound endpoint with a
 *       dedicated read-loop thread.</li>
 *   <li>TCP / TLS: classic blocking sockets, one virtual thread per
 *       connection — the JVM multiplexes them onto carrier threads.</li>
 * </ul>
 */
module com.sip.transport.nio {
    requires transitive com.sip.transport.api;
    requires com.sip.codec;
    requires org.slf4j;

    exports com.sip.transport.nio;
}

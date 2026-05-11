/**
 * Pure transport SPI. Implementations (NIO, Netty, in-memory fakes) live in
 * sibling modules and bind to this contract.
 */
module com.sip.transport.api {
    requires transitive com.sip.message;

    exports com.sip.transport;
}

/**
 * Transport SPI.
 *
 * <p>Higher layers (transaction, dialog, UA) depend only on this package,
 * never on a specific I/O implementation. The default NIO implementation
 * ships in {@code sip-transport-nio} and is wired in via
 * {@link java.util.ServiceLoader} or explicit composition.</p>
 */
package com.sip.transport;

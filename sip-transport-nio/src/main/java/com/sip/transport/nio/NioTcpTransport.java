package com.sip.transport.nio;

import com.sip.codec.SipCodecException;
import com.sip.codec.SipEncoder;
import com.sip.codec.SipParser;
import com.sip.message.SipMessage;
import com.sip.message.header.HeaderName;
import com.sip.transport.Endpoint;
import com.sip.transport.InboundMessage;
import com.sip.transport.MessageListener;
import com.sip.transport.Transport;
import com.sip.transport.TransportType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * TCP transport built on classic blocking sockets + virtual threads
 * (RFC 3261 §18.3 framing, RFC 5923 connection reuse).
 *
 * <h2>Threading model</h2>
 * <ul>
 *   <li>A single accept loop runs on a virtual thread.</li>
 *   <li>Each accepted connection (and each outbound dial) gets one
 *       dedicated virtual thread that loops reading SIP messages via
 *       {@code Content-Length}-driven framing.</li>
 *   <li>Sends serialize per-connection with a {@link ReentrantLock} —
 *       virtual-thread safe and never pins the carrier thread.</li>
 * </ul>
 *
 * <h2>Framing</h2>
 * <p>RFC 3261 §18.3: a SIP message on a stream transport is exactly one
 * header block (terminated by {@code CRLFCRLF}) followed by a body of
 * exactly {@code Content-Length} bytes. The reader assembles the header
 * block bytewise, parses it to discover {@code Content-Length}, then
 * reads the body in one shot.</p>
 *
 * <h2>Connection reuse</h2>
 * <p>RFC 5923: outbound sends to the same peer reuse the existing
 * {@link Connection}. Connections live until either side closes them.</p>
 */
public final class NioTcpTransport implements Transport {

    private static final Logger log = LoggerFactory.getLogger(NioTcpTransport.class);

    private final InetSocketAddress bindAddress;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicLong rxMessages = new AtomicLong();
    private final AtomicLong txMessages = new AtomicLong();
    private final AtomicLong parseErrors = new AtomicLong();
    private final ConcurrentHashMap<InetSocketAddress, Connection> connections =
            new ConcurrentHashMap<>();

    private volatile MessageListener listener;
    private volatile ServerSocket serverSocket;
    private volatile Endpoint local;
    private volatile java.util.concurrent.ExecutorService executor;

    public NioTcpTransport(InetSocketAddress bindAddress) {
        this.bindAddress = bindAddress;
    }

    @Override
    public TransportType type() {
        return TransportType.TCP;
    }

    @Override
    public Endpoint local() {
        return local;
    }

    @Override
    public CompletableFuture<Void> start() {
        if (!running.compareAndSet(false, true)) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("transport already started"));
        }
        try {
            ServerSocket ss = new ServerSocket();
            ss.setReuseAddress(true);
            ss.bind(bindAddress);
            this.serverSocket = ss;
            this.local = new Endpoint(TransportType.TCP,
                    (InetSocketAddress) ss.getLocalSocketAddress());
            this.executor = Executors.newThreadPerTaskExecutor(
                    Thread.ofVirtual().name("sip-tcp-", 0).factory());

            executor.submit(this::acceptLoop);
            log.info("TCP transport bound to {}", local.address());
            return CompletableFuture.completedFuture(null);
        } catch (IOException e) {
            running.set(false);
            return CompletableFuture.failedFuture(e);
        }
    }

    @Override
    public CompletableFuture<Void> send(SipMessage message, Endpoint peer) {
        if (!running.get()) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("transport not started"));
        }
        if (peer.transport() != TransportType.TCP) {
            return CompletableFuture.failedFuture(
                    new IllegalArgumentException(
                            "TCP transport cannot send to " + peer.transport() + " endpoint"));
        }
        try {
            byte[] bytes = SipEncoder.encode(message);
            Connection conn = connectionFor(peer.address());
            conn.send(bytes);
            txMessages.incrementAndGet();
            return CompletableFuture.completedFuture(null);
        } catch (IOException | SipCodecException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    @Override
    public void listener(MessageListener listener) {
        this.listener = listener;
    }

    @Override
    public void close() throws IOException {
        if (!running.compareAndSet(true, false)) {
            return;
        }
        ServerSocket ss = this.serverSocket;
        if (ss != null) {
            ss.close();
        }
        for (Connection conn : connections.values()) {
            conn.close();
        }
        connections.clear();
        java.util.concurrent.ExecutorService exec = this.executor;
        if (exec != null) {
            exec.shutdownNow();
        }
        log.info("TCP transport closed; rx={} tx={} parseErrors={}",
                rxMessages.get(), txMessages.get(), parseErrors.get());
    }

    public long receivedMessages() { return rxMessages.get(); }
    public long sentMessages()     { return txMessages.get(); }
    public long parseErrors()      { return parseErrors.get(); }

    /* -------- internals -------- */

    private void acceptLoop() {
        while (running.get()) {
            Socket socket;
            try {
                socket = serverSocket.accept();
            } catch (java.net.SocketException closed) {
                return;
            } catch (IOException e) {
                if (running.get()) {
                    log.warn("TCP accept error: {}", e.toString());
                }
                continue;
            }
            InetSocketAddress peerAddr = (InetSocketAddress) socket.getRemoteSocketAddress();
            Connection conn = new Connection(socket, peerAddr);
            connections.put(peerAddr, conn);
            executor.submit(conn::readLoop);
        }
    }

    private Connection connectionFor(InetSocketAddress peer) throws IOException {
        Connection existing = connections.get(peer);
        if (existing != null && existing.alive()) {
            return existing;
        }
        Socket socket = new Socket();
        socket.connect(peer, 5_000);
        Connection conn = new Connection(socket, peer);
        connections.put(peer, conn);
        executor.submit(conn::readLoop);
        return conn;
    }

    /**
     * A single peer connection. Bidirectional; both sides may originate
     * messages on it. Thread safety is provided by a per-connection lock
     * on writes; reads happen on the connection's own virtual thread.
     */
    final class Connection implements AutoCloseable {
        private final Socket socket;
        private final InetSocketAddress peerAddr;
        private final InputStream in;
        private final OutputStream out;
        private final ReentrantLock writeLock = new ReentrantLock();
        private volatile boolean closed;

        Connection(Socket socket, InetSocketAddress peerAddr) {
            this.socket = socket;
            this.peerAddr = peerAddr;
            try {
                this.in = socket.getInputStream();
                this.out = socket.getOutputStream();
            } catch (IOException e) {
                throw new RuntimeException("failed to open streams for " + peerAddr, e);
            }
        }

        boolean alive() {
            return !closed && !socket.isClosed();
        }

        void send(byte[] bytes) throws IOException {
            writeLock.lock();
            try {
                out.write(bytes);
                out.flush();
            } finally {
                writeLock.unlock();
            }
        }

        void readLoop() {
            try {
                while (running.get() && !closed) {
                    byte[] msgBytes = readOneMessage();
                    if (msgBytes == null) {
                        return;
                    }
                    rxMessages.incrementAndGet();
                    dispatch(msgBytes);
                }
            } catch (IOException e) {
                if (running.get()) {
                    log.debug("TCP read error on {}: {}", peerAddr, e.toString());
                }
            } finally {
                close();
            }
        }

        /**
         * Read a complete SIP message: header block until CRLFCRLF, parse it
         * for Content-Length, then read body bytes.
         */
        private byte[] readOneMessage() throws IOException {
            java.io.ByteArrayOutputStream header = new java.io.ByteArrayOutputStream(512);
            int crlfState = 0; // 0 init, 1 CR, 2 CRLF, 3 CRLF+CR, 4 CRLFCRLF
            while (crlfState != 4) {
                int b = in.read();
                if (b < 0) {
                    if (header.size() == 0) {
                        return null; // clean EOF
                    }
                    throw new IOException("EOF mid-header (read " + header.size() + " bytes)");
                }
                header.write(b);
                crlfState = switch (b) {
                    case '\r' -> (crlfState == 2) ? 3 : 1;
                    case '\n' -> (crlfState == 1) ? 2 : (crlfState == 3) ? 4 : 0;
                    default   -> 0;
                };
                if (header.size() > 64 * 1024) {
                    throw new IOException("header block exceeds 64 KiB");
                }
            }
            byte[] headerBytes = header.toByteArray();
            int contentLength = scanContentLength(headerBytes);
            if (contentLength == 0) {
                return headerBytes;
            }
            byte[] full = new byte[headerBytes.length + contentLength];
            System.arraycopy(headerBytes, 0, full, 0, headerBytes.length);
            int read = 0;
            while (read < contentLength) {
                int n = in.read(full, headerBytes.length + read, contentLength - read);
                if (n < 0) {
                    throw new IOException("EOF mid-body after "
                            + read + " of " + contentLength + " bytes");
                }
                read += n;
            }
            return full;
        }

        /**
         * Look for Content-Length in the header bytes. Case-insensitive,
         * tolerant of folded continuation lines (which a SIP sender SHOULD NOT
         * use for Content-Length, but we accept defensively).
         */
        private int scanContentLength(byte[] hdr) throws IOException {
            String text = new String(hdr, StandardCharsets.US_ASCII);
            int idx = 0;
            while (idx < text.length()) {
                int eol = text.indexOf("\r\n", idx);
                if (eol < 0) break;
                String line = text.substring(idx, eol);
                idx = eol + 2;
                int colon = line.indexOf(':');
                if (colon <= 0) continue;
                String name = line.substring(0, colon).trim();
                if (name.equalsIgnoreCase("Content-Length") || name.equalsIgnoreCase("l")) {
                    String value = line.substring(colon + 1).trim();
                    try {
                        int v = Integer.parseInt(value);
                        if (v < 0) {
                            throw new IOException("Content-Length is negative on TCP: " + v);
                        }
                        return v;
                    } catch (NumberFormatException e) {
                        throw new IOException("Content-Length not numeric: '" + value + "'");
                    }
                }
            }
            // RFC 3261 §18.3 requires Content-Length on TCP. Default to 0
            // to be tolerant; the upper layer will see a body-less message.
            return 0;
        }

        private void dispatch(byte[] bytes) {
            MessageListener l = listener;
            Endpoint peer = new Endpoint(TransportType.TCP, peerAddr);
            try {
                SipMessage msg = SipParser.parse(bytes);
                if (l != null) {
                    l.onMessage(new InboundMessage(msg, peer, local, Instant.now()));
                }
            } catch (SipCodecException e) {
                parseErrors.incrementAndGet();
                log.debug("parse error from {} [{}] @ byte {}: {}",
                        peer, e.category(), e.offset(), e.getMessage());
                if (l != null) {
                    try {
                        l.onError(peer, e);
                    } catch (Throwable t) {
                        log.warn("listener.onError threw: {}", t.toString());
                    }
                }
            } catch (Throwable t) {
                log.warn("listener.onMessage threw: {}", t.toString());
                if (l != null) {
                    try { l.onError(peer, t); } catch (Throwable ignore) { }
                }
            }
        }

        @Override
        public void close() {
            if (closed) return;
            closed = true;
            try { socket.close(); } catch (IOException ignore) { }
            connections.remove(peerAddr, this);
        }
    }

    /** Suppress unused-warning on Content-Length compact form header import. */
    @SuppressWarnings("unused")
    private static final HeaderName SENTINEL = HeaderName.CONTENT_LENGTH;
}

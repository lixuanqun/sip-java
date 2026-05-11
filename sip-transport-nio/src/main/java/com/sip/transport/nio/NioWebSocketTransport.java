package com.sip.transport.nio;

import com.sip.codec.SipCodecException;
import com.sip.codec.SipEncoder;
import com.sip.codec.SipParser;
import com.sip.message.SipMessage;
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
import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;

/**
 * WebSocket transport — SIP over WS / WSS (RFC 7118).
 *
 * <p>One TEXT WebSocket frame carries exactly one SIP message: this lets
 * the receiver use the frame boundary as message boundary, so the
 * {@code Content-Length}-driven framing logic from TCP is not needed.</p>
 *
 * <h2>Threading</h2>
 * <ul>
 *   <li>Server: a virtual-thread accept loop; each connection then runs
 *       handshake + frame read loop on its own virtual thread.</li>
 *   <li>Client: outbound dial opens a TCP socket, runs the client-side
 *       handshake, then reuses the same virtual-thread read loop.</li>
 *   <li>Sends serialise per-connection with a {@link ReentrantLock} so
 *       interleaved frames are well-formed.</li>
 * </ul>
 *
 * <h2>Path / host</h2>
 * <p>The server accepts upgrades on path {@code /}. The client transport
 * uses path {@code /} and {@code Host: host:port} by default. SIP-aware
 * intermediaries that key on the request URI can override later.</p>
 */
public final class NioWebSocketTransport implements Transport {

    private static final Logger log = LoggerFactory.getLogger(NioWebSocketTransport.class);

    private final InetSocketAddress bindAddress;
    private final boolean isClientRole;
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

    /**
     * @param bindAddress local socket address. For server role pass the
     *                    listening port; for pure client role pass 0
     *                    (an ephemeral port is allocated but never accepted on).
     * @param clientRole  {@code true} to disable the accept loop and only
     *                    use the transport for outbound dials (which still
     *                    receive responses on the dialed connection).
     */
    public NioWebSocketTransport(InetSocketAddress bindAddress, boolean clientRole) {
        this.bindAddress = bindAddress;
        this.isClientRole = clientRole;
    }

    public NioWebSocketTransport(InetSocketAddress bindAddress) {
        this(bindAddress, false);
    }

    @Override
    public TransportType type() {
        return TransportType.WS;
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
            this.executor = Executors.newThreadPerTaskExecutor(
                    Thread.ofVirtual().name("sip-ws-", 0).factory());
            ServerSocket ss = new ServerSocket();
            ss.setReuseAddress(true);
            ss.bind(bindAddress);
            this.serverSocket = ss;
            this.local = new Endpoint(TransportType.WS,
                    (InetSocketAddress) ss.getLocalSocketAddress());
            if (!isClientRole) {
                executor.submit(this::acceptLoop);
            }
            log.info("WebSocket transport bound to {} (role={})",
                    local.address(), isClientRole ? "client" : "server");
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
        if (peer.transport() != TransportType.WS) {
            return CompletableFuture.failedFuture(
                    new IllegalArgumentException(
                            "WS transport cannot send to " + peer.transport() + " endpoint"));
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
        log.info("WebSocket transport closed; rx={} tx={} parseErrors={}",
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
                    log.warn("WS accept error: {}", e.toString());
                }
                continue;
            }
            InetSocketAddress peerAddr = (InetSocketAddress) socket.getRemoteSocketAddress();
            executor.submit(() -> handleServerSide(socket, peerAddr));
        }
    }

    private void handleServerSide(Socket socket, InetSocketAddress peerAddr) {
        try {
            WebSocketHandshake.acceptServerHandshake(
                    socket.getInputStream(), socket.getOutputStream());
        } catch (IOException e) {
            log.debug("WS handshake failed from {}: {}", peerAddr, e.toString());
            try { socket.close(); } catch (IOException ignore) { }
            return;
        }
        Connection conn = new Connection(socket, peerAddr, /* maskOutbound */ false);
        connections.put(peerAddr, conn);
        conn.readLoop();
    }

    private Connection connectionFor(InetSocketAddress peer) throws IOException {
        Connection existing = connections.get(peer);
        if (existing != null && existing.alive()) {
            return existing;
        }
        Socket socket = new Socket();
        socket.connect(peer, 5_000);
        WebSocketHandshake.initiateClientHandshake(
                socket.getInputStream(), socket.getOutputStream(),
                peer.getHostString() + ":" + peer.getPort(), "/");
        Connection conn = new Connection(socket, peer, /* maskOutbound */ true);
        connections.put(peer, conn);
        executor.submit(conn::readLoop);
        return conn;
    }

    final class Connection implements AutoCloseable {
        private final Socket socket;
        private final InetSocketAddress peerAddr;
        private final InputStream in;
        private final OutputStream out;
        private final boolean maskOutbound;
        private final ReentrantLock writeLock = new ReentrantLock();
        private volatile boolean closed;

        Connection(Socket socket, InetSocketAddress peerAddr, boolean maskOutbound) {
            this.socket = socket;
            this.peerAddr = peerAddr;
            this.maskOutbound = maskOutbound;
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
                WebSocketFrame.write(out, WebSocketFrame.OPCODE_TEXT, bytes, maskOutbound);
            } finally {
                writeLock.unlock();
            }
        }

        void readLoop() {
            try {
                while (running.get() && !closed) {
                    WebSocketFrame.Frame frame;
                    try {
                        frame = WebSocketFrame.read(in);
                    } catch (java.io.EOFException eof) {
                        return;
                    }
                    if (!handleFrame(frame)) {
                        return;
                    }
                }
            } catch (IOException e) {
                if (running.get()) {
                    log.debug("WS read error on {}: {}", peerAddr, e.toString());
                }
            } finally {
                close();
            }
        }

        /** Returns {@code false} if the connection should be torn down. */
        private boolean handleFrame(WebSocketFrame.Frame frame) throws IOException {
            switch (frame.opcode()) {
                case WebSocketFrame.OPCODE_TEXT, WebSocketFrame.OPCODE_BINARY -> {
                    dispatch(frame.payload());
                    return true;
                }
                case WebSocketFrame.OPCODE_PING -> {
                    writeLock.lock();
                    try {
                        WebSocketFrame.write(out, WebSocketFrame.OPCODE_PONG,
                                frame.payload(), maskOutbound);
                    } finally {
                        writeLock.unlock();
                    }
                    return true;
                }
                case WebSocketFrame.OPCODE_PONG -> {
                    return true;
                }
                case WebSocketFrame.OPCODE_CLOSE -> {
                    writeLock.lock();
                    try {
                        WebSocketFrame.write(out, WebSocketFrame.OPCODE_CLOSE,
                                new byte[0], maskOutbound);
                    } finally {
                        writeLock.unlock();
                    }
                    return false;
                }
                default -> {
                    log.debug("ignoring unknown WS opcode 0x{} from {}",
                            Integer.toHexString(frame.opcode()), peerAddr);
                    return true;
                }
            }
        }

        private void dispatch(byte[] bytes) {
            MessageListener l = listener;
            rxMessages.incrementAndGet();
            Endpoint peer = new Endpoint(TransportType.WS, peerAddr);
            try {
                SipMessage msg = SipParser.parse(bytes);
                if (l != null) {
                    l.onMessage(new InboundMessage(msg, peer, local, Instant.now()));
                }
            } catch (SipCodecException e) {
                parseErrors.incrementAndGet();
                if (l != null) {
                    try { l.onError(peer, e); } catch (Throwable ignore) { }
                }
            } catch (Throwable t) {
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
}

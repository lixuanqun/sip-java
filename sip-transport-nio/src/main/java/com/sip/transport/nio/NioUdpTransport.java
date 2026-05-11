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
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.net.StandardSocketOptions;
import java.nio.ByteBuffer;
import java.nio.channels.DatagramChannel;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * UDP transport built on a single NIO {@link DatagramChannel}.
 *
 * <h2>Threading model</h2>
 * <ul>
 *   <li>A single dedicated <b>platform</b> thread runs the receive loop.
 *       Datagrams arrive on a {@code BufferedDatagramChannel} read; the
 *       loop never does CPU-heavy work.</li>
 *   <li>Parsing and listener dispatch are handed off to a per-call
 *       <b>virtual</b> thread so that slow listeners cannot stall the
 *       receive loop.</li>
 *   <li>{@link #send} writes synchronously on the calling thread —
 *       {@code DatagramChannel#send} is non-blocking on Linux even when the
 *       channel is in blocking mode, and the kernel send buffer absorbs
 *       bursts.</li>
 * </ul>
 *
 * <h2>Buffer sizing</h2>
 * <p>Receive buffer is {@value #DEFAULT_RECV_BUF_SIZE} bytes — large enough
 * for jumbo SIP REGISTER + Contact lists but well below typical
 * fragmentation thresholds. Datagrams larger than the buffer are silently
 * truncated by the kernel; the loop logs a warning when the parser then
 * fails.</p>
 */
public final class NioUdpTransport implements Transport {

    private static final Logger log = LoggerFactory.getLogger(NioUdpTransport.class);
    private static final int DEFAULT_RECV_BUF_SIZE = 65_536;

    private final InetSocketAddress bindAddress;
    private final int recvBufSize;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicLong rxDatagrams = new AtomicLong();
    private final AtomicLong txDatagrams = new AtomicLong();
    private final AtomicLong rxParseErrors = new AtomicLong();

    private volatile MessageListener listener;
    private volatile DatagramChannel channel;
    private volatile Endpoint local;
    private volatile Thread receiveThread;
    private volatile java.util.concurrent.ExecutorService dispatchExecutor;

    public NioUdpTransport(InetSocketAddress bindAddress) {
        this(bindAddress, DEFAULT_RECV_BUF_SIZE);
    }

    public NioUdpTransport(InetSocketAddress bindAddress, int recvBufSize) {
        this.bindAddress = bindAddress;
        this.recvBufSize = recvBufSize;
    }

    @Override
    public TransportType type() {
        return TransportType.UDP;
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
        CompletableFuture<Void> ready = new CompletableFuture<>();
        try {
            DatagramChannel ch = DatagramChannel.open();
            ch.setOption(StandardSocketOptions.SO_RCVBUF, recvBufSize * 4);
            ch.setOption(StandardSocketOptions.SO_REUSEADDR, true);
            ch.bind(bindAddress);
            ch.configureBlocking(true);

            this.channel = ch;
            InetSocketAddress bound = (InetSocketAddress) ch.getLocalAddress();
            this.local = new Endpoint(TransportType.UDP, bound);

            // Virtual-thread executor for parsing + dispatch. The receive loop
            // pulls bytes off the wire on a platform thread, then immediately
            // hands them to this executor so that listener callbacks never
            // block the read path.
            this.dispatchExecutor = Executors.newThreadPerTaskExecutor(virtualFactory());

            this.receiveThread = new Thread(this::receiveLoop, "sip-udp-rx-" + bound.getPort());
            this.receiveThread.setDaemon(true);
            this.receiveThread.start();

            log.info("UDP transport bound to {}", bound);
            ready.complete(null);
        } catch (IOException e) {
            running.set(false);
            ready.completeExceptionally(e);
        }
        return ready;
    }

    @Override
    public CompletableFuture<Void> send(SipMessage message, Endpoint peer) {
        if (!running.get() || channel == null) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("transport not started"));
        }
        if (peer.transport() != TransportType.UDP) {
            return CompletableFuture.failedFuture(
                    new IllegalArgumentException(
                            "UDP transport cannot send to " + peer.transport() + " endpoint"));
        }
        try {
            byte[] bytes = SipEncoder.encode(message);
            ByteBuffer buf = ByteBuffer.wrap(bytes);
            int sent = channel.send(buf, peer.address());
            if (sent != bytes.length) {
                log.warn("partial UDP send: {} of {} bytes to {}",
                        sent, bytes.length, peer.address());
            }
            txDatagrams.incrementAndGet();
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
        Thread rx = this.receiveThread;
        if (rx != null) {
            rx.interrupt();
        }
        java.util.concurrent.ExecutorService disp = this.dispatchExecutor;
        if (disp != null) {
            disp.shutdownNow();
        }
        DatagramChannel ch = this.channel;
        if (ch != null) {
            ch.close();
        }
        log.info("UDP transport closed; rx={} tx={} parseErrors={}",
                rxDatagrams.get(), txDatagrams.get(), rxParseErrors.get());
    }

    /* -------- diagnostics -------- */

    public long receivedDatagrams() { return rxDatagrams.get(); }
    public long sentDatagrams()     { return txDatagrams.get(); }
    public long parseErrors()       { return rxParseErrors.get(); }

    /* -------- internals -------- */

    private void receiveLoop() {
        ByteBuffer buf = ByteBuffer.allocateDirect(recvBufSize);
        while (running.get()) {
            buf.clear();
            SocketAddress from;
            try {
                from = channel.receive(buf);
            } catch (java.nio.channels.ClosedChannelException closed) {
                // Normal during shutdown — covers AsynchronousCloseException too.
                return;
            } catch (IOException e) {
                if (running.get()) {
                    log.warn("UDP receive error: {}", e.toString());
                }
                continue;
            }
            if (from == null) {
                continue;
            }
            buf.flip();
            byte[] copy = new byte[buf.remaining()];
            buf.get(copy);
            rxDatagrams.incrementAndGet();

            InetSocketAddress peerAddr = (InetSocketAddress) from;
            dispatchExecutor.submit(() -> dispatch(copy, peerAddr));
        }
    }

    private void dispatch(byte[] bytes, InetSocketAddress peerAddr) {
        MessageListener l = this.listener;
        if (l == null) {
            // Useful default for tests / observation deployments.
            log.debug("dropped {} byte datagram from {} (no listener registered)",
                    bytes.length, peerAddr);
            return;
        }
        Endpoint peer = new Endpoint(TransportType.UDP, peerAddr);
        try {
            SipMessage msg = SipParser.parse(bytes);
            l.onMessage(new InboundMessage(msg, peer, local, Instant.now()));
        } catch (SipCodecException e) {
            rxParseErrors.incrementAndGet();
            log.debug("parse error from {} [{}] @ byte {}: {}",
                    peerAddr, e.category(), e.offset(), e.getMessage());
            try {
                l.onError(peer, e);
            } catch (Throwable t) {
                log.warn("listener.onError threw: {}", t.toString());
            }
        } catch (Throwable t) {
            log.warn("listener.onMessage threw: {}", t.toString());
            try {
                l.onError(peer, t);
            } catch (Throwable t2) {
                log.warn("listener.onError threw on top of onMessage failure: {}",
                        t2.toString());
            }
        }
    }

    private static ThreadFactory virtualFactory() {
        return Thread.ofVirtual().name("sip-udp-disp-", 0).factory();
    }
}

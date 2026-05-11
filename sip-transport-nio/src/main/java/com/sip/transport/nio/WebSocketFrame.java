package com.sip.transport.nio;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.SecureRandom;

/**
 * RFC 6455 §5.2 WebSocket frame codec — TEXT / BINARY / CLOSE / PING / PONG.
 *
 * <p>Tailored to RFC 7118 (SIP-over-WebSocket): SIP messages are transported
 * as a single TEXT frame each, and the SIP framing is taken from the frame
 * boundary rather than from {@code Content-Length}.</p>
 *
 * <p>RFC 6455 mandates that client-originated frames be masked with a 32-bit
 * key. The {@link #write(OutputStream, int, byte[], boolean) write} method
 * generates a fresh random mask per frame when {@code maskOutbound = true}.</p>
 */
public final class WebSocketFrame {

    public static final int OPCODE_CONTINUATION = 0x0;
    public static final int OPCODE_TEXT         = 0x1;
    public static final int OPCODE_BINARY       = 0x2;
    public static final int OPCODE_CLOSE        = 0x8;
    public static final int OPCODE_PING         = 0x9;
    public static final int OPCODE_PONG         = 0xA;

    private static final SecureRandom RNG = new SecureRandom();
    /** RFC 6455 §5.2 — frames bigger than this are likely abuse. */
    static final int MAX_PAYLOAD = 4 * 1024 * 1024;

    private WebSocketFrame() { }

    public record Frame(boolean fin, int opcode, byte[] payload) {
        public Frame {
            payload = payload.clone();
        }
        @Override
        public byte[] payload() {
            return payload.clone();
        }
    }

    public static Frame read(InputStream in) throws IOException {
        DataInputStream dis = new DataInputStream(in);
        int b1 = dis.read();
        if (b1 < 0) {
            throw new java.io.EOFException("connection closed mid-frame");
        }
        boolean fin = (b1 & 0x80) != 0;
        int opcode = b1 & 0x0F;
        int b2 = dis.readUnsignedByte();
        boolean masked = (b2 & 0x80) != 0;
        long length = b2 & 0x7F;
        if (length == 126) {
            length = dis.readUnsignedShort();
        } else if (length == 127) {
            length = dis.readLong();
            if (length < 0 || length > MAX_PAYLOAD) {
                throw new IOException("payload too large: " + length);
            }
        }
        if (length > MAX_PAYLOAD) {
            throw new IOException("payload too large: " + length);
        }
        byte[] mask = null;
        if (masked) {
            mask = new byte[4];
            dis.readFully(mask);
        }
        byte[] payload = new byte[(int) length];
        dis.readFully(payload);
        if (masked) {
            for (int i = 0; i < payload.length; i++) {
                payload[i] = (byte) (payload[i] ^ mask[i & 3]);
            }
        }
        return new Frame(fin, opcode, payload);
    }

    /**
     * Write a single frame. {@code maskOutbound} should be {@code true} for
     * client-originated frames, {@code false} for server-originated frames
     * (RFC 6455 §5.1).
     */
    public static void write(OutputStream out, int opcode, byte[] payload,
                              boolean maskOutbound) throws IOException {
        DataOutputStream dos = new DataOutputStream(out);
        dos.writeByte(0x80 | (opcode & 0x0F)); // FIN=1
        int len = payload.length;
        int maskBit = maskOutbound ? 0x80 : 0;
        if (len <= 125) {
            dos.writeByte(maskBit | len);
        } else if (len <= 0xFFFF) {
            dos.writeByte(maskBit | 126);
            dos.writeShort(len);
        } else {
            dos.writeByte(maskBit | 127);
            dos.writeLong(len);
        }
        if (maskOutbound) {
            byte[] mask = new byte[4];
            RNG.nextBytes(mask);
            dos.write(mask);
            byte[] masked = new byte[len];
            for (int i = 0; i < len; i++) {
                masked[i] = (byte) (payload[i] ^ mask[i & 3]);
            }
            dos.write(masked);
        } else {
            dos.write(payload);
        }
        dos.flush();
    }
}

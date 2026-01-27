package com.sip.integration;

import com.sip.client.SipClient;
import com.sip.config.SipProperties;
import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;
import com.sip.event.SipRequestEvent;
import com.sip.server.SipMessageProcessor;
import com.sip.server.SipServer;
import com.sip.util.SipResponseBuilder;
import org.junit.jupiter.api.*;
import org.springframework.context.support.GenericApplicationContext;

import java.net.InetSocketAddress;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SIP 端到端测试
 * 
 * 完整测试请求发送、服务器处理、响应返回的流程
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SipEndToEndTest {
    
    private static SipProperties properties;
    private static SipServer sipServer;
    private static GenericApplicationContext context;
    private static TestMessageProcessor processor;
    
    @BeforeAll
    static void setup() throws Exception {
        // 创建配置
        properties = new SipProperties();
        properties.getServer().setHost("127.0.0.1");
        properties.getServer().setUdpPort(15061);
        properties.getServer().setTcpPort(15061);
        properties.getTransport().setWsEnabled(false);
        
        // 创建 Spring 上下文
        context = new GenericApplicationContext();
        context.refresh();
        
        // 创建测试消息处理器 - 自动回复响应
        processor = new TestMessageProcessor();
        
        // 创建并启动服务器
        sipServer = new SipServer(properties, context, processor);
        processor.setSipServer(sipServer);
        
        sipServer.start().get(10, TimeUnit.SECONDS);
        
        System.out.println("============================================");
        System.out.println("  SIP 端到端测试");
        System.out.println("  服务器: 127.0.0.1:" + properties.getServer().getUdpPort());
        System.out.println("============================================");
    }
    
    @AfterAll
    static void teardown() {
        if (sipServer != null) {
            sipServer.stop();
        }
        if (context != null) {
            context.close();
        }
        
        System.out.println("============================================");
        System.out.println("  测试完成");
        System.out.println("  收到请求数: " + processor.getRequestCount());
        System.out.println("============================================");
    }
    
    @Test
    @Order(1)
    @DisplayName("OPTIONS 请求 - 应收到 200 OK")
    void testOptionsRequest() throws Exception {
        SipClient client = new SipClient(properties, context);
        try {
            client.start("127.0.0.1", 0).get(5, TimeUnit.SECONDS);
            
            CompletableFuture<SIPResponse> future = client.sendOptions(
                "sip:127.0.0.1:" + properties.getServer().getUdpPort()
            );
            
            SIPResponse response = future.get(5, TimeUnit.SECONDS);
            
            assertNotNull(response, "应收到响应");
            assertEquals(200, response.getStatusCode(), "状态码应为 200");
            assertEquals("OK", response.getReasonPhrase(), "原因短语应为 OK");
            assertNotNull(response.getHeader("Allow"), "应包含 Allow 头");
            
            System.out.println("✓ OPTIONS: 200 OK (Allow: " + response.getHeader("Allow") + ")");
        } finally {
            client.stop();
        }
    }
    
    @Test
    @Order(2)
    @DisplayName("REGISTER 请求 - 应收到 200 OK")
    void testRegisterRequest() throws Exception {
        SipClient client = new SipClient(properties, context);
        try {
            client.start("127.0.0.1", 0).get(5, TimeUnit.SECONDS);
            
            CompletableFuture<SIPResponse> future = client.sendRegister(
                "sip:127.0.0.1:" + properties.getServer().getUdpPort(),
                "sip:alice@example.com",
                3600
            );
            
            SIPResponse response = future.get(5, TimeUnit.SECONDS);
            
            assertNotNull(response, "应收到响应");
            assertEquals(200, response.getStatusCode(), "状态码应为 200");
            
            System.out.println("✓ REGISTER: 200 OK");
        } finally {
            client.stop();
        }
    }
    
    @Test
    @Order(3)
    @DisplayName("MESSAGE 请求 - 应收到 200 OK")
    void testMessageRequest() throws Exception {
        SipClient client = new SipClient(properties, context);
        try {
            client.start("127.0.0.1", 0).get(5, TimeUnit.SECONDS);
            
            String messageContent = "Hello, SIP World! 你好，SIP世界！";
            
            CompletableFuture<SIPResponse> future = client.sendMessage(
                "sip:bob@127.0.0.1:" + properties.getServer().getUdpPort(),
                "sip:alice@example.com",
                "text/plain; charset=utf-8",
                messageContent.getBytes()
            );
            
            SIPResponse response = future.get(5, TimeUnit.SECONDS);
            
            assertNotNull(response, "应收到响应");
            assertEquals(200, response.getStatusCode(), "状态码应为 200");
            
            System.out.println("✓ MESSAGE: 200 OK (内容: " + messageContent + ")");
        } finally {
            client.stop();
        }
    }
    
    @Test
    @Order(4)
    @DisplayName("INVITE 请求 - 应收到 200 OK")
    void testInviteRequest() throws Exception {
        SipClient client = new SipClient(properties, context);
        try {
            client.start("127.0.0.1", 0).get(5, TimeUnit.SECONDS);
            
            String sdp = """
                v=0
                o=- 0 0 IN IP4 127.0.0.1
                s=Test Call
                c=IN IP4 127.0.0.1
                t=0 0
                m=audio 5004 RTP/AVP 0 8
                a=rtpmap:0 PCMU/8000
                a=rtpmap:8 PCMA/8000
                """;
            
            CompletableFuture<SIPResponse> future = client.sendInvite(
                "sip:bob@127.0.0.1:" + properties.getServer().getUdpPort(),
                "sip:alice@example.com",
                sdp.getBytes()
            );
            
            SIPResponse response = future.get(5, TimeUnit.SECONDS);
            
            assertNotNull(response, "应收到响应");
            assertEquals(200, response.getStatusCode(), "状态码应为 200");
            
            // 发送 ACK
            String toTag = extractTag(response.getTo());
            String fromTag = extractTag(response.getFrom());
            client.sendAck(
                "sip:bob@127.0.0.1:" + properties.getServer().getUdpPort(),
                "sip:alice@example.com",
                response.getCallId(),
                toTag,
                fromTag,
                1
            );
            
            System.out.println("✓ INVITE: 200 OK, ACK 已发送");
        } finally {
            client.stop();
        }
    }
    
    @Test
    @Order(5)
    @DisplayName("并发请求测试")
    void testConcurrentRequests() throws Exception {
        int numRequests = 20;
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);
        CompletableFuture<?>[] futures = new CompletableFuture[numRequests];
        
        SipClient client = new SipClient(properties, context);
        client.start("127.0.0.1", 0).get(5, TimeUnit.SECONDS);
        
        try {
            long startTime = System.currentTimeMillis();
            
            for (int i = 0; i < numRequests; i++) {
                final int reqId = i;
                futures[i] = client.sendOptions("sip:127.0.0.1:" + properties.getServer().getUdpPort())
                    .thenAccept(response -> {
                        if (response.getStatusCode() == 200) {
                            successCount.incrementAndGet();
                        } else {
                            failCount.incrementAndGet();
                        }
                    })
                    .exceptionally(e -> {
                        failCount.incrementAndGet();
                        return null;
                    });
            }
            
            // 等待所有请求完成
            CompletableFuture.allOf(futures).get(30, TimeUnit.SECONDS);
            
            long duration = System.currentTimeMillis() - startTime;
            double throughput = numRequests * 1000.0 / duration;
            
            assertEquals(numRequests, successCount.get(), "所有请求应成功");
            assertEquals(0, failCount.get(), "不应有失败请求");
            
            System.out.println("✓ 并发测试: " + numRequests + " 请求, 成功: " + successCount.get() + 
                ", 耗时: " + duration + "ms, 吞吐量: " + String.format("%.1f", throughput) + " req/s");
        } finally {
            client.stop();
        }
    }
    
    @Test
    @Order(6)
    @DisplayName("SUBSCRIBE 请求 - 应收到 200 OK")
    void testSubscribeRequest() throws Exception {
        SipClient client = new SipClient(properties, context);
        try {
            client.start("127.0.0.1", 0).get(5, TimeUnit.SECONDS);
            
            CompletableFuture<SIPResponse> future = client.sendSubscribe(
                "sip:presentity@127.0.0.1:" + properties.getServer().getUdpPort(),
                "sip:watcher@example.com",
                "presence",
                3600
            );
            
            SIPResponse response = future.get(5, TimeUnit.SECONDS);
            
            assertNotNull(response, "应收到响应");
            assertEquals(200, response.getStatusCode(), "状态码应为 200");
            
            System.out.println("✓ SUBSCRIBE: 200 OK");
        } finally {
            client.stop();
        }
    }
    
    private String extractTag(String header) {
        if (header != null && header.contains("tag=")) {
            int start = header.indexOf("tag=") + 4;
            int end = header.indexOf(";", start);
            if (end < 0) end = header.indexOf(">", start);
            if (end < 0) end = header.length();
            return header.substring(start, end);
        }
        return "defaulttag";
    }
    
    /**
     * 测试用消息处理器 - 自动回复 200 OK
     */
    static class TestMessageProcessor implements SipMessageProcessor {
        
        private SipServer sipServer;
        private final AtomicInteger requestCount = new AtomicInteger(0);
        
        public void setSipServer(SipServer sipServer) {
            this.sipServer = sipServer;
        }
        
        public int getRequestCount() {
            return requestCount.get();
        }
        
        @Override
        public void processRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
            requestCount.incrementAndGet();
            
            SIPResponse response;
            
            switch (request.getMethod()) {
                case "OPTIONS":
                    response = SipResponseBuilder.from(request)
                        .ok()
                        .header("Allow", "INVITE, ACK, CANCEL, BYE, REGISTER, OPTIONS, MESSAGE, SUBSCRIBE, NOTIFY")
                        .header("Accept", "application/sdp, text/plain")
                        .header("Accept-Encoding", "identity")
                        .build();
                    break;
                    
                case "REGISTER":
                    response = SipResponseBuilder.from(request)
                        .ok()
                        .contact(request.getContact())
                        .header("Expires", request.getHeader("Expires") != null ? request.getHeader("Expires") : "3600")
                        .build();
                    break;
                    
                case "INVITE":
                    // 发送 100 Trying
                    sipServer.send(
                        SipResponseBuilder.from(request).trying().build(),
                        remoteAddress, transport
                    );
                    
                    // 发送 180 Ringing
                    sipServer.send(
                        SipResponseBuilder.from(request).ringing().build(),
                        remoteAddress, transport
                    );
                    
                    // 发送 200 OK
                    String sdp = """
                        v=0
                        o=- 0 0 IN IP4 127.0.0.1
                        s=SIP Call
                        c=IN IP4 127.0.0.1
                        t=0 0
                        m=audio 5006 RTP/AVP 0
                        a=rtpmap:0 PCMU/8000
                        """;
                    response = SipResponseBuilder.from(request)
                        .ok()
                        .contact("<sip:server@127.0.0.1:" + sipServer.getProperties().getServer().getUdpPort() + ">")
                        .sdp(sdp.getBytes())
                        .build();
                    break;
                    
                case "BYE":
                case "CANCEL":
                case "ACK":
                case "MESSAGE":
                case "SUBSCRIBE":
                case "NOTIFY":
                case "INFO":
                    response = SipResponseBuilder.from(request).ok().build();
                    break;
                    
                default:
                    response = SipResponseBuilder.from(request).notImplemented().build();
            }
            
            sipServer.send(response, remoteAddress, transport);
        }
        
        @Override
        public void processResponse(SIPResponse response, InetSocketAddress remoteAddress, String transport) {
            // 不处理响应
        }
    }
}

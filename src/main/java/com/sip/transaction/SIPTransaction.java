package com.sip.transaction;

import com.sip.core.SIPMessage;
import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;

import java.net.InetSocketAddress;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * SIP 事务
 */
public class SIPTransaction {
    private String transactionId;
    private SIPRequest request;
    private SIPResponse response;
    private InetSocketAddress remoteAddress;
    private String transport;
    private long createdAt;
    private long timeout;
    private CompletableFuture<SIPResponse> responseFuture;
    private TransactionState state;
    
    public enum TransactionState {
        TRYING,
        PROCEEDING,
        COMPLETED,
        TERMINATED
    }
    
    public SIPTransaction(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        this.transactionId = generateTransactionId(request);
        this.request = request;
        this.remoteAddress = remoteAddress;
        this.transport = transport;
        this.createdAt = System.currentTimeMillis();
        this.timeout = 32000; // 32秒超时
        this.state = TransactionState.TRYING;
        this.responseFuture = new CompletableFuture<>();
    }
    
    private String generateTransactionId(SIPRequest request) {
        String via = request.getVia();
        String cseq = request.getCSeq();
        String callId = request.getCallId();
        String from = request.getFrom();
        String to = request.getTo();
        
        // 生成事务ID：method + Call-ID + CSeq + Via
        return request.getMethod() + "-" + callId + "-" + cseq + "-" + via;
    }
    
    public String getTransactionId() {
        return transactionId;
    }
    
    public SIPRequest getRequest() {
        return request;
    }
    
    public SIPResponse getResponse() {
        return response;
    }
    
    public void setResponse(SIPResponse response) {
        this.response = response;
        if (response.isProvisional()) {
            this.state = TransactionState.PROCEEDING;
        } else {
            this.state = TransactionState.COMPLETED;
            if (responseFuture != null && !responseFuture.isDone()) {
                responseFuture.complete(response);
            }
        }
    }
    
    public InetSocketAddress getRemoteAddress() {
        return remoteAddress;
    }
    
    public String getTransport() {
        return transport;
    }
    
    public TransactionState getState() {
        return state;
    }
    
    public void setState(TransactionState state) {
        this.state = state;
    }
    
    public boolean isExpired() {
        return System.currentTimeMillis() - createdAt > timeout;
    }
    
    public CompletableFuture<SIPResponse> getResponseFuture() {
        return responseFuture;
    }
    
    public void terminate() {
        this.state = TransactionState.TERMINATED;
        if (responseFuture != null && !responseFuture.isDone()) {
            responseFuture.cancel(true);
        }
    }
}


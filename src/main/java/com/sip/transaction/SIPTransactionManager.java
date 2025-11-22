package com.sip.transaction;

import com.sip.core.SIPMessage;
import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * SIP 事务管理器
 */
public class SIPTransactionManager {
    private static final Logger logger = LoggerFactory.getLogger(SIPTransactionManager.class);
    
    private final Map<String, SIPTransaction> transactions = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
    
    public SIPTransactionManager() {
        // 启动清理任务，每30秒清理一次过期事务
        scheduler.scheduleAtFixedRate(this::cleanupExpiredTransactions, 30, 30, TimeUnit.SECONDS);
    }
    
    /**
     * 创建客户端事务
     */
    public SIPTransaction createClientTransaction(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        SIPTransaction transaction = new SIPTransaction(request, remoteAddress, transport);
        transactions.put(transaction.getTransactionId(), transaction);
        logger.debug("Created client transaction: {}", transaction.getTransactionId());
        return transaction;
    }
    
    /**
     * 查找事务
     */
    public SIPTransaction findTransaction(SIPMessage message) {
        if (message instanceof SIPRequest) {
            return findTransactionByRequest((SIPRequest) message);
        } else if (message instanceof SIPResponse) {
            return findTransactionByResponse((SIPResponse) message);
        }
        return null;
    }
    
    private SIPTransaction findTransactionByRequest(SIPRequest request) {
        String via = request.getVia();
        String cseq = request.getCSeq();
        String callId = request.getCallId();
        
        String transactionId = request.getMethod() + "-" + callId + "-" + cseq + "-" + via;
        return transactions.get(transactionId);
    }
    
    private SIPTransaction findTransactionByResponse(SIPResponse response) {
        String via = response.getVia();
        String cseq = response.getCSeq();
        String callId = response.getCallId();
        
        // 尝试匹配所有可能的事务
        for (SIPTransaction transaction : transactions.values()) {
            SIPRequest request = transaction.getRequest();
            if (request != null) {
                if (callId != null && callId.equals(request.getCallId()) &&
                    cseq != null && cseq.equals(request.getCSeq()) &&
                    via != null && via.contains(request.getVia())) {
                    return transaction;
                }
            }
        }
        
        return null;
    }
    
    /**
     * 移除事务
     */
    public void removeTransaction(String transactionId) {
        SIPTransaction transaction = transactions.remove(transactionId);
        if (transaction != null) {
            transaction.terminate();
            logger.debug("Removed transaction: {}", transactionId);
        }
    }
    
    /**
     * 移除事务
     */
    public void removeTransaction(SIPTransaction transaction) {
        if (transaction != null) {
            removeTransaction(transaction.getTransactionId());
        }
    }
    
    /**
     * 清理过期事务
     */
    private void cleanupExpiredTransactions() {
        transactions.entrySet().removeIf(entry -> {
            SIPTransaction transaction = entry.getValue();
            if (transaction.isExpired() || 
                transaction.getState() == SIPTransaction.TransactionState.TERMINATED) {
                transaction.terminate();
                logger.debug("Cleaned up expired transaction: {}", entry.getKey());
                return true;
            }
            return false;
        });
    }
    
    /**
     * 关闭事务管理器
     */
    public void shutdown() {
        scheduler.shutdown();
        transactions.clear();
        logger.info("SIP transaction manager shut down");
    }
}


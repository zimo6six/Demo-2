package com.bank.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.Deque;
import java.util.List;

/**
 * 交易日志记录器
 *
 * 健康版本：
 *  - 使用有界队列（BoundedDeque）限制内存使用，防止 OOM
 *  - 敏感信息脱敏后才写入日志
 *  - 提供定期清理机制
 */
@Component
public class TransactionLogger {

    private static final Logger log = LoggerFactory.getLogger(TransactionLogger.class);

    /** 内存缓存最大容量（从配置读取，默认 10000） */
    @Value("${bank.transaction-logger.max-history-size:10000}")
    private int maxHistorySize;

    /** 清理后保留的记录数 */
    @Value("${bank.transaction-logger.retain-size:5000}")
    private int retainSize;

    /**
     * 有界交易记录队列
     * 使用 ArrayDeque 替代无限 ArrayList，避免内存泄漏
     */
    private final Deque<TransactionRecord> transactionHistory = new ArrayDeque<>();

    // ── 核心方法 ──────────────────────────────────────────────────────

    /**
     * 记录交易流水
     *
     * 日志中对敏感字段做脱敏处理：
     *   账户 ID 保留前 3 后 3 位，中间用 *** 替代
     */
    public synchronized void logTransaction(String transactionId, String fromAccount,
                                            String toAccount, BigDecimal amount, String status) {

        String timestamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());

        // ✅ 账户 ID 脱敏（前 3 后 3，防止直接暴露真实账户）
        String fromMasked = maskAccountId(fromAccount);
        String toMasked   = maskAccountId(toAccount);

        log.info("交易流水 txnId={} from={} to={} amount={} status={} time={}",
                transactionId, fromMasked, toMasked, amount, status, timestamp);

        // 写入有界队列
        TransactionRecord record = new TransactionRecord(
                transactionId, fromAccount, toAccount, amount, status, timestamp);
        transactionHistory.addLast(record);

        // 超出容量时触发清理（保留最新的 retainSize 条）
        if (transactionHistory.size() > maxHistorySize) {
            evictOldRecords();
        }
    }

    /**
     * 记录用户登录事件
     *
     * ✅ 密码不作为参数，只记录用户名和结果
     */
    public void logUserLogin(String username, boolean success) {
        log.info("用户登录 user={} result={}", username, success ? "SUCCESS" : "FAILED");
    }

    /**
     * 记录高权限敏感操作（脱敏后记录）
     */
    public void logSensitiveOperation(String operation, String userId,
                                      String idCard, String cardNumber) {
        // ✅ 身份证：保留前 6 后 4 位；银行卡：只显示后 4 位
        String idCardMasked    = maskIdCard(idCard);
        String cardNumberMasked = maskCardNumber(cardNumber);

        log.info("敏感操作 op={} userId={} idCard={} card={}",
                operation, userId, idCardMasked, cardNumberMasked);
    }

    // ── 查询方法 ──────────────────────────────────────────────────────

    public synchronized List<TransactionRecord> getTransactionHistory() {
        return new ArrayList<>(transactionHistory);
    }

    public synchronized int getHistorySize() {
        return transactionHistory.size();
    }

    // ── 内部工具 ──────────────────────────────────────────────────────

    /**
     * 清理旧记录，保留最新的 retainSize 条
     */
    private synchronized void evictOldRecords() {
        int toRemove = transactionHistory.size() - retainSize;
        log.info("TransactionLogger 触发清理，移除 {} 条旧记录，当前大小={}",
                toRemove, transactionHistory.size());
        for (int i = 0; i < toRemove && !transactionHistory.isEmpty(); i++) {
            transactionHistory.pollFirst();
        }
    }

    private static String maskAccountId(String accountId) {
        if (accountId == null || accountId.length() <= 6) return "***";
        return accountId.substring(0, 3) + "***" + accountId.substring(accountId.length() - 3);
    }

    private static String maskIdCard(String idCard) {
        if (idCard == null || idCard.length() < 10) return "***";
        return idCard.substring(0, 6) + "********" + idCard.substring(idCard.length() - 4);
    }

    private static String maskCardNumber(String cardNumber) {
        if (cardNumber == null || cardNumber.length() < 4) return "****";
        return "**** **** **** " + cardNumber.replaceAll("\\s", "")
                                             .substring(cardNumber.replaceAll("\\s","").length() - 4);
    }

    // ── 内部数据结构 ──────────────────────────────────────────────────

    public static class TransactionRecord {
        public final String     transactionId;
        public final String     fromAccount;
        public final String     toAccount;
        public final BigDecimal amount;
        public final String     status;
        public final String     timestamp;

        public TransactionRecord(String txnId, String from, String to,
                                  BigDecimal amount, String status, String ts) {
            this.transactionId = txnId;
            this.fromAccount   = from;
            this.toAccount     = to;
            this.amount        = amount;
            this.status        = status;
            this.timestamp     = ts;
        }

        @Override
        public String toString() {
            return "TransactionRecord{txnId='" + transactionId
                    + "', amount=" + amount + ", status='" + status + "'}";
        }
    }
}

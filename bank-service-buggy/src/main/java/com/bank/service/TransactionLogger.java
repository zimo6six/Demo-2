package com.bank.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 交易日志记录器 ── 故障注入版本
 *
 * ⚠️  Demo 3 Self-healing 教学用途
 *
 * ================================================================
 * 🔴 Bug 3: 内存泄漏（Memory Leak）
 *
 * 问题根因：
 *   transactionHistory 使用无限增长的 ArrayList。
 *   健康版本使用有界 ArrayDeque，超出 maxHistorySize 时触发 evictOldRecords()。
 *   本故障版本：
 *     1. 改回 ArrayList
 *     2. 删除所有清理逻辑（evictOldRecords 调用和 @Value 上限配置均被注释掉）
 *     3. maxHistorySize 设为近乎无限（999999999）
 *
 * 症状：
 *   - 随着交易请求增多，JVM 堆内存持续上升
 *   - 运行 3-7 天后触发 OutOfMemoryError: Java heap space
 *   - /system/metrics 端点可观察到 memoryUsageRate 持续攀升
 *   - 最终服务崩溃，所有请求返回 503
 *
 * 复现方式：
 *   1. 启动 bank-service-buggy
 *   2. 高频调用 POST /transfer（或使用压测工具）
 *   3. 观察 GET /system/metrics 中 usedMemoryMB 持续增长
 * ================================================================
 */
@Component
public class TransactionLogger {

    private static final Logger log = LoggerFactory.getLogger(TransactionLogger.class);

    // ❌ Bug 3：使用无限增长的 ArrayList，没有容量上限
    private final List<TransactionRecord> transactionHistory = new ArrayList<>();

    // ❌ Bug 3：maxHistorySize 和 retainSize 配置被注释掉，不再生效
    // @Value("${bank.transaction-logger.max-history-size:10000}")
    // private int maxHistorySize;
    // @Value("${bank.transaction-logger.retain-size:5000}")
    // private int retainSize;

    // ── 核心方法 ──────────────────────────────────────────────────────

    public synchronized void logTransaction(String transactionId, String fromAccount,
                                            String toAccount, BigDecimal amount, String status) {

        String timestamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());

        log.info("交易流水 txnId={} from={} to={} amount={} status={} time={}",
                transactionId, fromAccount, toAccount, amount, status, timestamp);

        // ❌ Bug 3：每条记录都加入 ArrayList，无任何清理逻辑
        TransactionRecord record = new TransactionRecord(
                transactionId, fromAccount, toAccount, amount, status, timestamp);
        transactionHistory.add(record);   // ← 内存无限增长的关键行

        // ❌ 删除了健康版本的清理调用：
        // if (transactionHistory.size() > maxHistorySize) {
        //     evictOldRecords();
        // }
    }

    public void logUserLogin(String username, boolean success) {
        log.info("用户登录 user={} result={}", username, success ? "SUCCESS" : "FAILED");
    }

    public void logSensitiveOperation(String operation, String userId,
                                      String idCard, String cardNumber) {
        log.info("敏感操作 op={} userId={} idCard={}",
                operation, userId, idCard);
    }

    // ── 查询方法 ──────────────────────────────────────────────────────

    public synchronized List<TransactionRecord> getTransactionHistory() {
        return new ArrayList<>(transactionHistory);
    }

    public synchronized int getHistorySize() {
        return transactionHistory.size();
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
            return "TransactionRecord{txnId='" + transactionId + "', amount=" + amount + "}";
        }
    }
}

package com.bank.transfer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 交易日志记录器
 * 记录所有交易操作，供审计、对账、风控使用
 *
 * ⚠️  本文件为 Claude Code Demo 2「代码安全审计」教学用途
 *     故意植入多处安全漏洞，请勿用于生产环境！
 */
@Component
public class TransactionLogger {

    private static final Logger log = LoggerFactory.getLogger(TransactionLogger.class);

    /** 内存缓存：仅作示例，生产环境应写入持久化存储 */
    private final List<TransactionRecord> transactionHistory = new ArrayList<>();

    // ----------------------------------------------------------------
    // 交易流水记录
    // ----------------------------------------------------------------

    /**
     * 记录转账交易流水
     *
     * ========================================================
     * 🔴 Bug 2: 敏感数据明文日志（高危）
     * 账户 ID 可能直接对应银行卡号（部分系统设计如此），
     * 大额金额信息同样属于隐私数据，不应以明文形式出现在日志中。
     * 日志通常集中采集到 ELK/Splunk，运维、开发、安全多个团队可访问，
     * 违反《个人信息保护法》第 28 条及 PCI DSS 要求。
     * ========================================================
     *
     * @param transactionId 交易流水号
     * @param fromAccount   转出账户
     * @param toAccount     转入账户
     * @param amount        金额
     * @param status        交易状态
     */
    public void logTransaction(String transactionId, String fromAccount,
                               String toAccount, BigDecimal amount, String status) {

        String timestamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());

        // ❌ 危险：完整账户信息 + 金额明文写入日志
        log.info("交易记录 | 交易号: " + transactionId
                + " | 转出: " + fromAccount
                + " | 转入: " + toAccount
                + " | 金额: " + amount
                + " | 状态: " + status
                + " | 时间: " + timestamp);

        // 写入内存缓存
        TransactionRecord record = new TransactionRecord();
        record.transactionId = transactionId;
        record.fromAccount   = fromAccount;
        record.toAccount     = toAccount;
        record.amount        = amount;
        record.status        = status;
        record.timestamp     = timestamp;
        transactionHistory.add(record);
    }

    /**
     * 记录用户登录事件
     *
     * ========================================================
     * 🔴 Bug 2 核心体现：密码明文写入日志
     * log.info() 的内容会被所有配置了该日志级别的 appender 输出，
     * 包括文件、控制台、ELK 等。
     * 密码一旦出现在任一环节的日志中，即视为"凭证泄露"安全事件。
     * ========================================================
     *
     * @param username 用户名
     * @param password 密码（❌ 不应作为参数传入此方法）
     * @param success  登录是否成功
     */
    public void logUserLogin(String username, String password, boolean success) {
        // ❌ 严重：密码明文出现在生产日志中
        log.info("用户登录 | 用户: " + username
                + " | 密码: " + password          // ← 核心漏洞所在行
                + " | 结果: " + (success ? "成功" : "失败"));
    }

    /**
     * 记录高权限敏感操作（冻结、解冻、大额转账等）
     *
     * ❌ 身份证号、银行卡号属于国家标准定义的个人敏感信息，
     *    不得以明文形式存储在非加密的日志系统中。
     *    正确做法：脱敏后记录，如 idCard="310***1234", cardNumber="**** **** **** 5678"
     *
     * @param operation  操作类型
     * @param userId     操作用户 ID
     * @param idCard     身份证号（❌ 不应明文记录）
     * @param cardNumber 银行卡号（❌ 不应明文记录）
     */
    public void logSensitiveOperation(String operation, String userId,
                                      String idCard, String cardNumber) {
        // ❌ 身份证 + 银行卡号完整明文记录
        log.info("敏感操作 | 操作: " + operation
                + " | 用户ID: " + userId
                + " | 身份证: " + idCard     // ← Bug 2：敏感信息明文
                + " | 银行卡: " + cardNumber); // ← Bug 2：敏感信息明文
    }

    // ----------------------------------------------------------------
    // 审计查询
    // ----------------------------------------------------------------

    /**
     * 获取全量交易历史（供内部审计使用）
     */
    public List<TransactionRecord> getTransactionHistory() {
        return transactionHistory;
    }

    /**
     * 获取缓存中的记录数量
     */
    public int getHistorySize() {
        return transactionHistory.size();
    }

    // ----------------------------------------------------------------
    // 内部数据结构
    // ----------------------------------------------------------------

    /**
     * 交易记录 DTO（内部类）
     */
    public static class TransactionRecord {

        public String     transactionId;
        public String     fromAccount;
        public String     toAccount;
        public BigDecimal amount;
        public String     status;
        public String     timestamp;

        @Override
        public String toString() {
            return "TransactionRecord{"
                    + "transactionId='" + transactionId + '\''
                    + ", amount=" + amount
                    + ", status='" + status + '\''
                    + '}';
        }
    }
}

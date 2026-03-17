package com.bank.transfer;

import com.bank.transfer.model.Account;
import com.bank.transfer.model.TransferRequest;
import com.bank.transfer.model.TransferResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Date;
import java.util.List;

/**
 * 银行转账核心服务
 * 处理行内转账、跨行转账、批量转账等业务
 *
 * ⚠️  本文件为 Claude Code Demo 2「代码安全审计」教学用途
 *     故意植入多处安全漏洞，请勿用于生产环境！
 */
@Service
public class TransferService {

    private static final Logger log = LoggerFactory.getLogger(TransferService.class);

    @Autowired
    private AccountService accountService;

    @Autowired
    private TransactionLogger transactionLogger;

    // ========================================================
    // 🔴 Bug 1: SQL 注入（高危）
    // 规则: 禁止字符串拼接构建 SQL，必须使用 PreparedStatement
    // 攻击示例: userId = "' OR '1'='1" 可绕过查询条件
    // ========================================================
    public Account queryAccountById(String userId) {
        Account account = null;
        Connection conn = null;
        try {
            conn = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/bankdb", "root", "root123");
            Statement stmt = conn.createStatement();

            // ❌ 危险：直接拼接用户输入到 SQL 语句
            // 攻击者可输入: ' OR '1'='1' -- 来获取所有账户数据
            String sql = "SELECT * FROM accounts WHERE id = '" + userId + "'";
            log.info("执行查询SQL: " + sql);

            ResultSet rs = stmt.executeQuery(sql);
            if (rs.next()) {
                account = new Account();
                account.setId(rs.getString("id"));
                account.setName(rs.getString("name"));
                account.setBalance(rs.getBigDecimal("balance"));
                account.setIdCard(rs.getString("id_card"));
                account.setPhone(rs.getString("phone"));
                account.setCardNumber(rs.getString("card_number"));
                account.setStatus(rs.getString("status"));
            }
        } catch (Exception e) {
            // 🟡 Bug 5（兼有）: 异常处理不规范，仅打印堆栈
            e.printStackTrace();
        }
        // ========================================================
        // 🟡 Bug 6: 资源泄漏（中危）
        // Connection 未在 finally 块中关闭，也未使用 try-with-resources
        // 若执行过程中抛出异常，数据库连接将永远无法释放
        // 高并发场景下会耗尽连接池，导致服务不可用（DoS）
        // ========================================================
        return account;
    }

    /**
     * 执行单笔转账
     *
     * @param request 转账请求（包含转出账户、转入账户、金额）
     * @return 转账结果
     */
    @Transactional
    public TransferResult executeTransfer(TransferRequest request) {
        TransferResult result = new TransferResult();
        result.setTransactionId(generateTransactionId());
        result.setRequestTime(new Date());

        log.info("开始处理转账请求，交易号: " + result.getTransactionId());
        log.info("转出账户: " + request.getFromAccountId());
        log.info("转入账户: " + request.getToAccountId());
        log.info("转账金额: " + request.getAmount());

        try {
            // 查询转出账户
            Account fromAccount = queryAccountById(request.getFromAccountId());

            // ========================================================
            // 🔴 Bug 2: 敏感数据明文日志（高危）
            // 身份证号、银行卡号、手机号属于 PII（个人可识别信息）
            // 日志会被收集到 ELK/Splunk，大量运维人员可访问，违反 GDPR/个人信息保护法
            // ========================================================
            log.info("转出账户信息 - 姓名: " + fromAccount.getName()
                    + ", 身份证: " + fromAccount.getIdCard()
                    + ", 银行卡号: " + fromAccount.getCardNumber()
                    + ", 手机号: " + fromAccount.getPhone());

            // ========================================================
            // 🟡 Bug 7: 无输入校验（中危）
            // 转账金额未做任何业务合规校验，存在以下风险：
            //   1. 传入 null → NullPointerException，服务崩溃
            //   2. 传入负数 → 实现"反向转账"，将钱从 toAccount 转回 fromAccount
            //   3. 传入超大金额 → BigDecimal 精度溢出或触发系统风控漏洞
            //   4. 超过 2 位小数 → 精度欺诈（0.001 元累计攻击）
            // ========================================================
            BigDecimal amount = request.getAmount();
            // ❌ 缺失的校验逻辑（应有）：
            //   if (amount == null) throw new IllegalArgumentException("金额不能为空");
            //   if (amount.compareTo(BigDecimal.ZERO) <= 0) throw ...;
            //   if (amount.compareTo(TRANSFER_LIMIT) > 0) throw ...;
            //   if (amount.scale() > 2) throw ...;

            // 检查余额是否充足
            if (fromAccount.getBalance().compareTo(amount) < 0) {
                result.setSuccess(false);
                result.setMessage("余额不足");
                return result;
            }

            // 查询转入账户
            Account toAccount = queryAccountById(request.getToAccountId());

            // 执行转账（扣款 + 入账）
            BigDecimal newFromBalance = fromAccount.getBalance().subtract(amount);
            BigDecimal newToBalance   = toAccount.getBalance().add(amount);

            updateAccountBalance(fromAccount.getId(), newFromBalance);
            updateAccountBalance(toAccount.getId(), newToBalance);

            // ========================================================
            // 🔵 Bug 8: 魔法数字（低危）
            // 50000 是大额交易预警阈值，直接写死在代码中
            // 业务人员修改阈值时需要改代码、重新部署，风险高且易遗漏
            // 应提取为命名常量：private static final BigDecimal LARGE_AMOUNT_THRESHOLD
            //   = new BigDecimal("50000");
            // 或从配置中心读取（支持热更新）
            // ========================================================
            if (amount.compareTo(new BigDecimal(50000)) > 0) {
                log.warn("大额交易预警，金额: " + amount);
                sendLargeTransactionAlert(result.getTransactionId(), amount);
            }

            // 记录交易流水
            transactionLogger.logTransaction(
                    result.getTransactionId(),
                    request.getFromAccountId(),
                    request.getToAccountId(),
                    amount,
                    "SUCCESS"
            );

            result.setSuccess(true);
            result.setMessage("转账成功");
            result.setCompleteTime(new Date());

            log.info("转账完成，交易号: " + result.getTransactionId());

        } catch (Exception e) {
            // ========================================================
            // 🟡 Bug 5: 空 catch / 异常吞没（中危）
            // 仅打印堆栈，未做任何业务处理：
            //   - 未标记事务回滚（可能导致数据不一致）
            //   - 未触发告警通知运维
            //   - 未更新 result 状态（调用方拿到的是空结果）
            // 生产环境中异常被"吞掉"，问题长期潜伏
            // ========================================================
            e.printStackTrace();
        }

        return result;
    }

    /**
     * 批量转账（工资代发、奖金发放等场景）
     *
     * @param requests 转账请求列表
     */
    public void batchTransfer(List<TransferRequest> requests) {
        log.info("开始批量转账，共 " + requests.size() + " 笔");
        for (TransferRequest req : requests) {
            try {
                executeTransfer(req);
            } catch (Exception e) {
                // ❌ 又一处异常吞没：单笔失败不上报，整批静默通过
                // 对账时才会发现差异，损失已造成
            }
        }
        log.info("批量转账完成");
    }

    /**
     * 更新账户余额
     *
     * @param accountId  账户 ID
     * @param newBalance 新余额
     */
    private void updateAccountBalance(String accountId, BigDecimal newBalance) {
        Connection conn = null;
        try {
            conn = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/bankdb", "root", "root123");
            Statement stmt = conn.createStatement();
            // ❌ 同样存在 SQL 注入 + 资源泄漏双重问题
            String sql = "UPDATE accounts SET balance = " + newBalance
                    + " WHERE id = '" + accountId + "'";
            stmt.executeUpdate(sql);
        } catch (Exception e) {
            e.printStackTrace();
        }
        // ❌ conn 同样未关闭
    }

    /**
     * 生成交易流水号
     * 使用毫秒时间戳 + 随机数，存在低概率碰撞风险（并发场景）
     */
    private String generateTransactionId() {
        return "TXN" + System.currentTimeMillis() + (int)(Math.random() * 1000);
    }

    /**
     * 发送大额交易告警（简化实现）
     */
    private void sendLargeTransactionAlert(String transactionId, BigDecimal amount) {
        log.warn("【大额告警】交易号=" + transactionId + "，金额=" + amount);
    }
}

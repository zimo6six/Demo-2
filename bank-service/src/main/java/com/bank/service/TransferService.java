package com.bank.service;

import com.bank.service.model.Account;
import com.bank.service.model.TransferRequest;
import com.bank.service.model.TransferResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

/**
 * 银行转账核心服务
 *
 * 健康版本（用于 Demo 3 Step ①「认识项目」）：
 *  - 使用 JdbcTemplate（通过 AccountService 间接调用），无直接 SQL 拼接
 *  - 转账金额完整校验（null / 负数 / 上限 / 精度）
 *  - null 安全：账户查询结果使用 Optional，缺失时提前返回错误
 *  - 规范异常处理：捕获后标记回滚、记录 error 日志、设置失败状态
 *  - 资源由 Spring 连接池管理，无手动 Connection 操作
 *  - 魔法数字提取为配置属性
 */
@Service
public class TransferService {

    private static final Logger log = LoggerFactory.getLogger(TransferService.class);

    /** 大额预警阈值（从配置读取） */
    @Value("${bank.transfer.large-amount-threshold:50000}")
    private BigDecimal largeAmountThreshold;

    /** 单笔转账上限（从配置读取） */
    @Value("${bank.transfer.max-amount:500000}")
    private BigDecimal maxTransferAmount;

    @Autowired
    private AccountService accountService;

    @Autowired
    private TransactionLogger transactionLogger;

    // ── 核心转账方法 ─────────────────────────────────────────────────

    /**
     * 执行单笔转账
     *
     * @param request 转账请求
     * @return 转账结果
     */
    @Transactional(rollbackFor = Exception.class)
    public TransferResult executeTransfer(TransferRequest request) {

        // 生成交易流水号并注入 MDC，便于全链路追踪
        String txnId = generateTransactionId();
        MDC.put("txnId", txnId);

        TransferResult result = new TransferResult();
        result.setTransactionId(txnId);
        result.setRequestTime(new Date());

        log.info("开始处理转账请求 {}", request);

        try {
            // ── Step 1: 入参校验 ──────────────────────────────────────
            String validationError = validateRequest(request);
            if (validationError != null) {
                return fail(result, validationError);
            }

            BigDecimal amount = request.getAmount();

            // ── Step 2: 查询转出账户（null 安全）────────────────────
            Optional<Account> fromOpt = accountService.findById(request.getFromAccountId());
            if (fromOpt.isEmpty()) {
                return fail(result, "转出账户不存在或已被冻结: " + request.getFromAccountId());
            }
            Account fromAccount = fromOpt.get();

            // ── Step 3: 余额检查 ─────────────────────────────────────
            if (fromAccount.getBalance().compareTo(amount) < 0) {
                return fail(result, "余额不足，当前余额: " + fromAccount.getBalance());
            }

            // ── Step 4: 查询转入账户 ─────────────────────────────────
            Optional<Account> toOpt = accountService.findById(request.getToAccountId());
            if (toOpt.isEmpty()) {
                return fail(result, "转入账户不存在或已被冻结: " + request.getToAccountId());
            }
            Account toAccount = toOpt.get();

            // ── Step 5: 执行余额变更 ─────────────────────────────────
            BigDecimal newFromBalance = fromAccount.getBalance().subtract(amount);
            BigDecimal newToBalance   = toAccount.getBalance().add(amount);
            accountService.updateBalance(fromAccount.getId(), newFromBalance);
            accountService.updateBalance(toAccount.getId(), newToBalance);

            // ── Step 6: 大额预警 ─────────────────────────────────────
            if (amount.compareTo(largeAmountThreshold) > 0) {
                log.warn("大额交易预警 txnId={} amount={}", txnId, amount);
                sendLargeAmountAlert(txnId, amount);
            }

            // ── Step 7: 记录流水 ─────────────────────────────────────
            transactionLogger.logTransaction(txnId,
                    request.getFromAccountId(), request.getToAccountId(), amount, "SUCCESS");

            result.setSuccess(true);
            result.setMessage("转账成功");
            result.setCompleteTime(new Date());
            log.info("转账完成 txnId={} amount={}", txnId, amount);

        } catch (Exception e) {
            // ✅ 规范异常处理：记录 error 日志，设置失败状态，事务由 @Transactional 回滚
            log.error("转账失败 txnId={} request={}", txnId, request, e);
            result.setSuccess(false);
            result.setMessage("系统内部错误，请联系客服");
            // 重新抛出，触发 @Transactional 回滚
            throw new RuntimeException("转账执行失败 txnId=" + txnId, e);
        } finally {
            MDC.remove("txnId");
        }

        return result;
    }

    /**
     * 批量转账（工资代发、奖金发放）
     *
     * @param requests 转账请求列表
     */
    public void batchTransfer(java.util.List<TransferRequest> requests) {
        log.info("批量转账开始，共 {} 笔", requests.size());
        int success = 0, fail = 0;
        for (TransferRequest req : requests) {
            try {
                TransferResult r = executeTransfer(req);
                if (r.isSuccess()) success++; else fail++;
            } catch (Exception e) {
                fail++;
                log.error("批量转账单笔失败 from={} to={} amount={}",
                        req.getFromAccountId(), req.getToAccountId(), req.getAmount(), e);
            }
        }
        log.info("批量转账完成 成功={} 失败={}", success, fail);
    }

    /**
     * 查询账户信息
     *
     * @param accountId 账户 ID
     * @return Optional 包装的账户
     */
    public Optional<Account> queryAccount(String accountId) {
        return accountService.findById(accountId);
    }

    // ── 内部工具方法 ─────────────────────────────────────────────────

    /**
     * 入参校验
     *
     * @return null 表示校验通过；非 null 表示错误信息
     */
    private String validateRequest(TransferRequest request) {
        if (request == null) return "请求不能为空";
        if (request.getFromAccountId() == null || request.getFromAccountId().isBlank())
            return "转出账户 ID 不能为空";
        if (request.getToAccountId() == null || request.getToAccountId().isBlank())
            return "转入账户 ID 不能为空";
        if (request.getFromAccountId().equals(request.getToAccountId()))
            return "转出账户与转入账户不能相同";

        BigDecimal amount = request.getAmount();
        if (amount == null)                              return "转账金额不能为空";
        if (amount.compareTo(BigDecimal.ZERO) <= 0)     return "转账金额必须大于零";
        if (amount.compareTo(maxTransferAmount) > 0)    return "超过单笔转账上限 " + maxTransferAmount;
        if (amount.scale() > 2)                         return "金额精度不能超过 2 位小数";

        return null;
    }

    private TransferResult fail(TransferResult result, String message) {
        log.warn("转账拒绝 txnId={} reason={}", result.getTransactionId(), message);
        result.setSuccess(false);
        result.setMessage(message);
        return result;
    }

    /** 生成全局唯一交易流水号（UUID 前缀 + 毫秒时间戳） */
    private String generateTransactionId() {
        return "TXN-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase()
                + "-" + System.currentTimeMillis();
    }

    private void sendLargeAmountAlert(String txnId, BigDecimal amount) {
        // 简化实现：实际接入告警系统（钉钉/企微/短信）
        log.warn("【大额告警】txnId={} amount={}", txnId, amount);
    }
}

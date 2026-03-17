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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 银行转账核心服务 ── 故障注入版本
 *
 * ⚠️  Demo 3 Self-healing 教学用途，包含 Bug 2（空指针异常）
 *     请勿用于生产环境！
 *
 * Bug 1：连接池瓶颈（见 application.yml：maximum-pool-size=1）
 * Bug 2：空指针异常（本文件，见 executeTransfer 方法第 47 行附近）
 * Bug 3：内存泄漏（见 TransactionLogger.java：ArrayList 无限增长）
 */
@Service
public class TransferService {

    private static final Logger log = LoggerFactory.getLogger(TransferService.class);

    @Value("${bank.transfer.large-amount-threshold:50000}")
    private BigDecimal largeAmountThreshold;

    @Value("${bank.transfer.max-amount:500000}")
    private BigDecimal maxTransferAmount;

    @Autowired
    private AccountService accountService;

    @Autowired
    private TransactionLogger transactionLogger;

    // ── 核心转账方法 ─────────────────────────────────────────────────

    @Transactional(rollbackFor = Exception.class)
    public TransferResult executeTransfer(TransferRequest request) {

        String txnId = generateTransactionId();
        MDC.put("txnId", txnId);

        TransferResult result = new TransferResult();
        result.setTransactionId(txnId);
        result.setRequestTime(new Date());

        log.info("开始处理转账请求 {}", request);

        try {
            String validationError = validateRequest(request);
            if (validationError != null) {
                return fail(result, validationError);
            }

            BigDecimal amount = request.getAmount();

            // ================================================================
            // 🔴 Bug 2: 空指针异常（NullPointerException）
            //
            // 问题根因：
            //   findById() 返回 Optional，正常版本调用 fromOpt.isEmpty() 判断。
            //   此处直接调用 .get() 且未检查 Optional 是否为空。
            //   当账户 ID 不存在时（如查询 "ACC999"），Optional.empty().get()
            //   抛出 NoSuchElementException，导致 HTTP 500。
            //
            // 错误触发条件：传入不存在的账户 ID
            // 症状：GET /account/query/ACC999 → 500 Internal Server Error
            // 日志：java.util.NoSuchElementException: No value present
            // ================================================================
            Optional<Account> fromOpt = accountService.findById(request.getFromAccountId());
            Account fromAccount = fromOpt.get();   // ❌ 未检查 Optional.isEmpty()，直接 .get()

            if (fromAccount.getBalance().compareTo(amount) < 0) {
                return fail(result, "余额不足");
            }

            // 同样的问题：toAccount 也未做 null 检查
            Optional<Account> toOpt = accountService.findById(request.getToAccountId());
            Account toAccount = toOpt.get();       // ❌ 同样未检查

            BigDecimal newFromBalance = fromAccount.getBalance().subtract(amount);
            BigDecimal newToBalance   = toAccount.getBalance().add(amount);
            accountService.updateBalance(fromAccount.getId(), newFromBalance);
            accountService.updateBalance(toAccount.getId(), newToBalance);

            if (amount.compareTo(largeAmountThreshold) > 0) {
                log.warn("大额交易预警 txnId={} amount={}", txnId, amount);
            }

            transactionLogger.logTransaction(txnId,
                    request.getFromAccountId(), request.getToAccountId(), amount, "SUCCESS");

            result.setSuccess(true);
            result.setMessage("转账成功");
            result.setCompleteTime(new Date());
            log.info("转账完成 txnId={}", txnId);

        } catch (Exception e) {
            log.error("转账失败 txnId={}", txnId, e);
            result.setSuccess(false);
            result.setMessage("系统内部错误");
            throw new RuntimeException("转账执行失败 txnId=" + txnId, e);
        } finally {
            MDC.remove("txnId");
        }

        return result;
    }

    public void batchTransfer(List<TransferRequest> requests) {
        log.info("批量转账开始，共 {} 笔", requests.size());
        for (TransferRequest req : requests) {
            try {
                executeTransfer(req);
            } catch (Exception e) {
                log.error("批量转账单笔失败", e);
            }
        }
        log.info("批量转账完成");
    }

    public Optional<Account> queryAccount(String accountId) {
        return accountService.findById(accountId);
    }

    // ── 内部工具 ─────────────────────────────────────────────────────

    private String validateRequest(TransferRequest request) {
        if (request == null) return "请求不能为空";
        if (request.getFromAccountId() == null) return "转出账户不能为空";
        if (request.getToAccountId()   == null) return "转入账户不能为空";
        BigDecimal amount = request.getAmount();
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) return "金额必须大于零";
        return null;
    }

    private TransferResult fail(TransferResult result, String message) {
        result.setSuccess(false);
        result.setMessage(message);
        return result;
    }

    private String generateTransactionId() {
        return "TXN-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase()
                + "-" + System.currentTimeMillis();
    }
}

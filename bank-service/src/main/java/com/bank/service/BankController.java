package com.bank.service;

import com.bank.service.model.Account;
import com.bank.service.model.TransferRequest;
import com.bank.service.model.TransferResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 转账与账户 REST API 控制器
 *
 * 主要端点：
 *   GET  /transfer/health          健康检查
 *   GET  /account/query/{id}       查询账户
 *   POST /transfer                 单笔转账
 *   POST /transfer/batch           批量转账
 *   GET  /admin/users              查询所有用户（需 ADMIN 角色）
 */
@RestController
public class BankController {

    private static final Logger log = LoggerFactory.getLogger(BankController.class);

    @Autowired
    private TransferService transferService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private TransactionLogger transactionLogger;

    // ── 健康检查 ─────────────────────────────────────────────────────

    /**
     * 系统健康检查（供 /self-heal 命令调用）
     * GET /transfer/health
     */
    @GetMapping("/transfer/health")
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> resp = new HashMap<>();
        resp.put("status", "UP");
        resp.put("service", "bank-service");
        resp.put("timestamp", System.currentTimeMillis());
        resp.put("transactionHistorySize", transactionLogger.getHistorySize());
        return ResponseEntity.ok(resp);
    }

    // ── 账户接口 ─────────────────────────────────────────────────────

    /**
     * 查询账户信息
     * GET /account/query/{id}
     */
    @GetMapping("/account/query/{id}")
    public ResponseEntity<?> getAccount(@PathVariable String id) {
        log.info("查询账户 id={}", id);
        Optional<Account> account = transferService.queryAccount(id);
        if (account.isEmpty()) {
            Map<String, String> err = Map.of("error", "账户不存在: " + id);
            return ResponseEntity.status(404).body(err);
        }
        return ResponseEntity.ok(account.get());
    }

    // ── 转账接口 ─────────────────────────────────────────────────────

    /**
     * 单笔转账
     * POST /transfer
     */
    @PostMapping("/transfer")
    public ResponseEntity<TransferResult> transfer(@RequestBody TransferRequest request) {
        log.info("收到转账请求 {}", request);
        TransferResult result = transferService.executeTransfer(request);
        int status = result.isSuccess() ? 200 : 400;
        return ResponseEntity.status(status).body(result);
    }

    /**
     * 批量转账
     * POST /transfer/batch
     */
    @PostMapping("/transfer/batch")
    public ResponseEntity<Map<String, Object>> batchTransfer(
            @RequestBody List<TransferRequest> requests) {
        transferService.batchTransfer(requests);
        return ResponseEntity.accepted().body(Map.of(
                "status", "processing",
                "count",  requests.size()
        ));
    }

    // ── 管理员接口 ───────────────────────────────────────────────────

    /**
     * 查询所有账户（管理员）
     * GET /admin/users
     *
     * ⚠️ Demo 3 注意：此接口在 BugInjected 版本中缺少权限校验
     *    正常版本应添加 @PreAuthorize("hasRole('ADMIN')")
     */
    @GetMapping("/admin/users")
    public ResponseEntity<List<Account>> getAllUsers() {
        return ResponseEntity.ok(accountService.findAll());
    }

    // ── 系统指标接口（供 /self-heal 读取内存使用率）───────────────────

    /**
     * 获取 JVM 内存使用情况
     * GET /system/metrics
     */
    @GetMapping("/system/metrics")
    public ResponseEntity<Map<String, Object>> metrics() {
        Runtime rt = Runtime.getRuntime();
        long totalMemory = rt.totalMemory();
        long freeMemory  = rt.freeMemory();
        long usedMemory  = totalMemory - freeMemory;
        double usageRate = (double) usedMemory / totalMemory * 100;

        Map<String, Object> metrics = new HashMap<>();
        metrics.put("totalMemoryMB",  totalMemory / 1024 / 1024);
        metrics.put("usedMemoryMB",   usedMemory  / 1024 / 1024);
        metrics.put("freeMemoryMB",   freeMemory  / 1024 / 1024);
        metrics.put("memoryUsageRate", String.format("%.1f%%", usageRate));
        metrics.put("transactionHistorySize", transactionLogger.getHistorySize());
        metrics.put("timestamp", System.currentTimeMillis());

        return ResponseEntity.ok(metrics);
    }
}

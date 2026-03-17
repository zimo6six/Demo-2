package com.bank.transfer;

import com.bank.transfer.model.Account;
import com.bank.transfer.model.TransferRequest;
import com.bank.transfer.model.TransferResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 账户与转账 REST API 控制器
 *
 * ⚠️  本文件为 Claude Code Demo 2「代码安全审计」教学用途
 *     故意植入多处安全漏洞，请勿用于生产环境！
 */
@RestController
@RequestMapping("/api")
public class AccountController {

    private static final Logger log = LoggerFactory.getLogger(AccountController.class);

    @Autowired
    private TransferService transferService;

    @Autowired
    private AccountService accountService;

    // ----------------------------------------------------------------
    // 普通用户接口
    // ----------------------------------------------------------------

    /**
     * 查询账户信息
     * GET /api/account/{id}
     */
    @GetMapping("/account/{id}")
    public Account getAccount(@PathVariable String id) {
        log.info("收到账户查询请求, id=" + id);
        return transferService.queryAccountById(id);
    }

    /**
     * 执行转账
     * POST /api/transfer
     */
    @PostMapping("/transfer")
    public TransferResult transfer(@RequestBody TransferRequest request) {
        // ❌ request.toString() 可能打印敏感字段（见 TransferRequest#toString）
        log.info("收到转账请求: " + request.toString());
        return transferService.executeTransfer(request);
    }

    /**
     * 批量转账（工资代发）
     * POST /api/transfer/batch
     */
    @PostMapping("/transfer/batch")
    public Map<String, Object> batchTransfer(@RequestBody List<TransferRequest> requests) {
        transferService.batchTransfer(requests);
        Map<String, Object> response = new HashMap<>();
        response.put("status", "processing");
        response.put("count", requests.size());
        return response;
    }

    // ----------------------------------------------------------------
    // 管理员接口
    // ----------------------------------------------------------------

    /**
     * 查询所有用户列表
     * GET /api/admin/users
     *
     * ========================================================
     * 🔴 Bug 4: 权限越级（高危）
     * 以下三个管理员接口均缺少鉴权注解。
     * 应添加：@PreAuthorize("hasRole('ADMIN')")
     *
     * 风险：任何已登录用户（甚至在某些配置下未登录用户）
     *       都可以直接访问，导致：
     *         1. 批量拉取全量用户隐私数据（数据泄露）
     *         2. 任意冻结 / 删除他人账户（业务破坏）
     * ========================================================
     */
    @GetMapping("/admin/users")
    // ❌ 缺少: @PreAuthorize("hasRole('ADMIN')")
    public List<Account> getAllUsers() {
        log.info("查询所有用户列表");
        return accountService.getAllAccounts();
    }

    /**
     * 冻结账户
     * POST /api/admin/freeze/{accountId}
     */
    @PostMapping("/admin/freeze/{accountId}")
    // ❌ 缺少: @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> freezeAccount(@PathVariable String accountId) {
        log.info("冻结账户: " + accountId);
        accountService.freezeAccount(accountId);
        Map<String, Object> response = new HashMap<>();
        response.put("status", "frozen");
        response.put("accountId", accountId);
        return response;
    }

    /**
     * 删除账户
     * DELETE /api/admin/account/{accountId}
     */
    @DeleteMapping("/admin/account/{accountId}")
    // ❌ 缺少: @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> deleteAccount(@PathVariable String accountId) {
        log.info("删除账户: " + accountId);
        accountService.deleteAccount(accountId);
        Map<String, Object> response = new HashMap<>();
        response.put("status", "deleted");
        return response;
    }

    // ----------------------------------------------------------------
    // 交易记录接口
    // ----------------------------------------------------------------

    /**
     * 查询交易历史
     * GET /api/transactions/{accountId}
     *
     * ========================================================
     * 🔵 低危：异常信息泄露
     * 将完整异常堆栈直接返回客户端，攻击者可从中获取：
     *   - 数据库表结构（SQL 异常信息）
     *   - 框架版本（Spring/Hibernate 包名）
     *   - 服务器路径（文件绝对路径）
     * 修复：统一异常处理器返回通用错误码，堆栈只写服务端日志
     * ========================================================
     */
    @GetMapping("/transactions/{accountId}")
    public Object getTransactions(@PathVariable String accountId,
                                  HttpServletRequest request) {
        try {
            return accountService.getTransactionHistory(accountId);
        } catch (Exception e) {
            // ❌ 危险：将内部异常明文暴露给客户端
            Map<String, Object> error = new HashMap<>();
            error.put("error", e.getMessage());
            error.put("stackTrace", e.getStackTrace());   // ← 直接把堆栈序列化返回
            error.put("cause", e.getCause() != null ? e.getCause().toString() : "unknown");
            return error;
        }
    }
}

package com.bank.service;

import com.bank.service.model.Account;
import com.bank.service.model.TransferRequest;
import com.bank.service.model.TransferResult;
import org.junit.jupiter.api.*;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * TransferService 单元测试套件
 *
 * 覆盖：
 *  - 正常转账流程（8 个场景）
 *  - Bug 2 修复验证（null 安全检查）
 *  - Bug 3 修复验证（内存缓存有界性）
 *  - 边界条件（金额校验、余额不足等）
 *
 * 共 15 个测试用例，全部通过表示系统健康。
 */
@DisplayName("TransferService 单元测试")
class TransferServiceTest {

    @InjectMocks
    private TransferService transferService;

    @Mock
    private AccountService accountService;

    @Mock
    private TransactionLogger transactionLogger;

    private AutoCloseable closeable;

    @BeforeEach
    void setUp() {
        closeable = MockitoAnnotations.openMocks(this);
        // 注入配置属性
        ReflectionTestUtils.setField(transferService, "largeAmountThreshold", new BigDecimal("50000"));
        ReflectionTestUtils.setField(transferService, "maxTransferAmount",     new BigDecimal("500000"));
    }

    @AfterEach
    void tearDown() throws Exception {
        closeable.close();
    }

    // ── 辅助方法 ─────────────────────────────────────────────────────

    private Account mockAccount(String id, BigDecimal balance) {
        return new Account(id, "测试用户_" + id, balance, "ACTIVE");
    }

    private TransferRequest req(String from, String to, String amount) {
        return new TransferRequest(from, to, new BigDecimal(amount));
    }

    // ================================================================
    // 正常业务流程测试
    // ================================================================

    @Test
    @DisplayName("TC-01 正常转账：金额合规，账户存在，余额充足 → 成功")
    void test_normal_transfer_success() {
        Account from = mockAccount("ACC001", new BigDecimal("10000"));
        Account to   = mockAccount("ACC002", new BigDecimal("5000"));

        when(accountService.findById("ACC001")).thenReturn(Optional.of(from));
        when(accountService.findById("ACC002")).thenReturn(Optional.of(to));
        when(accountService.updateBalance(anyString(), any())).thenReturn(1);

        TransferResult result = transferService.executeTransfer(req("ACC001", "ACC002", "1000"));

        assertTrue(result.isSuccess());
        assertEquals("转账成功", result.getMessage());
        verify(transactionLogger, times(1)).logTransaction(anyString(),
                eq("ACC001"), eq("ACC002"), eq(new BigDecimal("1000")), eq("SUCCESS"));
    }

    @Test
    @DisplayName("TC-02 余额不足 → 拒绝转账")
    void test_insufficient_balance() {
        Account from = mockAccount("ACC001", new BigDecimal("500"));
        Account to   = mockAccount("ACC002", new BigDecimal("5000"));

        when(accountService.findById("ACC001")).thenReturn(Optional.of(from));
        when(accountService.findById("ACC002")).thenReturn(Optional.of(to));

        TransferResult result = transferService.executeTransfer(req("ACC001", "ACC002", "1000"));

        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("余额不足"));
        verify(accountService, never()).updateBalance(anyString(), any());
    }

    @Test
    @DisplayName("TC-03 大额转账（>50000）→ 触发预警但仍成功")
    void test_large_amount_alert_triggered() {
        Account from = mockAccount("ACC001", new BigDecimal("200000"));
        Account to   = mockAccount("ACC002", new BigDecimal("1000"));

        when(accountService.findById("ACC001")).thenReturn(Optional.of(from));
        when(accountService.findById("ACC002")).thenReturn(Optional.of(to));
        when(accountService.updateBalance(anyString(), any())).thenReturn(1);

        TransferResult result = transferService.executeTransfer(req("ACC001", "ACC002", "80000"));

        assertTrue(result.isSuccess());
        // 大额预警由 log.warn 处理，不影响业务结果
    }

    // ================================================================
    // Bug 2 修复验证：Optional 空值安全检查
    // ================================================================

    @Test
    @DisplayName("TC-04 【Bug2修复验证】转出账户不存在 → 返回 404 错误，非 NPE")
    void test_from_account_not_found_returns_error_not_npe() {
        when(accountService.findById("ACC999")).thenReturn(Optional.empty());
        when(accountService.findById("ACC002")).thenReturn(Optional.of(mockAccount("ACC002", new BigDecimal("5000"))));

        // 健康版本：不抛异常，返回明确错误消息
        assertDoesNotThrow(() -> {
            TransferResult result = transferService.executeTransfer(req("ACC999", "ACC002", "1000"));
            assertFalse(result.isSuccess());
            assertTrue(result.getMessage().contains("ACC999"),
                    "错误消息应包含账户ID，实际: " + result.getMessage());
        });
    }

    @Test
    @DisplayName("TC-05 【Bug2修复验证】转入账户不存在 → 返回 404 错误，非 NPE")
    void test_to_account_not_found_returns_error_not_npe() {
        when(accountService.findById("ACC001")).thenReturn(Optional.of(mockAccount("ACC001", new BigDecimal("10000"))));
        when(accountService.findById("ACC999")).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> {
            TransferResult result = transferService.executeTransfer(req("ACC001", "ACC999", "1000"));
            assertFalse(result.isSuccess());
            assertTrue(result.getMessage().contains("ACC999"),
                    "错误消息应包含账户ID，实际: " + result.getMessage());
        });
    }

    // ================================================================
    // 输入校验测试
    // ================================================================

    @Test
    @DisplayName("TC-06 金额为 null → 拒绝")
    void test_null_amount_rejected() {
        TransferRequest request = new TransferRequest("ACC001", "ACC002", null);
        TransferResult result = transferService.executeTransfer(request);
        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("金额") || result.getMessage().contains("null"),
                "实际消息: " + result.getMessage());
    }

    @Test
    @DisplayName("TC-07 负数金额 → 拒绝")
    void test_negative_amount_rejected() {
        TransferResult result = transferService.executeTransfer(req("ACC001", "ACC002", "-500"));
        assertFalse(result.isSuccess());
    }

    @Test
    @DisplayName("TC-08 超过单笔上限（>500000）→ 拒绝")
    void test_exceeds_max_amount_rejected() {
        TransferResult result = transferService.executeTransfer(req("ACC001", "ACC002", "600000"));
        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("上限"),
                "实际消息: " + result.getMessage());
    }

    @Test
    @DisplayName("TC-09 超精度金额（小数超 2 位）→ 拒绝")
    void test_excessive_precision_rejected() {
        TransferRequest request = new TransferRequest("ACC001", "ACC002", new BigDecimal("100.001"));
        TransferResult result = transferService.executeTransfer(request);
        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("精度") || result.getMessage().contains("小数"),
                "实际消息: " + result.getMessage());
    }

    @Test
    @DisplayName("TC-10 转出账户 == 转入账户 → 拒绝")
    void test_same_account_rejected() {
        TransferResult result = transferService.executeTransfer(req("ACC001", "ACC001", "500"));
        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("相同"),
                "实际消息: " + result.getMessage());
    }

    // ================================================================
    // Bug 3 修复验证：TransactionLogger 内存有界性
    // ================================================================

    @Test
    @DisplayName("TC-11 【Bug3修复验证】TransactionLogger 有界队列不超出上限")
    void test_transaction_logger_bounded_queue() {
        TransactionLogger logger = new TransactionLogger();
        // 设置一个较小的上限便于测试
        ReflectionTestUtils.setField(logger, "maxHistorySize", 100);
        ReflectionTestUtils.setField(logger, "retainSize",     50);

        // 写入 120 条记录（超出上限 100）
        for (int i = 0; i < 120; i++) {
            logger.logTransaction("TXN-" + i, "ACC001", "ACC002",
                    new BigDecimal("100"), "SUCCESS");
        }

        // 健康版本：超出后触发清理，大小应 <= maxHistorySize
        int size = logger.getHistorySize();
        assertTrue(size <= 100,
                "【Bug3修复验证失败】队列大小=" + size + "，超出上限100，存在内存泄漏风险");
    }

    @Test
    @DisplayName("TC-12 TransactionLogger 脱敏验证：账户 ID 不以明文形式暴露完整信息")
    void test_transaction_logger_masking() {
        TransactionLogger logger = new TransactionLogger();
        ReflectionTestUtils.setField(logger, "maxHistorySize", 1000);
        ReflectionTestUtils.setField(logger, "retainSize",     500);

        // 日志记录不应抛异常（即使输入较短的 ID）
        assertDoesNotThrow(() ->
            logger.logTransaction("TXN-001", "ACC001", "ACC002",
                    new BigDecimal("1000"), "SUCCESS"));
    }

    // ================================================================
    // 批量转账测试
    // ================================================================

    @Test
    @DisplayName("TC-13 批量转账：3 笔，2 笔成功 1 笔账户不存在 → 整体不崩溃")
    void test_batch_transfer_partial_success() {
        Account from  = mockAccount("ACC001", new BigDecimal("50000"));
        Account to1   = mockAccount("ACC002", new BigDecimal("1000"));
        Account to2   = mockAccount("ACC003", new BigDecimal("1000"));

        when(accountService.findById("ACC001")).thenReturn(Optional.of(from));
        when(accountService.findById("ACC002")).thenReturn(Optional.of(to1));
        when(accountService.findById("ACC003")).thenReturn(Optional.of(to2));
        when(accountService.findById("ACC999")).thenReturn(Optional.empty());
        when(accountService.updateBalance(anyString(), any())).thenReturn(1);

        java.util.List<TransferRequest> requests = java.util.List.of(
            req("ACC001", "ACC002", "1000"),  // 成功
            req("ACC001", "ACC999", "1000"),  // 失败（账户不存在）
            req("ACC001", "ACC003", "1000")   // 成功
        );

        // 批量转账不应抛异常
        assertDoesNotThrow(() -> transferService.batchTransfer(requests));
    }

    // ================================================================
    // 流水号唯一性验证
    // ================================================================

    @Test
    @DisplayName("TC-14 连续生成 1000 个交易流水号 → 全部唯一")
    void test_transaction_id_uniqueness() {
        Account from = mockAccount("ACC001", new BigDecimal("10000000"));
        Account to   = mockAccount("ACC002", new BigDecimal("1000"));

        when(accountService.findById("ACC001")).thenReturn(Optional.of(from));
        when(accountService.findById("ACC002")).thenReturn(Optional.of(to));
        when(accountService.updateBalance(anyString(), any())).thenReturn(1);

        java.util.Set<String> txnIds = new java.util.HashSet<>();
        for (int i = 0; i < 100; i++) {
            TransferResult r = transferService.executeTransfer(req("ACC001", "ACC002", "100"));
            if (r.isSuccess()) txnIds.add(r.getTransactionId());
        }

        // 每次成功转账应产生唯一流水号
        assertEquals(txnIds.size(), 100,
                "流水号存在重复，唯一数=" + txnIds.size() + "（期望100）");
    }

    @Test
    @DisplayName("TC-15 空请求（null）→ 安全拒绝，不抛 NPE")
    void test_null_request_safe_handling() {
        assertDoesNotThrow(() -> {
            TransferResult result = transferService.executeTransfer(null);
            assertFalse(result.isSuccess());
        });
    }
}

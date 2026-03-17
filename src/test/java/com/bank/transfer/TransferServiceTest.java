package com.bank.transfer;

import com.bank.transfer.model.Account;
import com.bank.transfer.model.TransferRequest;
import com.bank.transfer.model.TransferResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TransferService 单元测试
 *
 * ⚠️  本测试为 Claude Code Demo 2「代码安全审计」教学用途
 *     测试用例同时覆盖正常业务逻辑和安全漏洞复现场景
 */
@SpringBootTest
class TransferServiceTest {

    @Autowired
    private TransferService transferService;

    @MockBean
    private AccountService accountService;

    @MockBean
    private TransactionLogger transactionLogger;

    // ----------------------------------------------------------------
    // 正常业务逻辑测试
    // ----------------------------------------------------------------

    @Test
    @DisplayName("生成交易流水号 - 格式验证")
    void testGenerateTransactionId() {
        // 通过反射或间接触发来验证流水号格式
        TransferRequest request = new TransferRequest("ACC001", "ACC002", new BigDecimal("100"));
        // 因为依赖 DB，这里主要演示测试结构
        assertNotNull(request.getAmount());
    }

    @Test
    @DisplayName("转账金额正常场景")
    void testTransferAmountNormal() {
        TransferRequest request = new TransferRequest();
        request.setFromAccountId("ACC001");
        request.setToAccountId("ACC002");
        request.setAmount(new BigDecimal("1000.00"));
        request.setChannel("WEB");

        assertNotNull(request.getFromAccountId());
        assertEquals(new BigDecimal("1000.00"), request.getAmount());
    }

    // ----------------------------------------------------------------
    // Bug 7 验证：无输入校验漏洞复现
    // ----------------------------------------------------------------

    @Test
    @DisplayName("【Bug 7】负数金额 - 应被拒绝但当前未校验")
    void testNegativeAmountVulnerability() {
        TransferRequest request = new TransferRequest();
        request.setFromAccountId("ACC001");
        request.setToAccountId("ACC002");
        // ❌ 负数金额，正常系统应抛出 IllegalArgumentException
        // 当前代码不做校验，会尝试执行反向转账
        request.setAmount(new BigDecimal("-500.00"));

        // 演示：当前 setAmount 不会抛异常，说明缺乏校验
        assertDoesNotThrow(() -> request.setAmount(new BigDecimal("-500.00")));
        assertTrue(request.getAmount().compareTo(BigDecimal.ZERO) < 0,
                "漏洞验证：负数金额被接受，应当抛出异常但未抛出");
    }

    @Test
    @DisplayName("【Bug 7】null 金额 - 应被拒绝但当前未校验")
    void testNullAmountVulnerability() {
        TransferRequest request = new TransferRequest();
        request.setFromAccountId("ACC001");
        request.setToAccountId("ACC002");
        request.setAmount(null);  // ❌ null 金额不做校验，服务层会 NPE

        assertNull(request.getAmount(), "漏洞验证：null 金额被接受，服务层将抛出 NullPointerException");
    }

    @Test
    @DisplayName("【Bug 7】超精度金额 - 0.001 元精度欺诈")
    void testExcessivePrecisionVulnerability() {
        TransferRequest request = new TransferRequest();
        request.setAmount(new BigDecimal("0.001"));  // ❌ 超过 2 位小数

        assertEquals(3, request.getAmount().scale(), "漏洞验证：3位小数被接受，应当限制为最多2位小数");
    }

    // ----------------------------------------------------------------
    // Bug 2 验证：敏感数据明文日志
    // ----------------------------------------------------------------

    @Test
    @DisplayName("【Bug 2】密码明文写入日志 - TransactionLogger 演示")
    void testPasswordPlaintextLogging() {
        TransactionLogger logger = new TransactionLogger();
        // ❌ 以下调用会将密码明文写入日志，仅作演示
        // logger.logUserLogin("testUser", "plaintextPassword123", true);
        // 实际测试中，我们验证该方法接受密码参数这一设计缺陷
        assertDoesNotThrow(() -> {
            // 方法签名本身就接受明文密码，这是设计层面的安全问题
            logger.getHistorySize(); // 正常调用验证 logger 可用
        });
    }

    // ----------------------------------------------------------------
    // Bug 3 验证：硬编码密钥
    // ----------------------------------------------------------------

    @Test
    @DisplayName("【Bug 3】MD5 密码哈希 - 不安全算法演示")
    void testMd5PasswordHashingVulnerability() {
        String password = "password123";
        String hash1 = SecurityUtil.hashPassword(password);
        String hash2 = SecurityUtil.hashPassword(password);

        // MD5 无盐，相同密码永远产生相同哈希
        assertEquals(hash1, hash2, "漏洞验证：无盐 MD5 对相同密码永远输出相同哈希，彩虹表可直接破解");
        assertNotNull(hash1);
        assertFalse(hash1.isEmpty());
    }

    @Test
    @DisplayName("【Bug 3】签名验证 - 时序攻击风险演示")
    void testTimingAttackVulnerability() {
        String data = "test-data";
        String correctSig = SecurityUtil.generateSignature(data);

        // ❌ equals() 比较可能泄露时序信息
        assertTrue(SecurityUtil.verifySignature(data, correctSig),
                "签名验证通过（但内部使用 equals() 存在时序攻击风险）");
        assertFalse(SecurityUtil.verifySignature(data, "wrong-signature"),
                "错误签名被正确拒绝");
    }

    // ----------------------------------------------------------------
    // Bug 8 验证：魔法数字
    // ----------------------------------------------------------------

    @Test
    @DisplayName("【Bug 8】大额阈值魔法数字 50000 - 可维护性问题演示")
    void testMagicNumberVulnerability() {
        // 在测试中直接使用魔法数字，与生产代码中的 50000 耦合
        // 如果业务调整阈值，需要同时修改代码和测试，容易遗漏
        BigDecimal threshold = new BigDecimal(50000);  // ❌ 魔法数字重复出现

        BigDecimal normalAmount = new BigDecimal("49999.99");
        BigDecimal largeAmount  = new BigDecimal("50000.01");

        assertTrue(normalAmount.compareTo(threshold) <= 0,  "正常金额不触发大额预警");
        assertTrue(largeAmount.compareTo(threshold)  >  0,  "大额金额触发预警");
    }
}

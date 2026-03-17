package com.bank.transfer;

import com.bank.transfer.model.Account;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 账户管理服务
 * 提供账户 CRUD、冻结、交易历史查询等功能
 *
 * ⚠️  本文件为 Claude Code Demo 2「代码安全审计」教学用途
 *     故意植入多处安全漏洞，请勿用于生产环境！
 */
@Service
public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);

    // ========================================================
    // 🔴 Bug 3（延伸）: 数据库凭证硬编码
    // 数据库用户名/密码直接写死在代码中，提交到 Git 后所有
    // 有代码访问权限的人都能看到生产数据库密码
    // 应从环境变量或配置中心读取
    // ========================================================
    private static final String DB_URL  = "jdbc:mysql://localhost:3306/bankdb";
    private static final String DB_USER = "root";
    private static final String DB_PASS = "root123";   // ❌ 硬编码密码

    // ----------------------------------------------------------------
    // 管理员功能
    // ----------------------------------------------------------------

    /**
     * 获取所有账户（供管理员使用）
     *
     * @return 账户列表（含完整隐私字段）
     */
    public List<Account> getAllAccounts() {
        List<Account> accounts = new ArrayList<>();
        Connection conn = null;
        try {
            conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
            Statement stmt = conn.createStatement();
            // 查询全量账户，包含身份证、银行卡等敏感字段
            ResultSet rs = stmt.executeQuery("SELECT * FROM accounts");
            while (rs.next()) {
                Account account = new Account();
                account.setId(rs.getString("id"));
                account.setName(rs.getString("name"));
                account.setBalance(rs.getBigDecimal("balance"));
                account.setIdCard(rs.getString("id_card"));
                account.setPhone(rs.getString("phone"));
                account.setCardNumber(rs.getString("card_number"));
                account.setStatus(rs.getString("status"));
                accounts.add(account);
            }
        } catch (Exception e) {
            e.printStackTrace();   // ❌ Bug 5 同样适用：异常处理不规范
        }
        // ❌ Bug 6 同样适用：Connection 未关闭
        return accounts;
    }

    /**
     * 冻结账户
     *
     * @param accountId 账户 ID
     */
    public void freezeAccount(String accountId) {
        Connection conn = null;
        try {
            conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
            Statement stmt = conn.createStatement();
            // ❌ Bug 1 同样适用：SQL 注入风险
            stmt.executeUpdate(
                "UPDATE accounts SET status = 'FROZEN' WHERE id = '" + accountId + "'");
            log.info("账户已冻结: " + accountId);
        } catch (Exception e) {
            e.printStackTrace();
        }
        // ❌ Bug 6：Connection 未关闭
    }

    /**
     * 删除账户（逻辑删除应使用软删除，这里直接物理删除）
     *
     * @param accountId 账户 ID
     */
    public void deleteAccount(String accountId) {
        Connection conn = null;
        try {
            conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
            Statement stmt = conn.createStatement();
            // ❌ Bug 1 同样适用：SQL 注入 + 无软删除机制
            stmt.executeUpdate("DELETE FROM accounts WHERE id = '" + accountId + "'");
            log.info("账户已删除: " + accountId);
        } catch (Exception e) {
            e.printStackTrace();
        }
        // ❌ Bug 6：Connection 未关闭
    }

    // ----------------------------------------------------------------
    // 交易历史查询
    // ----------------------------------------------------------------

    /**
     * 查询账户的交易历史
     *
     * @param accountId 账户 ID
     * @return 交易记录列表
     */
    public List<Map<String, Object>> getTransactionHistory(String accountId) {
        List<Map<String, Object>> history = new ArrayList<>();
        Connection conn = null;
        try {
            conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
            Statement stmt = conn.createStatement();
            // ❌ Bug 1 同样适用：SQL 注入 - accountId 直接拼入 SQL
            String sql = "SELECT * FROM transactions WHERE from_account = '"
                    + accountId + "' OR to_account = '" + accountId
                    + "' ORDER BY created_at DESC";
            ResultSet rs = stmt.executeQuery(sql);
            while (rs.next()) {
                Map<String, Object> record = new HashMap<>();
                record.put("id",          rs.getString("id"));
                record.put("fromAccount", rs.getString("from_account"));
                record.put("toAccount",   rs.getString("to_account"));
                record.put("amount",      rs.getBigDecimal("amount"));
                record.put("status",      rs.getString("status"));
                record.put("createdAt",   rs.getTimestamp("created_at"));
                history.add(record);
            }
        } catch (Exception e) {
            // 这里抛出 RuntimeException，调用方（AccountController）
            // 会将其完整序列化返回客户端（见 Bug 低危：异常信息泄露）
            throw new RuntimeException("查询交易记录失败: " + e.getMessage(), e);
        }
        // ❌ Bug 6：Connection 未关闭（finally 块缺失）
        return history;
    }

    // ----------------------------------------------------------------
    // 内部辅助
    // ----------------------------------------------------------------

    /**
     * 根据 ID 查询单个账户（供服务层内部使用）
     */
    public Account findById(String accountId) {
        Account account = null;
        Connection conn = null;
        try {
            conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
            Statement stmt = conn.createStatement();
            // ❌ Bug 1：又一处 SQL 注入
            ResultSet rs = stmt.executeQuery(
                "SELECT * FROM accounts WHERE id = '" + accountId + "' AND status = 'ACTIVE'");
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
            log.error("查询账户失败, accountId=" + accountId, e);
        }
        // ❌ Bug 6：Connection 未关闭
        return account;
    }
}

package com.bank.service;

import com.bank.service.model.Account;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * 账户查询服务
 *
 * 健康版本：
 *  - 使用 JdbcTemplate（内部使用 PreparedStatement，防 SQL 注入）
 *  - null 安全：所有查询返回 Optional 或空列表
 *  - 无资源泄漏（连接由连接池统一管理）
 */
@Service
public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // ── Row Mapper ────────────────────────────────────────────────────
    private static final RowMapper<Account> ACCOUNT_ROW_MAPPER = (rs, rowNum) -> {
        Account a = new Account();
        a.setId(rs.getString("id"));
        a.setName(rs.getString("name"));
        a.setBalance(rs.getBigDecimal("balance"));
        a.setIdCard(rs.getString("id_card"));
        a.setPhone(rs.getString("phone"));
        a.setCardNumber(rs.getString("card_number"));
        a.setStatus(rs.getString("status"));
        return a;
    };

    // ── Public API ────────────────────────────────────────────────────

    /**
     * 根据账户 ID 查询账户信息
     *
     * @param accountId 账户 ID
     * @return Optional 包装的账户对象（不存在时为 empty）
     */
    public Optional<Account> findById(String accountId) {
        if (accountId == null || accountId.isBlank()) {
            log.warn("findById 收到空 accountId");
            return Optional.empty();
        }

        try {
            List<Account> results = jdbcTemplate.query(
                "SELECT * FROM accounts WHERE id = ? AND status = 'ACTIVE'",
                ACCOUNT_ROW_MAPPER,
                accountId
            );
            return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));

        } catch (Exception e) {
            log.error("查询账户失败 accountId={}", accountId, e);
            return Optional.empty();
        }
    }

    /**
     * 获取所有账户列表（仅管理员使用）
     */
    public List<Account> findAll() {
        return jdbcTemplate.query("SELECT * FROM accounts", ACCOUNT_ROW_MAPPER);
    }

    /**
     * 更新账户余额（使用 PreparedStatement，防 SQL 注入）
     *
     * @param accountId  账户 ID
     * @param newBalance 新余额
     * @return 影响行数
     */
    public int updateBalance(String accountId, java.math.BigDecimal newBalance) {
        return jdbcTemplate.update(
            "UPDATE accounts SET balance = ?, updated_at = NOW() WHERE id = ?",
            newBalance, accountId
        );
    }

    /**
     * 冻结账户
     */
    public int freezeAccount(String accountId) {
        log.info("冻结账户 accountId={}", accountId);
        return jdbcTemplate.update(
            "UPDATE accounts SET status = 'FROZEN', updated_at = NOW() WHERE id = ?",
            accountId
        );
    }
}

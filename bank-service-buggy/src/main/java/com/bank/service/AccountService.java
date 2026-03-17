package com.bank.service;

import com.bank.service.model.Account;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * 账户查询服务（故障版本）
 * Bug 1 在此处生效：连接池 maxPoolSize=1，高并发时 getConnection() 超时
 */
@Service
public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Optional<Account> findById(String accountId) {
        if (accountId == null || accountId.isBlank()) return Optional.empty();
        try {
            // Bug 1 触发点：此处需要从连接池获取连接
            // 当 maximum-pool-size=1 且已有请求占用连接时，等待 3000ms 后抛出
            // SQLTransientConnectionException
            List<Account> results = jdbcTemplate.query(
                "SELECT * FROM accounts WHERE id = ? AND status = 'ACTIVE'",
                (rs, rowNum) -> {
                    Account a = new Account();
                    a.setId(rs.getString("id"));
                    a.setName(rs.getString("name"));
                    a.setBalance(rs.getBigDecimal("balance"));
                    a.setIdCard(rs.getString("id_card"));
                    a.setPhone(rs.getString("phone"));
                    a.setCardNumber(rs.getString("card_number"));
                    a.setStatus(rs.getString("status"));
                    return a;
                },
                accountId
            );
            return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
        } catch (Exception e) {
            log.error("查询账户失败 accountId={}", accountId, e);
            return Optional.empty();
        }
    }

    public List<Account> findAll() {
        return jdbcTemplate.query("SELECT * FROM accounts",
            (rs, rowNum) -> {
                Account a = new Account();
                a.setId(rs.getString("id"));
                a.setName(rs.getString("name"));
                a.setBalance(rs.getBigDecimal("balance"));
                a.setStatus(rs.getString("status"));
                return a;
            });
    }

    public int updateBalance(String accountId, java.math.BigDecimal newBalance) {
        return jdbcTemplate.update(
            "UPDATE accounts SET balance = ?, updated_at = NOW() WHERE id = ?",
            newBalance, accountId);
    }

    public int freezeAccount(String accountId) {
        return jdbcTemplate.update(
            "UPDATE accounts SET status = 'FROZEN', updated_at = NOW() WHERE id = ?",
            accountId);
    }
}

package com.bank.service.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 银行账户实体
 */
public class Account {

    private String   id;
    private String   name;
    private BigDecimal balance;
    private String   idCard;
    private String   phone;
    private String   cardNumber;
    private String   status;          // ACTIVE / FROZEN / CLOSED
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Account() {}

    public Account(String id, String name, BigDecimal balance, String status) {
        this.id      = id;
        this.name    = name;
        this.balance = balance;
        this.status  = status;
    }

    // ── Getters & Setters ────────────────────────────────────────────
    public String getId()                       { return id; }
    public void   setId(String id)              { this.id = id; }
    public String getName()                     { return name; }
    public void   setName(String name)          { this.name = name; }
    public BigDecimal getBalance()              { return balance; }
    public void   setBalance(BigDecimal b)      { this.balance = b; }
    public String getIdCard()                   { return idCard; }
    public void   setIdCard(String idCard)      { this.idCard = idCard; }
    public String getPhone()                    { return phone; }
    public void   setPhone(String phone)        { this.phone = phone; }
    public String getCardNumber()               { return cardNumber; }
    public void   setCardNumber(String cn)      { this.cardNumber = cn; }
    public String getStatus()                   { return status; }
    public void   setStatus(String status)      { this.status = status; }
    public LocalDateTime getCreatedAt()         { return createdAt; }
    public void   setCreatedAt(LocalDateTime t) { this.createdAt = t; }
    public LocalDateTime getUpdatedAt()         { return updatedAt; }
    public void   setUpdatedAt(LocalDateTime t) { this.updatedAt = t; }

    /** 脱敏 toString，不暴露敏感字段 */
    @Override
    public String toString() {
        return "Account{id='" + id + "', name='" + name + "', status='" + status + "'}";
    }
}

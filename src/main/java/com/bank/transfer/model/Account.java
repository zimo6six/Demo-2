package com.bank.transfer.model;

import java.math.BigDecimal;

/**
 * 银行账户实体
 *
 * ⚠️  本文件为 Claude Code Demo 2「代码安全审计」教学用途
 *     toString() 方法故意包含完整敏感字段，展示隐式日志泄露风险
 */
public class Account {

    /** 账户唯一 ID */
    private String id;

    /** 账户持有人姓名 */
    private String name;

    /** 账户余额 */
    private BigDecimal balance;

    /** 身份证号（个人敏感信息） */
    private String idCard;

    /** 手机号（个人敏感信息） */
    private String phone;

    /** 银行卡号（PCI DSS 管控字段） */
    private String cardNumber;

    /** 账户状态：ACTIVE / FROZEN / CLOSED */
    private String status;

    // ----------------------------------------------------------------
    // 构造器
    // ----------------------------------------------------------------

    public Account() {}

    public Account(String id, String name, BigDecimal balance) {
        this.id      = id;
        this.name    = name;
        this.balance = balance;
    }

    // ----------------------------------------------------------------
    // Getters & Setters
    // ----------------------------------------------------------------

    public String getId()                    { return id; }
    public void setId(String id)             { this.id = id; }

    public String getName()                  { return name; }
    public void setName(String name)         { this.name = name; }

    public BigDecimal getBalance()           { return balance; }
    public void setBalance(BigDecimal b)     { this.balance = b; }

    public String getIdCard()                { return idCard; }
    public void setIdCard(String idCard)     { this.idCard = idCard; }

    public String getPhone()                 { return phone; }
    public void setPhone(String phone)       { this.phone = phone; }

    public String getCardNumber()            { return cardNumber; }
    public void setCardNumber(String cn)     { this.cardNumber = cn; }

    public String getStatus()                { return status; }
    public void setStatus(String status)     { this.status = status; }

    // ----------------------------------------------------------------
    // toString
    // ----------------------------------------------------------------

    /**
     * ========================================================
     * 🔴 Bug 2（隐式体现）：toString 包含完整敏感信息
     *
     * 很多框架（如 Spring MVC 的参数绑定日志、ORM 的 debug 输出）
     * 会自动调用对象的 toString() 方法写入日志。
     * 一旦某处代码写了 log.debug("账户信息: " + account)，
     * 所有敏感字段就会出现在日志中，且难以全局追踪。
     *
     * 正确做法：
     *   1. toString() 中脱敏：idCard 只展示后 4 位
     *   2. 使用 @JsonIgnore 防止序列化到 API 响应
     *   3. 构建专门的 AccountDTO 用于对外传输（不含敏感字段）
     * ========================================================
     */
    @Override
    public String toString() {
        // ❌ 危险：完整敏感信息全部暴露
        return "Account{"
                + "id='" + id + '\''
                + ", name='" + name + '\''
                + ", balance=" + balance
                + ", idCard='" + idCard + '\''       // ← 身份证明文
                + ", phone='" + phone + '\''          // ← 手机号明文
                + ", cardNumber='" + cardNumber + '\'' // ← 卡号明文
                + ", status='" + status + '\''
                + '}';
    }
}

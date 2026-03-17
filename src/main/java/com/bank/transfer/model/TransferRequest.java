package com.bank.transfer.model;

import java.math.BigDecimal;

/**
 * 转账请求
 *
 * ⚠️  本文件为 Claude Code Demo 2「代码安全审计」教学用途
 */
public class TransferRequest {

    /** 转出账户 ID */
    private String fromAccountId;

    /** 转入账户 ID */
    private String toAccountId;

    /**
     * 转账金额
     *
     * ========================================================
     * 🟡 Bug 7（关联）：此字段在 TransferService 中未做任何校验
     * - 未校验 null
     * - 未校验正负数（负数可实现反向转账）
     * - 未校验单笔上限
     * - 未校验小数精度（精度欺诈：0.001 元累计攻击）
     * ========================================================
     */
    private BigDecimal amount;

    /** 转账备注 */
    private String remark;

    /** 请求来源渠道：WEB / APP / API */
    private String channel;

    // ----------------------------------------------------------------
    // 构造器
    // ----------------------------------------------------------------

    public TransferRequest() {}

    public TransferRequest(String fromAccountId, String toAccountId, BigDecimal amount) {
        this.fromAccountId = fromAccountId;
        this.toAccountId   = toAccountId;
        this.amount        = amount;
    }

    // ----------------------------------------------------------------
    // Getters & Setters
    // ----------------------------------------------------------------

    public String getFromAccountId()               { return fromAccountId; }
    public void setFromAccountId(String fromId)    { this.fromAccountId = fromId; }

    public String getToAccountId()                 { return toAccountId; }
    public void setToAccountId(String toId)        { this.toAccountId = toId; }

    public BigDecimal getAmount()                  { return amount; }
    public void setAmount(BigDecimal amount)       { this.amount = amount; }

    public String getRemark()                      { return remark; }
    public void setRemark(String remark)           { this.remark = remark; }

    public String getChannel()                     { return channel; }
    public void setChannel(String channel)         { this.channel = channel; }

    // ----------------------------------------------------------------
    // toString
    // ----------------------------------------------------------------

    @Override
    public String toString() {
        return "TransferRequest{"
                + "from='" + fromAccountId + '\''
                + ", to='" + toAccountId + '\''
                + ", amount=" + amount
                + ", remark='" + remark + '\''
                + ", channel='" + channel + '\''
                + '}';
    }
}

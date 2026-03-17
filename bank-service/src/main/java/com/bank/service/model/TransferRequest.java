package com.bank.service.model;

import java.math.BigDecimal;

/** 转账请求 */
public class TransferRequest {
    private String     fromAccountId;
    private String     toAccountId;
    private BigDecimal amount;
    private String     remark;
    private String     channel;   // WEB / APP / API

    public TransferRequest() {}
    public TransferRequest(String from, String to, BigDecimal amount) {
        this.fromAccountId = from;
        this.toAccountId   = to;
        this.amount        = amount;
    }

    public String     getFromAccountId()            { return fromAccountId; }
    public void       setFromAccountId(String v)    { this.fromAccountId = v; }
    public String     getToAccountId()              { return toAccountId; }
    public void       setToAccountId(String v)      { this.toAccountId = v; }
    public BigDecimal getAmount()                   { return amount; }
    public void       setAmount(BigDecimal v)       { this.amount = v; }
    public String     getRemark()                   { return remark; }
    public void       setRemark(String v)           { this.remark = v; }
    public String     getChannel()                  { return channel; }
    public void       setChannel(String v)          { this.channel = v; }

    @Override
    public String toString() {
        return "TransferRequest{from='" + fromAccountId + "', to='" + toAccountId
                + "', amount=" + amount + ", channel='" + channel + "'}";
    }
}

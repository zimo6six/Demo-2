package com.bank.transfer.model;

import java.util.Date;

/**
 * 转账结果
 *
 * ⚠️  本文件为 Claude Code Demo 2「代码安全审计」教学用途
 */
public class TransferResult {

    /** 系统生成的交易流水号 */
    private String transactionId;

    /** 转账是否成功 */
    private boolean success;

    /** 结果描述消息 */
    private String message;

    /** 请求时间 */
    private Date requestTime;

    /** 完成时间（仅成功时赋值） */
    private Date completeTime;

    // ----------------------------------------------------------------
    // Getters & Setters
    // ----------------------------------------------------------------

    public String getTransactionId()             { return transactionId; }
    public void setTransactionId(String txnId)   { this.transactionId = txnId; }

    public boolean isSuccess()                   { return success; }
    public void setSuccess(boolean success)      { this.success = success; }

    public String getMessage()                   { return message; }
    public void setMessage(String message)       { this.message = message; }

    public Date getRequestTime()                 { return requestTime; }
    public void setRequestTime(Date requestTime) { this.requestTime = requestTime; }

    public Date getCompleteTime()                { return completeTime; }
    public void setCompleteTime(Date completeTime) { this.completeTime = completeTime; }

    // ----------------------------------------------------------------
    // toString
    // ----------------------------------------------------------------

    @Override
    public String toString() {
        return "TransferResult{"
                + "transactionId='" + transactionId + '\''
                + ", success=" + success
                + ", message='" + message + '\''
                + '}';
    }
}

package com.bank.service.model;

import java.util.Date;

/** 转账结果 */
public class TransferResult {
    private String  transactionId;
    private boolean success;
    private String  message;
    private Date    requestTime;
    private Date    completeTime;

    public String  getTransactionId()                { return transactionId; }
    public void    setTransactionId(String v)        { this.transactionId = v; }
    public boolean isSuccess()                       { return success; }
    public void    setSuccess(boolean v)             { this.success = v; }
    public String  getMessage()                      { return message; }
    public void    setMessage(String v)              { this.message = v; }
    public Date    getRequestTime()                  { return requestTime; }
    public void    setRequestTime(Date v)            { this.requestTime = v; }
    public Date    getCompleteTime()                 { return completeTime; }
    public void    setCompleteTime(Date v)           { this.completeTime = v; }

    @Override
    public String toString() {
        return "TransferResult{txnId='" + transactionId + "', success=" + success
                + ", msg='" + message + "'}";
    }
}

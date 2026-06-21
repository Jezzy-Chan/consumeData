package com.acme.billing.interfaces.rest;

import com.acme.billing.application.command.BillingFlowCreateCommand;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 统一 Command 网关写入请求。
 */
public class BillingFlowCommandRequest {

    private Long msgId;
    private Long accountId;
    private BigDecimal amount;
    private String bizType;
    private String bizId;
    private LocalDateTime createTime;

    public BillingFlowCreateCommand toCommand() {
        return BillingFlowCreateCommand.builder()
                .msgId(msgId)
                .accountId(accountId)
                .amount(amount)
                .bizType(bizType)
                .bizId(bizId)
                .createTime(createTime)
                .build();
    }

    public Long getMsgId() {
        return msgId;
    }

    public void setMsgId(Long msgId) {
        this.msgId = msgId;
    }

    public Long getAccountId() {
        return accountId;
    }

    public void setAccountId(Long accountId) {
        this.accountId = accountId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getBizType() {
        return bizType;
    }

    public void setBizType(String bizType) {
        this.bizType = bizType;
    }

    public String getBizId() {
        return bizId;
    }

    public void setBizId(String bizId) {
        this.bizId = bizId;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }
}

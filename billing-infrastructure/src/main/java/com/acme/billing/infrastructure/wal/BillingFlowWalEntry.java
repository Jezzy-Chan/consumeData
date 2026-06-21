package com.acme.billing.infrastructure.wal;

/**
 * JSON line persisted in the local WAL.
 */
public class BillingFlowWalEntry {

    private String walId;
    private String status;
    private Long msgId;
    private Long accountId;
    private String amount;
    private String bizType;
    private String bizId;
    private String createTime;
    private String redisKey;
    private String redisToken;
    private String traceId;
    private String rocketMsgId;
    private String keys;
    private String reason;
    private Long timestampMillis;

    public String getWalId() {
        return walId;
    }

    public void setWalId(String walId) {
        this.walId = walId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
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

    public String getAmount() {
        return amount;
    }

    public void setAmount(String amount) {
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

    public String getCreateTime() {
        return createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public String getRedisKey() {
        return redisKey;
    }

    public void setRedisKey(String redisKey) {
        this.redisKey = redisKey;
    }

    public String getRedisToken() {
        return redisToken;
    }

    public void setRedisToken(String redisToken) {
        this.redisToken = redisToken;
    }

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }

    public String getRocketMsgId() {
        return rocketMsgId;
    }

    public void setRocketMsgId(String rocketMsgId) {
        this.rocketMsgId = rocketMsgId;
    }

    public String getKeys() {
        return keys;
    }

    public void setKeys(String keys) {
        this.keys = keys;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Long getTimestampMillis() {
        return timestampMillis;
    }

    public void setTimestampMillis(Long timestampMillis) {
        this.timestampMillis = timestampMillis;
    }
}

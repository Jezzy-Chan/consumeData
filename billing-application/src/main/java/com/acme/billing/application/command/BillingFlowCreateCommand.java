package com.acme.billing.application.command;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 创建计费流水命令。
 *
 * <p>命令对象只承载入口参数，不放置技术适配逻辑；领域不变量由聚合根和值对象统一校验。</p>
 */
public final class BillingFlowCreateCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    private final Long msgId;
    private final Long accountId;
    private final BigDecimal amount;
    private final String bizType;
    private final String bizId;
    private final LocalDateTime createTime;

    private BillingFlowCreateCommand(Builder builder) {
        this.msgId = builder.msgId;
        this.accountId = builder.accountId;
        this.amount = builder.amount;
        this.bizType = builder.bizType;
        this.bizId = builder.bizId;
        this.createTime = builder.createTime;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Long getMsgId() {
        return msgId;
    }

    public Long getAccountId() {
        return accountId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getBizType() {
        return bizType;
    }

    public String getBizId() {
        return bizId;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public static final class Builder {

        private Long msgId;
        private Long accountId;
        private BigDecimal amount;
        private String bizType;
        private String bizId;
        private LocalDateTime createTime;

        private Builder() {
        }

        public Builder msgId(Long msgId) {
            this.msgId = msgId;
            return this;
        }

        public Builder accountId(Long accountId) {
            this.accountId = accountId;
            return this;
        }

        public Builder amount(BigDecimal amount) {
            this.amount = amount;
            return this;
        }

        public Builder bizType(String bizType) {
            this.bizType = bizType;
            return this;
        }

        public Builder bizId(String bizId) {
            this.bizId = bizId;
            return this;
        }

        public Builder createTime(LocalDateTime createTime) {
            this.createTime = createTime;
            return this;
        }

        public BillingFlowCreateCommand build() {
            return new BillingFlowCreateCommand(this);
        }
    }
}

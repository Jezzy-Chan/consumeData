package com.acme.billing.domain.model;

import com.acme.billing.domain.exception.InvalidBillingFlowException;
import com.acme.billing.domain.model.valueobject.AccountId;
import com.acme.billing.domain.model.valueobject.BillingAmount;
import com.acme.billing.domain.model.valueobject.BillingFlowId;
import com.acme.billing.domain.model.valueobject.BillingMessageId;
import com.acme.billing.domain.model.valueobject.BusinessIdentity;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 计费流水聚合根。
 *
 * <p>聚合根负责守护计费流水落库前的领域不变量，技术细节由基础设施层适配。</p>
 */
public final class BillingFlow implements Serializable {

    private static final long serialVersionUID = 1L;

    private final BillingFlowId id;
    private final BillingMessageId msgId;
    private final AccountId accountId;
    private final BillingAmount amount;
    private final BusinessIdentity businessIdentity;
    private final LocalDateTime createTime;
    private final LocalDateTime receiveTime;

    private BillingFlow(Builder builder) {
        this.id = BillingFlowId.of(builder.id);
        this.msgId = BillingMessageId.of(builder.msgId);
        this.accountId = AccountId.of(builder.accountId);
        this.amount = BillingAmount.of(builder.amount);
        this.businessIdentity = BusinessIdentity.of(builder.bizType, builder.bizId);
        this.createTime = requireTime(builder.createTime, "createTime");
        this.receiveTime = requireTime(builder.receiveTime, "receiveTime");
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * 保留显式校验入口，便于仓储、测试或未来批处理链路统一调用。
     */
    public void validate() {
        requireTime(createTime, "createTime");
        requireTime(receiveTime, "receiveTime");
    }

    public boolean isCredit() {
        return amount.isCredit();
    }

    public boolean isDebit() {
        return amount.isDebit();
    }

    public BillingFlowId getBillingFlowId() {
        return id;
    }

    public BillingMessageId getBillingMessageId() {
        return msgId;
    }

    public AccountId getAccountIdValue() {
        return accountId;
    }

    public BillingAmount getBillingAmount() {
        return amount;
    }

    public BusinessIdentity getBusinessIdentity() {
        return businessIdentity;
    }

    public Long getId() {
        return id.value();
    }

    public Long getMsgId() {
        return msgId.value();
    }

    public Long getAccountId() {
        return accountId.value();
    }

    public BigDecimal getAmount() {
        return amount.value();
    }

    public String getBizType() {
        return businessIdentity.getBizType();
    }

    public String getBizId() {
        return businessIdentity.getBizId();
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public LocalDateTime getReceiveTime() {
        return receiveTime;
    }

    private static LocalDateTime requireTime(LocalDateTime value, String fieldName) {
        if (value == null) {
            throw new InvalidBillingFlowException(fieldName + " must not be null");
        }
        return value;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof BillingFlow)) {
            return false;
        }
        BillingFlow that = (BillingFlow) object;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "BillingFlow{"
                + "id=" + id
                + ", msgId=" + msgId
                + ", accountId=" + accountId
                + ", amount=" + amount
                + ", businessIdentity=" + businessIdentity
                + ", createTime=" + createTime
                + ", receiveTime=" + receiveTime
                + '}';
    }

    public static final class Builder {

        private Long id;
        private Long msgId;
        private Long accountId;
        private BigDecimal amount;
        private String bizType;
        private String bizId;
        private LocalDateTime createTime;
        private LocalDateTime receiveTime;

        private Builder() {
        }

        public Builder id(Long id) {
            this.id = id;
            return this;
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

        public Builder receiveTime(LocalDateTime receiveTime) {
            this.receiveTime = receiveTime;
            return this;
        }

        public BillingFlow build() {
            return new BillingFlow(this);
        }
    }
}

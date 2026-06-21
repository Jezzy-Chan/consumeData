package com.acme.billing.domain.model.valueobject;

import com.acme.billing.domain.exception.InvalidBillingFlowException;
import java.io.Serializable;
import java.util.Objects;

/**
 * 全局消息 ID 值对象。
 */
public final class BillingMessageId implements Serializable {

    private static final long serialVersionUID = 1L;

    private final Long value;

    private BillingMessageId(Long value) {
        if (value == null || value <= 0L) {
            throw new InvalidBillingFlowException("msgId must be positive");
        }
        this.value = value;
    }

    public static BillingMessageId of(Long value) {
        return new BillingMessageId(value);
    }

    public Long value() {
        return value;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof BillingMessageId)) {
            return false;
        }
        BillingMessageId that = (BillingMessageId) object;
        return Objects.equals(value, that.value);
    }

    @Override
    public int hashCode() {
        return Objects.hash(value);
    }

    @Override
    public String toString() {
        return String.valueOf(value);
    }
}

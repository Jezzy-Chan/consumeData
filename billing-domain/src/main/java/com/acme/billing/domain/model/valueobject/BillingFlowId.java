package com.acme.billing.domain.model.valueobject;

import com.acme.billing.domain.exception.InvalidBillingFlowException;
import java.io.Serializable;
import java.util.Objects;

/**
 * 计费流水主键 ID 值对象。
 */
public final class BillingFlowId implements Serializable {

    private static final long serialVersionUID = 1L;

    private final Long value;

    private BillingFlowId(Long value) {
        if (value == null || value <= 0L) {
            throw new InvalidBillingFlowException("id must be positive");
        }
        this.value = value;
    }

    public static BillingFlowId of(Long value) {
        return new BillingFlowId(value);
    }

    public Long value() {
        return value;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof BillingFlowId)) {
            return false;
        }
        BillingFlowId that = (BillingFlowId) object;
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

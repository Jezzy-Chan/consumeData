package com.acme.billing.domain.model.valueobject;

import com.acme.billing.domain.exception.InvalidBillingFlowException;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * 计费金额值对象。
 */
public final class BillingAmount implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final int MAX_AMOUNT_SCALE = 6;

    private final BigDecimal value;

    private BillingAmount(BigDecimal value) {
        if (value == null) {
            throw new InvalidBillingFlowException("amount must not be null");
        }
        if (BigDecimal.ZERO.compareTo(value) == 0) {
            throw new InvalidBillingFlowException("amount must not be zero");
        }
        if (value.scale() > MAX_AMOUNT_SCALE) {
            throw new InvalidBillingFlowException("amount scale must be less than or equal to " + MAX_AMOUNT_SCALE);
        }
        this.value = value;
    }

    public static BillingAmount of(BigDecimal value) {
        return new BillingAmount(value);
    }

    public BigDecimal value() {
        return value;
    }

    public boolean isCredit() {
        return value.compareTo(BigDecimal.ZERO) > 0;
    }

    public boolean isDebit() {
        return value.compareTo(BigDecimal.ZERO) < 0;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof BillingAmount)) {
            return false;
        }
        BillingAmount that = (BillingAmount) object;
        return Objects.equals(value, that.value);
    }

    @Override
    public int hashCode() {
        return Objects.hash(value);
    }

    @Override
    public String toString() {
        return value.toPlainString();
    }
}

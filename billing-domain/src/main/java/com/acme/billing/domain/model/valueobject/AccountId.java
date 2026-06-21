package com.acme.billing.domain.model.valueobject;

import com.acme.billing.domain.exception.InvalidBillingFlowException;
import java.io.Serializable;
import java.util.Objects;

/**
 * 账户 ID 值对象，也是分库分表 hash 路由键。
 */
public final class AccountId implements Serializable {

    private static final long serialVersionUID = 1L;

    private final Long value;

    private AccountId(Long value) {
        if (value == null || value <= 0L) {
            throw new InvalidBillingFlowException("accountId must be positive");
        }
        this.value = value;
    }

    public static AccountId of(Long value) {
        return new AccountId(value);
    }

    public Long value() {
        return value;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof AccountId)) {
            return false;
        }
        AccountId accountId = (AccountId) object;
        return Objects.equals(value, accountId.value);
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

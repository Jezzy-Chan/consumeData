package com.acme.billing.domain.exception;

/**
 * 计费流水不满足领域不变量异常。
 */
public class InvalidBillingFlowException extends BillingDomainException {

    private static final long serialVersionUID = 1L;

    public InvalidBillingFlowException(String message) {
        super(message);
    }
}

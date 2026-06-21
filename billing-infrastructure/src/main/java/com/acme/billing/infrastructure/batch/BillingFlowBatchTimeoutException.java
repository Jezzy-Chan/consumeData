package com.acme.billing.infrastructure.batch;

/**
 * Raised when the caller waits too long for a batch persistence result.
 */
public class BillingFlowBatchTimeoutException extends BillingFlowBatchException {

    private static final long serialVersionUID = 1L;

    public BillingFlowBatchTimeoutException(String message, Throwable cause) {
        super(message, cause, false);
    }
}

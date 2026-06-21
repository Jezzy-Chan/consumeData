package com.acme.billing.infrastructure.batch;

/**
 * Raised when the local bounded queue cannot accept more messages.
 */
public class BillingFlowBufferRejectedException extends BillingFlowBatchException {

    private static final long serialVersionUID = 1L;

    public BillingFlowBufferRejectedException(String message) {
        super(message, true);
    }
}

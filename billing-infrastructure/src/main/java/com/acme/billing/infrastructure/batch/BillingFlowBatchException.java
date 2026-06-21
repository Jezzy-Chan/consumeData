package com.acme.billing.infrastructure.batch;

/**
 * Base exception for local batch engine failures.
 */
public class BillingFlowBatchException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final boolean releaseReservation;

    public BillingFlowBatchException(String message, boolean releaseReservation) {
        super(message);
        this.releaseReservation = releaseReservation;
    }

    public BillingFlowBatchException(String message, Throwable cause, boolean releaseReservation) {
        super(message, cause);
        this.releaseReservation = releaseReservation;
    }

    public boolean isReleaseReservation() {
        return releaseReservation;
    }
}

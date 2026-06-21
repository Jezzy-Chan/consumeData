package com.acme.billing.infrastructure.wal;

/**
 * WAL record status.
 */
public enum BillingFlowWalStatus {
    APPEND,
    COMMITTED,
    DUPLICATE,
    FAILED,
    ABORTED
}

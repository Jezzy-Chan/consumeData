package com.acme.billing.infrastructure.wal;

/**
 * Handle returned by a WAL append operation.
 */
public final class BillingFlowWalHandle {

    private final String walId;
    private final Long msgId;
    private final boolean enabled;

    private BillingFlowWalHandle(String walId, Long msgId, boolean enabled) {
        this.walId = walId;
        this.msgId = msgId;
        this.enabled = enabled;
    }

    public static BillingFlowWalHandle enabled(String walId, Long msgId) {
        return new BillingFlowWalHandle(walId, msgId, true);
    }

    public static BillingFlowWalHandle disabled(Long msgId) {
        return new BillingFlowWalHandle(null, msgId, false);
    }

    public String getWalId() {
        return walId;
    }

    public Long getMsgId() {
        return msgId;
    }

    public boolean isEnabled() {
        return enabled;
    }
}

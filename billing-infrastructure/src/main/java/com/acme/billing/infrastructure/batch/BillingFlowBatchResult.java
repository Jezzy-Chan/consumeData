package com.acme.billing.infrastructure.batch;

/**
 * Per-message result returned by the local batch engine.
 */
public final class BillingFlowBatchResult {

    private final Status status;
    private final Long billingFlowId;
    private final Long msgId;

    private BillingFlowBatchResult(Status status, Long billingFlowId, Long msgId) {
        this.status = status;
        this.billingFlowId = billingFlowId;
        this.msgId = msgId;
    }

    public static BillingFlowBatchResult created(Long billingFlowId, Long msgId) {
        return new BillingFlowBatchResult(Status.CREATED, billingFlowId, msgId);
    }

    public static BillingFlowBatchResult duplicate(Long msgId) {
        return new BillingFlowBatchResult(Status.DUPLICATE, null, msgId);
    }

    public boolean isCreated() {
        return Status.CREATED == status;
    }

    public boolean isDuplicate() {
        return Status.DUPLICATE == status;
    }

    public Status getStatus() {
        return status;
    }

    public Long getBillingFlowId() {
        return billingFlowId;
    }

    public Long getMsgId() {
        return msgId;
    }

    public enum Status {
        CREATED,
        DUPLICATE
    }
}

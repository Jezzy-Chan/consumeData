package com.acme.billing.application.result;

import java.io.Serializable;

/**
 * 创建计费流水用例结果。
 */
public final class BillingFlowCreateResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private final Status status;
    private final Long billingFlowId;
    private final Long msgId;

    private BillingFlowCreateResult(Status status, Long billingFlowId, Long msgId) {
        this.status = status;
        this.billingFlowId = billingFlowId;
        this.msgId = msgId;
    }

    public static BillingFlowCreateResult created(Long billingFlowId, Long msgId) {
        return new BillingFlowCreateResult(Status.CREATED, billingFlowId, msgId);
    }

    public static BillingFlowCreateResult duplicate(Long msgId) {
        return new BillingFlowCreateResult(Status.DUPLICATE, null, msgId);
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
        /**
         * 新流水已写入。
         */
        CREATED,

        /**
         * 全局消息已存在，本次请求幂等收口。
         */
        DUPLICATE
    }
}

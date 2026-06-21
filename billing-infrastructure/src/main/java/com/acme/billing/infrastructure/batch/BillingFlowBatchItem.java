package com.acme.billing.infrastructure.batch;

import com.acme.billing.application.command.BillingFlowCreateCommand;
import com.acme.billing.domain.model.BillingFlow;
import com.acme.billing.infrastructure.idempotency.RedisIdempotencyReservation;
import com.acme.billing.infrastructure.wal.BillingFlowWalHandle;
import java.util.concurrent.CompletableFuture;

/**
 * A single message inside the local micro-batch buffer.
 */
final class BillingFlowBatchItem {

    private final BillingFlowCreateCommand command;
    private final RedisIdempotencyReservation reservation;
    private final String traceId;
    private final String rocketMsgId;
    private final String keys;
    private final BillingFlowWalHandle walHandle;
    private final long enqueueNanoTime;
    private final CompletableFuture<BillingFlowBatchResult> future = new CompletableFuture<BillingFlowBatchResult>();

    private BillingFlow billingFlow;

    BillingFlowBatchItem(BillingFlowCreateCommand command, RedisIdempotencyReservation reservation,
            String traceId, String rocketMsgId, String keys, BillingFlowWalHandle walHandle) {
        this.command = command;
        this.reservation = reservation;
        this.traceId = traceId;
        this.rocketMsgId = rocketMsgId;
        this.keys = keys;
        this.walHandle = walHandle;
        this.enqueueNanoTime = System.nanoTime();
    }

    BillingFlowCreateCommand getCommand() {
        return command;
    }

    RedisIdempotencyReservation getReservation() {
        return reservation;
    }

    String getTraceId() {
        return traceId;
    }

    String getRocketMsgId() {
        return rocketMsgId;
    }

    String getKeys() {
        return keys;
    }

    BillingFlowWalHandle getWalHandle() {
        return walHandle;
    }

    long getEnqueueNanoTime() {
        return enqueueNanoTime;
    }

    CompletableFuture<BillingFlowBatchResult> getFuture() {
        return future;
    }

    BillingFlow getBillingFlow() {
        return billingFlow;
    }

    void setBillingFlow(BillingFlow billingFlow) {
        this.billingFlow = billingFlow;
    }
}

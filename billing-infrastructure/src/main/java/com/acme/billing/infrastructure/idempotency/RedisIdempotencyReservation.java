package com.acme.billing.infrastructure.idempotency;

/**
 * Redis idempotency reservation result.
 */
public final class RedisIdempotencyReservation {

    private final Status status;
    private final Long msgId;
    private final String key;
    private final String token;

    private RedisIdempotencyReservation(Status status, Long msgId, String key, String token) {
        this.status = status;
        this.msgId = msgId;
        this.key = key;
        this.token = token;
    }

    public static RedisIdempotencyReservation accepted(Long msgId, String key, String token) {
        return new RedisIdempotencyReservation(Status.ACCEPTED, msgId, key, token);
    }

    public static RedisIdempotencyReservation duplicate(Long msgId, String key) {
        return new RedisIdempotencyReservation(Status.DUPLICATE, msgId, key, null);
    }

    public static RedisIdempotencyReservation inProgress(Long msgId, String key) {
        return new RedisIdempotencyReservation(Status.IN_PROGRESS, msgId, key, null);
    }

    public static RedisIdempotencyReservation bypassed(Long msgId) {
        return new RedisIdempotencyReservation(Status.BYPASSED, msgId, null, null);
    }

    public boolean isAccepted() {
        return Status.ACCEPTED == status;
    }

    public boolean isDuplicate() {
        return Status.DUPLICATE == status;
    }

    public boolean isInProgress() {
        return Status.IN_PROGRESS == status;
    }

    public boolean isBypassed() {
        return Status.BYPASSED == status;
    }

    public Status getStatus() {
        return status;
    }

    public Long getMsgId() {
        return msgId;
    }

    public String getKey() {
        return key;
    }

    public String getToken() {
        return token;
    }

    public enum Status {
        ACCEPTED,
        DUPLICATE,
        IN_PROGRESS,
        BYPASSED
    }
}

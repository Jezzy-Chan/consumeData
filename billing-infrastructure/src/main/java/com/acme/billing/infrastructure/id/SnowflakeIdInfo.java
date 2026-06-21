package com.acme.billing.infrastructure.id;

import java.time.Instant;

/**
 * Snowflake ID 解析结果。
 */
public final class SnowflakeIdInfo {

    private final long id;
    private final Instant timestamp;
    private final long dataCenterId;
    private final long workerId;
    private final long sequence;

    public SnowflakeIdInfo(long id, Instant timestamp, long dataCenterId, long workerId, long sequence) {
        this.id = id;
        this.timestamp = timestamp;
        this.dataCenterId = dataCenterId;
        this.workerId = workerId;
        this.sequence = sequence;
    }

    public long getId() {
        return id;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public long getDataCenterId() {
        return dataCenterId;
    }

    public long getWorkerId() {
        return workerId;
    }

    public long getSequence() {
        return sequence;
    }
}

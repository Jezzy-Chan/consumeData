package com.acme.billing.infrastructure.id;

import java.time.Instant;
import org.springframework.stereotype.Component;

/**
 * Snowflake ID 解析器。
 */
@Component
public class SnowflakeIdInspector {

    private static final long EPOCH_MILLIS = 1704067200000L;
    private static final long WORKER_ID_BITS = 5L;
    private static final long SEQUENCE_BITS = 12L;

    private static final long WORKER_ID_SHIFT = SEQUENCE_BITS;
    private static final long DATA_CENTER_ID_SHIFT = SEQUENCE_BITS + WORKER_ID_BITS;
    private static final long TIMESTAMP_LEFT_SHIFT = SEQUENCE_BITS + WORKER_ID_BITS + 5L;
    private static final long SEQUENCE_MASK = ~(-1L << SEQUENCE_BITS);
    private static final long WORKER_ID_MASK = ~(-1L << WORKER_ID_BITS);
    private static final long DATA_CENTER_ID_MASK = WORKER_ID_MASK;

    public SnowflakeIdInfo parse(long id) {
        if (id <= 0L) {
            throw new IllegalArgumentException("snowflake id must be positive");
        }
        long timestampMillis = (id >> TIMESTAMP_LEFT_SHIFT) + EPOCH_MILLIS;
        long dataCenterId = (id >> DATA_CENTER_ID_SHIFT) & DATA_CENTER_ID_MASK;
        long workerId = (id >> WORKER_ID_SHIFT) & WORKER_ID_MASK;
        long sequence = id & SEQUENCE_MASK;
        return new SnowflakeIdInfo(id, Instant.ofEpochMilli(timestampMillis), dataCenterId, workerId, sequence);
    }
}

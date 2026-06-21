package com.acme.billing.infrastructure.id;

import com.acme.billing.application.port.IdGenerator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Snowflake ID 生成器。
 *
 * <p>位分配：1 位符号位 + 41 位毫秒时间戳 + 5 位数据中心 + 5 位机器号 + 12 位序列号。</p>
 */
@Component
public class SnowflakeIdGenerator implements IdGenerator {

    private static final long EPOCH_MILLIS = 1704067200000L;
    private static final long WORKER_ID_BITS = 5L;
    private static final long DATA_CENTER_ID_BITS = 5L;
    private static final long SEQUENCE_BITS = 12L;

    private static final long MAX_WORKER_ID = ~(-1L << WORKER_ID_BITS);
    private static final long MAX_DATA_CENTER_ID = ~(-1L << DATA_CENTER_ID_BITS);
    private static final long WORKER_ID_SHIFT = SEQUENCE_BITS;
    private static final long DATA_CENTER_ID_SHIFT = SEQUENCE_BITS + WORKER_ID_BITS;
    private static final long TIMESTAMP_LEFT_SHIFT = SEQUENCE_BITS + WORKER_ID_BITS + DATA_CENTER_ID_BITS;
    private static final long SEQUENCE_MASK = ~(-1L << SEQUENCE_BITS);
    private static final long MAX_TOLERATE_BACKWARD_MILLIS = 5L;

    private final long workerId;
    private final long dataCenterId;

    private long sequence;
    private long lastTimestamp = -1L;

    public SnowflakeIdGenerator(
            @Value("${billing.snowflake.worker-id:0}") long workerId,
            @Value("${billing.snowflake.data-center-id:0}") long dataCenterId) {
        if (workerId < 0 || workerId > MAX_WORKER_ID) {
            throw new IllegalArgumentException("workerId must between 0 and " + MAX_WORKER_ID);
        }
        if (dataCenterId < 0 || dataCenterId > MAX_DATA_CENTER_ID) {
            throw new IllegalArgumentException("dataCenterId must between 0 and " + MAX_DATA_CENTER_ID);
        }
        this.workerId = workerId;
        this.dataCenterId = dataCenterId;
    }

    @Override
    public synchronized long nextId() {
        long currentTimestamp = currentTimeMillis();
        if (currentTimestamp < lastTimestamp) {
            currentTimestamp = handleClockBackwards(currentTimestamp);
        }
        if (currentTimestamp == lastTimestamp) {
            sequence = (sequence + 1) & SEQUENCE_MASK;
            if (sequence == 0L) {
                currentTimestamp = waitUntilNextMillis(lastTimestamp);
            }
        } else {
            sequence = 0L;
        }
        lastTimestamp = currentTimestamp;
        return ((currentTimestamp - EPOCH_MILLIS) << TIMESTAMP_LEFT_SHIFT)
                | (dataCenterId << DATA_CENTER_ID_SHIFT)
                | (workerId << WORKER_ID_SHIFT)
                | sequence;
    }

    private long handleClockBackwards(long currentTimestamp) {
        long offset = lastTimestamp - currentTimestamp;
        if (offset <= MAX_TOLERATE_BACKWARD_MILLIS) {
            try {
                Thread.sleep(offset << 1);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("snowflake generator interrupted when waiting clock recovery", exception);
            }
            long retryTimestamp = currentTimeMillis();
            if (retryTimestamp >= lastTimestamp) {
                return retryTimestamp;
            }
        }
        throw new IllegalStateException("clock moved backwards, refused to generate id for " + offset + " ms");
    }

    private long waitUntilNextMillis(long lastTimestampValue) {
        long timestamp = currentTimeMillis();
        while (timestamp <= lastTimestampValue) {
            timestamp = currentTimeMillis();
        }
        return timestamp;
    }

    private long currentTimeMillis() {
        return System.currentTimeMillis();
    }
}

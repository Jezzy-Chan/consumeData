package com.acme.billing.infrastructure.batch;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Local micro-batch engine configuration.
 */
@Component
@ConfigurationProperties(prefix = "billing.batch")
public class BillingFlowBatchProperties {

    private int queueCapacity = 200000;
    private int workerCount = Math.max(2, Runtime.getRuntime().availableProcessors());
    private int bulkSize = 500;
    private long flushIntervalMillis = 50L;
    private long enqueueTimeoutMillis = 100L;
    private long persistTimeoutMillis = 120000L;
    private long workerPollTimeoutMillis = 100L;
    private long shutdownWaitMillis = 30000L;

    public int getQueueCapacity() {
        return queueCapacity;
    }

    public void setQueueCapacity(int queueCapacity) {
        this.queueCapacity = queueCapacity;
    }

    public int getWorkerCount() {
        return workerCount;
    }

    public void setWorkerCount(int workerCount) {
        this.workerCount = workerCount;
    }

    public int getBulkSize() {
        return bulkSize;
    }

    public void setBulkSize(int bulkSize) {
        this.bulkSize = bulkSize;
    }

    public long getFlushIntervalMillis() {
        return flushIntervalMillis;
    }

    public void setFlushIntervalMillis(long flushIntervalMillis) {
        this.flushIntervalMillis = flushIntervalMillis;
    }

    public long getEnqueueTimeoutMillis() {
        return enqueueTimeoutMillis;
    }

    public void setEnqueueTimeoutMillis(long enqueueTimeoutMillis) {
        this.enqueueTimeoutMillis = enqueueTimeoutMillis;
    }

    public long getPersistTimeoutMillis() {
        return persistTimeoutMillis;
    }

    public void setPersistTimeoutMillis(long persistTimeoutMillis) {
        this.persistTimeoutMillis = persistTimeoutMillis;
    }

    public long getWorkerPollTimeoutMillis() {
        return workerPollTimeoutMillis;
    }

    public void setWorkerPollTimeoutMillis(long workerPollTimeoutMillis) {
        this.workerPollTimeoutMillis = workerPollTimeoutMillis;
    }

    public long getShutdownWaitMillis() {
        return shutdownWaitMillis;
    }

    public void setShutdownWaitMillis(long shutdownWaitMillis) {
        this.shutdownWaitMillis = shutdownWaitMillis;
    }
}

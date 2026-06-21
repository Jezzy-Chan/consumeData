package com.acme.billing.infrastructure.idempotency;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Redis pre-idempotency configuration.
 */
@Component
@ConfigurationProperties(prefix = "billing.idempotency.redis")
public class RedisIdempotencyProperties {

    private boolean enabled = true;
    private String keyPrefix = "billing:flow:idempotency:";
    private Duration doneTtl = Duration.ofHours(24L);
    private Duration processingTtl = Duration.ofMinutes(5L);
    private boolean leaseRenewEnabled = true;
    private Duration leaseRenewInterval = Duration.ofMinutes(1L);

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getKeyPrefix() {
        return keyPrefix;
    }

    public void setKeyPrefix(String keyPrefix) {
        this.keyPrefix = keyPrefix;
    }

    public Duration getDoneTtl() {
        return doneTtl;
    }

    public void setDoneTtl(Duration doneTtl) {
        this.doneTtl = doneTtl;
    }

    public Duration getProcessingTtl() {
        return processingTtl;
    }

    public void setProcessingTtl(Duration processingTtl) {
        this.processingTtl = processingTtl;
    }

    public boolean isLeaseRenewEnabled() {
        return leaseRenewEnabled;
    }

    public void setLeaseRenewEnabled(boolean leaseRenewEnabled) {
        this.leaseRenewEnabled = leaseRenewEnabled;
    }

    public Duration getLeaseRenewInterval() {
        return leaseRenewInterval;
    }

    public void setLeaseRenewInterval(Duration leaseRenewInterval) {
        this.leaseRenewInterval = leaseRenewInterval;
    }
}

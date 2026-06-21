package com.acme.billing.infrastructure.idempotency;

import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

/**
 * Redis based hot-duplicate shielding.
 *
 * <p>Redis is a lease-style pre-filter only. MySQL uk_global_msg_id remains the final financial-grade idempotency line.</p>
 */
@Component
public class RedisPreIdempotencyService implements SmartLifecycle {

    private static final Logger LOGGER = LoggerFactory.getLogger(RedisPreIdempotencyService.class);
    private static final String DONE_VALUE = "DONE";
    private static final String PROCESSING_PREFIX = "PROCESSING:";
    private static final long REDIS_ERROR_LOG_INTERVAL_MILLIS = TimeUnit.MINUTES.toMillis(1L);

    private final StringRedisTemplate redisTemplate;
    private final RedisIdempotencyProperties properties;
    private final DefaultRedisScript<Long> releaseScript;
    private final DefaultRedisScript<Long> markDoneScript;
    private final DefaultRedisScript<Long> renewScript;
    private final ConcurrentMap<String, RedisIdempotencyReservation> activeLeases =
            new ConcurrentHashMap<String, RedisIdempotencyReservation>();
    private final ScheduledExecutorService renewExecutor;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicLong lastRedisErrorLogMillis = new AtomicLong(0L);

    public RedisPreIdempotencyService(StringRedisTemplate redisTemplate, RedisIdempotencyProperties properties) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
        this.releaseScript = new DefaultRedisScript<Long>(
                "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
                Long.class);
        this.markDoneScript = new DefaultRedisScript<Long>(
                "if redis.call('get', KEYS[1]) == ARGV[1] then "
                        + "redis.call('set', KEYS[1], ARGV[2], 'PX', ARGV[3]); return 1 "
                        + "elseif redis.call('get', KEYS[1]) == ARGV[2] then return 1 "
                        + "else return 0 end",
                Long.class);
        this.renewScript = new DefaultRedisScript<Long>(
                "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('pexpire', KEYS[1], ARGV[2]) "
                        + "else return 0 end",
                Long.class);
        this.renewExecutor = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
            private final AtomicInteger sequence = new AtomicInteger(0);

            @Override
            public Thread newThread(Runnable runnable) {
                Thread thread = new Thread(runnable, "billing-redis-idempotency-renew-"
                        + sequence.incrementAndGet());
                thread.setDaemon(true);
                return thread;
            }
        });
    }

    public RedisIdempotencyReservation tryReserve(Long msgId, String traceId) {
        if (!properties.isEnabled()) {
            return RedisIdempotencyReservation.bypassed(msgId);
        }
        String key = properties.getKeyPrefix() + msgId;
        String token = traceId + ":" + UUID.randomUUID().toString();
        String processingValue = processingValue(token);
        try {
            Boolean acquired = redisTemplate.opsForValue().setIfAbsent(key, processingValue, properties.getProcessingTtl());
            if (Boolean.TRUE.equals(acquired)) {
                RedisIdempotencyReservation reservation = RedisIdempotencyReservation.accepted(msgId, key, token);
                watch(reservation);
                return reservation;
            }
            String currentValue = redisTemplate.opsForValue().get(key);
            if (DONE_VALUE.equals(currentValue)) {
                return RedisIdempotencyReservation.duplicate(msgId, key);
            }
            return RedisIdempotencyReservation.inProgress(msgId, key);
        } catch (RuntimeException exception) {
            logRedisError("redis pre-idempotency unavailable, fallback to db unique key, msgId=" + msgId, exception);
            return RedisIdempotencyReservation.bypassed(msgId);
        }
    }

    public void markDone(RedisIdempotencyReservation reservation) {
        if (reservation == null || reservation.isBypassed() || reservation.isInProgress()) {
            return;
        }
        unwatch(reservation);
        try {
            Long result = redisTemplate.execute(markDoneScript, Collections.singletonList(reservation.getKey()),
                    processingValue(reservation.getToken()), DONE_VALUE, String.valueOf(properties.getDoneTtl().toMillis()));
            if (!Long.valueOf(1L).equals(result)) {
                LOGGER.warn("mark redis idempotency done skipped because lease token changed, msgId={}",
                        reservation.getMsgId());
            }
        } catch (RuntimeException exception) {
            logRedisError("mark redis idempotency done failed, msgId=" + reservation.getMsgId(), exception);
        }
    }

    public void release(RedisIdempotencyReservation reservation) {
        if (reservation == null || !reservation.isAccepted()) {
            return;
        }
        unwatch(reservation);
        try {
            redisTemplate.execute(releaseScript, Collections.singletonList(reservation.getKey()),
                    processingValue(reservation.getToken()));
        } catch (RuntimeException exception) {
            logRedisError("release redis idempotency reservation failed, msgId=" + reservation.getMsgId(), exception);
        }
    }

    @Override
    public void start() {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        if (properties.isEnabled() && properties.isLeaseRenewEnabled()) {
            long intervalMillis = Math.max(1000L, properties.getLeaseRenewInterval().toMillis());
            renewExecutor.scheduleWithFixedDelay(new Runnable() {
                @Override
                public void run() {
                    renewActiveLeases();
                }
            }, intervalMillis, intervalMillis, TimeUnit.MILLISECONDS);
        }
    }

    @Override
    public void stop() {
        if (!running.compareAndSet(true, false)) {
            return;
        }
        renewExecutor.shutdownNow();
        activeLeases.clear();
    }

    @Override
    public void stop(Runnable callback) {
        stop();
        callback.run();
    }

    @Override
    public boolean isRunning() {
        return running.get();
    }

    @Override
    public boolean isAutoStartup() {
        return true;
    }

    @Override
    public int getPhase() {
        return Integer.MAX_VALUE - 2000;
    }

    private void watch(RedisIdempotencyReservation reservation) {
        if (properties.isLeaseRenewEnabled() && reservation != null && reservation.isAccepted()) {
            activeLeases.put(reservation.getKey(), reservation);
        }
    }

    private void unwatch(RedisIdempotencyReservation reservation) {
        if (reservation != null && reservation.getKey() != null) {
            activeLeases.remove(reservation.getKey());
        }
    }

    private void renewActiveLeases() {
        if (activeLeases.isEmpty()) {
            return;
        }
        String ttlMillis = String.valueOf(properties.getProcessingTtl().toMillis());
        for (RedisIdempotencyReservation reservation : activeLeases.values()) {
            try {
                Long result = redisTemplate.execute(renewScript, Collections.singletonList(reservation.getKey()),
                        processingValue(reservation.getToken()), ttlMillis);
                if (!Long.valueOf(1L).equals(result)) {
                    activeLeases.remove(reservation.getKey());
                    LOGGER.warn("redis idempotency lease renew skipped because lease token changed, msgId={}",
                            reservation.getMsgId());
                }
            } catch (RuntimeException exception) {
                logRedisError("renew redis idempotency lease failed, msgId=" + reservation.getMsgId(), exception);
            }
        }
    }

    private String processingValue(String token) {
        return PROCESSING_PREFIX + token;
    }

    private void logRedisError(String message, RuntimeException exception) {
        long nowMillis = System.currentTimeMillis();
        long lastMillis = lastRedisErrorLogMillis.get();
        if (nowMillis - lastMillis <= REDIS_ERROR_LOG_INTERVAL_MILLIS) {
            return;
        }
        if (lastRedisErrorLogMillis.compareAndSet(lastMillis, nowMillis)) {
            LOGGER.warn(message, exception);
        }
    }
}

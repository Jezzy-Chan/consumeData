package com.acme.billing.infrastructure.mq;

import com.acme.billing.application.command.BillingFlowCreateCommand;
import com.acme.billing.domain.exception.BillingDomainException;
import com.acme.billing.infrastructure.batch.BillingFlowBatchException;
import com.acme.billing.infrastructure.batch.BillingFlowBatchProcessor;
import com.acme.billing.infrastructure.batch.BillingFlowBatchResult;
import com.acme.billing.infrastructure.id.SnowflakeIdInfo;
import com.acme.billing.infrastructure.id.SnowflakeIdInspector;
import com.acme.billing.infrastructure.idempotency.RedisIdempotencyReservation;
import com.acme.billing.infrastructure.idempotency.RedisPreIdempotencyService;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.annotation.ConsumeMode;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * RocketMQ listener for high-throughput billing flow persistence.
 *
 * <p>Flow: deserialize -> Redis pre-idempotency reservation -> local micro-batch queue -> wait persisted result -> ACK.
 * The listener never ACKs a message before the batch worker completes DB persistence.</p>
 */
@Component
@ConditionalOnProperty(name = "billing.mq.enabled", havingValue = "true")
@RocketMQMessageListener(
        topic = "${billing.mq.topic:billing-flow-topic}",
        consumerGroup = "${billing.mq.consumer-group:billing-flow-persist-consumer}",
        selectorExpression = "${billing.mq.tags:*}",
        consumeMode = ConsumeMode.CONCURRENTLY,
        consumeThreadNumber = 64,
        consumeThreadMax = 256,
        maxReconsumeTimes = 16
)
public class BillingFlowRocketMqListener implements RocketMQListener<MessageExt> {

    private static final Logger LOGGER = LoggerFactory.getLogger(BillingFlowRocketMqListener.class);

    private static final long METRIC_LOG_INTERVAL_MILLIS = TimeUnit.MINUTES.toMillis(1L);
    private static final long WARN_SNOWFLAKE_DRIFT_MILLIS = TimeUnit.DAYS.toMillis(1L);

    private final BillingFlowMessageConverter messageConverter;
    private final BillingFlowBatchProcessor batchProcessor;
    private final RedisPreIdempotencyService idempotencyService;
    private final SnowflakeIdInspector snowflakeIdInspector;

    private final LongAdder successCounter = new LongAdder();
    private final LongAdder redisDuplicateCounter = new LongAdder();
    private final LongAdder dbDuplicateCounter = new LongAdder();
    private final LongAdder inProgressCounter = new LongAdder();
    private final LongAdder invalidCounter = new LongAdder();
    private final LongAdder retryCounter = new LongAdder();
    private final AtomicLong lastMetricLogMillis = new AtomicLong(System.currentTimeMillis());
    private final AtomicLong lastSnowflakeWarnMillis = new AtomicLong(0L);

    public BillingFlowRocketMqListener(BillingFlowMessageConverter messageConverter,
            BillingFlowBatchProcessor batchProcessor,
            RedisPreIdempotencyService idempotencyService,
            SnowflakeIdInspector snowflakeIdInspector) {
        this.messageConverter = messageConverter;
        this.batchProcessor = batchProcessor;
        this.idempotencyService = idempotencyService;
        this.snowflakeIdInspector = snowflakeIdInspector;
    }

    @Override
    public void onMessage(MessageExt messageExt) {
        BillingFlowCreateCommand command = null;
        String traceId = resolveTraceId(messageExt);
        putMdc(messageExt, traceId);
        try {
            command = messageConverter.toCommand(messageExt);
            SnowflakeIdInfo msgIdInfo = snowflakeIdInspector.parse(command.getMsgId());
            warnIfSnowflakeTimestampAbnormal(command.getMsgId(), msgIdInfo);

            RedisIdempotencyReservation reservation = idempotencyService.tryReserve(command.getMsgId(), traceId);
            if (reservation.isDuplicate()) {
                redisDuplicateCounter.increment();
                logDuplicateIfNecessary("redis", command.getMsgId(), messageExt);
                return;
            }
            if (reservation.isInProgress()) {
                inProgressCounter.increment();
                throw new BillingFlowBatchException("billing flow is being processed by another consumer, msgId="
                        + command.getMsgId(), false);
            }

            BillingFlowBatchResult result = batchProcessor.submitAndWait(command, reservation, traceId,
                    messageExt.getMsgId(), messageExt.getKeys());
            if (result.isDuplicate()) {
                dbDuplicateCounter.increment();
                logDuplicateIfNecessary("db", result.getMsgId(), messageExt);
                return;
            }
            successCounter.increment();
        } catch (BillingDomainException | IllegalArgumentException exception) {
            invalidCounter.increment();
            LOGGER.warn("discard invalid billing message, rocketMsgId={}, keys={}, bodyPreview={}, reason={}",
                    messageExt.getMsgId(), messageExt.getKeys(), messageConverter.bodyPreview(messageExt),
                    exception.getMessage());
        } catch (BillingFlowBatchException exception) {
            retryCounter.increment();
            if (shouldLogRetry(messageExt.getReconsumeTimes())) {
                LOGGER.error("consume billing message failed in batch engine, will retry, rocketMsgId={}, keys={}, "
                                + "reconsumeTimes={}, msgId={}, releaseReservation={}",
                        messageExt.getMsgId(), messageExt.getKeys(), messageExt.getReconsumeTimes(),
                        command == null ? null : command.getMsgId(), exception.isReleaseReservation(), exception);
            }
            throw exception;
        } catch (RuntimeException exception) {
            retryCounter.increment();
            if (shouldLogRetry(messageExt.getReconsumeTimes())) {
                LOGGER.error("consume billing message failed, will retry, rocketMsgId={}, keys={}, reconsumeTimes={}, msgId={}",
                        messageExt.getMsgId(), messageExt.getKeys(), messageExt.getReconsumeTimes(),
                        command == null ? null : command.getMsgId(), exception);
            }
            throw exception;
        } finally {
            logMetricsIfNecessary();
            clearMdc();
        }
    }

    private void warnIfSnowflakeTimestampAbnormal(Long msgId, SnowflakeIdInfo msgIdInfo) {
        long driftMillis = Math.abs(Duration.between(msgIdInfo.getTimestamp(), Instant.now()).toMillis());
        if (driftMillis <= WARN_SNOWFLAKE_DRIFT_MILLIS) {
            return;
        }
        long nowMillis = System.currentTimeMillis();
        long lastMillis = lastSnowflakeWarnMillis.get();
        if (nowMillis - lastMillis > METRIC_LOG_INTERVAL_MILLIS
                && lastSnowflakeWarnMillis.compareAndSet(lastMillis, nowMillis)) {
            LOGGER.warn("snowflake msgId timestamp drift too large, msgId={}, timestamp={}, dataCenterId={}, workerId={}, sequence={}",
                    msgId, msgIdInfo.getTimestamp(), msgIdInfo.getDataCenterId(), msgIdInfo.getWorkerId(),
                    msgIdInfo.getSequence());
        }
    }

    private void logDuplicateIfNecessary(String source, Long msgId, MessageExt messageExt) {
        if (LOGGER.isDebugEnabled()) {
            LOGGER.debug("duplicate billing message ignored, source={}, rocketMsgId={}, keys={}, msgId={}",
                    source, messageExt.getMsgId(), messageExt.getKeys(), msgId);
        }
    }

    private boolean shouldLogRetry(int reconsumeTimes) {
        return reconsumeTimes == 0
                || reconsumeTimes == 1
                || reconsumeTimes == 2
                || reconsumeTimes == 4
                || reconsumeTimes == 8
                || reconsumeTimes >= 15;
    }

    private void logMetricsIfNecessary() {
        long nowMillis = System.currentTimeMillis();
        long lastMillis = lastMetricLogMillis.get();
        if (nowMillis - lastMillis <= METRIC_LOG_INTERVAL_MILLIS) {
            return;
        }
        if (!lastMetricLogMillis.compareAndSet(lastMillis, nowMillis)) {
            return;
        }
        LOGGER.info("billing consumer metrics, success={}, redisDuplicate={}, dbDuplicate={}, inProgress={}, "
                        + "invalid={}, retry={}",
                successCounter.sumThenReset(), redisDuplicateCounter.sumThenReset(), dbDuplicateCounter.sumThenReset(),
                inProgressCounter.sumThenReset(), invalidCounter.sumThenReset(), retryCounter.sumThenReset());
    }

    private String resolveTraceId(MessageExt messageExt) {
        if (messageExt.getKeys() != null && !messageExt.getKeys().trim().isEmpty()) {
            return messageExt.getKeys().trim();
        }
        return messageExt.getMsgId();
    }

    private void putMdc(MessageExt messageExt, String traceId) {
        MDC.put("traceId", traceId);
        MDC.put("rocketMsgId", messageExt.getMsgId());
        if (messageExt.getKeys() != null) {
            MDC.put("rocketKeys", messageExt.getKeys());
        }
    }

    private void clearMdc() {
        MDC.remove("traceId");
        MDC.remove("rocketMsgId");
        MDC.remove("rocketKeys");
    }
}

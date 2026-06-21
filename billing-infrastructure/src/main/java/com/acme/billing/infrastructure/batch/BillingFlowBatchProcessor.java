package com.acme.billing.infrastructure.batch;

import com.acme.billing.application.command.BillingFlowCreateCommand;
import com.acme.billing.application.port.IdGenerator;
import com.acme.billing.domain.exception.DuplicateBillingFlowException;
import com.acme.billing.domain.model.BillingFlow;
import com.acme.billing.domain.repository.BillingFlowRepository;
import com.acme.billing.infrastructure.idempotency.RedisIdempotencyReservation;
import com.acme.billing.infrastructure.idempotency.RedisPreIdempotencyService;
import com.acme.billing.infrastructure.persistence.repository.BillingFlowBulkRepository;
import com.acme.billing.infrastructure.wal.BillingFlowLocalWal;
import com.acme.billing.infrastructure.wal.BillingFlowWalHandle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.SmartLifecycle;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

/**
 * High-throughput local micro-batch processor.
 *
 * <p>The caller waits for the item result before ACKing RocketMQ. This keeps the buffer asynchronous for database I/O
 * while avoiding ACK-before-persist data loss.</p>
 */
@Component
public class BillingFlowBatchProcessor implements SmartLifecycle {

    private static final Logger LOGGER = LoggerFactory.getLogger(BillingFlowBatchProcessor.class);
    private static final long METRIC_LOG_INTERVAL_MILLIS = TimeUnit.MINUTES.toMillis(1L);

    private final BillingFlowBatchProperties properties;
    private final IdGenerator idGenerator;
    private final BillingFlowBulkRepository bulkRepository;
    private final BillingFlowRepository singleRepository;
    private final RedisPreIdempotencyService idempotencyService;
    private final BillingFlowLocalWal localWal;
    private final ArrayBlockingQueue<BillingFlowBatchItem> queue;
    private final List<Thread> workers = new ArrayList<Thread>();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicInteger workerSequence = new AtomicInteger(0);
    private final AtomicLong lastMetricLogMillis = new AtomicLong(System.currentTimeMillis());
    private final LongAdder persistedCounter = new LongAdder();
    private final LongAdder duplicateCounter = new LongAdder();
    private final LongAdder failedCounter = new LongAdder();
    private final LongAdder batchCounter = new LongAdder();

    public BillingFlowBatchProcessor(BillingFlowBatchProperties properties,
            IdGenerator idGenerator,
            BillingFlowBulkRepository bulkRepository,
            BillingFlowRepository singleRepository,
            RedisPreIdempotencyService idempotencyService,
            BillingFlowLocalWal localWal) {
        this.properties = properties;
        this.idGenerator = idGenerator;
        this.bulkRepository = bulkRepository;
        this.singleRepository = singleRepository;
        this.idempotencyService = idempotencyService;
        this.localWal = localWal;
        this.queue = new ArrayBlockingQueue<BillingFlowBatchItem>(properties.getQueueCapacity());
    }

    public BillingFlowBatchResult submitAndWait(BillingFlowCreateCommand command,
            RedisIdempotencyReservation reservation,
            String traceId,
            String rocketMsgId,
            String keys) {
        BillingFlowWalHandle walHandle;
        try {
            walHandle = localWal.append(command, reservation, traceId, rocketMsgId, keys);
        } catch (RuntimeException exception) {
            idempotencyService.release(reservation);
            throw new BillingFlowBatchException("append billing flow local WAL failed, msgId=" + command.getMsgId(),
                    exception, true);
        }
        BillingFlowBatchItem item = new BillingFlowBatchItem(command, reservation, traceId, rocketMsgId, keys,
                walHandle);
        boolean offered;
        try {
            offered = queue.offer(item, properties.getEnqueueTimeoutMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            localWal.markFailed(walHandle, "interrupted while enqueue");
            idempotencyService.release(reservation);
            throw new BillingFlowBatchException("interrupted while enqueue billing flow, msgId=" + command.getMsgId(),
                    exception, true);
        }
        if (!offered) {
            localWal.markAborted(walHandle, "local buffer is full");
            idempotencyService.release(reservation);
            throw new BillingFlowBufferRejectedException("billing flow local buffer is full");
        }
        try {
            return awaitResult(item.getFuture(), command.getMsgId());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new BillingFlowBatchException("interrupted while waiting billing flow persist, msgId="
                    + command.getMsgId(), exception, false);
        }
    }

    @Override
    public void start() {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        for (int index = 0; index < properties.getWorkerCount(); index++) {
            Thread worker = new Thread(new Worker(), "billing-flow-batch-worker-" + workerSequence.incrementAndGet());
            worker.start();
            workers.add(worker);
        }
        LOGGER.info("billing flow batch processor started, workers={}, queueCapacity={}, bulkSize={}, flushIntervalMs={}",
                properties.getWorkerCount(), properties.getQueueCapacity(), properties.getBulkSize(),
                properties.getFlushIntervalMillis());
    }

    @Override
    public void stop() {
        if (!running.compareAndSet(true, false)) {
            return;
        }
        long deadlineMillis = System.currentTimeMillis() + properties.getShutdownWaitMillis();
        for (Thread worker : workers) {
            long waitMillis = deadlineMillis - System.currentTimeMillis();
            if (waitMillis <= 0L) {
                break;
            }
            try {
                worker.join(waitMillis);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        LOGGER.info("billing flow batch processor stopped, remainingQueueSize={}", queue.size());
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
        return Integer.MAX_VALUE - 1000;
    }

    private BillingFlowBatchResult awaitResult(CompletableFuture<BillingFlowBatchResult> future, Long msgId)
            throws InterruptedException {
        try {
            return future.get(properties.getPersistTimeoutMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException exception) {
            throw new BillingFlowBatchTimeoutException("wait billing flow batch persist timeout, msgId=" + msgId,
                    exception);
        } catch (ExecutionException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            }
            throw new BillingFlowBatchException("billing flow batch persist failed, msgId=" + msgId, cause, true);
        }
    }

    private final class Worker implements Runnable {

        @Override
        public void run() {
            while (running.get() || !queue.isEmpty()) {
                try {
                    List<BillingFlowBatchItem> batch = drainBatch();
                    if (!batch.isEmpty()) {
                        persistBatch(batch);
                    }
                } catch (InterruptedException exception) {
                    if (!running.get()) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                } catch (RuntimeException exception) {
                    LOGGER.error("billing flow batch worker unexpected error", exception);
                }
            }
        }
    }

    private List<BillingFlowBatchItem> drainBatch() throws InterruptedException {
        BillingFlowBatchItem first = queue.poll(properties.getWorkerPollTimeoutMillis(), TimeUnit.MILLISECONDS);
        if (first == null) {
            return new ArrayList<BillingFlowBatchItem>(0);
        }
        List<BillingFlowBatchItem> batch = new ArrayList<BillingFlowBatchItem>(properties.getBulkSize());
        batch.add(first);
        long deadlineNanoTime = System.nanoTime()
                + TimeUnit.MILLISECONDS.toNanos(properties.getFlushIntervalMillis());
        while (batch.size() < properties.getBulkSize()) {
            long remainingNanos = deadlineNanoTime - System.nanoTime();
            if (remainingNanos <= 0L) {
                break;
            }
            BillingFlowBatchItem item = queue.poll(remainingNanos, TimeUnit.NANOSECONDS);
            if (item == null) {
                break;
            }
            batch.add(item);
        }
        return batch;
    }

    private void persistBatch(List<BillingFlowBatchItem> batch) {
        String batchId = UUID.randomUUID().toString();
        MDC.put("batchId", batchId);
        try {
            Map<BillingFlowRoutingKey, List<BillingFlowBatchItem>> groupedItems = buildAndGroup(batch);
            for (List<BillingFlowBatchItem> groupItems : groupedItems.values()) {
                persistRouteGroup(groupItems);
            }
            batchCounter.increment();
            logMetricsIfNecessary();
        } finally {
            MDC.remove("batchId");
        }
    }

    private Map<BillingFlowRoutingKey, List<BillingFlowBatchItem>> buildAndGroup(List<BillingFlowBatchItem> batch) {
        Map<BillingFlowRoutingKey, List<BillingFlowBatchItem>> groupedItems =
                new LinkedHashMap<BillingFlowRoutingKey, List<BillingFlowBatchItem>>();
        for (BillingFlowBatchItem item : batch) {
            try {
                BillingFlow billingFlow = buildBillingFlow(item.getCommand());
                item.setBillingFlow(billingFlow);
                BillingFlowRoutingKey routingKey = BillingFlowRoutingKey.from(billingFlow);
                List<BillingFlowBatchItem> routeItems = groupedItems.get(routingKey);
                if (routeItems == null) {
                    routeItems = new ArrayList<BillingFlowBatchItem>();
                    groupedItems.put(routingKey, routeItems);
                }
                routeItems.add(item);
            } catch (RuntimeException exception) {
                completeInvalid(item, exception);
            }
        }
        return groupedItems;
    }

    private BillingFlow buildBillingFlow(BillingFlowCreateCommand command) {
        return BillingFlow.builder()
                .id(idGenerator.nextId())
                .msgId(command.getMsgId())
                .accountId(command.getAccountId())
                .amount(command.getAmount())
                .bizType(command.getBizType())
                .bizId(command.getBizId())
                .createTime(command.getCreateTime())
                .receiveTime(java.time.LocalDateTime.now())
                .build();
    }

    private void persistRouteGroup(List<BillingFlowBatchItem> groupItems) {
        List<BillingFlow> billingFlows = new ArrayList<BillingFlow>(groupItems.size());
        for (BillingFlowBatchItem item : groupItems) {
            billingFlows.add(item.getBillingFlow());
        }
        try {
            bulkRepository.saveBatch(billingFlows);
            for (BillingFlowBatchItem item : groupItems) {
                completeCreated(item);
            }
        } catch (DuplicateKeyException exception) {
            fallbackPersistOneByOne(groupItems);
        } catch (RuntimeException exception) {
            for (BillingFlowBatchItem item : groupItems) {
                completeFailure(item, exception);
            }
        }
    }

    private void fallbackPersistOneByOne(List<BillingFlowBatchItem> groupItems) {
        for (BillingFlowBatchItem item : groupItems) {
            try {
                singleRepository.save(item.getBillingFlow());
                completeCreated(item);
            } catch (DuplicateBillingFlowException exception) {
                completeDuplicate(item);
            } catch (RuntimeException exception) {
                completeFailure(item, exception);
            }
        }
    }

    private void completeCreated(BillingFlowBatchItem item) {
        idempotencyService.markDone(item.getReservation());
        localWal.markCommitted(item.getWalHandle());
        persistedCounter.increment();
        item.getFuture().complete(BillingFlowBatchResult.created(item.getBillingFlow().getId(),
                item.getBillingFlow().getMsgId()));
    }

    private void completeDuplicate(BillingFlowBatchItem item) {
        idempotencyService.markDone(item.getReservation());
        localWal.markDuplicate(item.getWalHandle());
        duplicateCounter.increment();
        item.getFuture().complete(BillingFlowBatchResult.duplicate(item.getCommand().getMsgId()));
    }

    private void completeInvalid(BillingFlowBatchItem item, RuntimeException exception) {
        idempotencyService.release(item.getReservation());
        localWal.markFailed(item.getWalHandle(), exception.getMessage());
        failedCounter.increment();
        item.getFuture().completeExceptionally(exception);
    }

    private void completeFailure(BillingFlowBatchItem item, RuntimeException exception) {
        idempotencyService.release(item.getReservation());
        localWal.markFailed(item.getWalHandle(), exception.getMessage());
        failedCounter.increment();
        item.getFuture().completeExceptionally(new BillingFlowBatchException(
                "billing flow persistence failed, msgId=" + item.getCommand().getMsgId(), exception, true));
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
        LOGGER.info("billing batch metrics, batch={}, persisted={}, duplicate={}, failed={}, queueSize={}",
                batchCounter.sumThenReset(), persistedCounter.sumThenReset(), duplicateCounter.sumThenReset(),
                failedCounter.sumThenReset(), queue.size());
    }
}

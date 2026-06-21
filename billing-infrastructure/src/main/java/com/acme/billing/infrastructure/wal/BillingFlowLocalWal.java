package com.acme.billing.infrastructure.wal;

import com.acme.billing.application.command.BillingFlowCreateCommand;
import com.acme.billing.infrastructure.idempotency.RedisIdempotencyReservation;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.locks.ReentrantLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Component;

/**
 * Append-only local WAL.
 *
 * <p>The current consumer still ACKs after DB persistence. WAL gives an auditable local double-write trail and a
 * recovery hook for future fully asynchronous ACK modes.</p>
 */
@Component
public class BillingFlowLocalWal implements InitializingBean, DisposableBean {

    private static final Logger LOGGER = LoggerFactory.getLogger(BillingFlowLocalWal.class);

    private final BillingFlowWalProperties properties;
    private final ObjectMapper objectMapper;
    private final ReentrantLock appendLock = new ReentrantLock();
    private final ConcurrentMap<String, Long> pendingMsgIds = new ConcurrentHashMap<String, Long>();

    private FileChannel fileChannel;

    public BillingFlowLocalWal(BillingFlowWalProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        if (!properties.isEnabled()) {
            LOGGER.info("billing local WAL disabled");
            return;
        }
        Path directory = Paths.get(properties.getDirectory());
        Files.createDirectories(directory);
        Path walPath = directory.resolve(properties.getFileName());
        recoverPending(walPath);
        fileChannel = FileChannel.open(walPath, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
                StandardOpenOption.APPEND);
        LOGGER.info("billing local WAL opened, path={}, pendingRecords={}", walPath.toAbsolutePath(),
                pendingMsgIds.size());
    }

    public BillingFlowWalHandle append(BillingFlowCreateCommand command,
            RedisIdempotencyReservation reservation,
            String traceId,
            String rocketMsgId,
            String keys) {
        if (!properties.isEnabled()) {
            return BillingFlowWalHandle.disabled(command.getMsgId());
        }
        String walId = UUID.randomUUID().toString();
        BillingFlowWalEntry entry = baseEntry(BillingFlowWalStatus.APPEND, walId, command, reservation, traceId,
                rocketMsgId, keys, null);
        write(entry, properties.isForceOnAppend());
        pendingMsgIds.put(walId, command.getMsgId());
        return BillingFlowWalHandle.enabled(walId, command.getMsgId());
    }

    public void markCommitted(BillingFlowWalHandle handle) {
        markTerminal(handle, BillingFlowWalStatus.COMMITTED, null);
    }

    public void markDuplicate(BillingFlowWalHandle handle) {
        markTerminal(handle, BillingFlowWalStatus.DUPLICATE, null);
    }

    public void markFailed(BillingFlowWalHandle handle, String reason) {
        markTerminal(handle, BillingFlowWalStatus.FAILED, reason);
    }

    public void markAborted(BillingFlowWalHandle handle, String reason) {
        markTerminal(handle, BillingFlowWalStatus.ABORTED, reason);
    }

    @Override
    public void destroy() throws Exception {
        if (fileChannel != null) {
            fileChannel.force(true);
            fileChannel.close();
        }
    }

    private void markTerminal(BillingFlowWalHandle handle, BillingFlowWalStatus status, String reason) {
        if (handle == null || !handle.isEnabled()) {
            return;
        }
        BillingFlowWalEntry entry = new BillingFlowWalEntry();
        entry.setWalId(handle.getWalId());
        entry.setMsgId(handle.getMsgId());
        entry.setStatus(status.name());
        entry.setReason(reason);
        entry.setTimestampMillis(System.currentTimeMillis());
        write(entry, properties.isForceOnTerminal());
        pendingMsgIds.remove(handle.getWalId());
    }

    private BillingFlowWalEntry baseEntry(BillingFlowWalStatus status,
            String walId,
            BillingFlowCreateCommand command,
            RedisIdempotencyReservation reservation,
            String traceId,
            String rocketMsgId,
            String keys,
            String reason) {
        BillingFlowWalEntry entry = new BillingFlowWalEntry();
        entry.setWalId(walId);
        entry.setStatus(status.name());
        entry.setMsgId(command.getMsgId());
        entry.setAccountId(command.getAccountId());
        entry.setAmount(command.getAmount() == null ? null : command.getAmount().toPlainString());
        entry.setBizType(command.getBizType());
        entry.setBizId(command.getBizId());
        entry.setCreateTime(command.getCreateTime() == null ? null : command.getCreateTime().toString());
        entry.setRedisKey(reservation == null ? null : reservation.getKey());
        entry.setRedisToken(reservation == null ? null : reservation.getToken());
        entry.setTraceId(traceId);
        entry.setRocketMsgId(rocketMsgId);
        entry.setKeys(keys);
        entry.setReason(reason);
        entry.setTimestampMillis(System.currentTimeMillis());
        return entry;
    }

    private void write(BillingFlowWalEntry entry, boolean force) {
        appendLock.lock();
        try {
            byte[] bytes = (objectMapper.writeValueAsString(entry) + System.lineSeparator())
                    .getBytes(StandardCharsets.UTF_8);
            fileChannel.write(ByteBuffer.wrap(bytes));
            if (force) {
                fileChannel.force(false);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("write billing local WAL failed", exception);
        } finally {
            appendLock.unlock();
        }
    }

    private void recoverPending(Path walPath) {
        if (!Files.exists(walPath)) {
            return;
        }
        try (BufferedReader reader = Files.newBufferedReader(walPath, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) {
                    continue;
                }
                BillingFlowWalEntry entry = objectMapper.readValue(line, BillingFlowWalEntry.class);
                if (BillingFlowWalStatus.APPEND.name().equals(entry.getStatus())) {
                    pendingMsgIds.put(entry.getWalId(), entry.getMsgId());
                } else {
                    pendingMsgIds.remove(entry.getWalId());
                }
            }
        } catch (IOException exception) {
            throw new IllegalStateException("recover billing local WAL failed", exception);
        }
    }
}

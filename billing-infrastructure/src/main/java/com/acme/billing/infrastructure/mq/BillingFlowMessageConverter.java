package com.acme.billing.infrastructure.mq;

import com.acme.billing.application.command.BillingFlowCreateCommand;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import org.apache.rocketmq.common.message.MessageExt;
import org.springframework.stereotype.Component;

/**
 * MQ 消息转换器。
 */
@Component
public class BillingFlowMessageConverter {

    private final ObjectMapper objectMapper;

    public BillingFlowMessageConverter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public BillingFlowCreateCommand toCommand(MessageExt messageExt) {
        byte[] body = messageExt.getBody();
        if (body == null || body.length == 0) {
            throw new IllegalArgumentException("message body must not be empty");
        }
        BillingFlowMqMessage mqMessage = deserialize(body);
        return BillingFlowCreateCommand.builder()
                .msgId(parsePositiveLong(mqMessage.getMsgId(), "msgId"))
                .accountId(parsePositiveLong(mqMessage.getAccountId(), "accountId"))
                .amount(parseAmount(mqMessage.getAmount()))
                .bizType(requiredText(mqMessage.getBizType(), "bizType"))
                .bizId(requiredText(mqMessage.getBizId(), "bizId"))
                .createTime(parseCreateTime(mqMessage.getCreateTime()))
                .build();
    }

    public String bodyPreview(MessageExt messageExt) {
        byte[] body = messageExt.getBody();
        if (body == null || body.length == 0) {
            return "";
        }
        String text = new String(body, StandardCharsets.UTF_8);
        int maxLength = 512;
        if (text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength);
    }

    private BillingFlowMqMessage deserialize(byte[] body) {
        try {
            return objectMapper.readValue(body, BillingFlowMqMessage.class);
        } catch (IOException exception) {
            throw new IllegalArgumentException("message body is not valid json", exception);
        }
    }

    private Long parsePositiveLong(String value, String fieldName) {
        String text = requiredText(value, fieldName);
        try {
            long parsedValue = Long.parseLong(text);
            if (parsedValue <= 0L) {
                throw new IllegalArgumentException(fieldName + " must be positive");
            }
            return parsedValue;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(fieldName + " must be valid long", exception);
        }
    }

    private BigDecimal parseAmount(String value) {
        String text = requiredText(value, "amount");
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("amount must be valid decimal", exception);
        }
    }

    private LocalDateTime parseCreateTime(String value) {
        String text = requiredText(value, "createTime");
        try {
            return LocalDateTime.parse(text, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        } catch (DateTimeParseException ignored) {
            try {
                return OffsetDateTime.parse(text, DateTimeFormatter.ISO_OFFSET_DATE_TIME).toLocalDateTime();
            } catch (DateTimeParseException offsetException) {
                try {
                    return LocalDateTime.ofInstant(Instant.ofEpochMilli(Long.parseLong(text)), ZoneId.systemDefault());
                } catch (RuntimeException millisException) {
                    throw new IllegalArgumentException("createTime must be ISO local datetime, ISO offset datetime or epoch millis",
                            offsetException);
                }
            }
        }
    }

    private String requiredText(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        return value.trim();
    }
}

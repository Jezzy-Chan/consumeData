package com.acme.billing.infrastructure.sharding;

import com.google.common.collect.Range;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import org.apache.shardingsphere.sharding.api.sharding.complex.ComplexKeysShardingAlgorithm;
import org.apache.shardingsphere.sharding.api.sharding.complex.ComplexKeysShardingValue;

/**
 * billing_flow 按月 + 账户 hash 的复合分片算法。
 *
 * <p>物理表格式：billing_flow_yyyyMM_00 ~ billing_flow_yyyyMM_31。</p>
 */
public final class BillingMonthHashTableShardingAlgorithm implements ComplexKeysShardingAlgorithm<Comparable<?>> {

    private static final String ACCOUNT_ID_COLUMN = "account_id";
    private static final String CREATE_TIME_COLUMN = "create_time";
    private static final int TABLE_SHARD_COUNT = 32;
    private static final DateTimeFormatter MONTH_FORMATTER = DateTimeFormatter.ofPattern("yyyyMM");

    @Override
    public Collection<String> doSharding(Collection<String> availableTargetNames,
            ComplexKeysShardingValue<Comparable<?>> shardingValue) {
        Map<String, Collection<Comparable<?>>> preciseValueMap = shardingValue.getColumnNameAndShardingValuesMap();
        Map<String, Range<Comparable<?>>> rangeValueMap = shardingValue.getColumnNameAndRangeValuesMap();

        Long accountId = findAccountId(preciseValueMap);
        Set<String> targetMonths = findTargetMonths(preciseValueMap, rangeValueMap, availableTargetNames);
        Set<String> targetSuffixes = findTargetSuffixes(accountId);
        Set<String> result = new LinkedHashSet<>();
        for (String actualTableName : availableTargetNames) {
            if (matches(actualTableName, targetMonths, targetSuffixes)) {
                result.add(actualTableName);
            }
        }
        if (result.isEmpty()) {
            throw new IllegalArgumentException("no actual billing_flow table matched, months=" + targetMonths
                    + ", suffixes=" + targetSuffixes);
        }
        return result;
    }

    @Override
    public void init(Properties props) {
        // 当前算法无外部参数；保留 init 方法便于后续把分片数量做成配置项。
    }

    @Override
    public String getType() {
        return "BILLING_MONTH_HASH";
    }

    private Long findAccountId(Map<String, Collection<Comparable<?>>> preciseValueMap) {
        Collection<Comparable<?>> values = findPreciseValues(preciseValueMap, ACCOUNT_ID_COLUMN);
        if (values == null || values.isEmpty()) {
            return null;
        }
        return toLong(values.iterator().next());
    }

    private Set<String> findTargetMonths(Map<String, Collection<Comparable<?>>> preciseValueMap,
            Map<String, Range<Comparable<?>>> rangeValueMap, Collection<String> availableTargetNames) {
        Collection<Comparable<?>> preciseValues = findPreciseValues(preciseValueMap, CREATE_TIME_COLUMN);
        if (preciseValues != null && !preciseValues.isEmpty()) {
            Comparable<?> createTime = preciseValues.iterator().next();
            return Collections.singleton(formatMonth(toLocalDateTime(createTime)));
        }
        Range<Comparable<?>> range = findRangeValue(rangeValueMap, CREATE_TIME_COLUMN);
        if (range == null) {
            return extractAllMonths(availableTargetNames);
        }
        return expandMonths(range, availableTargetNames);
    }

    private Set<String> findTargetSuffixes(Long accountId) {
        Set<String> suffixes = new LinkedHashSet<>();
        if (accountId == null) {
            for (int index = 0; index < TABLE_SHARD_COUNT; index++) {
                suffixes.add(formatSuffix(index));
            }
            return suffixes;
        }
        suffixes.add(formatSuffix(Math.floorMod(accountId, TABLE_SHARD_COUNT)));
        return suffixes;
    }

    private boolean matches(String actualTableName, Set<String> targetMonths, Set<String> targetSuffixes) {
        for (String month : targetMonths) {
            for (String suffix : targetSuffixes) {
                if (actualTableName.endsWith("_" + month + "_" + suffix)) {
                    return true;
                }
            }
        }
        return false;
    }

    private Collection<Comparable<?>> findPreciseValues(Map<String, Collection<Comparable<?>>> preciseValueMap,
            String columnName) {
        for (Map.Entry<String, Collection<Comparable<?>>> entry : preciseValueMap.entrySet()) {
            if (columnName.equalsIgnoreCase(entry.getKey())) {
                return entry.getValue();
            }
        }
        return null;
    }

    private Range<Comparable<?>> findRangeValue(Map<String, Range<Comparable<?>>> rangeValueMap, String columnName) {
        for (Map.Entry<String, Range<Comparable<?>>> entry : rangeValueMap.entrySet()) {
            if (columnName.equalsIgnoreCase(entry.getKey())) {
                return entry.getValue();
            }
        }
        return null;
    }

    private Set<String> expandMonths(Range<Comparable<?>> range, Collection<String> availableTargetNames) {
        if (!range.hasLowerBound() || !range.hasUpperBound()) {
            return extractAllMonths(availableTargetNames);
        }
        YearMonth startMonth = YearMonth.from(toLocalDateTime(range.lowerEndpoint()));
        YearMonth endMonth = YearMonth.from(toLocalDateTime(range.upperEndpoint()));
        Set<String> allAvailableMonths = extractAllMonths(availableTargetNames);
        Set<String> result = new LinkedHashSet<>();
        YearMonth current = startMonth;
        while (!current.isAfter(endMonth)) {
            String month = current.format(MONTH_FORMATTER);
            if (allAvailableMonths.contains(month)) {
                result.add(month);
            }
            current = current.plusMonths(1L);
        }
        if (result.isEmpty()) {
            return allAvailableMonths;
        }
        return result;
    }

    private Set<String> extractAllMonths(Collection<String> availableTargetNames) {
        Set<String> months = new LinkedHashSet<>();
        for (String tableName : availableTargetNames) {
            String[] parts = tableName.split("_");
            if (parts.length >= 4) {
                months.add(parts[2]);
            }
        }
        return months;
    }

    private LocalDateTime toLocalDateTime(Object value) {
        if (value instanceof LocalDateTime) {
            return (LocalDateTime) value;
        }
        if (value instanceof Timestamp) {
            return ((Timestamp) value).toLocalDateTime();
        }
        if (value instanceof java.util.Date) {
            return new Timestamp(((java.util.Date) value).getTime()).toLocalDateTime();
        }
        if (value instanceof LocalDate) {
            return ((LocalDate) value).atStartOfDay();
        }
        if (value instanceof CharSequence) {
            return parseDateTime(value.toString());
        }
        throw new IllegalArgumentException("unsupported create_time sharding value type: " + value.getClass().getName());
    }

    private LocalDateTime parseDateTime(String text) {
        try {
            return LocalDateTime.parse(text, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        } catch (DateTimeParseException ignored) {
            return LocalDate.parse(text, DateTimeFormatter.ISO_LOCAL_DATE).atStartOfDay();
        }
    }

    private Long toLong(Object value) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        if (value instanceof CharSequence) {
            return Long.parseLong(value.toString());
        }
        throw new IllegalArgumentException("unsupported account_id sharding value type: " + value.getClass().getName());
    }

    private String formatMonth(LocalDateTime createTime) {
        return YearMonth.from(createTime).format(MONTH_FORMATTER);
    }

    private String formatSuffix(long index) {
        return String.format("%02d", index);
    }
}

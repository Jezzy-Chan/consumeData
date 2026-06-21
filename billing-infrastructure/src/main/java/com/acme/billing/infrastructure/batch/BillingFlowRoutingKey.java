package com.acme.billing.infrastructure.batch;

import com.acme.billing.domain.model.BillingFlow;
import java.time.YearMonth;
import java.util.Objects;

/**
 * Logical route bucket aligned with ShardingSphere's account_id/create_time sharding keys.
 */
final class BillingFlowRoutingKey {

    private static final int DATABASE_SHARD_COUNT = 4;
    private static final int TABLE_SHARD_COUNT = 32;

    private final int databaseIndex;
    private final YearMonth month;
    private final int tableIndex;

    private BillingFlowRoutingKey(int databaseIndex, YearMonth month, int tableIndex) {
        this.databaseIndex = databaseIndex;
        this.month = month;
        this.tableIndex = tableIndex;
    }

    static BillingFlowRoutingKey from(BillingFlow billingFlow) {
        long accountId = billingFlow.getAccountId();
        return new BillingFlowRoutingKey(
                Math.floorMod(accountId, DATABASE_SHARD_COUNT),
                YearMonth.from(billingFlow.getCreateTime()),
                Math.floorMod(accountId, TABLE_SHARD_COUNT));
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof BillingFlowRoutingKey)) {
            return false;
        }
        BillingFlowRoutingKey that = (BillingFlowRoutingKey) object;
        return databaseIndex == that.databaseIndex
                && tableIndex == that.tableIndex
                && Objects.equals(month, that.month);
    }

    @Override
    public int hashCode() {
        return Objects.hash(databaseIndex, month, tableIndex);
    }

    @Override
    public String toString() {
        return "db=" + databaseIndex + ", month=" + month + ", table=" + tableIndex;
    }
}

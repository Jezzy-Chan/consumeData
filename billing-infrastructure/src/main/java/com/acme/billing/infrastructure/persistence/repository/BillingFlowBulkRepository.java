package com.acme.billing.infrastructure.persistence.repository;

import com.acme.billing.domain.model.BillingFlow;
import java.util.List;

/**
 * Infrastructure-only bulk persistence port.
 */
public interface BillingFlowBulkRepository {

    /**
     * Batch insert billing flows through the logical table. ShardingSphere routes by each row's sharding keys.
     *
     * @param billingFlows billing flows in the same logical route bucket
     */
    void saveBatch(List<BillingFlow> billingFlows);
}

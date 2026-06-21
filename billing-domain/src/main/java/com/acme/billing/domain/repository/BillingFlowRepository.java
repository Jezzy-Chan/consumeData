package com.acme.billing.domain.repository;

import com.acme.billing.domain.model.BillingFlow;

/**
 * 计费流水仓储接口。
 *
 * <p>领域层只定义“保存计费流水”的业务语义，具体分库分表、唯一索引幂等由基础设施层实现。</p>
 */
public interface BillingFlowRepository {

    /**
     * 持久化计费流水。
     *
     * @param billingFlow 计费流水聚合根
     */
    void save(BillingFlow billingFlow);
}

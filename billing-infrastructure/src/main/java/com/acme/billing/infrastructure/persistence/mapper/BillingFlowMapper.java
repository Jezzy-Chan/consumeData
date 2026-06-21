package com.acme.billing.infrastructure.persistence.mapper;

import com.acme.billing.infrastructure.persistence.dataobject.BillingFlowDO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * Billing flow MyBatis mapper.
 */
@Mapper
public interface BillingFlowMapper {

    int insert(BillingFlowDO billingFlowDO);

    int insertBatch(@Param("list") List<BillingFlowDO> billingFlowDOList);
}

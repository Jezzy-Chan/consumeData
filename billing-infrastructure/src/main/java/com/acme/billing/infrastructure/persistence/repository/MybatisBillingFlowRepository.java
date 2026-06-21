package com.acme.billing.infrastructure.persistence.repository;

import com.acme.billing.domain.exception.DuplicateBillingFlowException;
import com.acme.billing.domain.model.BillingFlow;
import com.acme.billing.domain.repository.BillingFlowRepository;
import com.acme.billing.infrastructure.persistence.dataobject.BillingFlowDO;
import com.acme.billing.infrastructure.persistence.mapper.BillingFlowMapper;
import java.util.ArrayList;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * MyBatis implementation for billing flow persistence.
 */
@Repository
public class MybatisBillingFlowRepository implements BillingFlowRepository, BillingFlowBulkRepository {

    private final BillingFlowMapper billingFlowMapper;

    public MybatisBillingFlowRepository(BillingFlowMapper billingFlowMapper) {
        this.billingFlowMapper = billingFlowMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void save(BillingFlow billingFlow) {
        billingFlow.validate();
        try {
            billingFlowMapper.insert(toDataObject(billingFlow));
        } catch (DuplicateKeyException exception) {
            // MySQL unique key uk_global_msg_id is the final idempotency line.
            throw new DuplicateBillingFlowException(billingFlow.getMsgId(), exception);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveBatch(List<BillingFlow> billingFlows) {
        if (billingFlows == null || billingFlows.isEmpty()) {
            return;
        }
        List<BillingFlowDO> dataObjects = new ArrayList<BillingFlowDO>(billingFlows.size());
        for (BillingFlow billingFlow : billingFlows) {
            billingFlow.validate();
            dataObjects.add(toDataObject(billingFlow));
        }
        billingFlowMapper.insertBatch(dataObjects);
    }

    private BillingFlowDO toDataObject(BillingFlow billingFlow) {
        BillingFlowDO billingFlowDO = new BillingFlowDO();
        billingFlowDO.setId(billingFlow.getId());
        billingFlowDO.setMsgId(billingFlow.getMsgId());
        billingFlowDO.setAccountId(billingFlow.getAccountId());
        billingFlowDO.setAmount(billingFlow.getAmount());
        billingFlowDO.setBizType(billingFlow.getBizType());
        billingFlowDO.setBizId(billingFlow.getBizId());
        billingFlowDO.setCreateTime(billingFlow.getCreateTime());
        billingFlowDO.setReceiveTime(billingFlow.getReceiveTime());
        return billingFlowDO;
    }
}

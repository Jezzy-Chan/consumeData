package com.acme.billing.application.service;

import com.acme.billing.application.command.BillingFlowCreateCommand;
import com.acme.billing.application.port.IdGenerator;
import com.acme.billing.application.result.BillingFlowCreateResult;
import com.acme.billing.domain.exception.DuplicateBillingFlowException;
import com.acme.billing.domain.model.BillingFlow;
import com.acme.billing.domain.repository.BillingFlowRepository;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 计费流水写入应用服务。
 *
 * <p>应用层负责用例编排和事务边界，不感知 MQ、MyBatis、ShardingSphere 等基础设施细节。</p>
 */
@Service
public class BillingFlowCommandService {

    private final BillingFlowRepository billingFlowRepository;
    private final IdGenerator idGenerator;

    public BillingFlowCommandService(BillingFlowRepository billingFlowRepository, IdGenerator idGenerator) {
        this.billingFlowRepository = billingFlowRepository;
        this.idGenerator = idGenerator;
    }

    /**
     * 创建并落库计费流水。
     *
     * <p>重复消息由仓储实现转换为领域异常，应用层统一收敛为 DUPLICATE 结果。</p>
     *
     * @param command 创建命令
     * @return 创建结果
     */
    @Transactional(rollbackFor = Exception.class)
    public BillingFlowCreateResult create(BillingFlowCreateCommand command) {
        BillingFlow billingFlow = BillingFlow.builder()
                .id(idGenerator.nextId())
                .msgId(command.getMsgId())
                .accountId(command.getAccountId())
                .amount(command.getAmount())
                .bizType(command.getBizType())
                .bizId(command.getBizId())
                .createTime(command.getCreateTime())
                .receiveTime(LocalDateTime.now())
                .build();
        try {
            billingFlowRepository.save(billingFlow);
            return BillingFlowCreateResult.created(billingFlow.getId(), billingFlow.getMsgId());
        } catch (DuplicateBillingFlowException exception) {
            return BillingFlowCreateResult.duplicate(exception.getMsgId());
        }
    }
}

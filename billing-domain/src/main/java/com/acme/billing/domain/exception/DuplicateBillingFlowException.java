package com.acme.billing.domain.exception;

/**
 * 计费流水重复写入异常。
 *
 * <p>该异常表达“同一全局消息已经落库”的领域事实，底层可能来自唯一索引、去重表或其他幂等组件。</p>
 */
public class DuplicateBillingFlowException extends BillingDomainException {

    private static final long serialVersionUID = 1L;

    private final Long msgId;

    public DuplicateBillingFlowException(Long msgId, Throwable cause) {
        super("billing flow message already exists, msgId=" + msgId, cause);
        this.msgId = msgId;
    }

    public Long getMsgId() {
        return msgId;
    }
}

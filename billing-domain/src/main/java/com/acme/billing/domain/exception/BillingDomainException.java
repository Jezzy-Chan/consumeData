package com.acme.billing.domain.exception;

/**
 * 计费领域异常基类。
 *
 * <p>领域层只抛出领域语义异常，不暴露数据库、MQ、框架等技术异常。</p>
 */
public class BillingDomainException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public BillingDomainException(String message) {
        super(message);
    }

    public BillingDomainException(String message, Throwable cause) {
        super(message, cause);
    }
}

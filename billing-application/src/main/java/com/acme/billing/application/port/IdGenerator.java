package com.acme.billing.application.port;

/**
 * 全局 ID 生成端口。
 */
public interface IdGenerator {

    /**
     * 生成下一个全局唯一 ID。
     *
     * @return Snowflake ID
     */
    long nextId();
}

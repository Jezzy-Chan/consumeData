-- 逻辑表：billing_flow
-- 物理表：billing_flow_yyyyMM_00 ~ billing_flow_yyyyMM_31
-- 建议每月提前创建下月 32 张表，并在 ShardingSphere actual-data-nodes 中追加月份范围。

CREATE TABLE IF NOT EXISTS billing_flow_202605_00 (
    id BIGINT NOT NULL COMMENT 'Snowflake 主键',
    msg_id BIGINT NOT NULL COMMENT '全局消息 ID，唯一索引用于幂等',
    account_id BIGINT NOT NULL COMMENT '账户 ID，分库分表键',
    amount DECIMAL(20, 6) NOT NULL COMMENT '计费金额，正负均可',
    biz_type VARCHAR(64) NOT NULL COMMENT '业务类型',
    biz_id VARCHAR(128) NOT NULL COMMENT '上游业务唯一号',
    create_time DATETIME(3) NOT NULL COMMENT '业务发生时间',
    receive_time DATETIME(3) NOT NULL COMMENT '中台接收时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_global_msg_id (msg_id),
    KEY idx_account_create_time (account_id, create_time),
    KEY idx_biz_id (biz_id),
    KEY idx_create_time (create_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '计费流水表';

-- 批量建表时，将 202605 和 00 替换为目标月份与 00~31 分片号。

-- Flink CDC -> Apache Doris 实时数仓同步脚本
-- 适配 MySQL 分库 DB_00~DB_03、分表 billing_flow_yyyyMM_00~31。

CREATE TABLE ods_billing_flow_mysql (
    id BIGINT,
    msg_id BIGINT,
    account_id BIGINT,
    amount DECIMAL(20, 6),
    biz_type STRING,
    biz_id STRING,
    create_time TIMESTAMP(3),
    receive_time TIMESTAMP(3),
    source_db STRING METADATA FROM 'database_name' VIRTUAL,
    source_table STRING METADATA FROM 'table_name' VIRTUAL,
    op_ts TIMESTAMP_LTZ(3) METADATA FROM 'op_ts' VIRTUAL,
    proc_time AS PROCTIME(),
    PRIMARY KEY (id) NOT ENFORCED
) WITH (
    'connector' = 'mysql-cdc',
    'hostname' = '${mysql.hostname}',
    'port' = '${mysql.port}',
    'username' = '${mysql.username}',
    'password' = '${mysql.password}',
    'database-name' = 'DB_0[0-3]',
    'table-name' = 'billing_flow_.*',
    'server-id' = '5401-5499',
    'scan.incremental.snapshot.enabled' = 'true',
    'scan.incremental.snapshot.chunk.size' = '8096',
    'debezium.snapshot.locking.mode' = 'none'
);

CREATE TABLE dim_biz_type_mysql (
    biz_type STRING,
    biz_type_name STRING,
    fee_category STRING,
    PRIMARY KEY (biz_type) NOT ENFORCED
) WITH (
    'connector' = 'jdbc',
    'url' = 'jdbc:mysql://${dim.mysql.hostname}:${dim.mysql.port}/${dim.mysql.database}?useUnicode=true&characterEncoding=utf8&useSSL=false&serverTimezone=Asia/Shanghai',
    'table-name' = 'dim_biz_type',
    'username' = '${dim.mysql.username}',
    'password' = '${dim.mysql.password}',
    'lookup.cache.max-rows' = '10000',
    'lookup.cache.ttl' = '10 min'
);

CREATE TABLE dwd_billing_flow_doris (
    id BIGINT,
    msg_id BIGINT,
    account_id BIGINT,
    amount DECIMAL(20, 6),
    amount_direction STRING,
    biz_type STRING,
    biz_type_name STRING,
    fee_category STRING,
    biz_id STRING,
    flow_month STRING,
    event_date DATE,
    shard_no INT,
    source_db STRING,
    source_table STRING,
    create_time TIMESTAMP(3),
    receive_time TIMESTAMP(3),
    cdc_op_time TIMESTAMP_LTZ(3),
    etl_time TIMESTAMP(3),
    PRIMARY KEY (id) NOT ENFORCED
) WITH (
    'connector' = 'doris',
    'fenodes' = '${doris.fenodes}',
    'table.identifier' = '${doris.database}.dwd_billing_flow',
    'username' = '${doris.username}',
    'password' = '${doris.password}',
    'sink.label-prefix' = 'billing_flow_cdc',
    'sink.enable-delete' = 'true',
    'sink.properties.format' = 'json',
    'sink.properties.read_json_by_line' = 'true'
);

INSERT INTO dwd_billing_flow_doris
SELECT
    f.id,
    f.msg_id,
    f.account_id,
    f.amount,
    CASE
        WHEN f.amount >= 0 THEN 'CREDIT'
        ELSE 'DEBIT'
    END AS amount_direction,
    f.biz_type,
    COALESCE(d.biz_type_name, f.biz_type) AS biz_type_name,
    COALESCE(d.fee_category, 'UNKNOWN') AS fee_category,
    f.biz_id,
    DATE_FORMAT(f.create_time, 'yyyyMM') AS flow_month,
    CAST(f.create_time AS DATE) AS event_date,
    CAST(REGEXP_EXTRACT(f.source_table, '.*_(\\d{2})$', 1) AS INT) AS shard_no,
    f.source_db,
    f.source_table,
    f.create_time,
    f.receive_time,
    f.op_ts,
    LOCALTIMESTAMP AS etl_time
FROM ods_billing_flow_mysql AS f
LEFT JOIN dim_biz_type_mysql FOR SYSTEM_TIME AS OF f.proc_time AS d
ON f.biz_type = d.biz_type;

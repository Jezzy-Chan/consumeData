# 计费账单中台核心落库链路

这是一个基于 Spring Boot、RocketMQ、ShardingSphere-JDBC、MyBatis 的 DDD 多模块工程骨架，覆盖计费流水从 MQ 消费、应用用例编排、领域建模、幂等落库、分库分表到 Flink CDC 同步 Doris 的核心链路。

## 1. DDD 工程目录

```text
billing-center-parent
|-- billing-interfaces
|   `-- src/main/java/com/acme/billing/interfaces
|       |-- BillingCenterApplication.java
|       `-- rest
|           |-- BillingFlowCommandController.java
|           `-- BillingFlowCommandRequest.java
|-- billing-application
|   `-- src/main/java/com/acme/billing/application
|       |-- command/BillingFlowCreateCommand.java
|       |-- port/IdGenerator.java
|       |-- result/BillingFlowCreateResult.java
|       `-- service/BillingFlowCommandService.java
|-- billing-domain
|   `-- src/main/java/com/acme/billing/domain
|       |-- exception
|       |   |-- BillingDomainException.java
|       |   |-- DuplicateBillingFlowException.java
|       |   `-- InvalidBillingFlowException.java
|       |-- model
|       |   |-- BillingFlow.java
|       |   `-- valueobject
|       |       |-- AccountId.java
|       |       |-- BillingAmount.java
|       |       |-- BillingFlowId.java
|       |       |-- BillingMessageId.java
|       |       `-- BusinessIdentity.java
|       `-- repository/BillingFlowRepository.java
|-- billing-infrastructure
|   `-- src/main/java/com/acme/billing/infrastructure
|       |-- id/SnowflakeIdGenerator.java
|       |-- id/SnowflakeIdInspector.java
|       |-- mq/BillingFlowRocketMqListener.java
|       |-- persistence
|       |   |-- dataobject/BillingFlowDO.java
|       |   |-- mapper/BillingFlowMapper.java
|       |   `-- repository/MybatisBillingFlowRepository.java
|       `-- sharding/BillingMonthHashTableShardingAlgorithm.java
|-- docs/mysql-billing-flow-schema.sql
`-- olap/flink-cdc-to-doris.sql
```

## 2. 分层职责

`Interfaces`：外部入口适配层。负责 Spring Boot 启动、REST Command 入口、请求响应转换；不直接处理数据库异常。

`Application`：应用用例层。负责事务边界、ID 生成端口调用、聚合根创建、仓储调用和幂等结果收口。

`Domain`：领域层。包含 `BillingFlow` 聚合根、账户/金额/消息/业务身份值对象、领域异常和仓储接口；不依赖 Spring、MQ、MyBatis、ShardingSphere。

`Infrastructure`：基础设施层。实现 Snowflake、RocketMQ 消费、MyBatis 仓储、ShardingSphere 分片算法；负责把 `DuplicateKeyException` 转换为领域语义 `DuplicateBillingFlowException`。

## 3. 核心链路

1. RocketMQ 消费者读取消息体并反序列化为 `BillingFlowCreateCommand`。
2. 消费者解析上游 `msgId` 的 Snowflake 时间、机房、机器、序列信息，用于排障和异常漂移告警。
3. `BillingFlowCommandService` 生成本地 Snowflake 主键，构建 `BillingFlow` 聚合根。
4. 聚合根组合 `BillingAmount`、`AccountId`、`BillingMessageId`、`BusinessIdentity` 等值对象，统一守护领域不变量。
5. MyBatis 对逻辑表 `billing_flow` 执行普通 `INSERT`。
6. ShardingSphere 根据 `account_id % 4` 路由到 `ds_0`~`ds_3`，根据 `create_time` 月份和 `account_id % 32` 路由到 `billing_flow_yyyyMM_00`~`31`。
7. 数据库唯一索引 `uk_global_msg_id(msg_id)` 承担最终幂等防线；仓储实现捕获 `DuplicateKeyException` 并转换为 `DuplicateBillingFlowException`。
8. 应用服务将重复消息收敛为 `BillingFlowCreateResult.DUPLICATE`，MQ 消费者直接 ACK，REST 入口返回 `409 Conflict`。

## 4. 关键文件

- ShardingSphere 配置：[application-sharding.yml](billing-interfaces/src/main/resources/application-sharding.yml)
- RocketMQ 消费者：[BillingFlowRocketMqListener.java](billing-infrastructure/src/main/java/com/acme/billing/infrastructure/mq/BillingFlowRocketMqListener.java)
- 应用服务：[BillingFlowCommandService.java](billing-application/src/main/java/com/acme/billing/application/service/BillingFlowCommandService.java)
- 领域聚合根：[BillingFlow.java](billing-domain/src/main/java/com/acme/billing/domain/model/BillingFlow.java)
- 领域仓储接口：[BillingFlowRepository.java](billing-domain/src/main/java/com/acme/billing/domain/repository/BillingFlowRepository.java)
- MyBatis 仓储实现：[MybatisBillingFlowRepository.java](billing-infrastructure/src/main/java/com/acme/billing/infrastructure/persistence/repository/MybatisBillingFlowRepository.java)
- Flink CDC Doris 脚本：[flink-cdc-to-doris.sql](olap/flink-cdc-to-doris.sql)
- MySQL 建表模板：[mysql-billing-flow-schema.sql](docs/mysql-billing-flow-schema.sql)

## 5. MQ 消息示例

```json
{
  "msgId": "317854842070016000",
  "accountId": "10000001",
  "amount": "12.340000",
  "bizType": "API_CALL",
  "bizId": "api-call-202605260001",
  "createTime": "2026-05-26T10:15:30.123"
}
```

## 6. 接入注意事项

`application-sharding.yml` 当前示例枚举 `202601` 到 `202612` 的物理表。生产环境建议每月提前创建下月 32 张表，并通过配置中心或发布流程同步追加 `actualDataNodes` 月份范围。

消费者默认不打印单条成功日志，只按分钟聚合输出 success、duplicate、invalid、retry 指标，避免 4000 万级消息产生日志风暴。

坏消息会被 ACK 丢弃并记录摘要；数据库连接异常、死锁、网络抖动等运行时异常会抛回 RocketMQ 触发重试，最终由 RocketMQ DLQ 兜底。

## 7. 启动

```bash
mvn clean package -DskipTests
java -jar billing-interfaces/target/billing-interfaces-1.0.0-SNAPSHOT.jar
```

默认配置会关闭 RocketMQ 消费者，便于本地直接启动验证 Spring Boot 装配。生产环境请设置 `BILLING_MQ_ENABLED=true`，并确认目标环境可连接 `DB_00`~`DB_03` 与 `ROCKETMQ_NAME_SERVER`。

默认配置同时关闭数据库健康检查，避免本地没有 MySQL 时 `/actuator/health` 失败；生产环境可设置 `MANAGEMENT_HEALTH_DB_ENABLED=true` 打开 DB 探测。

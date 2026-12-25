# Mall · Java 微服务商城

一个基于 Spring Boot 和 Spring Cloud 的电商后端学习项目，覆盖商品管理、会员登录、购物车、优惠结算、下单、沙箱支付和商品搜索。仓库提供后端 API、数据库迁移脚本、HTTP 请求示例和容器部署配置。

## 系统架构

项目由五个 Maven 模块组成。客户端通过网关访问业务接口，登录时由认证服务向对应的账号服务核验身份。商品和订单写入 MySQL，搜索服务异步更新 Elasticsearch 索引，因此商品编辑成功后，搜索结果可能稍后才反映这次变更。

下图以 [Docker Compose 部署](deploy/r15/compose.yml) 为例。实线表示请求或数据读写，虚线表示商品变更事件的异步传递。

```mermaid
flowchart TD
    Client[客户端] --> Nginx --> GW[mall-gateway]
    GW -->|登录与会话| Auth[mall-auth]
    GW -->|商品与导出| Admin[mall-admin]
    GW -->|购物车与订单| Cart
    GW -->|商品检索| Search[mall-search]
    subgraph Portal[mall-portal]
        Member[member · 会员内部接口]
        Cart[cart · 购物车与交易接口]
    end
    Auth -->|管理员核验| Admin
    Auth -->|会员核验与结算查询| Member
    Auth -->|会话| Redis[(Redis)]
    Admin -->|商品与事件| DB[(MySQL)]
    Member --> DB
    Cart --> DB
    DB -.->|读取待发布事件| Relay[mall-search 内的事件发布任务]
    Relay -.-> MQ[RabbitMQ]
    MQ -.->|商品变更| Search
    Search --> ES[(Elasticsearch)]
```

### 五个模块如何协作

1. **mall-gateway · 请求入口**

   网关按路径和 HTTP 方法选择服务，传递请求 ID，并对指定接口限流。查看 [路由配置](mall-gateway/src/main/resources/application.properties) 可以看到两种寻址方式：管理端和认证服务使用 `lb://` 服务名，购物车与搜索服务使用可配置的 HTTP 地址。

2. **mall-auth · 身份认证与会话**

   管理员和会员使用不同的账号数据。认证服务分别通过 [管理员客户端](mall-auth/src/main/java/com/yuan/mallauth/client/AdminAccountClient.java) 和 [会员客户端](mall-auth/src/main/java/com/yuan/mallauth/client/MemberAccountClient.java) 调用内部接口核验身份，再通过 Sa-Token 和 Redis 管理会话。用户登录后，购物车和订单请求可由网关直接转发到交易接口。

3. **mall-admin · 商品管理与后台操作**

   管理端负责维护分类、商品属性和 SKU，也为认证服务提供 [管理员账号核验](mall-admin/src/main/java/com/yuan/malladmin/controller/InternalAccountController.java)。修改商品时，[商品服务](mall-admin/src/main/java/com/yuan/malladmin/service/ProductService.java) 将变更事件写入 MySQL，搜索服务随后处理这些事件。后台请求无需等待 Elasticsearch 完成更新。

4. **mall-portal · 会员与交易**

   同一个模块在 Compose 中启动两个进程。[MemberApiApplication](mall-portal/src/main/java/com/yuan/mallmemberapi/MemberApiApplication.java) 提供会员账号、优惠券与结算查询等内部接口。[CartWriteApiApplication](mall-portal/src/main/java/com/yuan/mallcartwriteapi/CartWriteApiApplication.java) 接收购物车、收货地址、下单和沙箱支付请求。排查登录问题时先看 `member`，排查下单失败时先看 `cart`。

5. **mall-search · 商品检索与索引维护**

   查询时，[搜索服务](mall-search/src/main/java/com/yuan/mallsearch/ProductSearchService.java) 从 Elasticsearch 获取结果。更新时，模块内的定时任务读取商品事件并发送到 RabbitMQ，消费端再同步索引。若后台已更新而搜索仍显示旧数据，可依次检查事件是否发布、消息是否消费以及索引是否写入。

## 模块与接口

| Maven 模块 | 主要职责 | 从这里读起 |
| --- | --- | --- |
| [mall-gateway](mall-gateway/pom.xml) | 路由转发、请求限流、跟踪请求 ID | [路由规则](mall-gateway/src/main/resources/application.properties) · [TraceIdWebFilter](mall-gateway/src/main/java/com/yuan/mallgateway/filter/TraceIdWebFilter.java) |
| [mall-auth](mall-auth/pom.xml) | 管理员与会员登录、会话管理 | [管理员登录](mall-auth/src/main/java/com/yuan/mallauth/controller/AuthController.java) · [会员登录](mall-auth/src/main/java/com/yuan/mallauth/controller/MemberAuthController.java) |
| [mall-admin](mall-admin/pom.xml) | 商品、分类、规格、库存及导出任务 | [商品接口](mall-admin/src/main/java/com/yuan/malladmin/controller/ProductController.java) · [导出接口](mall-admin/src/main/java/com/yuan/malladmin/export/ExportController.java) |
| [mall-portal](mall-portal/pom.xml) | 购物车、地址、订单、支付和退款补偿 | [购物车](mall-portal/src/main/java/com/yuan/mallcartwriteapi/web/PublicCartAddController.java) · [支付](mall-portal/src/main/java/com/yuan/mallcartwriteapi/web/PaymentController.java) · [退款补偿](mall-portal/src/main/java/com/yuan/mallportal/lifecycle/RefundCompensationService.java) |
| [mall-search](mall-search/pom.xml) | 商品检索、索引同步与重建 | [搜索接口](mall-search/src/main/java/com/yuan/mallsearch/SearchController.java) · [索引重建](mall-search/src/main/java/com/yuan/mallsearch/IndexRebuildService.java) |

## 技术栈与源码

[父 POM](pom.xml) 统一管理 Java 17、Spring Boot 3.5.14、Spring Cloud 2025.0.2、Spring Cloud Alibaba 2025.0.0.0 和 Sa-Token 1.42.0。

| 技术 | 在项目中的用途 | 代码与配置 |
| --- | --- | --- |
| Spring Cloud Gateway · WebFlux | 网关按路径和 HTTP 方法匹配路由，在过滤器中执行限流 | [网关入口](mall-gateway/src/main/java/com/yuan/mallgateway/MallGatewayApplication.java) · [限流过滤器](mall-gateway/src/main/java/com/yuan/mallgateway/protection/R14RateLimitGatewayFilterFactory.java) |
| Nacos · Spring Cloud LoadBalancer | 注册和发现服务，按服务名转发请求。管理端可从 Nacos 加载配置 | [服务发现](mall-gateway/src/main/resources/application-discovery.properties) · [配置中心](mall-admin/src/main/resources/application-configcenter.properties) |
| OpenFeign · Resilience4j | 认证服务远程核验账号，通过信号量限制并发，并在依赖持续异常时熔断 | [Feign 接口](mall-auth/src/main/java/com/yuan/mallauth/client/AdminAccountClient.java) · [调用保护](mall-auth/src/main/java/com/yuan/mallauth/protection/AccountDependencyFacade.java) · [熔断配置](mall-auth/src/main/java/com/yuan/mallauth/protection/AccountProtectionConfig.java) |
| Sa-Token · Redis | 分别管理管理员和会员会话 | [管理员会话](mall-auth/src/main/java/com/yuan/mallauth/config/AdminSessionConfig.java) · [会员会话](mall-auth/src/main/java/com/yuan/mallauth/service/SaTokenMemberSessionGateway.java) |
| MySQL · Flyway | 管理端启动时执行数据库迁移，按版本维护表结构 | [Flyway 配置](mall-admin/src/main/resources/application.properties) · [迁移目录](database/migration) · [订单表](database/migration/V012__create_order_snapshot.sql) |
| MyBatis Spring Boot Starter 3.0.4 | 通过 Mapper 接口与 XML 映射商品查询和写入操作 | [ProductMapper](mall-admin/src/main/java/com/yuan/malladmin/mapper/ProductMapper.java) · [对应 SQL](mall-admin/src/main/resources/mapper/ProductMapper.xml) |
| Redis · Lua | 管理商品详情缓存的回填与失效，在网关实现共享令牌桶 | [详情缓存](mall-admin/src/main/java/com/yuan/malladmin/cache/ProductDetailCache.java) · [回填脚本](mall-admin/src/main/resources/redis/product-detail-fill.lua) · [令牌桶脚本](mall-gateway/src/main/resources/r14-token-bucket.lua) |
| Spring 事务管理 | 在同一数据库事务中写入订单和明细、预留库存、冻结优惠券与积分 | [下单事务](mall-portal/src/main/java/com/yuan/mallportal/member/service/OrderPlacementTxService.java) · [库存预留](mall-portal/src/main/java/com/yuan/mallportal/member/service/OrderStockReservationService.java) · [权益冻结](mall-portal/src/main/java/com/yuan/mallportal/member/service/OrderBenefitHoldService.java) |
| RabbitMQ · Spring AMQP | 将待发送事件存入本地 Outbox 表，由后台任务领取并投递 | [事件表](database/migration/V003__create_outbox_event.sql) · [调度任务](mall-portal/src/main/java/com/yuan/mallportal/messaging/OutboxDispatchJob.java) · [消息发布](mall-portal/src/main/java/com/yuan/mallportal/messaging/RabbitEventPublisher.java) |
| Elasticsearch | 将商品数据映射为索引文档，通过 HTTP 执行检索与索引操作 | [商品文档](mall-search/src/main/java/com/yuan/mallsearch/EsProductDocument.java) · [搜索服务](mall-search/src/main/java/com/yuan/mallsearch/ProductSearchService.java) · [HTTP 通信](mall-search/src/main/java/com/yuan/mallsearch/ElasticTransport.java) |
| Actuator · Micrometer · Prometheus · Grafana | 采集服务指标，配置抓取、告警和仪表盘 | [导出指标](mall-admin/src/main/java/com/yuan/malladmin/export/ExportObservabilityConfig.java) · [抓取配置](deploy/r15/monitoring/prometheus.yml) · [告警规则](deploy/r15/monitoring/alerts.yml) · [仪表盘](deploy/r15/monitoring/mall.json) |
| Docker Compose · Nginx | 编排服务和基础设施，通过反向代理提供 API 入口 | [Java 镜像](deploy/r15/Dockerfile.java) · [服务编排](deploy/r15/compose.yml) · [反向代理](deploy/r15/nginx.conf) |

## 沿业务流程读源码

### 提交订单时，价格和库存如何确定？

1. 从 [确认订单请求](docs/http/confirm-order.http) 进入 [确认订单服务](mall-portal/src/main/java/com/yuan/mallportal/member/service/ConfirmOrderService.java)，对照 [计价规则](docs/pricing-rules.md) 理解促销、优惠券和积分如何影响应付金额。
2. 跟随 [下单请求](docs/http/place-order.http) 进入 [下单接口](mall-portal/src/main/java/com/yuan/mallcartwriteapi/web/PublicOrderPlacementController.java) 和 [OrderPlacementFacade](mall-portal/src/main/java/com/yuan/mallportal/member/service/OrderPlacementFacade.java)。
3. 在 [下单事务](mall-portal/src/main/java/com/yuan/mallportal/member/service/OrderPlacementTxService.java) 中查看 [订单快照](mall-portal/src/main/java/com/yuan/mallportal/member/service/OrderSnapshotAssembler.java) 的生成和库存预留顺序，再对照 [事务测试](mall-portal/src/test/java/com/yuan/mallportal/member/OrderPlacementTransactionTest.java) 阅读异常分支。

### 商品修改后，搜索索引如何更新？

1. [商品服务](mall-admin/src/main/java/com/yuan/malladmin/service/ProductService.java) 通过 [OutboxWriter](mall-admin/src/main/java/com/yuan/malladmin/service/OutboxWriter.java) 记录商品变更。
2. 搜索模块的 [ProductEventRelay](mall-search/src/main/java/com/yuan/mallsearch/ProductEventRelay.java) 领取待发布事件，发送到 RabbitMQ 并检查发布确认。
3. 从 [消息接收器](mall-search/src/main/java/com/yuan/mallsearch/ProductChangedReceiver.java) 继续阅读 [索引同步逻辑](mall-search/src/main/java/com/yuan/mallsearch/ProductIndexSyncService.java) 和 [索引写入实现](mall-search/src/main/java/com/yuan/mallsearch/ProductIndexRepository.java)。

## 构建与验证

安装 JDK 17，在仓库根目录使用 Maven Wrapper。首次运行需要联网下载 Maven 和依赖。

```powershell
# Windows PowerShell
.\mvnw.cmd -Poffline-verification test
.\mvnw.cmd -DskipTests package
```

macOS 和 Linux 下将 `.\mvnw.cmd` 换成 `./mvnw`。父 POM 中的 `offline-verification` 排除了 `MallAdminApplicationTests` 和 `R11MySqlOptInTest`，完整联调还需要启动对应的数据库和中间件。

- **接口验证**　[HTTP 请求示例](docs/http) 包含登录、购物车、下单和导出等请求。账号、密码和令牌请放在本地 `docs/http/http-client.private.env.json` 中。
- **容器部署**　按照 [部署手册](deploy/r15/README.md) 准备 [环境配置](deploy/r15/.env.r15.example)，使用独立生成的密码和密钥。示例配置仅供本地学习使用。

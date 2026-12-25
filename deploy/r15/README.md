# R15：从可执行Jar到独立容器交付、Linux重建与恢复

日期：2026-12-13。下面全部针对重建项目，旧mall-swarm和旧Docker环境保持独立。代码、Jar打包、Compose解析和离线契约检查完成；实际镜像构建、容器启动、Linux与恢复演练由学习者执行。未执行的部分在`验收记录.md`中保持待执行。没有前端页面，本阶段Nginx提供API入口和一个简单的根路径JSON。

## 1．先复习知识点，再看文件

复习`微服务/Docker-项目部署.pptx`：第14—19页镜像/容器/命名及端口；第26—30页数据卷；后面的Dockerfile、容器网络与Compose部分。抽取记录在`mall-admin/target/verification/r15/material-review.json`。不要把“容器Up”当成“业务已经验收”。

| 知识点 | 当前任务中的含义 | 对应文件 |
|---|---|---|
| Jar | 编译后的Java程序和依赖 | 各模块pom、target/app.jar |
| 镜像 | Jar、JRE和启动方式组成的运行模板 | Dockerfile.java |
| 容器 | 一个镜像启动的一次独立进程环境 | compose.yml各service |
| 环境变量 | 告诉同一份程序连接哪套依赖 | .env.r15、Compose environment、application-docker.properties |
| 容器网络 | 同网内用服务名与容器端口通信 | backend/entry/telemetry |
| 数据卷 | 把需要保留的数据放在容器生命周期之外 | MySQL、Redis、Nacos、Rabbit、ES、导出及日志卷 |
| 就绪检查 | 判断此进程当前是否满足选定接流量条件 | HealthProbe、Actuator readiness |
| 镜像锁定 | 记录并核对将运行的确切内容 | images.public-lock.json、release manifest |
| 备份恢复 | 保存一致数据，并在另一套目标里核验能否恢复 | ops.py backup/restore |
| 应用回滚 | 切回旧程序，保留已经提交的数据 | ops.py rollback及兼容性审查 |

`.env`只负责Compose变量替换，不会自动变成Java配置。Compose的environment选择哪些变量进入容器；Spring再通过配置占位符读取。容器内的`127.0.0.1`是容器自己，所以MySQL地址是`mysql:3306`，不是IDE使用的`127.0.0.1:3307`。

## 2．新手按什么顺序变更代码

1. 在父pom统一`finalName=app`，给portal补Spring Boot ZIP/PropertiesLauncher打包；给portal/search补Actuator和Prometheus依赖。不要先编Dockerfile，再发现根本没有可启动Jar。
2. 写五个模块的`application-docker.properties`，统一容器内业务8080、管理8081、0.0.0.0监听及依赖地址。原IDE配置保留。
3. 保留portal的会员API、购物车写API和定价CLI，部署时通过LOADER_MAIN选择入口，不把它们合并。沙箱支付加显式sandbox profile，一次性账号初始化加显式bootstrap profile。
4. 写HealthProbe和Dockerfile，再写Compose的网络、环境、数据卷和depends_on。先基础设施，再迁移所有者admin，再其余应用，再Nginx。
5. 把Nginx路径与既有网关路由对齐；为固定可信Nginx补来源解析，不能直接相信任意X-Forwarded-For。
6. 接入实际业务积压指标、Prometheus和Grafana；再增加trace元数据、发布/消费MDC作用域。V018只增加可空观测列，不改变事件业务payload/schemaVersion。
7. 编写发布、镜像转运、停写备份、独立恢复、兼容回滚工具；最后才按步骤执行实际部署验收。

## 3．Jar怎样变成多个应用进程

原项目当前有五个Maven模块，但部署有六个常驻Java进程：

| Compose服务 | Jar来源 | main入口 | 连接方式 |
|---|---|---|---|
| admin | mall-admin | MallAdminApplication | 向独立Nacos注册mall-admin，唯一Flyway所有者 |
| auth | mall-auth | MallAuthApplication | 向Nacos注册mall-auth，核验admin走lb，会员内部API走member DNS |
| gateway | mall-gateway | MallGatewayApplication | 向Nacos注册mall-gateway，保持原23条显式路由 |
| member | mall-portal | MemberApiApplication | auth通过http://member:8080调用，无需虚构一个Nacos注册 |
| cart | mall-portal | CartWriteApiApplication | gateway通过http://cart:8080调用，保留原分离设计 |
| search | mall-search | MallSearchApplication | gateway通过http://search:8080调用 |

portal的`app.jar` Main-Class是PropertiesLauncher，默认Start-Class仍是原定价CLI；Compose为member/cart设置不同LOADER_MAIN。因此共享镜像不等于共享内存、线程或Spring容器。一次性订单事件恢复使用同一Jar中的OrderRecoveryApplication，也不新增HTTP端口。

Dockerfile.java先用JDK编译一个很小的HealthProbe，再将probe class及已构建Jar复制到JRE镜像。探针也是独立JVM，启动时显式清除应用JAVA_TOOL_OPTIONS/JDK_JAVA_OPTIONS，限制为8—32MiB堆，避免每次探针继承384MiB预算或重写主进程同一个GC日志。镜像用10001用户运行，业务可写路径只放在数据/日志卷，/tmp用tmpfs，根文件系统只读。镜像构建时不读取.env、私有运行配置、堆文件或数据库备份；`.dockerignore`仍允许`target/app.jar`进入构建上下文。

```mermaid
flowchart TD
    S[Java源码与pom] --> M[Maven offline-verification verify]
    M --> J[五个模块target/app.jar]
    J --> D[Dockerfile.java：Jar加JRE和HealthProbe]
    D --> I[版本化应用镜像]
    I --> A[admin/auth/gateway/search进程]
    I --> P[portal镜像]
    P -->|LOADER_MAIN| R[member进程]
    P -->|LOADER_MAIN| W[cart进程]
```

基础镜像的公开manifest元数据已经核对，11个引用写入digest锁。它只证明查询到相应manifest，不证明镜像已拉取、插件已构建或应用已运行。ES使用相同8.18.8版本的官方library镜像镜像站，并在Dockerfile中安装同版本smartcn。

## 4．一个真实API请求在容器之间怎样走

请求示例：`http://127.0.0.1:18080/api/mall-admin/products`。

1. 宿主机18080映射到Nginx容器8080。
2. Nginx的`location /api/`与`proxy_pass http://gateway:8080/`末尾斜杠配合，去掉/api前缀。
3. gateway收到`/mall-admin/products`，匹配原admin-products路由，再StripPrefix去掉/mall-admin。
4. gateway按Nacos中mall-admin实例地址转发，admin收到`/products`。
5. admin执行原鉴权、Service、Mapper、数据库逻辑；响应原路返回。

```mermaid
flowchart LR
    U[客户端18080/api/mall-admin/products] --> N[Nginx8080：去掉/api]
    N --> G[gateway8080：匹配原路由并去掉/mall-admin]
    G -->|lb/Nacos中的地址| A[admin8080/products]
    A --> DB[mysql3306]
    A --> R[redis6379]
```

最终配置没有发布gateway、admin、auth、member、cart、search、MySQL、Redis、Rabbit、Nacos或ES宿主机端口。monitor覆盖文件只将Prometheus19090和Grafana13000绑定到宿主机127.0.0.1。初始化Nacos的临时覆盖文件另开28880/28848/29848，也是环回绑定，避免占用此前学习环境的18880等端口。

backend/entry/telemetry为独立内部网络；Nginx另连edge。admin/auth/gateway有固定backend地址并用SERVICE_REGISTER_IP注册，防止把IDE的127.0.0.1或不可达管理网地址注册进去。固定子网只是本学习环境的可审查选择，执行前要检查与已有Docker/VPN网络是否冲突。

Nginx覆盖`X-Mall-Client-IP=$remote_addr`；gateway只有看到固定R15_PROXY_IP这个真实socket来源，才接受该头。普通客户端的伪造头被忽略；可信代理传来的缺失、重复、非法地址报错。LOGIN仍按真实客户端来源限流，ADMIN/MEMBER仍从auth的/me获取身份。代理头不是登录凭据。

## 5．健康检查、监控和日志之间的关系

HealthProbe访问容器自己的`127.0.0.1:8081/actuator/health/readiness`，只有HTTP200才退出0。Compose用service_healthy控制启动顺序，但它不是持续故障自动切流平台，也不保证业务已经可用。

| 应用 | readiness依赖 |
|---|---|
| admin | readinessState、MySQL、Redis |
| auth | readinessState、Redis，不把admin宕机直接等同auth进程死亡 |
| gateway | readinessState、Redis |
| member | readinessState、MySQL |
| cart | readinessState、MySQL、Redis；MQ故障不禁止可落Outbox的写入 |
| search | readinessState、MySQL；启动前Compose检查ES/Rabbit，就绪端点本身不保证别名和所有搜索语义 |

liveness只包含进程存活状态，不因所有外部依赖抖动而反复重启。member的内部凭据过滤器只映射/internal/*，所有内部业务仍受保护，管理端点不再误收403。管理端口不发布到公网。

DeploymentMetricsConfiguration用单独的1线程调度器后台采样。SQL只读、每条设2秒查询超时，使用现有连接池；抓取指标时不执行SQL。采样失败时保留旧值但sample.up=0，sample.age继续增长，不能把旧积压伪装成0。member的none角色不注册虚假的采样健康值。

实际指标包括Outbox待投递/DEAD/最老年龄、Inbox重试/DEAD、到期未支付订单、未结退款、搜索任务及版本差。Hikari由现有连接池指标观察，不套用Druid名称。Grafana16个面板覆盖HTTP/JVM/GC/线程/连接池/导出/消息/订单/搜索/补偿；HTTP5xx曲线不是业务code成功率，功能验收仍需检查响应体。

trace链：网关生成traceId → HTTP/Feign传递 → 请求线程MDC → 与业务同事务写入Outbox.trace_id → 后台领取保留traceId → Rabbit发布头X-Trace-Id → 消费者临时MDC → 日志记录eventId/orderId或productId → finally恢复线程原上下文。指标不使用订单ID、用户ID等高基数标签。

```mermaid
flowchart TD
    H[HTTP请求traceId] --> T[请求线程TraceScope/MDC]
    T --> O[原业务事务写Outbox及可空trace_id]
    O --> P[后台领取并发布，恢复该trace]
    P --> B[Rabbit消息头X-Trace-Id]
    B --> C[消费者TraceScope及eventId日志]
    C --> F[原事务/ACK流程不变，finally恢复MDC]
    Q[业务与JVM状态] --> M[Micrometer/后台只读采样]
    M --> A[容器8081 Actuator]
    A --> PR[Prometheus]
    PR --> GR[Grafana及告警]
```

旧Outbox行trace_id为空时不会伪造原请求trace；可以按eventId关联。独立扫描生成的事件、失败恢复及搜索合并任务也不保证都保留同一个原始请求trace，按持久eventId/聚合ID继续关联。这里没有声称已实现完整分布式链路追踪平台。

## 6．你在Windows构建机实际执行的顺序

下面以mall项目根目录为当前位置。它们是你执行的命令，不代表本次已经启动过容器。

```powershell
# ① 生成独立私有环境；存在时拒绝覆盖，不打印密码
python deploy/r15/ops.py prepare

# ② 编译、离线可执行测试、打包五个Jar
mvn -Poffline-verification verify

# ③ 校验Compose，拉取固定基础镜像，构建应用/ES/Nginx镜像
python deploy/r15/ops.py validate
python deploy/r15/ops.py pull
python deploy/r15/ops.py build

# ④ 启动独立基础设施
python deploy/r15/ops.py infra
```

`offline-verification`明确排除旧MallAdminApplicationTests整应用启动测试及R11MySqlOptInTest真实数据库测试，不将它们伪装为通过。其余离线测试使用替身。真实测试要另备明确隔离的环境，不让构建过程自动连接当前学习库。

新`.env.r15`包含独立随机凭据。生成NACOS_PASSWORD不等于初始化账号：临时叠加setup文件，进入`http://127.0.0.1:28880`，用该私有值初始化新的Nacos管理员；创建namespace ID为mall-r15-learning的独立空间，在group MALL_REBUILD导入`nacos/mall-admin-docker.properties`。它只含非敏感业务规则，不把数据库密码搬到Nacos。

```powershell
docker compose --env-file deploy/r15/.env.r15 -f deploy/r15/compose.yml -f deploy/r15/compose.setup.yml up -d --no-build --pull never nacos

# ⑤ 所有常驻应用尚未启动时，迁移并初始化一次新管理员
python deploy/r15/ops.py bootstrap-admin

# ⑥ 首次为新ES建立物理索引和别名，后台消息组件关闭
python deploy/r15/ops.py bootstrap-search --target mall-products-v202612130001
```

bootstrap-admin通过getpass读取新管理员密码，只通过子进程环境传入，不写命令行、不写镜像；它使用显式bootstrap profile，不打开local的其他功能，已有账号不覆盖。admin独占Flyway，当前包含V018可空trace元数据迁移，其余应用不迁移。

首次搜索初始化复用IndexRebuildService，创建新物理索引、校验数量/样本、切换mall-products别名。不能跳过这步就把搜索接口200当成功。已有别名时，重建还要求先排空相关工作；切换结果不确定时保留维护门闩，不能乱删索引或强行开闸。

从Nacos控制台导出本namespace配置ZIP；从Rabbit导出定义JSON。可在初始化期间使用`docker compose ... exec -T rabbitmq rabbitmqctl export_definitions /tmp/r15-definitions.json`后用同一项目的compose cp复制到`deploy/r15/private/`。这些导出文件按敏感交付物保存，绝不提交公开仓库。

```powershell
# ⑦ 冻结：记录部署文件、迁移、Jar摘要，镜像ID、平台及基础设施导出摘要
python deploy/r15/ops.py freeze --release deploy/r15/releases/r15-learning-1 --nacos-export deploy/r15/private/nacos-configs.zip --rabbit-definitions deploy/r15/private/rabbit-definitions.json

# ⑧ 核对冻结内容后启动最终拓扑，不再叠加setup文件
python deploy/r15/ops.py up --release deploy/r15/releases/r15-learning-1
python deploy/r15/ops.py status
```

最终up会按新配置重建需要移除setup端口的Nacos容器，持久卷保留。必须再检查真实ps/inspect，确认28880等临时端口确实消失。不要只删除覆盖文件就认为运行端口已经删除。

此时访问API入口18080、Prometheus19090、Grafana13000；Grafana用户名mall_monitor，密码从本项目私有环境取得。依次验收登录、权限、商品、会员、购物车、下单取消、签名沙箱回调、搜索同步、导出和重启恢复，检查HTTP及业务code。沙箱支付内存丢失后查询UNKNOWN，不虚构真实第三方支付或退款成功。

本机可让旧IDE环境继续存在，但只有独立namespace/项目/卷/地址且资源足够时才算真正隔离；不通过停止旧项目来伪造隔离。若你手动复用namespace，必须先处理旧IDE实例，不能把宿主机地址混进容器注册列表。

## 7．为什么发布需要manifest，Linux怎样重建

tag只是名字，可以被新构建覆盖；registry digest标识仓库manifest；本地Image ID标识实际镜像配置内容。这些不是同一个字段。`freeze`记录真实Image ID与平台、可取得的RepoDigests，不能在尚未构建时编一个digest。

公开基础镜像已固定digest，但docker save/load不应被假定必然保留全部RepoDigest查询能力。因此freeze还给基础/工具镜像建立确定别名，写runtime-images.env；保存这些别名，Linux加载后按Image ID验证。up自动在私有环境之后加载这份只含镜像引用的文件，并阻止宿主机同名环境变量偷偷覆盖冻结值。

```powershell
python deploy/r15/ops.py save-images --release deploy/r15/releases/r15-learning-1
```

交付：本项目代码/部署文件、该release目录及其images.tar/校验文件、配置导出；私有.env.r15通过单独安全渠道提供。不要把.env放进镜像。以字节保留方式传输已冻结文件，避免跨平台换行转换后摘要不一致；摘要不同就重新审查并生成新版本，不关闭校验。

Linux选择新目录，例如`/opt/mall-r15/releases/r15-learning-1`，使用Docker Linux引擎、Compose v2及Python3.10+。执行`python3 deploy/r15/linux_preflight.py`，只检查不安装、不改sysctl或防火墙。当前完整示例预算要求引擎至少12GiB内存、15GiB可用磁盘、vm.max_map_count至少1048576；这是学习基线，不是所有实际负载的容量保证。

```bash
python3 deploy/r15/ops.py load-images --release deploy/r15/releases/r15-learning-1
python3 deploy/r15/ops.py infra --release deploy/r15/releases/r15-learning-1
# 通过本机临时setup覆盖＋SSH隧道初始化新的Nacos账号、namespace和配置；过程同上。
python3 deploy/r15/ops.py bootstrap-admin --release deploy/r15/releases/r15-learning-1
python3 deploy/r15/ops.py bootstrap-search --release deploy/r15/releases/r15-learning-1 --target mall-products-v202612130002
python3 deploy/r15/ops.py up --release deploy/r15/releases/r15-learning-1
```

Linux保持Nginx环回访问，可由你建立SSH隧道到18080；初始化控制台隧道目标28880。公开网站的域名/TLS/防火墙由实际部署另行配置，本阶段没有编造域名和证书，也没有把基础设施开放到公网。没有Linux主机运行证据时，本节只能标为交付实现完成，不能标Linux验收通过。

## 8．备份怎样与事务、消息和文件连起来

直接复制在线MySQL目录不是本工具的逻辑备份。先停本项目应用写入，再执行single-transaction/quick的mysqldump，并一起保存迁移历史、关键表数量、Nacos/Rabbit导出、导出文件卷及摘要。

```powershell
python deploy/r15/ops.py quiesce
python deploy/r15/ops.py backup --release deploy/r15/releases/r15-learning-1 --directory deploy/r15/backups/r15-check-1 --nacos-export deploy/r15/private/nacos-configs.zip --rabbit-definitions deploy/r15/private/rabbit-definitions.json
python deploy/r15/ops.py restore --release deploy/r15/releases/r15-learning-1 --directory deploy/r15/backups/r15-check-1
```

quiesce只停止本项目Nginx和应用，不删除卷。backup会再确认应用没有运行；你还须保证没有其他人工或外部写入者。SQL和文件以流方式传输，不把整个备份加载到内存。恢复还核对冻结积分与HELD记录、HELD券与未支付订单、SKU锁定量与未支付订单行数量；这些约束依赖当前重建项目的资源预占设计，不直接套给别的业务模型。应用账号权限另存为审查证据，不盲目执行指向原库的GRANT语句。

```mermaid
flowchart TD
    Q[停止本项目应用写入] --> B[MySQL逻辑备份＋导出卷tar＋配置导出]
    B --> H[记录SHA、表数量、Flyway历史]
    H --> V[恢复前验证备份摘要]
    V --> D[创建全新mall_restore_*数据库]
    D --> R[导入，不切换应用配置]
    R --> C[核对数量、迁移、库存和订单金额约束]
    C --> F[核对未过期SUCCESS导出与tar内文件大小/摘要]
    F --> N[解包到新的项目restore_exports_*卷]
    N --> REPORT[生成隔离恢复报告，应用切换仍待验收]
```

恢复从不DROP当前库，也不把应用指向恢复库，不自动启动消费者。恢复报告只证明检查的数量/约束/文件一致，不冒充所有业务语义通过。

需要继续验证恢复后的应用时，先保持停写，再显式准备另一份配置。下面报告文件名要替换成restore实际生成的文件名：

```powershell
python deploy/r15/ops.py prepare-restored-config --restore-report deploy/r15/backups/r15-check-1/替换为实际恢复报告.json --output-env deploy/r15/private/restored.env --session-database 3
python deploy/r15/ops.py --env-file deploy/r15/private/restored.env infra --release deploy/r15/releases/r15-learning-1
python deploy/r15/ops.py --env-file deploy/r15/private/restored.env bootstrap-search --release deploy/r15/releases/r15-learning-1 --target mall-products-v202612130003
python deploy/r15/ops.py --env-file deploy/r15/private/restored.env up --release deploy/r15/releases/r15-learning-1
```

prepare-restored-config只授权本项目应用账号访问新恢复库，生成新的私有环境，不覆盖原.env；它要求选定Redis会话库为空，不清空任何库。它还创建独立Rabbit vhost，选择新的ES卷，避免恢复应用消费原队列中的消息或把旧ES投影当成恢复结果。随后infra会在保留原卷的情况下使用新ES卷，bootstrap-search从恢复库重建。恢复后的应用仍使用同一Compose项目，不能与原应用同时运行；原MySQL库、ES卷、导出卷及原配置保留，回到原配置前先quiesce。真实登录、订单、权益、消息及导出功能检查完成后，才填写应用恢复验收。

Redis会话本备份不恢复，恢复环境重新登录；缓存可回源。ES从恢复的MySQL重建投影。Rabbit只导出定义，不把在线卷副本当一致消息备份。Broker丢失后，NEW/RETRY由原扫描继续，SENT不能假设Broker还保留。

确已审查Broker丢失、应用已停写时，可逐条运行：

```powershell
python deploy/r15/ops.py recover-order-event --release deploy/r15/releases/r15-learning-1 --outbox-id 123 --broker-loss-confirmed
```

这个命令选择独立无Web/调度器维护入口，调用既有OutboxClaimService.replayConfirmed，只将一条符合范围的SENT订单事件重新放回NEW，原eventId保持。消费者靠原Inbox及业务CAS防重，不能换新eventId“恢复”，也不能无审核批量重放所有支付消息。DEAD、无效消息、搜索任务及补偿仍走已有人工审查路径；恢复Nacos到新namespace，核对环境地址，不能导回Windows的127.0.0.1服务地址。

## 9．升级和回滚怎样保证不误删业务数据

发布新APP_VERSION → 构建并冻结新release → 停写备份 → 兼容性审查 → 新镜像启动 → 功能回归。Compose是单机交付，不承诺零停机。

up会核对实际Image ID、平台和部署文件摘要；数据库出现目标release没有的迁移脚本时，拒绝直接以普通up启动旧版本。回滚必须先审查schema、消息schemaVersion、幂等记录、ES别名、导出文件兼容性。

把`rollback-compatibility.example.json`复制到private目录，填写目标版本、当前Flyway历史摘要、已验证备份位置和审查结论。只有确认兼容才设database_compatibility_verified=true，再将.env中的APP_VERSION切到已冻结旧版本，使用那一版部署文件：

```powershell
python deploy/r15/ops.py rollback --release deploy/r15/releases/已冻结旧版本 --compatibility deploy/r15/private/rollback-review.json
```

工具核对当前数据库历史与审查摘要相同，才请求旧镜像启动。它不反向执行DDL，不清空订单、库存、Inbox或Outbox，不执行down -v。示例审查文件默认false，不能直接拿来通过。

## 10．本阶段证据边界与后续验收

已实际完成：五模块离线检查与Jar打包；portal多个入口和启动器静态核对；Compose真实解析（仅dummy环境）；部署/恢复工具的替身及文件检查；基础镜像公开manifest核对。实际镜像构建、容器健康、Linux重建、真实数据库/文件恢复与回滚尚未执行，保留待执行。

本轮早期曾将旧整应用contextLoads测试误纳入，它依赖真实私有配置而失败；后续明确排除该项及真实MySQL opt-in测试，保留原测试与失败记录，不将其计入离线通过。工具测试中的Docker/MySQL调用全部为替身，不能据此宣布真实恢复成功。

参考：[Compose启动依赖](https://docs.docker.com/compose/how-tos/startup-order)、[Spring Boot PropertiesLauncher](https://docs.spring.io/spring-boot/specification/executable-jar/property-launcher.html)、[Nacos 3健康端点](https://nacos.io/en/docs/latest/manual/admin/monitor/)。当前实际文件覆盖第13—14章较早的示意模板；模板原文保留，执行以本节及当前deploy/r15目录为准。

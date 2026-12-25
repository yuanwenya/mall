# mall重建与本地真实mall-swarm源码差异清单

审计日期：2026-11-07（Asia/Shanghai）。本报告只读对比源码；没有改业务代码、合并启动类、执行SQL迁移或运行服务。

## 1. 对比对象与边界

- 重建：`mall`。
- 原真实项目：`projects\mall-swarm`，以当前本地文件为准，不假设等于某个网络发行版；此前学习修改也属于此次原项目现状。
- 全量枚举并提取所纳入文件的路径、类别、类/公开方法摘要及SHA256；对主要业务调用链、Mapper SQL、迁移与配置结构做静态语义对照。**不宣称704个文件逐行人工证明等价，也不将文件存在当作运行成功。**
- 不读取`.env*`、IDE私有运行配置；排除`.git`、`.idea`、`.run`、`target`、`node_modules`等构建/私有目录。纳入Java、XML、SQL、properties/YAML、PowerShell/shell、Lua、HTTP及Dockerfile。Markdown和图片/PPT等不计为生产代码。
- 本次没有新增依赖、联网升级、访问数据库、发送登录请求或进行真实服务验收。运行状态、容器实际镜像、数据库实际表数均不能从此报告推断。

结论：当前工程是围绕真实商城主题构建的**自定义学习实现**，不是原项目逐文件复刻。部分差异是有意增强，部分改变了业务结果，部分是尚未实施；不能统一叫作Bug，也不能继续将其都称为“原项目就是这样”。

## 2. 数量及相同点

| 项目 | 重建 | 本地原项目 |
| --- | ---: | ---: |
| 纳入代码/配置/脚本文件 | 327 | 704 |
| src/main/java文件 | 216 | 526 |
| src/test文件 | 48 | 7 |
| SQL定义业务表 | 18 | 76 |

两边父POM当前均为Java 17、Spring Boot 3.5.14、Spring Cloud 2025.0.2、Alibaba 2025.0.0.0、Sa-Token 1.42.0。**不能将这些版本称为重建相对当前原项目的升级。**双方都使用Spring、MyBatis、BCrypt、BigDecimal和事务，但具体装配、模型、认证模式与金额规则存在下述差异。

Java文件数量包含DTO、record、模型和生成代码；原MBG生成类占较大比例，不能拿526与216直接评判功能或代码质量。

## 3. 差异索引

| 编号 | 对比项 | 分类 |
| --- | --- | --- |
| D01 | 模块边界与公共层 | 架构偏离 |
| D02 | portal启动入口与额外端口 | 架构偏离 |
| D03 | Bean装配与Service组织 | 实现方式不同 |
| D04 | 根目录遗留启动骨架 | 工程整理项 |
| D05 | Mapper与SQL生成方式 | 实现方式不同 |
| D06 | 数据库初始化与迁移 | 流程新增/数据不兼容 |
| D07 | 登录校验与令牌签发位置 | 架构偏离 |
| D08 | Sa-Token令牌模式 | 认证协议不同 |
| D09 | 网关鉴权责任 | 架构偏离 |
| D10 | 权限模型与后台管理接口 | 模型不同/功能未完成 |
| D11 | Session数据及账户版本复核 | 重建新增保护 |
| D12 | 服务间调用与内部凭据 | 实现方式不同/新增边界 |
| D13 | auth承担会员业务代理 | 架构偏离 |
| D14 | API路径、参数与兼容性 | 接口契约不同 |
| D15 | 响应封装与HTTP异常状态 | 接口契约不同 |
| D16 | 分页与查询参数 | 实现与返回契约不同 |
| D17 | SPU商品字段及价格含义 | 数据模型不同 |
| D18 | SKU规格与库存字段 | 数据模型不同 |
| D19 | 属性分类、参数与可选值 | 数据模型不同 |
| D20 | 商品修改并发与业务限制 | 重建新增限制/保护 |
| D21 | 商品管理覆盖范围 | 原功能未完成 |
| D22 | 会员账户模型和功能覆盖 | 模型不同/未完成 |
| D23 | 购物车持久化结构与选中方式 | 数据模型不同 |
| D24 | 购物车数量修改 | 重建新增并发保护 |
| D25 | 购物车闭环 | 原功能未完成 |
| D26 | 促销计算粒度 | 业务规则偏离 |
| D27 | 折扣和满减叠加及档位 | 业务规则偏离 |
| D28 | 优惠分摊与舍入 | 重建新增算法 |
| D29 | 优惠券表、范围和选券标识 | 数据/业务规则不同 |
| D30 | 领券、发券和用券生命周期 | 原功能未完成 |
| D31 | 积分抵扣规则来源和基数 | 业务规则不同 |
| D32 | 运费规则 | 业务规则偏离 |
| D33 | 报价门面与下单边界 | 重建新增拆分/订单未完成 |
| D34 | 商品详情缓存与版本栅栏 | 重建新增设计 |
| D35 | 缓存回源并发控制 | 重建新增设计 |
| D36 | 本地消息表、缓存失效重试与Job | 重建新增设计 |
| D37 | Nacos与动态配置教学链 | 环境/实现范围不同 |
| D38 | 部署范围 | 原部署能力尚未复刻 |
| D39 | TraceId、实例标识及运维 | 新增与缺失并存 |
| D40 | 订单管理、支付和售后 | 原功能未实现 |
| D41 | 搜索、Mongo、对象存储与营销内容 | 原功能未实现 |
| D42 | 测试和学习校验代码 | 实现范围不同/验收边界 |

## 4. 逐项对照及代码依据

### D01 模块边界与公共层

分类：架构偏离。

原项目：父POM包含common、mbg、demo、admin、search、portal、monitor、gateway、auth九个模块；通用响应、异常、Redis能力和生成模型有独立公共模块。

重建项目：父POM只列admin、auth、gateway、portal四个模块；各模块自建响应/异常/DTO，没有原来的common、mbg、search、monitor模块。

影响：这是自定义学习工程结构；并不等于原项目模块已全部复刻。跨服务重复DTO需要自行维护契约。

重建代码：

- [pom.xml](<../../pom.xml>)
- [mall-auth/src/main/java/com/yuan/mallauth/common/ApiResponse.java](<../../mall-auth/src/main/java/com/yuan/mallauth/common/ApiResponse.java>)

原项目代码：

- `mall-swarm/pom.xml`
- `mall-swarm/mall-common/src/main/java/com/macro/mall/common/api/CommonResult.java`

### D02 portal启动入口与额外端口

分类：架构偏离。

原项目：MallPortalApplication统一启动门户Web应用；MyBatisConfig扫描公共Mapper及portal DAO，并启用事务管理。

重建项目：同一portal模块保留CLI入口MallPortalApplication，另有MemberApiApplication和CartWriteApiApplication两个Web入口，分别使用独立配置与profile；会员读入口18003、购物车写入口18004。

影响：为读写学习阶段分设进程是重建新增设计，不是原商城把每个Service单开端口。未执行任何入口合并。

重建代码：

- [mall-portal/src/main/java/com/yuan/mallportal/MallPortalApplication.java](<../../mall-portal/src/main/java/com/yuan/mallportal/MallPortalApplication.java>)
- [mall-portal/src/main/java/com/yuan/mallmemberapi/MemberApiApplication.java](<../../mall-portal/src/main/java/com/yuan/mallmemberapi/MemberApiApplication.java>)
- [mall-portal/src/main/java/com/yuan/mallmemberapi/MemberApiConfiguration.java](<../../mall-portal/src/main/java/com/yuan/mallmemberapi/MemberApiConfiguration.java>)
- [mall-portal/src/main/java/com/yuan/mallcartwriteapi/CartWriteApiApplication.java](<../../mall-portal/src/main/java/com/yuan/mallcartwriteapi/CartWriteApiApplication.java>)
- [mall-portal/src/main/java/com/yuan/mallcartwriteapi/CartWriteApiConfiguration.java](<../../mall-portal/src/main/java/com/yuan/mallcartwriteapi/CartWriteApiConfiguration.java>)

原项目代码：

- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/MallPortalApplication.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/config/MyBatisConfig.java`

### D03 Bean装配与Service组织

分类：实现方式不同。

原项目：业务通常采用Service接口、ServiceImpl实现类与@Service，注入大量使用@Autowired；部分事务注解位于Service接口上。

重建项目：大量具体类使用构造器注入；计价内核是普通Java类，通过CheckoutPricingConfig的@Bean显式组装；购物车写配置还显式注册MapperFactoryBean。

影响：@Bean和@Service均可注册Bean，区别是装配位置和扫描边界；这不是由Spring版本决定的。单构造器注入依赖不等于自动注入请求业务参数。

重建代码：

- [mall-portal/src/main/java/com/yuan/mallportal/config/CheckoutPricingConfig.java](<../../mall-portal/src/main/java/com/yuan/mallportal/config/CheckoutPricingConfig.java>)
- [mall-portal/src/main/java/com/yuan/mallcartwriteapi/CartWriteApiConfiguration.java](<../../mall-portal/src/main/java/com/yuan/mallcartwriteapi/CartWriteApiConfiguration.java>)

原项目代码：

- `mall-swarm/mall-admin/src/main/java/com/macro/mall/service/PmsProductService.java`
- `mall-swarm/mall-admin/src/main/java/com/macro/mall/service/impl/PmsProductServiceImpl.java`

### D04 根目录遗留启动骨架

分类：工程整理项。

原项目：业务代码位于各实际模块。

重建项目：父工程根下还存在src/main/java/com/yuan/mall/MallApplication.java及根测试骨架，而父POM是packaging=pom，只聚合四个子模块。

影响：该骨架不是当前四模块标准Maven生产编译入口；容易误以为存在统一启动全部服务的main方法。这里只记录，不删除。

重建代码：

- [src/main/java/com/yuan/mall/MallApplication.java](<../../src/main/java/com/yuan/mall/MallApplication.java>)
- [pom.xml](<../../pom.xml>)

原项目代码：

- `mall-swarm/pom.xml`

### D05 Mapper与SQL生成方式

分类：实现方式不同。

原项目：mall-mbg包含生成的Model、Example、Mapper/XML；admin和portal再用DAO/XML实现复杂查询。

重建项目：手写精简Model/record、Mapper和XML，直接编写条件与分页SQL，没有PmsProductExample一整套生成结构。

影响：方法名、字段、SQL及结果映射均不能拿原项目生成文件直接替换。

重建代码：

- [mall-admin/src/main/java/com/yuan/malladmin/mapper/ProductMapper.java](<../../mall-admin/src/main/java/com/yuan/malladmin/mapper/ProductMapper.java>)
- [mall-admin/src/main/resources/mapper/ProductMapper.xml](<../../mall-admin/src/main/resources/mapper/ProductMapper.xml>)

原项目代码：

- `mall-swarm/mall-mbg/src/main/java/com/macro/mall/model/PmsProductExample.java`
- `mall-swarm/mall-mbg/src/main/java/com/macro/mall/mapper/PmsProductMapper.java`

### D06 数据库初始化与迁移

分类：流程新增/数据不兼容。

原项目：参考SQL为document/sql/mall.sql，包含76张业务表的建表语句和原项目数据；当前对照不是线上数据库。

重建项目：database/migration中的15个Flyway脚本定义18张业务表；Flyway历史表由运行时创建，不算在这18张中。admin负责加载迁移资源。

影响：Flyway是版本化执行SQL，不是自动把已有数据库搬进Docker。原SQL与重建模型不兼容，不能直接覆盖导入当作升级。

重建代码：

- [mall-admin/pom.xml](<../../mall-admin/pom.xml>)

原项目代码：

- `mall-swarm/document/sql/mall.sql`

### D07 登录校验与令牌签发位置

分类：架构偏离。

原项目：auth的AuthController按clientId转发登录；实际密码检查和StpUtil/StpMemberUtil.login发生在admin/portal服务。

重建项目：auth先调用内部账户核验接口取得principal，再由AuthSessionService或会员SessionGateway签发会话；账户服务不在该核验接口签发token。

影响：原链路是auth代理登录，重建链路是账户核验和会话签发分离；不能用同一张登录流程图说明。

关键调用：`login / verifyCredentials / verify / sessions.login`。

重建代码：

- [mall-auth/src/main/java/com/yuan/mallauth/service/AuthSessionService.java](<../../mall-auth/src/main/java/com/yuan/mallauth/service/AuthSessionService.java>)
- [mall-auth/src/main/java/com/yuan/mallauth/service/SaTokenMemberSessionGateway.java](<../../mall-auth/src/main/java/com/yuan/mallauth/service/SaTokenMemberSessionGateway.java>)
- [mall-admin/src/main/java/com/yuan/malladmin/controller/InternalAccountController.java](<../../mall-admin/src/main/java/com/yuan/malladmin/controller/InternalAccountController.java>)
- [mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberInternalAccountController.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberInternalAccountController.java>)

原项目代码：

- `mall-swarm/mall-auth/src/main/java/com/macro/mall/auth/controller/AuthController.java`
- `mall-swarm/mall-admin/src/main/java/com/macro/mall/service/impl/UmsAdminServiceImpl.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/service/impl/UmsMemberServiceImpl.java`

### D08 Sa-Token令牌模式

分类：认证协议不同。

原项目：admin配置StpLogicJwtForSimple，gateway的会员工具也使用该JWT Simple逻辑；这份本地原项目不是旧版Spring Security OAuth2实现。

重建项目：使用普通StpLogic("admin")和StpLogic("member")，配置random-64令牌及Redis会话。

影响：同用Sa-Token不等于同用JWT。原JWT Simple也不能直接推断为无任何Redis/session依赖；各服务独立验JWT、刷新令牌、密钥轮换尚未落地。

重建代码：

- [mall-auth/src/main/java/com/yuan/mallauth/config/AdminSessionConfig.java](<../../mall-auth/src/main/java/com/yuan/mallauth/config/AdminSessionConfig.java>)
- [mall-auth/src/main/java/com/yuan/mallauth/config/MemberSessionConfig.java](<../../mall-auth/src/main/java/com/yuan/mallauth/config/MemberSessionConfig.java>)

原项目代码：

- `mall-swarm/mall-admin/src/main/java/com/macro/mall/config/SaTokenConfigure.java`
- `mall-swarm/mall-gateway/src/main/java/com/macro/mall/util/StpMemberUtil.java`

### D09 网关鉴权责任

分类：架构偏离。

原项目：SaTokenConfig注册SaReactorFilter：白名单外会员路径查会员登录，后台路径查后台登录，并从Redis路径规则匹配资源权限。

重建项目：gateway主要负责路由、TraceId和网关异常；后台权限检查在AdminPermissionService，会员会话在auth处理，并调用portal复核账户。

影响：当前不能说“所有请求都先经过auth”。匹配的登录/报价路由进入auth，后台商品路由进入admin；鉴权责任必须按实际路由分别看。

重建代码：

- [mall-gateway/src/main/java/com/yuan/mallgateway/MallGatewayApplication.java](<../../mall-gateway/src/main/java/com/yuan/mallgateway/MallGatewayApplication.java>)
- [mall-admin/src/main/java/com/yuan/malladmin/service/AdminPermissionService.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/AdminPermissionService.java>)
- [mall-auth/src/main/java/com/yuan/mallauth/service/MemberAccountStateVerifier.java](<../../mall-auth/src/main/java/com/yuan/mallauth/service/MemberAccountStateVerifier.java>)

原项目代码：

- `mall-swarm/mall-gateway/src/main/java/com/macro/mall/config/SaTokenConfig.java`
- `mall-swarm/mall-gateway/src/main/java/com/macro/mall/component/StpInterfaceImpl.java`

### D10 权限模型与后台管理接口

分类：模型不同/功能未完成。

原项目：角色、菜单、资源及资源分类有完整Controller；网关URL规则对接Redis资源映射，登录Session含用户权限。

重建项目：使用资源code与enabled、authzVersion等字段，在后台Controller/Service调用require检查；只有基础权限读写链，没有对应完整菜单、角色、资源管理API。

影响：有RBAC表及商品权限检查，不等于原后台权限管理功能已经实现。原前端菜单分配接口不可直接复用。

重建代码：

- [mall-admin/src/main/java/com/yuan/malladmin/service/AdminPermissionService.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/AdminPermissionService.java>)
- [mall-admin/src/main/resources/mapper/AdminAccountMapper.xml](<../../mall-admin/src/main/resources/mapper/AdminAccountMapper.xml>)
- [mall-admin/src/main/java/com/yuan/malladmin/controller/ProductController.java](<../../mall-admin/src/main/java/com/yuan/malladmin/controller/ProductController.java>)

原项目代码：

- `mall-swarm/mall-admin/src/main/java/com/macro/mall/controller/UmsRoleController.java`
- `mall-swarm/mall-admin/src/main/java/com/macro/mall/controller/UmsMenuController.java`
- `mall-swarm/mall-admin/src/main/java/com/macro/mall/controller/UmsResourceController.java`

### D11 Session数据及账户版本复核

分类：重建新增保护。

原项目：登录后将UserDto写入Account Session，后台包含permissionList；会员缓存与用户表采用原模型。

重建项目：TokenSession保存username、身份版本等标量；管理员authzVersion、会员authVersion用于复核状态。会员密码变更与会话有效性有独立服务。

影响：提高禁用/版本变更后的复核能力，同时增加查询与跨服务依赖；不是原项目原样移植。核验和创建会话仍是两步，不应宣称整个分布式过程原子化。

重建代码：

- [mall-auth/src/main/java/com/yuan/mallauth/service/AuthSessionService.java](<../../mall-auth/src/main/java/com/yuan/mallauth/service/AuthSessionService.java>)
- [mall-auth/src/main/java/com/yuan/mallauth/service/SaTokenMemberSessionGateway.java](<../../mall-auth/src/main/java/com/yuan/mallauth/service/SaTokenMemberSessionGateway.java>)
- [mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberPasswordService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberPasswordService.java>)

原项目代码：

- `mall-swarm/mall-admin/src/main/java/com/macro/mall/service/impl/UmsAdminServiceImpl.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/service/impl/UmsMemberServiceImpl.java`

### D12 服务间调用与内部凭据

分类：实现方式不同/新增边界。

原项目：auth通过OpenFeign调用admin/portal登录服务。

重建项目：auth客户端配置及内部账户/会员接口采用独立内部凭据头与过滤器；使用客户端配置控制固定地址或服务发现调用。

影响：新增内部凭据校验不是原登录API的原有要求；它与用户Bearer token是两种用途。此审计不读取或展示凭据实值。

重建代码：

- [mall-auth/src/main/java/com/yuan/mallauth/client/InternalAccountClientConfig.java](<../../mall-auth/src/main/java/com/yuan/mallauth/client/InternalAccountClientConfig.java>)
- [mall-admin/src/main/java/com/yuan/malladmin/filter/InternalCredentialFilter.java](<../../mall-admin/src/main/java/com/yuan/malladmin/filter/InternalCredentialFilter.java>)
- [mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberInternalAccessFilter.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberInternalAccessFilter.java>)

原项目代码：

- `mall-swarm/mall-auth/src/main/java/com/macro/mall/auth/controller/AuthController.java`

### D13 auth承担会员业务代理

分类：架构偏离。

原项目：auth主要代理认证；商城购物车、订单和券业务位于portal Controller/Service。

重建项目：MemberCheckoutController及MemberCouponController位于auth，识别会话后再经客户端调用portal内部报价/券查询API。

影响：多了一次业务转发，auth知道报价DTO和购物车/券命令；不是原项目auth的职责范围。

重建代码：

- [mall-auth/src/main/java/com/yuan/mallauth/controller/MemberCheckoutController.java](<../../mall-auth/src/main/java/com/yuan/mallauth/controller/MemberCheckoutController.java>)
- [mall-auth/src/main/java/com/yuan/mallauth/controller/MemberCouponController.java](<../../mall-auth/src/main/java/com/yuan/mallauth/controller/MemberCouponController.java>)
- [mall-auth/src/main/java/com/yuan/mallauth/service/MemberCheckoutService.java](<../../mall-auth/src/main/java/com/yuan/mallauth/service/MemberCheckoutService.java>)

原项目代码：

- `mall-swarm/mall-auth/src/main/java/com/macro/mall/auth/controller/AuthController.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/controller/OmsPortalOrderController.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/controller/UmsMemberCouponController.java`

### D14 API路径、参数与兼容性

分类：接口契约不同。

原项目：商品/product、购物车/cart、会员/sso等既有路径；登录等接口有@RequestParam，后台更新很多是POST和批量ID。

重建项目：使用/products、/product-categories、/auth/admin/login、/auth/member/login与JSON command；更新商品及购物车等采用新的REST契约。

影响：原管理前端无法仅替换端口就全面适配；HTTP方法、参数名、token返回值、分页字段均需对照。前端暂缓是用户已确定的范围。

重建代码：

- [mall-admin/src/main/java/com/yuan/malladmin/controller/ProductController.java](<../../mall-admin/src/main/java/com/yuan/malladmin/controller/ProductController.java>)
- [mall-auth/src/main/java/com/yuan/mallauth/controller/AuthController.java](<../../mall-auth/src/main/java/com/yuan/mallauth/controller/AuthController.java>)
- [mall-auth/src/main/java/com/yuan/mallauth/controller/MemberAuthController.java](<../../mall-auth/src/main/java/com/yuan/mallauth/controller/MemberAuthController.java>)
- [mall-portal/src/main/java/com/yuan/mallcartwriteapi/web/CartQuantityController.java](<../../mall-portal/src/main/java/com/yuan/mallcartwriteapi/web/CartQuantityController.java>)

原项目代码：

- `mall-swarm/mall-admin/src/main/java/com/macro/mall/controller/PmsProductController.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/controller/OmsCartItemController.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/controller/UmsMemberController.java`

### D15 响应封装与HTTP异常状态

分类：接口契约不同。

原项目：CommonResult在common；已检查的GlobalExceptionHandler返回业务失败包装，没有显式设置对应HTTP异常状态。

重建项目：各模块ApiResponse/内部响应独立定义，包含traceId；异常处理明确返回400、401、403、404、409、503等HTTP状态。部分创建成功HTTP201，业务code仍200。

影响：HTTP状态与JSON.code是两个层次；原curl/前端只看业务code的处理不能原样套用。不是宣称原项目所有响应必然HTTP200。

重建代码：

- [mall-admin/src/main/java/com/yuan/malladmin/exception/GlobalExceptionHandler.java](<../../mall-admin/src/main/java/com/yuan/malladmin/exception/GlobalExceptionHandler.java>)
- [mall-admin/src/main/java/com/yuan/malladmin/common/ApiResponse.java](<../../mall-admin/src/main/java/com/yuan/malladmin/common/ApiResponse.java>)
- [mall-auth/src/main/java/com/yuan/mallauth/exception/AuthExceptionHandler.java](<../../mall-auth/src/main/java/com/yuan/mallauth/exception/AuthExceptionHandler.java>)

原项目代码：

- `mall-swarm/mall-common/src/main/java/com/macro/mall/common/exception/GlobalExceptionHandler.java`
- `mall-swarm/mall-common/src/main/java/com/macro/mall/common/api/CommonResult.java`

### D16 分页与查询参数

分类：实现与返回契约不同。

原项目：PageHelper/CommonPage返回pageNum、pageSize、totalPage、total、list；这份本地原PmsProductQueryParam已含minPrice/maxPrice。

重建项目：显式count和LIMIT/OFFSET，PageResult使用items等字段；ProductQueryPolicy对分页上限做动态校验。价格过滤面向重建min_price。

影响：不能把价格区间查询说成原项目当前缺失；两次查询若无一致快照，total与items不构成天然原子读。

重建代码：

- [mall-admin/src/main/java/com/yuan/malladmin/common/PageResult.java](<../../mall-admin/src/main/java/com/yuan/malladmin/common/PageResult.java>)
- [mall-admin/src/main/java/com/yuan/malladmin/dto/ProductQueryParam.java](<../../mall-admin/src/main/java/com/yuan/malladmin/dto/ProductQueryParam.java>)
- [mall-admin/src/main/java/com/yuan/malladmin/service/ProductQueryPolicy.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/ProductQueryPolicy.java>)
- [mall-admin/src/main/resources/mapper/ProductMapper.xml](<../../mall-admin/src/main/resources/mapper/ProductMapper.xml>)

原项目代码：

- `mall-swarm/mall-common/src/main/java/com/macro/mall/common/api/CommonPage.java`
- `mall-swarm/mall-admin/src/main/java/com/macro/mall/dto/PmsProductQueryParam.java`

### D17 SPU商品字段及价格含义

分类：数据模型不同。

原项目：PmsProduct含品牌、分类、price、促销价、属性分类、详情图文、审核/推荐、新品、积分成长等字段。

重建项目：Product保留基础字段，category_id、min_price、version等；最低价根据符合条件SKU重算。

影响：原SPU.price与新minPrice不是同一个字段语义；品牌、图文详情等不是已经迁移，只是未实现。

重建代码：

- [mall-admin/src/main/java/com/yuan/malladmin/model/Product.java](<../../mall-admin/src/main/java/com/yuan/malladmin/model/Product.java>)
- [mall-admin/src/main/java/com/yuan/malladmin/service/ProductService.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/ProductService.java>)

原项目代码：

- `mall-swarm/mall-mbg/src/main/java/com/macro/mall/model/PmsProduct.java`
- `mall-swarm/mall-admin/src/main/java/com/macro/mall/dto/PmsProductParam.java`

### D18 SKU规格与库存字段

分类：数据模型不同。

原项目：PmsSkuStock含sp_data数组样式规格、图片、预警库存、销量、促销价等。

重建项目：SkuStock使用spec_json对象式规格，新增status、version和时间字段；保留stock与lock_stock。

影响：原规格JSON不能不转换就写入新模型。stock-lockStock的概念相同，不代表字段和全业务一致。

重建代码：

- [mall-admin/src/main/java/com/yuan/malladmin/model/SkuStock.java](<../../mall-admin/src/main/java/com/yuan/malladmin/model/SkuStock.java>)
- [mall-admin/src/main/resources/mapper/SkuStockMapper.xml](<../../mall-admin/src/main/resources/mapper/SkuStockMapper.xml>)

原项目代码：

- `mall-swarm/mall-mbg/src/main/java/com/macro/mall/model/PmsSkuStock.java`

### D19 属性分类、参数与可选值

分类：数据模型不同。

原项目：商品属性归属product_attribute_category，销售属性/参数用type区分，选择范围等保存在input_list等字段。

重建项目：属性直接关联重建商品category_id；引入独立pms_product_attribute_option、required和更严格的参数/规格校验。

影响：原“商品分类”与“商品属性分类”是不同概念；当前将其收敛，后台分类联动不能照搬。

重建代码：

- [mall-admin/src/main/java/com/yuan/malladmin/service/ProductAttributeService.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/ProductAttributeService.java>)
- [mall-admin/src/main/java/com/yuan/malladmin/service/ProductParameterService.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/ProductParameterService.java>)
- [mall-admin/src/main/resources/mapper/ProductAttributeMapper.xml](<../../mall-admin/src/main/resources/mapper/ProductAttributeMapper.xml>)

原项目代码：

- `mall-swarm/mall-admin/src/main/java/com/macro/mall/controller/PmsProductAttributeCategoryController.java`
- `mall-swarm/mall-mbg/src/main/java/com/macro/mall/model/PmsProductAttribute.java`

### D20 商品修改并发与业务限制

分类：重建新增限制/保护。

原项目：PmsProductService接口对create/update等已有@Transactional；实现写入多组关联数据，SKU有新增、更新和移除处理。

重建项目：更新先锁商品并核验预期version，SKU按序处理并检查版本/锁库存；修改和删除等要求先下架，写后更新最低价与缓存失效事件。

影响：两边都有事务，不能说事务是重建才有；新version冲突、下架约束和SKU生命周期协议与原更新页面逻辑不兼容。

重建代码：

- [mall-admin/src/main/java/com/yuan/malladmin/service/ProductService.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/ProductService.java>)
- [mall-admin/src/main/resources/mapper/ProductMapper.xml](<../../mall-admin/src/main/resources/mapper/ProductMapper.xml>)
- [mall-admin/src/main/resources/mapper/SkuStockMapper.xml](<../../mall-admin/src/main/resources/mapper/SkuStockMapper.xml>)

原项目代码：

- `mall-swarm/mall-admin/src/main/java/com/macro/mall/service/PmsProductService.java`
- `mall-swarm/mall-admin/src/main/java/com/macro/mall/service/impl/PmsProductServiceImpl.java`

### D21 商品管理覆盖范围

分类：原功能未完成。

原项目：分类、品牌、SKU、属性分类、批量审核/上下架/新品/推荐，商品关联专题和优选区有相应接口。

重建项目：以分类读取、商品基础CRUD、属性/参数、SKU及发布状态为主，没有对应全部品牌、审核、推荐和CMS关联管理接口。

影响：当前“商品链完成”只能指学习章节目标，不能表示原商城完整后台商品域已经复刻。

重建代码：

- [mall-admin/src/main/java/com/yuan/malladmin/controller/ProductController.java](<../../mall-admin/src/main/java/com/yuan/malladmin/controller/ProductController.java>)
- [mall-admin/src/main/java/com/yuan/malladmin/controller/ProductCategoryController.java](<../../mall-admin/src/main/java/com/yuan/malladmin/controller/ProductCategoryController.java>)

原项目代码：

- `mall-swarm/mall-admin/src/main/java/com/macro/mall/controller/PmsProductController.java`
- `mall-swarm/mall-admin/src/main/java/com/macro/mall/controller/PmsBrandController.java`
- `mall-swarm/mall-admin/src/main/java/com/macro/mall/controller/PmsProductCategoryController.java`

### D22 会员账户模型和功能覆盖

分类：模型不同/未完成。

原项目：ums_member及相关服务支持手机号、资料、会员等级、积分成长、地址等；有注册、验证码等入口。

重建项目：ums_member_account采用精简凭据/状态/authVersion/积分模型；注册和改密Service存在，但没有同等公开HTTP流程。

影响：存在Service类不代表外部功能可用；当前会员地址、等级成长及完整资料管理仍缺。

重建代码：

- [mall-portal/src/main/java/com/yuan/mallportal/member/model/MemberAccount.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/model/MemberAccount.java>)
- [mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberRegistrationService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberRegistrationService.java>)
- [mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberPasswordService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberPasswordService.java>)

原项目代码：

- `mall-swarm/mall-mbg/src/main/java/com/macro/mall/model/UmsMember.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/controller/UmsMemberController.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/controller/UmsMemberReceiveAddressController.java`

### D23 购物车持久化结构与选中方式

分类：数据模型不同。

原项目：oms_cart_item含商品及SKU信息快照、价格、图片/品牌/属性和逻辑删除等；确认订单按请求cartIds选择。

重建项目：精简为会员、SKU、数量、checked、version与时间；按持久化checked筛选并重新查询商品现价。

影响：“本次传哪些cartIds”与“数据库哪些checked=1”不是同一选择协议；原快照展示和失效商品显示链也尚未复刻。

重建代码：

- [mall-portal/src/main/java/com/yuan/mallportal/member/model/CartItem.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/model/CartItem.java>)
- [mall-portal/src/main/java/com/yuan/mallportal/member/service/CartSelectionService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/service/CartSelectionService.java>)
- [mall-portal/src/main/resources/mapper/MemberCartMapper.xml](<../../mall-portal/src/main/resources/mapper/MemberCartMapper.xml>)

原项目代码：

- `mall-swarm/mall-mbg/src/main/java/com/macro/mall/model/OmsCartItem.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/controller/OmsCartItemController.java`

### D24 购物车数量修改

分类：重建新增并发保护。

原项目：OmsCartItemController.updateQuantity接收id和quantity，Service结合当前会员更新；没有重建的expectedVersion协议。

重建项目：CartQuantityService/change及MemberCartWriteMapper.updateQuantity单SQL同时核验归属、版本、会员启用及authVersion，成功version+1。

影响：返回409是并发/状态不再匹配的契约；写接口另开18004是独立架构选择，乐观锁本身不要求单开端口。

重建代码：

- [mall-portal/src/main/java/com/yuan/mallportal/member/service/CartQuantityService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/service/CartQuantityService.java>)
- [mall-portal/src/main/resources/mapper/MemberCartWriteMapper.xml](<../../mall-portal/src/main/resources/mapper/MemberCartWriteMapper.xml>)
- [mall-portal/src/main/java/com/yuan/mallcartwriteapi/web/CartQuantityController.java](<../../mall-portal/src/main/java/com/yuan/mallcartwriteapi/web/CartQuantityController.java>)

原项目代码：

- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/controller/OmsCartItemController.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/service/impl/OmsCartItemServiceImpl.java`

### D25 购物车闭环

分类：原功能未完成。

原项目：有添加、列表、数量修改、规格修改、删除、清空等Controller/Service。

重建项目：已有选中项读取报价与数量修改链，未提供同等完整加购、选中状态修改、列表、删除及清空HTTP闭环。

影响：目前不应继续以“购物车已完整实现”描述，必须分别列出实际入口和待补入口。

重建代码：

- [mall-portal/src/main/java/com/yuan/mallportal/member/service/CartSelectionService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/service/CartSelectionService.java>)
- [mall-portal/src/main/java/com/yuan/mallcartwriteapi/web/CartQuantityController.java](<../../mall-portal/src/main/java/com/yuan/mallcartwriteapi/web/CartQuantityController.java>)

原项目代码：

- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/controller/OmsCartItemController.java`

### D26 促销计算粒度

分类：业务规则偏离。

原项目：OmsPromotionServiceImpl.calcCartPromotion先按productId即SPU分组，同一商品不同SKU可合并计算件数或金额门槛。

重建项目：按SKU读取sms_sku_promotion规则并逐SKU计算，数量先按SKU规范化。

影响：同一SPU两种规格各买1件，原规则可能合成2件达标，当前每SKU仍是1件；会直接改变应付金额。

重建代码：

- [mall-portal/src/main/java/com/yuan/mallportal/pricing/CheckoutService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/CheckoutService.java>)
- [mall-portal/src/main/resources/mapper/CheckoutPromotionMapper.xml](<../../mall-portal/src/main/resources/mapper/CheckoutPromotionMapper.xml>)
- [mall-portal/src/main/java/com/yuan/mallportal/pricing/PromotionPricingService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/PromotionPricingService.java>)

原项目代码：

- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/service/impl/OmsPromotionServiceImpl.java`

### D27 折扣和满减叠加及档位

分类：业务规则偏离。

原项目：按promotionType分支：单品促销、阶梯折扣、满减或无优惠；折扣和满减不在同一分支顺序叠加，阶梯列表选符合门槛的档。

重建项目：calculateStacked固定先折扣、按分舍入后再判断满减；每SKU每种类型一条规则，允许折扣与满减叠加，不是原多档促销表。

影响：这来自学习扩展，不是原项目业务定义；若目标是复刻，应先单独决定是否恢复原promotionType/SPU多档规则。

重建代码：

- [mall-portal/src/main/java/com/yuan/mallportal/pricing/PromotionPricingService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/PromotionPricingService.java>)
- [mall-portal/src/main/resources/mapper/CheckoutPromotionMapper.xml](<../../mall-portal/src/main/resources/mapper/CheckoutPromotionMapper.xml>)

原项目代码：

- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/service/impl/OmsPromotionServiceImpl.java`

### D28 优惠分摊与舍入

分类：重建新增算法。

原项目：促销满减和订单优惠有按金额比例折算到单位商品的处理，相关分支使用HALF_EVEN等运算。

重建项目：DiscountAllocator以整数分做最大余数分配，余数相同按SKU顺序处理，保证分摊汇总守恒；折扣阶段使用HALF_UP。

影响：有助于明确分摊到分的约束，但边界金额可能与原输出不同。不能拿两边金额必须逐分相同作为默认验收标准。

重建代码：

- [mall-portal/src/main/java/com/yuan/mallportal/pricing/DiscountAllocator.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/DiscountAllocator.java>)
- [mall-portal/src/main/java/com/yuan/mallportal/pricing/PromotionPricingService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/PromotionPricingService.java>)

原项目代码：

- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/service/impl/OmsPromotionServiceImpl.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/service/impl/OmsPortalOrderServiceImpl.java`

### D29 优惠券表、范围和选券标识

分类：数据/业务规则不同。

原项目：SmsCoupon/SmsCouponHistory以及商品、分类关联表；范围包括全场、分类、SPU商品。订单参数couponId按券模板选取可用领取记录。

重建项目：sms_coupon_template、sms_member_coupon、sms_coupon_sku；范围只有ALL/SKU，请求用memberCouponId定位本次实际领取记录，状态AVAILABLE/HELD/USED。

影响：精确领取记录ID是新增约束；分类券缺失，SKU券与SPU商品券不等价。定义HELD并不表示已经完成占券/释放券流程。

重建代码：

- [mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberCouponReadService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberCouponReadService.java>)
- [mall-portal/src/main/java/com/yuan/mallportal/pricing/CouponScope.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/CouponScope.java>)
- [mall-auth/src/main/java/com/yuan/mallauth/dto/MemberCouponCheckoutCommand.java](<../../mall-auth/src/main/java/com/yuan/mallauth/dto/MemberCouponCheckoutCommand.java>)

原项目代码：

- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/service/impl/UmsMemberCouponServiceImpl.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/service/impl/OmsPortalOrderServiceImpl.java`

### D30 领券、发券和用券生命周期

分类：原功能未完成。

原项目：券管理、领取限制、券库存/数量、领取历史、可用/不可用券筛选及订单用券状态变更有对应服务。

重建项目：只读取所属会员券、校验模板与活动时间并报价，另有历史分页；没有领券发券API、下单占券/核销/取消释放闭环。

影响：能查询券并算出折后价不等于券已被实际使用；不能把报价成功写成完成扣券。

重建代码：

- [mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberCouponReadService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberCouponReadService.java>)
- [mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberCouponQueryService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberCouponQueryService.java>)

原项目代码：

- `mall-swarm/mall-admin/src/main/java/com/macro/mall/controller/SmsCouponController.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/service/impl/UmsMemberCouponServiceImpl.java`

### D31 积分抵扣规则来源和基数

分类：业务规则不同。

原项目：读取ums_integration_consume_setting的useUnit、couponStatus、maxPercentPerOrder；是否与券同用、比例及上限由配置决定。

重建项目：按用户已确认的学习规则：100积分抵1元，至少100且为100整数倍，最多抵券后商品金额20%，可叠券、不抵运费；常量在IntegrationPricingService。

影响：当前规则是确认过的扩展，不能称原项目同款；也尚未实现订单实际冻结、扣减或返还积分。

重建代码：

- [mall-portal/src/main/java/com/yuan/mallportal/pricing/IntegrationPricingService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/IntegrationPricingService.java>)

原项目代码：

- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/service/impl/OmsPortalOrderServiceImpl.java`
- `mall-swarm/mall-mbg/src/main/java/com/macro/mall/model/UmsIntegrationConsumeSetting.java`

### D32 运费规则

分类：业务规则偏离。

原项目：已检查的确认/生成订单金额分支直接设置freightAmount为0。

重建项目：FreightPricingService明确标注临时学习策略：运费6元，券后积分前商品额满99免运费。

影响：不是原项目现成的运费模板计算，也没有地址/地区联动。需要把此规则列为自定义策略，而非复刻完成。

重建代码：

- [mall-portal/src/main/java/com/yuan/mallportal/pricing/FreightPricingService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/FreightPricingService.java>)

原项目代码：

- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/service/impl/OmsPortalOrderServiceImpl.java`

### D33 报价门面与下单边界

分类：重建新增拆分/订单未完成。

原项目：OmsPortalOrderServiceImpl组织确认与提交：订单/明细、库存锁定、用券积分及消息等相关操作。

重建项目：CheckoutQuoteFacade依次组织商品促销、券、积分、运费；输出报价快照，只读校验不形成正式订单。

影响：报价不保证后续提交时商品/账户/库存不变。当前没有等价下单事务、订单号/明细落库、支付后扣库存与取消恢复。

重建代码：

- [mall-portal/src/main/java/com/yuan/mallportal/pricing/CheckoutQuoteFacade.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/CheckoutQuoteFacade.java>)
- [mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberCheckoutService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberCheckoutService.java>)

原项目代码：

- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/service/impl/OmsPortalOrderServiceImpl.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/service/OmsPortalOrderService.java`

### D34 商品详情缓存与版本栅栏

分类：重建新增设计。

原项目：原项目有管理员/会员Redis缓存服务，但已检查的后台商品读取没有重建这一套详情缓存协议。

重建项目：ProductDetailCache用Lua读/回填/失效、空值占位与版本栅栏；CacheKeys组织键；ProductCacheService负责数据库回源与降级。

影响：这些是缓存一致性学习扩展，不是原商品Service的直接翻译。版本推进负责阻止旧数据回填，不等于主动加载最新详情。

重建代码：

- [mall-admin/src/main/java/com/yuan/malladmin/cache/ProductDetailCache.java](<../../mall-admin/src/main/java/com/yuan/malladmin/cache/ProductDetailCache.java>)
- [mall-admin/src/main/java/com/yuan/malladmin/cache/CacheKeys.java](<../../mall-admin/src/main/java/com/yuan/malladmin/cache/CacheKeys.java>)
- [mall-admin/src/main/java/com/yuan/malladmin/service/ProductCacheService.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/ProductCacheService.java>)

原项目代码：

- `mall-swarm/mall-admin/src/main/java/com/macro/mall/service/impl/PmsProductServiceImpl.java`
- `mall-swarm/mall-admin/src/main/java/com/macro/mall/service/impl/UmsAdminCacheServiceImpl.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/service/impl/UmsMemberCacheServiceImpl.java`

### D35 缓存回源并发控制

分类：重建新增设计。

原项目：原后台商品链未采用对应的本地合并、Redis重建租约组合。

重建项目：ProductLoadCoordinator用ConcurrentHashMap/CompletableFuture合并本进程同键回源并用Semaphore限并发；ProductRebuildLock用Redis SET NX租约及UUID持有者校验解锁。

影响：本地合并只覆盖单JVM，Redis租约覆盖多实例竞争；不是读写锁里的共享读锁，也不是CompletableFuture就必然新建线程池。

重建代码：

- [mall-admin/src/main/java/com/yuan/malladmin/service/ProductLoadCoordinator.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/ProductLoadCoordinator.java>)
- [mall-admin/src/main/java/com/yuan/malladmin/cache/ProductRebuildLock.java](<../../mall-admin/src/main/java/com/yuan/malladmin/cache/ProductRebuildLock.java>)
- [mall-admin/src/main/java/com/yuan/malladmin/service/ProductRebuildCoordinator.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/ProductRebuildCoordinator.java>)

原项目代码：

- `mall-swarm/mall-admin/src/main/java/com/macro/mall/service/impl/PmsProductServiceImpl.java`

### D36 本地消息表、缓存失效重试与Job

分类：重建新增设计。

原项目：原取消订单使用Rabbit发送/消费组件，并有定时取消扫描。

重建项目：商品事务写outbox_event；CacheRetryJob扫描缓存失效任务，ClaimService以FOR UPDATE SKIP LOCKED领任务，维护租约、重试、DEAD等状态。

影响：这是数据库驱动的缓存任务，不能称已经实现Rabbit可靠发布、消费ACK或完整事务消息。Job是否执行仍受启用配置影响。

重建代码：

- [mall-admin/src/main/java/com/yuan/malladmin/service/OutboxWriter.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/OutboxWriter.java>)
- [mall-admin/src/main/java/com/yuan/malladmin/job/CacheRetryJob.java](<../../mall-admin/src/main/java/com/yuan/malladmin/job/CacheRetryJob.java>)
- [mall-admin/src/main/java/com/yuan/malladmin/service/CacheInvalidationClaimService.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/CacheInvalidationClaimService.java>)
- [mall-admin/src/main/resources/mapper/CacheInvalidationMapper.xml](<../../mall-admin/src/main/resources/mapper/CacheInvalidationMapper.xml>)

原项目代码：

- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/component/CancelOrderSender.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/component/CancelOrderReceiver.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/component/OrderTimeOutCancelTask.java`

### D37 Nacos与动态配置教学链

分类：环境/实现范围不同。

原项目：原服务有Nacos发现和配置文件及多服务路由；本地原环境脚本与重建独立环境不同。

重建项目：使用新建学习Nacos及独立namespace/group/dataId，ProductQueryPolicy监听EnvironmentChangeEvent，验证后替换volatile不可变Snapshot；配置不合法则保留旧值。

影响：Nacos提供地址发现/配置，不替网关转发HTTP；volatile保证快照引用发布可见性，不使任意复合业务操作自动原子。namespace和端口不同本身是有意隔离。

重建代码：

- [mall-admin/src/main/java/com/yuan/malladmin/service/ProductQueryPolicy.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/ProductQueryPolicy.java>)
- [deploy/compose.nacos.yml](<../../deploy/compose.nacos.yml>)

原项目代码：

- `mall-swarm/mall-gateway/src/main/java/com/macro/mall/config/SaTokenConfig.java`

### D38 部署范围

分类：原部署能力尚未复刻。

原项目：document下有环境与应用Docker部署及其他部署资料；服务模块覆盖更多中间件。

重建项目：deploy提供MySQL、Redis及独立Nacos的Compose，使用环境变量替换和容器环境配置；Java开发运行仍以本地入口为主。

影响：中间件容器启动不等于商城所有Java服务已容器部署；完整应用镜像、服务编排及生产化配置仍须单独实施。

重建代码：

- [deploy/compose.yml](<../../deploy/compose.yml>)
- [deploy/compose.local.yml](<../../deploy/compose.local.yml>)
- [deploy/compose.nacos.yml](<../../deploy/compose.nacos.yml>)

原项目代码：

- `mall-swarm/pom.xml`

### D39 TraceId、实例标识及运维

分类：新增与缺失并存。

原项目：有monitor模块、接口文档和原日志/监控配置；网关有GlobalCorsConfig。

重建项目：新增跨服务TraceId与实例标识响应头、网关异常DTO；尚无对应monitor模块和完整API文档/指标链，也无同等独立网关CORS配置类。

影响：可定位一次请求不是完整可观测性平台；浏览器跨域适配必须以实际部署方案另行确定。

重建代码：

- [mall-admin/src/main/java/com/yuan/malladmin/filter/TraceIdFilter.java](<../../mall-admin/src/main/java/com/yuan/malladmin/filter/TraceIdFilter.java>)
- [mall-admin/src/main/java/com/yuan/malladmin/filter/InstanceHeaderFilter.java](<../../mall-admin/src/main/java/com/yuan/malladmin/filter/InstanceHeaderFilter.java>)
- [mall-gateway/src/main/java/com/yuan/mallgateway/filter/TraceIdWebFilter.java](<../../mall-gateway/src/main/java/com/yuan/mallgateway/filter/TraceIdWebFilter.java>)
- [mall-gateway/src/main/java/com/yuan/mallgateway/exception/GatewayExceptionHandler.java](<../../mall-gateway/src/main/java/com/yuan/mallgateway/exception/GatewayExceptionHandler.java>)

原项目代码：

- `mall-swarm/mall-gateway/src/main/java/com/macro/mall/config/GlobalCorsConfig.java`
- `mall-swarm/mall-monitor/src/main/java/com/macro/mall/MallMonitorApplication.java`

### D40 订单管理、支付和售后

分类：原功能未实现。

原项目：订单提交、确认收货、支付、后台订单处理、退货申请/原因、订单设置等有源码。

重建项目：没有对应oms_order/oms_order_item业务建表和完整服务，当前仍是报价和部分购物车链。

影响：这是距离完整商城闭环最大的功能差距，不能由报价Facade或缓存Outbox替代。

重建代码：

- [mall-portal/src/main/java/com/yuan/mallportal/pricing/CheckoutQuoteFacade.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/CheckoutQuoteFacade.java>)

原项目代码：

- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/controller/OmsPortalOrderController.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/controller/AlipayController.java`
- `mall-swarm/mall-admin/src/main/java/com/macro/mall/controller/OmsOrderController.java`
- `mall-swarm/mall-admin/src/main/java/com/macro/mall/controller/OmsOrderReturnApplyController.java`

### D41 搜索、Mongo、对象存储与营销内容

分类：原功能未实现。

原项目：mall-search提供ES商品检索；Mongo支持收藏/关注/浏览记录；后台有OSS/Minio以及首页广告、专题、秒杀等Controller。

重建项目：没有对应搜索模块、Mongo业务、文件上传存储及完整首页CMS/秒杀服务。

影响：当前MySQL商品列表不是原ES搜索替代；缓存任务表也不是原MQ和营销功能替代。

重建代码：

- [pom.xml](<../../pom.xml>)

原项目代码：

- `mall-swarm/mall-search/src/main/java/com/macro/mall/search/controller/EsProductController.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/controller/MemberReadHistoryController.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/controller/MemberProductCollectionController.java`
- `mall-swarm/mall-admin/src/main/java/com/macro/mall/controller/MinioController.java`
- `mall-swarm/mall-admin/src/main/java/com/macro/mall/controller/SmsFlashPromotionController.java`
- `mall-swarm/mall-portal/src/main/java/com/macro/mall/portal/controller/HomeController.java`

### D42 测试和学习校验代码

分类：实现范围不同/验收边界。

原项目：本次纳入7个src/test文件；父POM有跳过测试的设置。

重建项目：纳入48个src/test文件，覆盖计价、会话、网关和缓存等；另有target/verification中的临时校验和文档生成脚本。

影响：文件数量不代表测试通过率或覆盖率。target/verification不属于生产源码，不应当作应用运行入口；本次不启动服务、不运行测试，不新增已验证结论。

重建代码：

- [pom.xml](<../../pom.xml>)

原项目代码：

- `mall-swarm/pom.xml`

## 5. 两套真实链路对照

### 5.1 登录、鉴权与业务调用

```mermaid
flowchart TD
  subgraph O[原本地mall-swarm]
    O1[客户端登录] --> O2[auth AuthController.login]
    O2 --> O3[Feign调用admin或portal登录]
    O3 --> O4[业务服务BCrypt核验]
    O4 --> O5[业务服务JWT Simple逻辑登录并保存Session]
    O5 --> O6[返回SaTokenInfo]
    O7[后续业务请求] --> O8[网关SaReactorFilter]
    O8 --> O9[白名单或会员登录检查或后台资源权限检查]
    O9 --> O10[admin或portal业务]
  end
  subgraph R[重建mall]
    R1[客户端登录] --> R2[auth登录Controller]
    R2 --> R3[内部凭据客户端调用账户核验]
    R3 --> R4[admin或portal返回principal]
    R4 --> R5[auth StpLogic登录及Redis TokenSession]
    R5 --> R6[返回自定义TokenView]
    R7[后台商品请求] --> R8[网关路由到admin]
    R8 --> R9[AdminPermissionService检查身份和资源code]
    R9 --> R10[商品业务]
    R11[会员报价请求] --> R12[网关路由到auth会员业务Controller]
    R12 --> R13[会话检查及账户状态复核]
    R13 --> R14[内部调用portal报价]
  end
```

对应文件见D07—D13。图示省略框架内部序列化和网络细节，不表示登录核验到会话创建跨服务原子化，也不表示所有路径都要求登录。

### 5.2 当前计价新增文件关系及执行顺序

```mermaid
flowchart TD
  A[MemberCheckoutController in auth] --> B[MemberCheckoutService in auth]
  B --> C[MemberCheckoutClient或Cart或Coupon客户端]
  C --> D[MemberInternalCheckoutController in portal]
  D --> E[MemberCheckoutService in portal]
  E --> F[账户和购物车及所属券读取]
  E --> G[CheckoutQuoteFacade]
  H[CheckoutPricingConfig显式组装Bean] -.注入依赖.-> G
  G --> I[CheckoutService读取SKU和促销]
  I --> J[PricingService和PromotionPricingService]
  G --> K[CouponPricingService]
  K --> L[CouponScopeService和DiscountAllocator]
  G --> M[IntegrationPricingService]
  M --> L
  G --> N[FreightPricingService]
  N --> P[只读报价结果]
```

报价路径按有券/无券、直接选SKU/读取购物车分别调用相应客户端，不是每次都调用所有客户端。执行阶段为：服务端读取身份与现价 → SKU促销 → 券 → 积分 → 运费 → 应付汇总。原路径主要在OmsPromotionServiceImpl与OmsPortalOrderServiceImpl中组织，具体规则见D26—D33。

### 5.3 当前缓存写入与失效链

```mermaid
flowchart TD
  A[ProductController写请求] --> B[ProductService事务]
  B --> C[ProductMapper和SkuStockMapper更新]
  B --> D[OutboxWriter同事务记录失效事件]
  C --> E[事务提交]
  D --> E
  F[已启用的CacheRetryJob定时触发] --> G[ClaimService事务领任务]
  G --> H[CacheInvalidationHandler处理]
  H --> I[ProductDetailCache Lua推进栅栏和失效]
  H --> J[标记DONE或RETRY或DEAD]
  K[下次详情请求] --> L[ProductCacheService]
  L --> M[缓存未命中则受控回源]
  M --> N[按版本条件回填]
```

此处是缓存失效任务，和原Rabbit订单超时取消链是两套不同实现。提交后才由其他事务看到已提交任务；不能把Job触发误认为是@Transactional自动发送消息。

## 6. 数据库同名表逐列差异

来源仅为迁移DDL与原SQL建表部分；解析考虑了重建ALTER RENAME和ADD COLUMN。此表比较**列名**，不是类型、索引、默认值、外键或约束的完整等价证明。相同列名也可能语义不同。

| 重建表 | 原项目同名表 | 重建独有列名 | 原表存在但重建缺少列名 |
| --- | --- | --- | --- |
| `pms_product` | 有 | category_id, min_price, version, created_at, updated_at | brand_id, product_category_id, feight_template_id, product_attribute_category_id, pic, product_sn, new_status, recommand_status, verify_status, sort, sale, price, promotion_price, gift_growth, gift_point, use_point_limit, sub_title, description, original_price, stock, low_stock, unit, weight, preview_status, service_ids, keywords, note, album_pics, detail_title, detail_desc, detail_html, detail_mobile_html, promotion_start_time, promotion_end_time, promotion_per_limit, promotion_type, brand_name, product_category_name |
| `pms_sku_stock` | 有 | spec_json, status, version, created_at, updated_at | low_stock, pic, sale, promotion_price, sp_data |
| `pms_product_attribute` | 有 | category_id, required | product_attribute_category_id, select_type, input_list, filter_type, search_type, related_status, hand_add_status |
| `pms_product_attribute_option` | 无，新增表名 | id, attribute_id, value, sort | — |
| `pms_product_attribute_value` | 有 | attribute_id | product_attribute_id |
| `pms_product_category` | 有 | created_at, updated_at | level, product_count, product_unit, nav_status, show_status, icon, keywords, description |
| `ums_admin` | 有 | password_hash, enabled, authz_version, created_at, updated_at | password, icon, email, nick_name, note, create_time, login_time, status |
| `ums_role` | 有 | code, enabled | description, admin_count, create_time, status, sort |
| `ums_resource` | 有 | code, enabled | create_time, url, description, category_id |
| `ums_admin_role_relation` | 有 | — | id |
| `ums_role_resource_relation` | 有 | — | id |
| `outbox_event` | 无，新增表名 | id, event_id, producer, aggregate_type, aggregate_id, aggregate_version, event_type, payload, state, attempts, next_attempt_at, lease_until, lease_owner, publish_attempt_id, last_error, created_at, updated_at | — |
| `sms_sku_promotion` | 无，新增表名 | id, sku_id, name, enabled, starts_at, ends_at, min_quantity, discount_rate, promotion_type, threshold_amount, reduction_amount | — |
| `ums_member_account` | 无，新增表名 | id, username, password_hash, status, integration_points, auth_version, created_at, updated_at | — |
| `sms_coupon_template` | 无，新增表名 | id, name, scope_type, minimum_amount, discount_amount, enabled, starts_at_utc, expires_at_utc | — |
| `sms_member_coupon` | 无，新增表名 | id, member_id, coupon_id, state | — |
| `sms_coupon_sku` | 无，新增表名 | coupon_id, sku_id | — |
| `oms_cart_item` | 有 | sku_id, checked, version, created_at, updated_at | product_id, product_sku_id, price, product_pic, product_name, product_sub_title, product_sku_code, member_nickname, create_date, modify_date, delete_status, product_category_id, product_brand, product_sn, product_attr |

原SQL存在、当前迁移没有同名建表的表：

`cms_help`, `cms_help_category`, `cms_member_report`, `cms_prefrence_area`, `cms_prefrence_area_product_relation`, `cms_subject`, `cms_subject_category`, `cms_subject_comment`, `cms_subject_product_relation`, `cms_topic`, `cms_topic_category`, `cms_topic_comment`, `oms_company_address`, `oms_order`, `oms_order_item`, `oms_order_operate_history`, `oms_order_return_apply`, `oms_order_return_reason`, `oms_order_setting`, `pms_album`, `pms_album_pic`, `pms_brand`, `pms_comment`, `pms_comment_replay`, `pms_feight_template`, `pms_member_price`, `pms_product_attribute_category`, `pms_product_category_attribute_relation`, `pms_product_full_reduction`, `pms_product_ladder`, `pms_product_operate_log`, `pms_product_vertify_record`, `sms_coupon`, `sms_coupon_history`, `sms_coupon_product_category_relation`, `sms_coupon_product_relation`, `sms_flash_promotion`, `sms_flash_promotion_log`, `sms_flash_promotion_product_relation`, `sms_flash_promotion_session`, `sms_home_advertise`, `sms_home_brand`, `sms_home_new_product`, `sms_home_recommend_product`, `sms_home_recommend_subject`, `ums_admin_login_log`, `ums_admin_permission_relation`, `ums_growth_change_history`, `ums_integration_change_history`, `ums_integration_consume_setting`, `ums_member`, `ums_member_level`, `ums_member_login_log`, `ums_member_member_tag_relation`, `ums_member_product_category_relation`, `ums_member_receive_address`, `ums_member_rule_setting`, `ums_member_statistics_info`, `ums_member_tag`, `ums_member_task`, `ums_menu`, `ums_permission`, `ums_resource_category`, `ums_role_menu_relation`, `ums_role_permission_relation`。

表名不同不一定代表领域缺失，例如ums_member_account是当前精简会员实现；但oms_order等缺失同时也没有相应订单服务，属于业务尚未实施。V004旧sms_sku_tier_promotion已在V005重命名sms_sku_promotion，不能把历史迁移表名当成最终两张表。

## 7. 建议的对齐顺序（尚未实施）

1. 先明确职责：以原portal单一Web应用为参照，评估目前CLI、会员读与购物车写入口的保留方式；本报告不自动合并或迁移。
2. 明确认证契约：是否追随原网关鉴权和业务服务签发，或保留当前auth签发/业务复核。先确定流程，再统一路径、DTO与权限模型，不能只替换一个StpLogic就称完成JWT改造。
3. 明确数据与业务规则：SPU/SKU促销粒度、叠加、多档、券范围、积分配置、运费；已确认的学习扩展可以保留，但必须标注与原项目不同。
4. 补齐购物车和会员API后，再实施订单/明细、提交重算、库存与券积分状态流转、幂等、支付和取消补偿。
5. 最后逐步补ES、Rabbit、Mongo、对象存储、监控与完整应用部署；保留已完成的缓存保护、金额守恒和版本校验学习成果。

以上是待讨论顺序，不是用户已批准的架构变更任务；没有将“代码存在”升级为“真实验证完成”。

## 8. 文件覆盖索引

下面逐一列出纳入的重建文件，并按职责映射到本报告条目。此映射是**人工规则归类的导航**，不表示每个测试/DTO都在原项目有同名一一对应文件。原项目逐文件路径、摘要与SHA256见source-inventory；原生成类不在正文重复粘贴。

| 文件 | 类别 | 对照条目 |
| --- | --- | --- |
| [.mvn/wrapper/maven-wrapper.properties](<../../.mvn/wrapper/maven-wrapper.properties>) | support | D01—D03、D38、D42（启动/支撑） |
| [database/migration/V001_1__seed_product_categories.sql](<../../database/migration/V001_1__seed_product_categories.sql>) | migration | D06、D17—D19、D22—D31、D36 |
| [database/migration/V001_2__create_product.sql](<../../database/migration/V001_2__create_product.sql>) | migration | D06、D17—D19、D22—D31、D36 |
| [database/migration/V001_3__create_sku_stock.sql](<../../database/migration/V001_3__create_sku_stock.sql>) | migration | D06、D17—D19、D22—D31、D36 |
| [database/migration/V001_4__seed_products_and_skus.sql](<../../database/migration/V001_4__seed_products_and_skus.sql>) | migration | D06、D17—D19、D22—D31、D36 |
| [database/migration/V001_5__create_product_attribute.sql](<../../database/migration/V001_5__create_product_attribute.sql>) | migration | D06、D17—D19、D22—D31、D36 |
| [database/migration/V001_6__create_product_attribute_value.sql](<../../database/migration/V001_6__create_product_attribute_value.sql>) | migration | D06、D17—D19、D22—D31、D36 |
| [database/migration/V001__create_product_category.sql](<../../database/migration/V001__create_product_category.sql>) | migration | D06、D17—D19、D22—D31、D36 |
| [database/migration/V002__create_admin_and_rbac.sql](<../../database/migration/V002__create_admin_and_rbac.sql>) | migration | D06、D17—D19、D22—D31、D36 |
| [database/migration/V003__create_outbox_event.sql](<../../database/migration/V003__create_outbox_event.sql>) | migration | D06、D17—D19、D22—D31、D36 |
| [database/migration/V004__create_sku_tier_promotion.sql](<../../database/migration/V004__create_sku_tier_promotion.sql>) | migration | D06、D17—D19、D22—D31、D36 |
| [database/migration/V005__extend_sku_promotion_types.sql](<../../database/migration/V005__extend_sku_promotion_types.sql>) | migration | D06、D17—D19、D22—D31、D36 |
| [database/migration/V006__allow_two_promotion_types_per_sku.sql](<../../database/migration/V006__allow_two_promotion_types_per_sku.sql>) | migration | D06、D17—D19、D22—D31、D36 |
| [database/migration/V007__create_member_account.sql](<../../database/migration/V007__create_member_account.sql>) | migration | D06、D17—D19、D22—D31、D36 |
| [database/migration/V008__create_member_coupon.sql](<../../database/migration/V008__create_member_coupon.sql>) | migration | D06、D17—D19、D22—D31、D36 |
| [database/migration/V009__create_member_cart.sql](<../../database/migration/V009__create_member_cart.sql>) | migration | D06、D17—D19、D22—D31、D36 |
| [deploy/compose.local.yml](<../../deploy/compose.local.yml>) | support | D37、D38 |
| [deploy/compose.nacos.yml](<../../deploy/compose.nacos.yml>) | support | D37、D38 |
| [deploy/compose.yml](<../../deploy/compose.yml>) | support | D37、D38 |
| [deploy/Initialize-NacosEnv.ps1](<../../deploy/Initialize-NacosEnv.ps1>) | support | D37、D38 |
| [deploy/nacos/mall-admin-learning.properties](<../../deploy/nacos/mall-admin-learning.properties>) | support | D37、D38 |
| [docs/http/auth-discovery.http](<../http/auth-discovery.http>) | support | D07—D13、D22 |
| [docs/http/gateway.http](<../http/gateway.http>) | support | D01—D03、D38、D42（启动/支撑） |
| [docs/http/Invoke-AuthLearningLogin.ps1](<../http/Invoke-AuthLearningLogin.ps1>) | support | D07—D13、D22 |
| [docs/sql/checkout-preview-candidates.sql](<../sql/checkout-preview-candidates.sql>) | support | D13、D26—D33 |
| [docs/sql/create-learning-full-reduction.sql](<../sql/create-learning-full-reduction.sql>) | support | D01—D03、D38、D42（启动/支撑） |
| [docs/sql/create-learning-tier-promotion.sql](<../sql/create-learning-tier-promotion.sql>) | support | D01—D03、D38、D42（启动/支撑） |
| [mall-admin/.mvn/wrapper/maven-wrapper.properties](<../../mall-admin/.mvn/wrapper/maven-wrapper.properties>) | support | D01—D03、D38、D42（启动/支撑） |
| [mall-admin/pom.xml](<../../mall-admin/pom.xml>) | build | D01、D05—D08、D38、D42 |
| [mall-admin/src/main/java/com/yuan/malladmin/cache/CacheKeys.java](<../../mall-admin/src/main/java/com/yuan/malladmin/cache/CacheKeys.java>) | java-main | D34—D36 |
| [mall-admin/src/main/java/com/yuan/malladmin/cache/ProductDetailCache.java](<../../mall-admin/src/main/java/com/yuan/malladmin/cache/ProductDetailCache.java>) | java-main | D34—D36 |
| [mall-admin/src/main/java/com/yuan/malladmin/cache/ProductRebuildLock.java](<../../mall-admin/src/main/java/com/yuan/malladmin/cache/ProductRebuildLock.java>) | java-main | D34—D36 |
| [mall-admin/src/main/java/com/yuan/malladmin/common/ApiResponse.java](<../../mall-admin/src/main/java/com/yuan/malladmin/common/ApiResponse.java>) | java-main | D14—D16 |
| [mall-admin/src/main/java/com/yuan/malladmin/common/PageResult.java](<../../mall-admin/src/main/java/com/yuan/malladmin/common/PageResult.java>) | java-main | D14—D16 |
| [mall-admin/src/main/java/com/yuan/malladmin/config/AdminBootstrapRunner.java](<../../mall-admin/src/main/java/com/yuan/malladmin/config/AdminBootstrapRunner.java>) | java-main | D01—D03、D38、D42（启动/支撑） |
| [mall-admin/src/main/java/com/yuan/malladmin/config/AdminSessionConfig.java](<../../mall-admin/src/main/java/com/yuan/malladmin/config/AdminSessionConfig.java>) | java-main | D07—D13、D22 |
| [mall-admin/src/main/java/com/yuan/malladmin/config/CacheInvalidationSchedulingConfig.java](<../../mall-admin/src/main/java/com/yuan/malladmin/config/CacheInvalidationSchedulingConfig.java>) | java-main | D34—D36 |
| [mall-admin/src/main/java/com/yuan/malladmin/config/InternalAccessConfig.java](<../../mall-admin/src/main/java/com/yuan/malladmin/config/InternalAccessConfig.java>) | java-main | D07—D13、D22 |
| [mall-admin/src/main/java/com/yuan/malladmin/config/PasswordConfig.java](<../../mall-admin/src/main/java/com/yuan/malladmin/config/PasswordConfig.java>) | java-main | D07—D13、D22 |
| [mall-admin/src/main/java/com/yuan/malladmin/config/TraceIdFilterConfig.java](<../../mall-admin/src/main/java/com/yuan/malladmin/config/TraceIdFilterConfig.java>) | java-main | D15、D39 |
| [mall-admin/src/main/java/com/yuan/malladmin/controller/HealthController.java](<../../mall-admin/src/main/java/com/yuan/malladmin/controller/HealthController.java>) | java-main | D01—D03、D38、D42（启动/支撑） |
| [mall-admin/src/main/java/com/yuan/malladmin/controller/InternalAccountController.java](<../../mall-admin/src/main/java/com/yuan/malladmin/controller/InternalAccountController.java>) | java-main | D07—D13、D22 |
| [mall-admin/src/main/java/com/yuan/malladmin/controller/ProductAttributeController.java](<../../mall-admin/src/main/java/com/yuan/malladmin/controller/ProductAttributeController.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/controller/ProductCategoryController.java](<../../mall-admin/src/main/java/com/yuan/malladmin/controller/ProductCategoryController.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/controller/ProductController.java](<../../mall-admin/src/main/java/com/yuan/malladmin/controller/ProductController.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/dto/AdminCredentialCommand.java](<../../mall-admin/src/main/java/com/yuan/malladmin/dto/AdminCredentialCommand.java>) | java-main | D07—D13、D22 |
| [mall-admin/src/main/java/com/yuan/malladmin/dto/AdminIdentity.java](<../../mall-admin/src/main/java/com/yuan/malladmin/dto/AdminIdentity.java>) | java-main | D01—D03、D38、D42（启动/支撑） |
| [mall-admin/src/main/java/com/yuan/malladmin/dto/ProductCreateCommand.java](<../../mall-admin/src/main/java/com/yuan/malladmin/dto/ProductCreateCommand.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/dto/ProductDetail.java](<../../mall-admin/src/main/java/com/yuan/malladmin/dto/ProductDetail.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/dto/ProductParameterCommand.java](<../../mall-admin/src/main/java/com/yuan/malladmin/dto/ProductParameterCommand.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/dto/ProductPublishCommand.java](<../../mall-admin/src/main/java/com/yuan/malladmin/dto/ProductPublishCommand.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/dto/ProductQueryParam.java](<../../mall-admin/src/main/java/com/yuan/malladmin/dto/ProductQueryParam.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/dto/ProductUpdateCommand.java](<../../mall-admin/src/main/java/com/yuan/malladmin/dto/ProductUpdateCommand.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/dto/SkuAddCommand.java](<../../mall-admin/src/main/java/com/yuan/malladmin/dto/SkuAddCommand.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/dto/SkuCreateCommand.java](<../../mall-admin/src/main/java/com/yuan/malladmin/dto/SkuCreateCommand.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/dto/SkuStatusCommand.java](<../../mall-admin/src/main/java/com/yuan/malladmin/dto/SkuStatusCommand.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/dto/SkuUpdateCommand.java](<../../mall-admin/src/main/java/com/yuan/malladmin/dto/SkuUpdateCommand.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/exception/AccessCheckUnavailableException.java](<../../mall-admin/src/main/java/com/yuan/malladmin/exception/AccessCheckUnavailableException.java>) | java-main | D14—D16 |
| [mall-admin/src/main/java/com/yuan/malladmin/exception/AdminSessionInvalidException.java](<../../mall-admin/src/main/java/com/yuan/malladmin/exception/AdminSessionInvalidException.java>) | java-main | D07—D13、D22 |
| [mall-admin/src/main/java/com/yuan/malladmin/exception/AuthenticationFailedException.java](<../../mall-admin/src/main/java/com/yuan/malladmin/exception/AuthenticationFailedException.java>) | java-main | D07—D13、D22 |
| [mall-admin/src/main/java/com/yuan/malladmin/exception/ConflictException.java](<../../mall-admin/src/main/java/com/yuan/malladmin/exception/ConflictException.java>) | java-main | D14—D16 |
| [mall-admin/src/main/java/com/yuan/malladmin/exception/GlobalExceptionHandler.java](<../../mall-admin/src/main/java/com/yuan/malladmin/exception/GlobalExceptionHandler.java>) | java-main | D14—D16 |
| [mall-admin/src/main/java/com/yuan/malladmin/exception/InvalidRequestException.java](<../../mall-admin/src/main/java/com/yuan/malladmin/exception/InvalidRequestException.java>) | java-main | D14—D16 |
| [mall-admin/src/main/java/com/yuan/malladmin/exception/PermissionDeniedException.java](<../../mall-admin/src/main/java/com/yuan/malladmin/exception/PermissionDeniedException.java>) | java-main | D07—D13、D22 |
| [mall-admin/src/main/java/com/yuan/malladmin/exception/ProductReadBusyException.java](<../../mall-admin/src/main/java/com/yuan/malladmin/exception/ProductReadBusyException.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/exception/ResourceNotFoundException.java](<../../mall-admin/src/main/java/com/yuan/malladmin/exception/ResourceNotFoundException.java>) | java-main | D14—D16 |
| [mall-admin/src/main/java/com/yuan/malladmin/filter/InstanceHeaderFilter.java](<../../mall-admin/src/main/java/com/yuan/malladmin/filter/InstanceHeaderFilter.java>) | java-main | D15、D39 |
| [mall-admin/src/main/java/com/yuan/malladmin/filter/InternalCredentialFilter.java](<../../mall-admin/src/main/java/com/yuan/malladmin/filter/InternalCredentialFilter.java>) | java-main | D07—D13、D22 |
| [mall-admin/src/main/java/com/yuan/malladmin/filter/TraceIdFilter.java](<../../mall-admin/src/main/java/com/yuan/malladmin/filter/TraceIdFilter.java>) | java-main | D15、D39 |
| [mall-admin/src/main/java/com/yuan/malladmin/job/CacheRetryJob.java](<../../mall-admin/src/main/java/com/yuan/malladmin/job/CacheRetryJob.java>) | java-main | D34—D36 |
| [mall-admin/src/main/java/com/yuan/malladmin/MallAdminApplication.java](<../../mall-admin/src/main/java/com/yuan/malladmin/MallAdminApplication.java>) | java-main | D01—D03、D38、D42（启动/支撑） |
| [mall-admin/src/main/java/com/yuan/malladmin/mapper/AdminAccountMapper.java](<../../mall-admin/src/main/java/com/yuan/malladmin/mapper/AdminAccountMapper.java>) | java-main | D07—D13、D22 |
| [mall-admin/src/main/java/com/yuan/malladmin/mapper/CacheInvalidationMapper.java](<../../mall-admin/src/main/java/com/yuan/malladmin/mapper/CacheInvalidationMapper.java>) | java-main | D34—D36 |
| [mall-admin/src/main/java/com/yuan/malladmin/mapper/OutboxMapper.java](<../../mall-admin/src/main/java/com/yuan/malladmin/mapper/OutboxMapper.java>) | java-main | D34—D36 |
| [mall-admin/src/main/java/com/yuan/malladmin/mapper/ProductAttributeMapper.java](<../../mall-admin/src/main/java/com/yuan/malladmin/mapper/ProductAttributeMapper.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/mapper/ProductAttributeValueMapper.java](<../../mall-admin/src/main/java/com/yuan/malladmin/mapper/ProductAttributeValueMapper.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/mapper/ProductCategoryMapper.java](<../../mall-admin/src/main/java/com/yuan/malladmin/mapper/ProductCategoryMapper.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/mapper/ProductMapper.java](<../../mall-admin/src/main/java/com/yuan/malladmin/mapper/ProductMapper.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/mapper/SkuStockMapper.java](<../../mall-admin/src/main/java/com/yuan/malladmin/mapper/SkuStockMapper.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/model/AdminAccount.java](<../../mall-admin/src/main/java/com/yuan/malladmin/model/AdminAccount.java>) | java-main | D07—D13、D22 |
| [mall-admin/src/main/java/com/yuan/malladmin/model/CacheInvalidationTask.java](<../../mall-admin/src/main/java/com/yuan/malladmin/model/CacheInvalidationTask.java>) | java-main | D34—D36 |
| [mall-admin/src/main/java/com/yuan/malladmin/model/OutboxEvent.java](<../../mall-admin/src/main/java/com/yuan/malladmin/model/OutboxEvent.java>) | java-main | D34—D36 |
| [mall-admin/src/main/java/com/yuan/malladmin/model/Product.java](<../../mall-admin/src/main/java/com/yuan/malladmin/model/Product.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/model/ProductAttribute.java](<../../mall-admin/src/main/java/com/yuan/malladmin/model/ProductAttribute.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/model/ProductAttributeOption.java](<../../mall-admin/src/main/java/com/yuan/malladmin/model/ProductAttributeOption.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/model/ProductAttributeValue.java](<../../mall-admin/src/main/java/com/yuan/malladmin/model/ProductAttributeValue.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/model/ProductCategory.java](<../../mall-admin/src/main/java/com/yuan/malladmin/model/ProductCategory.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/model/SkuStock.java](<../../mall-admin/src/main/java/com/yuan/malladmin/model/SkuStock.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/service/AccountService.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/AccountService.java>) | java-main | D07—D13、D22 |
| [mall-admin/src/main/java/com/yuan/malladmin/service/AdminBootstrapService.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/AdminBootstrapService.java>) | java-main | D01—D03、D38、D42（启动/支撑） |
| [mall-admin/src/main/java/com/yuan/malladmin/service/AdminPermissionService.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/AdminPermissionService.java>) | java-main | D07—D13、D22 |
| [mall-admin/src/main/java/com/yuan/malladmin/service/CacheInvalidationClaimService.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/CacheInvalidationClaimService.java>) | java-main | D34—D36 |
| [mall-admin/src/main/java/com/yuan/malladmin/service/CacheInvalidationHandler.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/CacheInvalidationHandler.java>) | java-main | D34—D36 |
| [mall-admin/src/main/java/com/yuan/malladmin/service/OutboxWriter.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/OutboxWriter.java>) | java-main | D34—D36 |
| [mall-admin/src/main/java/com/yuan/malladmin/service/ProductAttributeService.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/ProductAttributeService.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/service/ProductCacheService.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/ProductCacheService.java>) | java-main | D34—D36 |
| [mall-admin/src/main/java/com/yuan/malladmin/service/ProductCategoryService.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/ProductCategoryService.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/service/ProductLoadCoordinator.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/ProductLoadCoordinator.java>) | java-main | D34—D36 |
| [mall-admin/src/main/java/com/yuan/malladmin/service/ProductParameterService.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/ProductParameterService.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/java/com/yuan/malladmin/service/ProductQueryPolicy.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/ProductQueryPolicy.java>) | java-main | D16、D37 |
| [mall-admin/src/main/java/com/yuan/malladmin/service/ProductRebuildCoordinator.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/ProductRebuildCoordinator.java>) | java-main | D34—D36 |
| [mall-admin/src/main/java/com/yuan/malladmin/service/ProductService.java](<../../mall-admin/src/main/java/com/yuan/malladmin/service/ProductService.java>) | java-main | D05、D14、D16—D21 |
| [mall-admin/src/main/resources/application-configcenter.properties](<../../mall-admin/src/main/resources/application-configcenter.properties>) | configuration | D02、D05—D06、D14、D37—D38 |
| [mall-admin/src/main/resources/application-discovery.properties](<../../mall-admin/src/main/resources/application-discovery.properties>) | configuration | D02、D05—D06、D14、D37—D38 |
| [mall-admin/src/main/resources/application.properties](<../../mall-admin/src/main/resources/application.properties>) | configuration | D02、D05—D06、D14、D37—D38 |
| [mall-admin/src/main/resources/mapper/AdminAccountMapper.xml](<../../mall-admin/src/main/resources/mapper/AdminAccountMapper.xml>) | mapper-resource | D07—D13、D22 |
| [mall-admin/src/main/resources/mapper/CacheInvalidationMapper.xml](<../../mall-admin/src/main/resources/mapper/CacheInvalidationMapper.xml>) | mapper-resource | D34—D36 |
| [mall-admin/src/main/resources/mapper/OutboxMapper.xml](<../../mall-admin/src/main/resources/mapper/OutboxMapper.xml>) | mapper-resource | D34—D36 |
| [mall-admin/src/main/resources/mapper/ProductAttributeMapper.xml](<../../mall-admin/src/main/resources/mapper/ProductAttributeMapper.xml>) | mapper-resource | D05、D14、D16—D21 |
| [mall-admin/src/main/resources/mapper/ProductAttributeValueMapper.xml](<../../mall-admin/src/main/resources/mapper/ProductAttributeValueMapper.xml>) | mapper-resource | D05、D14、D16—D21 |
| [mall-admin/src/main/resources/mapper/ProductCategoryMapper.xml](<../../mall-admin/src/main/resources/mapper/ProductCategoryMapper.xml>) | mapper-resource | D05、D14、D16—D21 |
| [mall-admin/src/main/resources/mapper/ProductMapper.xml](<../../mall-admin/src/main/resources/mapper/ProductMapper.xml>) | mapper-resource | D05、D14、D16—D21 |
| [mall-admin/src/main/resources/mapper/SkuStockMapper.xml](<../../mall-admin/src/main/resources/mapper/SkuStockMapper.xml>) | mapper-resource | D05、D14、D16—D21 |
| [mall-admin/src/main/resources/redis/product-detail-fill.lua](<../../mall-admin/src/main/resources/redis/product-detail-fill.lua>) | configuration | D05、D14、D16—D21 |
| [mall-admin/src/main/resources/redis/product-detail-invalidate.lua](<../../mall-admin/src/main/resources/redis/product-detail-invalidate.lua>) | configuration | D05、D14、D16—D21 |
| [mall-admin/src/main/resources/redis/product-detail-read.lua](<../../mall-admin/src/main/resources/redis/product-detail-read.lua>) | configuration | D05、D14、D16—D21 |
| [mall-admin/src/main/resources/redis/product-rebuild-unlock.lua](<../../mall-admin/src/main/resources/redis/product-rebuild-unlock.lua>) | configuration | D05、D14、D16—D21 |
| [mall-admin/src/test/java/com/yuan/malladmin/MallAdminApplicationTests.java](<../../mall-admin/src/test/java/com/yuan/malladmin/MallAdminApplicationTests.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-auth/pom.xml](<../../mall-auth/pom.xml>) | build | D01、D05—D08、D38、D42 |
| [mall-auth/src/main/java/com/yuan/mallauth/client/AdminAccountClient.java](<../../mall-auth/src/main/java/com/yuan/mallauth/client/AdminAccountClient.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/client/InternalAccountClientConfig.java](<../../mall-auth/src/main/java/com/yuan/mallauth/client/InternalAccountClientConfig.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/client/MemberAccountClient.java](<../../mall-auth/src/main/java/com/yuan/mallauth/client/MemberAccountClient.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/client/MemberAccountStateClient.java](<../../mall-auth/src/main/java/com/yuan/mallauth/client/MemberAccountStateClient.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/client/MemberCartCheckoutClient.java](<../../mall-auth/src/main/java/com/yuan/mallauth/client/MemberCartCheckoutClient.java>) | java-main | D13、D23—D25、D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/client/MemberCheckoutClient.java](<../../mall-auth/src/main/java/com/yuan/mallauth/client/MemberCheckoutClient.java>) | java-main | D13、D26—D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/client/MemberCouponCheckoutClient.java](<../../mall-auth/src/main/java/com/yuan/mallauth/client/MemberCouponCheckoutClient.java>) | java-main | D13、D29—D30、D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/client/MemberCouponQueryClient.java](<../../mall-auth/src/main/java/com/yuan/mallauth/client/MemberCouponQueryClient.java>) | java-main | D13、D29—D30、D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/common/ApiResponse.java](<../../mall-auth/src/main/java/com/yuan/mallauth/common/ApiResponse.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/config/AdminSessionConfig.java](<../../mall-auth/src/main/java/com/yuan/mallauth/config/AdminSessionConfig.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/config/MemberSessionConfig.java](<../../mall-auth/src/main/java/com/yuan/mallauth/config/MemberSessionConfig.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/config/TraceIdFilterConfig.java](<../../mall-auth/src/main/java/com/yuan/mallauth/config/TraceIdFilterConfig.java>) | java-main | D15、D39 |
| [mall-auth/src/main/java/com/yuan/mallauth/controller/AuthController.java](<../../mall-auth/src/main/java/com/yuan/mallauth/controller/AuthController.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/controller/MemberAuthController.java](<../../mall-auth/src/main/java/com/yuan/mallauth/controller/MemberAuthController.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/controller/MemberCheckoutController.java](<../../mall-auth/src/main/java/com/yuan/mallauth/controller/MemberCheckoutController.java>) | java-main | D13、D26—D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/controller/MemberCouponController.java](<../../mall-auth/src/main/java/com/yuan/mallauth/controller/MemberCouponController.java>) | java-main | D13、D29—D30、D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/dto/AdminLoginCommand.java](<../../mall-auth/src/main/java/com/yuan/mallauth/dto/AdminLoginCommand.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/dto/AdminPrincipal.java](<../../mall-auth/src/main/java/com/yuan/mallauth/dto/AdminPrincipal.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/dto/LoginTokenView.java](<../../mall-auth/src/main/java/com/yuan/mallauth/dto/LoginTokenView.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/dto/MemberCartCheckoutCommand.java](<../../mall-auth/src/main/java/com/yuan/mallauth/dto/MemberCartCheckoutCommand.java>) | java-main | D13、D23—D25、D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/dto/MemberCartCouponCheckoutCommand.java](<../../mall-auth/src/main/java/com/yuan/mallauth/dto/MemberCartCouponCheckoutCommand.java>) | java-main | D13、D23—D25、D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/dto/MemberCheckoutCommand.java](<../../mall-auth/src/main/java/com/yuan/mallauth/dto/MemberCheckoutCommand.java>) | java-main | D13、D26—D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/dto/MemberCheckoutQuoteView.java](<../../mall-auth/src/main/java/com/yuan/mallauth/dto/MemberCheckoutQuoteView.java>) | java-main | D13、D26—D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/dto/MemberCouponCheckoutCommand.java](<../../mall-auth/src/main/java/com/yuan/mallauth/dto/MemberCouponCheckoutCommand.java>) | java-main | D13、D29—D30、D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/dto/MemberCouponListQuery.java](<../../mall-auth/src/main/java/com/yuan/mallauth/dto/MemberCouponListQuery.java>) | java-main | D13、D29—D30、D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/dto/MemberCouponPageView.java](<../../mall-auth/src/main/java/com/yuan/mallauth/dto/MemberCouponPageView.java>) | java-main | D13、D29—D30、D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/dto/MemberInternalCartCheckoutCommand.java](<../../mall-auth/src/main/java/com/yuan/mallauth/dto/MemberInternalCartCheckoutCommand.java>) | java-main | D13、D23—D25、D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/dto/MemberInternalCartCouponCheckoutCommand.java](<../../mall-auth/src/main/java/com/yuan/mallauth/dto/MemberInternalCartCouponCheckoutCommand.java>) | java-main | D13、D23—D25、D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/dto/MemberInternalCheckoutCommand.java](<../../mall-auth/src/main/java/com/yuan/mallauth/dto/MemberInternalCheckoutCommand.java>) | java-main | D13、D26—D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/dto/MemberInternalCouponCheckoutCommand.java](<../../mall-auth/src/main/java/com/yuan/mallauth/dto/MemberInternalCouponCheckoutCommand.java>) | java-main | D13、D29—D30、D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/dto/MemberInternalCouponListCommand.java](<../../mall-auth/src/main/java/com/yuan/mallauth/dto/MemberInternalCouponListCommand.java>) | java-main | D13、D29—D30、D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/dto/MemberLoginCommand.java](<../../mall-auth/src/main/java/com/yuan/mallauth/dto/MemberLoginCommand.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/dto/MemberLoginTokenView.java](<../../mall-auth/src/main/java/com/yuan/mallauth/dto/MemberLoginTokenView.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/dto/MemberPrincipal.java](<../../mall-auth/src/main/java/com/yuan/mallauth/dto/MemberPrincipal.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/exception/AuthExceptionHandler.java](<../../mall-auth/src/main/java/com/yuan/mallauth/exception/AuthExceptionHandler.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/exception/AuthUnavailableException.java](<../../mall-auth/src/main/java/com/yuan/mallauth/exception/AuthUnavailableException.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/exception/CheckoutRejectedException.java](<../../mall-auth/src/main/java/com/yuan/mallauth/exception/CheckoutRejectedException.java>) | java-main | D13、D26—D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/exception/CouponQueryRejectedException.java](<../../mall-auth/src/main/java/com/yuan/mallauth/exception/CouponQueryRejectedException.java>) | java-main | D13、D29—D30、D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/exception/LoginRejectedException.java](<../../mall-auth/src/main/java/com/yuan/mallauth/exception/LoginRejectedException.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/filter/TraceIdFilter.java](<../../mall-auth/src/main/java/com/yuan/mallauth/filter/TraceIdFilter.java>) | java-main | D15、D39 |
| [mall-auth/src/main/java/com/yuan/mallauth/MallAuthApplication.java](<../../mall-auth/src/main/java/com/yuan/mallauth/MallAuthApplication.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/service/AuthSessionService.java](<../../mall-auth/src/main/java/com/yuan/mallauth/service/AuthSessionService.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/service/MemberAccountStateVerifier.java](<../../mall-auth/src/main/java/com/yuan/mallauth/service/MemberAccountStateVerifier.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/service/MemberAccountVerifier.java](<../../mall-auth/src/main/java/com/yuan/mallauth/service/MemberAccountVerifier.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/service/MemberCheckoutService.java](<../../mall-auth/src/main/java/com/yuan/mallauth/service/MemberCheckoutService.java>) | java-main | D13、D26—D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/service/MemberCouponQueryService.java](<../../mall-auth/src/main/java/com/yuan/mallauth/service/MemberCouponQueryService.java>) | java-main | D13、D29—D30、D33 |
| [mall-auth/src/main/java/com/yuan/mallauth/service/MemberSessionGateway.java](<../../mall-auth/src/main/java/com/yuan/mallauth/service/MemberSessionGateway.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/service/MemberSessionService.java](<../../mall-auth/src/main/java/com/yuan/mallauth/service/MemberSessionService.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/java/com/yuan/mallauth/service/SaTokenMemberSessionGateway.java](<../../mall-auth/src/main/java/com/yuan/mallauth/service/SaTokenMemberSessionGateway.java>) | java-main | D07—D13、D22 |
| [mall-auth/src/main/resources/application-discovery.properties](<../../mall-auth/src/main/resources/application-discovery.properties>) | configuration | D07—D13、D22 |
| [mall-auth/src/main/resources/application.properties](<../../mall-auth/src/main/resources/application.properties>) | configuration | D07—D13、D22 |
| [mall-auth/src/test/java/com/yuan/mallauth/MemberAccountStateVerifierTest.java](<../../mall-auth/src/test/java/com/yuan/mallauth/MemberAccountStateVerifierTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-auth/src/test/java/com/yuan/mallauth/MemberAccountVerifierTest.java](<../../mall-auth/src/test/java/com/yuan/mallauth/MemberAccountVerifierTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-auth/src/test/java/com/yuan/mallauth/MemberCartCheckoutTest.java](<../../mall-auth/src/test/java/com/yuan/mallauth/MemberCartCheckoutTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-auth/src/test/java/com/yuan/mallauth/MemberCheckoutTest.java](<../../mall-auth/src/test/java/com/yuan/mallauth/MemberCheckoutTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-auth/src/test/java/com/yuan/mallauth/MemberCouponQueryTest.java](<../../mall-auth/src/test/java/com/yuan/mallauth/MemberCouponQueryTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-auth/src/test/java/com/yuan/mallauth/MemberSessionServiceTest.java](<../../mall-auth/src/test/java/com/yuan/mallauth/MemberSessionServiceTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-auth/src/test/java/com/yuan/mallauth/service/MemberSessionSnapshotTest.java](<../../mall-auth/src/test/java/com/yuan/mallauth/service/MemberSessionSnapshotTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-auth/src/test/java/com/yuan/mallauth/SessionLogicConfigTest.java](<../../mall-auth/src/test/java/com/yuan/mallauth/SessionLogicConfigTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-gateway/pom.xml](<../../mall-gateway/pom.xml>) | build | D01、D05—D08、D38、D42 |
| [mall-gateway/src/main/java/com/yuan/mallgateway/dto/GatewayErrorResponse.java](<../../mall-gateway/src/main/java/com/yuan/mallgateway/dto/GatewayErrorResponse.java>) | java-main | D09、D14—D15、D37、D39 |
| [mall-gateway/src/main/java/com/yuan/mallgateway/exception/GatewayExceptionHandler.java](<../../mall-gateway/src/main/java/com/yuan/mallgateway/exception/GatewayExceptionHandler.java>) | java-main | D09、D14—D15、D37、D39 |
| [mall-gateway/src/main/java/com/yuan/mallgateway/filter/TraceIdWebFilter.java](<../../mall-gateway/src/main/java/com/yuan/mallgateway/filter/TraceIdWebFilter.java>) | java-main | D09、D14—D15、D37、D39 |
| [mall-gateway/src/main/java/com/yuan/mallgateway/MallGatewayApplication.java](<../../mall-gateway/src/main/java/com/yuan/mallgateway/MallGatewayApplication.java>) | java-main | D09、D14—D15、D37、D39 |
| [mall-gateway/src/main/resources/application-discovery.properties](<../../mall-gateway/src/main/resources/application-discovery.properties>) | configuration | D09、D14—D15、D37、D39 |
| [mall-gateway/src/main/resources/application.properties](<../../mall-gateway/src/main/resources/application.properties>) | configuration | D09、D14—D15、D37、D39 |
| [mall-gateway/src/test/java/com/yuan/mallgateway/GatewayExceptionHandlerTest.java](<../../mall-gateway/src/test/java/com/yuan/mallgateway/GatewayExceptionHandlerTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-gateway/src/test/java/com/yuan/mallgateway/GatewayRouteContractTest.java](<../../mall-gateway/src/test/java/com/yuan/mallgateway/GatewayRouteContractTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-gateway/src/test/java/com/yuan/mallgateway/TraceIdWebFilterTest.java](<../../mall-gateway/src/test/java/com/yuan/mallgateway/TraceIdWebFilterTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/pom.xml](<../../mall-portal/pom.xml>) | build | D01、D05—D08、D38、D42 |
| [mall-portal/src/main/java/com/yuan/mallcartwriteapi/CartWriteApiApplication.java](<../../mall-portal/src/main/java/com/yuan/mallcartwriteapi/CartWriteApiApplication.java>) | java-main | D02—D03、D23—D25 |
| [mall-portal/src/main/java/com/yuan/mallcartwriteapi/CartWriteApiConfiguration.java](<../../mall-portal/src/main/java/com/yuan/mallcartwriteapi/CartWriteApiConfiguration.java>) | java-main | D02—D03、D23—D25 |
| [mall-portal/src/main/java/com/yuan/mallcartwriteapi/web/CartQuantityCommand.java](<../../mall-portal/src/main/java/com/yuan/mallcartwriteapi/web/CartQuantityCommand.java>) | java-main | D02—D03、D23—D25 |
| [mall-portal/src/main/java/com/yuan/mallcartwriteapi/web/CartQuantityController.java](<../../mall-portal/src/main/java/com/yuan/mallcartwriteapi/web/CartQuantityController.java>) | java-main | D02—D03、D23—D25 |
| [mall-portal/src/main/java/com/yuan/mallcartwriteapi/web/CartQuantityExceptionHandler.java](<../../mall-portal/src/main/java/com/yuan/mallcartwriteapi/web/CartQuantityExceptionHandler.java>) | java-main | D02—D03、D23—D25 |
| [mall-portal/src/main/java/com/yuan/mallmemberapi/MemberApiApplication.java](<../../mall-portal/src/main/java/com/yuan/mallmemberapi/MemberApiApplication.java>) | java-main | D02—D03、D12—D13、D22 |
| [mall-portal/src/main/java/com/yuan/mallmemberapi/MemberApiConfiguration.java](<../../mall-portal/src/main/java/com/yuan/mallmemberapi/MemberApiConfiguration.java>) | java-main | D02—D03、D12—D13、D22 |
| [mall-portal/src/main/java/com/yuan/mallportal/config/CheckoutPricingConfig.java](<../../mall-portal/src/main/java/com/yuan/mallportal/config/CheckoutPricingConfig.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/MallPortalApplication.java](<../../mall-portal/src/main/java/com/yuan/mallportal/MallPortalApplication.java>) | java-main | D01—D03、D38、D42（启动/支撑） |
| [mall-portal/src/main/java/com/yuan/mallportal/mapper/CheckoutPromotionMapper.java](<../../mall-portal/src/main/java/com/yuan/mallportal/mapper/CheckoutPromotionMapper.java>) | java-main | D13、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/mapper/CheckoutSkuMapper.java](<../../mall-portal/src/main/java/com/yuan/mallportal/mapper/CheckoutSkuMapper.java>) | java-main | D13、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/config/MemberPasswordConfig.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/config/MemberPasswordConfig.java>) | java-main | D07—D13、D22 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/exception/CartConflictException.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/exception/CartConflictException.java>) | java-main | D13、D23—D25、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/exception/MemberAccessRejectedException.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/exception/MemberAccessRejectedException.java>) | java-main | D07—D13、D22 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/exception/MemberLoginRejectedException.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/exception/MemberLoginRejectedException.java>) | java-main | D07—D13、D22 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/exception/MemberRegistrationRejectedException.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/exception/MemberRegistrationRejectedException.java>) | java-main | D07—D13、D22 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/mapper/MemberAccountMapper.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/mapper/MemberAccountMapper.java>) | java-main | D07—D13、D22 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/mapper/MemberCartMapper.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/mapper/MemberCartMapper.java>) | java-main | D13、D23—D25、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/mapper/MemberCartWriteMapper.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/mapper/MemberCartWriteMapper.java>) | java-main | D13、D23—D25、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/mapper/MemberCouponMapper.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/mapper/MemberCouponMapper.java>) | java-main | D13、D29—D30、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/mapper/MemberCouponQueryMapper.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/mapper/MemberCouponQueryMapper.java>) | java-main | D13、D29—D30、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/model/CartCheckoutSnapshot.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/model/CartCheckoutSnapshot.java>) | java-main | D13、D23—D25、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/model/CartItem.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/model/CartItem.java>) | java-main | D13、D23—D25、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/model/CartQuantityChange.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/model/CartQuantityChange.java>) | java-main | D13、D23—D25、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/model/CouponTemplateRow.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/model/CouponTemplateRow.java>) | java-main | D13、D29—D30、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/model/MemberAccount.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/model/MemberAccount.java>) | java-main | D07—D13、D22 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/model/MemberCouponListItem.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/model/MemberCouponListItem.java>) | java-main | D13、D29—D30、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/model/MemberCouponPage.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/model/MemberCouponPage.java>) | java-main | D13、D29—D30、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/model/MemberCredentials.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/model/MemberCredentials.java>) | java-main | D07—D13、D22 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/model/MemberIdentity.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/model/MemberIdentity.java>) | java-main | D07—D13、D22 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/service/CartQuantityService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/service/CartQuantityService.java>) | java-main | D13、D23—D25、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/service/CartSelectionService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/service/CartSelectionService.java>) | java-main | D13、D23—D25、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberAccountService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberAccountService.java>) | java-main | D07—D13、D22 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberCheckoutService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberCheckoutService.java>) | java-main | D13、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberCouponQueryService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberCouponQueryService.java>) | java-main | D13、D29—D30、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberCouponReadService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberCouponReadService.java>) | java-main | D13、D29—D30、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberCredentialService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberCredentialService.java>) | java-main | D07—D13、D22 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberPasswordService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberPasswordService.java>) | java-main | D07—D13、D22 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberRegistrationService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/service/MemberRegistrationService.java>) | java-main | D07—D13、D22 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberCartCheckoutCommand.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberCartCheckoutCommand.java>) | java-main | D13、D23—D25、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberCartCouponCheckoutCommand.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberCartCouponCheckoutCommand.java>) | java-main | D13、D23—D25、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberCheckoutCommand.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberCheckoutCommand.java>) | java-main | D13、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberCheckoutExceptionHandler.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberCheckoutExceptionHandler.java>) | java-main | D13、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberCouponCheckoutCommand.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberCouponCheckoutCommand.java>) | java-main | D13、D29—D30、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberCouponListCommand.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberCouponListCommand.java>) | java-main | D13、D29—D30、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberCouponQueryExceptionHandler.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberCouponQueryExceptionHandler.java>) | java-main | D13、D29—D30、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberCredentialCommand.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberCredentialCommand.java>) | java-main | D07—D13、D22 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberInternalAccessFilter.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberInternalAccessFilter.java>) | java-main | D07—D13、D22 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberInternalAccountController.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberInternalAccountController.java>) | java-main | D07—D13、D22 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberInternalCheckoutController.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberInternalCheckoutController.java>) | java-main | D13、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberInternalCouponController.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberInternalCouponController.java>) | java-main | D13、D29—D30、D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberInternalExceptionHandler.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberInternalExceptionHandler.java>) | java-main | D07—D13、D22 |
| [mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberInternalResponse.java](<../../mall-portal/src/main/java/com/yuan/mallportal/member/web/MemberInternalResponse.java>) | java-main | D07—D13、D22 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/CheckoutAmountResult.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/CheckoutAmountResult.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/CheckoutItemNormalizer.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/CheckoutItemNormalizer.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/CheckoutQuote.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/CheckoutQuote.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/CheckoutQuoteFacade.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/CheckoutQuoteFacade.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/CheckoutSelectionParser.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/CheckoutSelectionParser.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/CheckoutService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/CheckoutService.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/CouponAmountRule.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/CouponAmountRule.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/CouponCheckoutLine.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/CouponCheckoutLine.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/CouponCheckoutResult.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/CouponCheckoutResult.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/CouponDefinition.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/CouponDefinition.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/CouponPricingResult.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/CouponPricingResult.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/CouponPricingService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/CouponPricingService.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/CouponScope.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/CouponScope.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/CouponScopeService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/CouponScopeService.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/CouponValidity.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/CouponValidity.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/DiscountAllocator.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/DiscountAllocator.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/DiscountBase.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/DiscountBase.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/DiscountShare.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/DiscountShare.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/FreightPricingService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/FreightPricingService.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/FullReductionRule.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/FullReductionRule.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/IntegrationPricingResult.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/IntegrationPricingResult.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/IntegrationPricingService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/IntegrationPricingService.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/MemberCoupon.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/MemberCoupon.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/PricedOrderLine.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/PricedOrderLine.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/PricingResult.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/PricingResult.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/PricingService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/PricingService.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/PromotionPreviewResult.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/PromotionPreviewResult.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/PromotionPricingService.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/PromotionPricingService.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/PromotionResult.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/PromotionResult.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/PromotionStep.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/PromotionStep.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/PromotionType.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/PromotionType.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/SkuPriceInput.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/SkuPriceInput.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/SkuPromotion.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/SkuPromotion.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/SkuQuote.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/SkuQuote.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/SkuSelection.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/SkuSelection.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/java/com/yuan/mallportal/pricing/TierPromotionRule.java](<../../mall-portal/src/main/java/com/yuan/mallportal/pricing/TierPromotionRule.java>) | java-main | D03、D26—D33 |
| [mall-portal/src/main/resources/application-cart-write-api.properties](<../../mall-portal/src/main/resources/application-cart-write-api.properties>) | configuration | D13、D23—D25、D33 |
| [mall-portal/src/main/resources/application-member-api.properties](<../../mall-portal/src/main/resources/application-member-api.properties>) | configuration | D07—D13、D22 |
| [mall-portal/src/main/resources/application.properties](<../../mall-portal/src/main/resources/application.properties>) | configuration | D02、D05—D06、D14、D37—D38 |
| [mall-portal/src/main/resources/mapper/CheckoutPromotionMapper.xml](<../../mall-portal/src/main/resources/mapper/CheckoutPromotionMapper.xml>) | mapper-resource | D13、D26—D33 |
| [mall-portal/src/main/resources/mapper/CheckoutSkuMapper.xml](<../../mall-portal/src/main/resources/mapper/CheckoutSkuMapper.xml>) | mapper-resource | D13、D26—D33 |
| [mall-portal/src/main/resources/mapper/MemberAccountMapper.xml](<../../mall-portal/src/main/resources/mapper/MemberAccountMapper.xml>) | mapper-resource | D07—D13、D22 |
| [mall-portal/src/main/resources/mapper/MemberCartMapper.xml](<../../mall-portal/src/main/resources/mapper/MemberCartMapper.xml>) | mapper-resource | D13、D23—D25、D33 |
| [mall-portal/src/main/resources/mapper/MemberCartWriteMapper.xml](<../../mall-portal/src/main/resources/mapper/MemberCartWriteMapper.xml>) | mapper-resource | D13、D23—D25、D33 |
| [mall-portal/src/main/resources/mapper/MemberCouponMapper.xml](<../../mall-portal/src/main/resources/mapper/MemberCouponMapper.xml>) | mapper-resource | D13、D29—D30、D33 |
| [mall-portal/src/main/resources/mapper/MemberCouponQueryMapper.xml](<../../mall-portal/src/main/resources/mapper/MemberCouponQueryMapper.xml>) | mapper-resource | D13、D29—D30、D33 |
| [mall-portal/src/test/java/com/yuan/mallportal/member/CartQuantityServiceTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/member/CartQuantityServiceTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/member/CartQuantityWebTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/member/CartQuantityWebTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/member/CartSelectionServiceTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/member/CartSelectionServiceTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/member/MemberAccountMapperContractTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/member/MemberAccountMapperContractTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/member/MemberAccountServiceTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/member/MemberAccountServiceTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/member/MemberCheckoutTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/member/MemberCheckoutTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/member/MemberCouponMapperContractTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/member/MemberCouponMapperContractTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/member/MemberCouponQueryTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/member/MemberCouponQueryTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/member/MemberCouponReadServiceTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/member/MemberCouponReadServiceTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/member/MemberCredentialServiceTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/member/MemberCredentialServiceTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/member/MemberInternalAccessFilterTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/member/MemberInternalAccessFilterTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/member/MemberInternalAccountWebTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/member/MemberInternalAccountWebTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/member/MemberPasswordServiceTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/member/MemberPasswordServiceTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/member/MemberRegistrationServiceTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/member/MemberRegistrationServiceTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/CheckoutItemNormalizerTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/CheckoutItemNormalizerTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/CheckoutPricingConfigTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/CheckoutPricingConfigTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/CheckoutPromotionMapperContractTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/CheckoutPromotionMapperContractTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/CheckoutPromotionTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/CheckoutPromotionTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/CheckoutQuoteFacadeTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/CheckoutQuoteFacadeTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/CheckoutSelectionParserTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/CheckoutSelectionParserTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/CheckoutServiceTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/CheckoutServiceTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/CheckoutSkuMapperContractTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/CheckoutSkuMapperContractTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/CouponCheckoutTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/CouponCheckoutTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/CouponDefinitionTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/CouponDefinitionTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/CouponPricingServiceTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/CouponPricingServiceTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/CouponScopeServiceTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/CouponScopeServiceTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/CouponValidityTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/CouponValidityTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/DiscountAllocatorTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/DiscountAllocatorTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/FreightPricingServiceTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/FreightPricingServiceTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/FullReductionPricingTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/FullReductionPricingTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/IntegrationPricingServiceTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/IntegrationPricingServiceTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/MemberCouponTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/MemberCouponTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/PricingServiceTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/PricingServiceTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/PromotionPricingServiceTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/PromotionPricingServiceTest.java>) | test | D42（被测职责再参见对应业务项） |
| [mall-portal/src/test/java/com/yuan/mallportal/pricing/StackedPromotionPricingTest.java](<../../mall-portal/src/test/java/com/yuan/mallportal/pricing/StackedPromotionPricingTest.java>) | test | D42（被测职责再参见对应业务项） |
| [pom.xml](<../../pom.xml>) | build | D01、D05—D08、D38、D42 |
| [src/main/java/com/yuan/mall/MallApplication.java](<../../src/main/java/com/yuan/mall/MallApplication.java>) | java-main | D04、D42 |
| [src/main/resources/application.properties](<../../src/main/resources/application.properties>) | configuration | D04、D42 |
| [src/test/java/com/yuan/mall/MallApplicationTests.java](<../../src/test/java/com/yuan/mall/MallApplicationTests.java>) | test | D42（被测职责再参见对应业务项） |

## 9. 可复查的数据清单

- [source-inventory-2026-11-07.json](<../audit/source-inventory-2026-11-07.json>)
- [schema-inventory-2026-11-07.json](<../audit/schema-inventory-2026-11-07.json>)

限制：静态阅读不能证明运行时路由已生效、事务代理已启用、Redis键实际存在、数据库迁移已执行或测试已通过。本文不记录凭据与令牌，也没有给这些状态作新的成功断言。

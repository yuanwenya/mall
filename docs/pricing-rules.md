# R07计价规则

**2026-11-08当前有效约定：已分叉的计价功能继续按重建项目学习和运行，不回退为原项目规则。保留先折扣后满减、既有券/积分/运费链；尚未涉及的新功能才先参考原项目并接入现有工程。主实施手册7.2.56的原项目促销分支仅作参考，没有替换本计价实现。**

当前规则与本地原mall-swarm的对照见[2026-11-07源码差异清单D26—D33](<audit/mall-swarm-差异清单-2026-11-07.md>)。本文件后面的分阶段描述保留学习快照，不代表每项都已接入或真实验收。当前按SKU叠加折扣/满减、精确领取记录选券、固定积分规则与6元/99元运费策略属于重建规则；原项目按SPU分组并按促销类型择一，积分读数据库配置，检查到的订单运费分支设置0。报价链存在不等于已经创建订单、锁库存、扣积分或核销券。

## 已实现：普通价商品小计

- 内部输入为服务端读取的SKU编号、当前单价与已规范化数量；不直接绑定客户端提交的单价。
- 已写入CheckoutService与CheckoutSkuMapper/XML读取适配、一次性非Web入口和Bean组装；学习者已确认真实数据库小计预览及重复SKU合并成功。会员身份、购物车与HTTP端点尚未接入，离线检查和真实运行记录分别保留。
- 每次计算1至100个不同SKU，每个数量1至999；重复SKU在上游合并后再调用，内核遇到重复会拒绝。
- 人民币精确到分，BigDecimal运算；不能精确到分的单价拒绝，不在普通价分支悄悄四舍五入。
- 每个金额非负且不超过DECIMAL(18,2)上限9999999999999999.99元，单价、行金额、商品总额均检查。
- 行金额=当前单价×数量；goodsAmount=所有行金额之和。
- goodsAmount只是商品原价小计，尚不是含优惠、积分及运费的最终应付。
- 零价商品允许计算为0.00，不据此宣称支持完整零元订单支付流程。
- 输出行列表防御性复制，保持本次计算快照不受调用方集合后续变更影响。

## 后续依次实现

1. 接会员身份及地址归属；普通价真实读取链已按学习者反馈验证。
2. 件数/满减及固定顺序叠加已编码；V005/V006真实迁移与叠加输出、多档及活动时间边界仍待完成，旧件数活动筛选已由学习者反馈成功。
3. 券适用范围、门槛、有效期；按行金额分摊到分的独立内核已编码，尚未接入真实用券/CLI。
4. 积分兑换比例、最低量、步进、叠加和抵扣上限。
5. 运费及最终应付汇总、报价与下单重算边界。

未实现部分不以默认0替代；会员接口接入前先完成会员认证，不复用管理员身份作为memberId。

## 已实现：结算选择规范化

- SkuSelection只携带skuId与quantity，不含单价。
- CheckoutItemNormalizer.normalize接收1至100条原始选择，校验每条SKU和数量，再合并重复SKU。
- 每条数量1至999，同SKU合并后也不能超过999；先校验原始正数量，禁止用正负数量相抵绕过。
- 合并结果保持SKU首次出现顺序，返回不可修改的独立列表；不会修改购物车数据库或预占库存。
- 每次调用的合并Map只在方法内使用，不跨请求共享；这不代表调用方可在计算时并发修改传入集合。

## 已编码：当前SKU读取与商品小计预览

- CheckoutService.previewGoods合并数量后一次批量查询SKU；按SKU编号关联返回行，不依赖数据库结果顺序。
- 查询使用SKU的price，不使用SPU的min_price，也不读取客户端单价。
- 只返回SKU启用、SPU已上架且未逻辑删除的记录；任一选择不存在或不可售则整次预览拒绝，不静默丢弃。
- availableStock=stock-lock_stock，比较合并后的数量；该检查只是当前可用性，不预占库存、不保证稍后下单成功。
- Mapper参数使用绑定占位符；空SKU集合对应AND 1=0，避免误查全部。
- 当前previewGoods只是商品小计编排，不包含会员认证、地址、优惠、运费或完整确认订单。

## 已编码：单SKU件数门槛折扣

- TierPromotionRule由服务器定义，minQuantity为1至999，discountRate在(0,1]且能精确表示为4位小数；0.9代表九折，不是减九成。
- 当前只针对一个合并SKU行，达到门槛后整行享受一次折扣；不是每满N件才折其中N件，也不叠乘。
- 先使用PricingService根据可信SKU单价算原行金额，再乘discountRate，最后在行金额层面HALF_UP保留两位。
- promotionAmount=originalAmount-payableAmount，保证原金额=优惠金额+促销后行金额。
- 原SKU单价保留，不改数据库价格；不生成一个已舍入的优惠后单价再乘数量，避免尾差。
- PromotionResult尚不包含优惠券、积分、运费；活动读取与CheckoutService/命令行接入已编码，开启前需先由学习者完成V004迁移及活动配置，不能把测试规则当作已生效的商品活动。

## 已编码：按SKU筛选有效活动

- V004创建空的sms_sku_tier_promotion表，每个SKU唯一一条规则；默认不参加任何活动。
- enabled=1、starts_at<=数据库当前时间、ends_at>数据库当前时间且SKU在本次选择中，才返回规则；时间窗口为左闭右开。
- 无有效活动走普通价；有活动只按该SKU合并数量判断门槛，不把其他SKU数量计入，不隐式叠加多条规则。
- 促销查询失败则预览失败，不能当作“没有活动”静默按原价返回。
- 默认命令行仍走普通价；增加--checkout.promotions=true后调用previewPromotions并输出原金额、优惠额、促销后金额。
- 此开关只是本地预览模式，不接受客户端折扣率，也不替代活动归属和有效期检查。
- 活动规则不覆盖已有商品price，不预占库存；V004和示例活动SQL尚未由助手在真实数据库执行。

## 已编码：单次满减计算分支

- FullReductionRule定义金额门槛thresholdAmount和固定减免reductionAmount，均为金额范围内且能精确到分的正数，减免不超过门槛。
- calculateFullReduction先按可信SKU单价和合并数量计算原行金额，再用compareTo判断是否达到门槛；达标只减一次，不按门槛倍数重复减。
- 满100减10：99.99不减，100.00减10，200.00也只减10；与九折不同，不默认叠加。
- 规则保证原金额达到门槛时不会被减成负数；减免等于门槛允许结果0.00，但完整零元下单/支付流程未实现。
- 7.1.7阶段仅实现计算分支；7.1.8已通过活动类型接入Mapper和CLI，真实数据库须由学习者先应用V005。

## 阶段记录：服务器活动类型分派（V005，后续叠加见V006）

- V005将sms_sku_tier_promotion更名为sms_sku_promotion，保留已有活动和SKU唯一约束；已有行默认TIER_DISCOUNT，旧V004保持不变。
- TIER_DISCOUNT只填写min_quantity/discount_rate；FULL_REDUCTION只填写threshold_amount/reduction_amount。另一类型的字段必须为NULL，数据库CHECK和Java分支都校验字段组合。
- XML使用PromotionType枚举映射promotion_type，minQuantity改为可空Integer；没有类型或规则非法时预览失败。
- 先按SKU/启用/有效时间筛选，再按类型选择calculateTier或calculateFullReduction；一个SKU只执行一个分支，无有效活动才走普通价。
- 满减仍针对单个合并SKU行，不累计其他SKU金额，不是跨商品满减；满200仍只减一次10，不与九折叠加。
- 46项离线检查与全模块编译通过；V005、满减活动数据、真实混合预览尚待学习者操作确认。示例SQL不会覆盖已有活动。

## 当前实现：先折扣，再按折后金额判断单次满减（V006）

- V006保留活动行，把唯一键从sku_id改为(sku_id,promotion_type)：同SKU可有两种活动，每种最多一条。V004/V005不改写。
- 本节固定允许同SKU两种有效活动叠加，没有可配置的互斥组或优先级；配置两种有效活动就按固定顺序计算，不按数据库返回顺序计算。
- CheckoutService按SKU和类型归类并拒绝同类型重复记录，再构造TierPromotionRule与FullReductionRule，调用calculateStacked。
- calculateStacked先算可信原行金额；件数达标乘折扣率并HALF_UP保留两位，随后以该金额判断满减门槛，达标固定减一次。
- 原200、九折、满200减20：180不达满减门槛，结果180；若门槛180则结果160。
- 件数不足时仍可独立满足满减；缺某种活动只执行另一种，无有效活动时保持原价。
- PromotionStep记录已配置有效活动的每一步：type、qualified、beforeAmount、discountAmount、afterAmount；未达门槛也记录，优惠额0。
- 原金额=所有步骤优惠之和+最终促销后金额；steps防御性复制，不修改SKU单价、不拼造优惠后单价。
- 活动时间/SKU范围过滤仍在Mapper；不跨SKU凑单、不叠加同类型多条活动、不循环满减。
- 步骤尚未保存活动ID、版本或订单快照；后续落订单时需要补充，当前只做实时预览。
- 54项离线检查通过；真实V005/V006、叠加活动数据和CLI输出待学习者确认，零元支付流程尚未实现。

## 当前新增：行优惠分摊内核（7.2.1）

- DiscountBase只表示服务器已经筛选出的可参与行及其当前可抵扣额，通常来自前面促销后的payableAmount；不让客户端指定权重或优惠额。
- DiscountAllocator.allocate先把人民币精确转为整数分，再按每行金额权重分配。基础份额向下取整，尾差按余数从大到小补1分；余数相同按SKU编号升序决定，输出仍保持输入顺序。
- 1至100行、SKU正数且唯一、金额非负精确到分、行及总额不超过DECIMAL(18,2)；优惠不能超过参与行总额。
- 使用BigInteger乘除，避免“优惠分×行金额分”中间乘积溢出long；先限制业务金额范围，不把BigInteger当成无限制金额。
- 零金额行权重0；总金额为0只允许优惠0，显式避免除0；允许分摊后为0但不代表支持零元支付。
- sum(行优惠)=本次分摊优惠，每行basisAmount=discountAmount+payableAmount，行优惠不超本行金额。
- DiscountShare为行级结果，没有生成每件均摊价，不能按每件四舍五入再乘数量重建账务金额。
- 本节只提供可复用计算类和单元测试；未注册Bean、未接CheckoutService/CLI、未实现优惠券查询授权、门槛/有效期或会员权益。
- portal 62项离线检查通过，含新增8项分摊测试；不改数据库迁移，不执行真实业务操作。

## 当前新增：券适用范围筛选（7.2.2）

- CouponScope明确ALL或SKU；ALL的SKU集合必须为空，SKU类型必须指定非空正编号集合。空SKU集合不能自动解释为全商品。
- CouponScopeService.selectEligible从促销后行按范围筛选DiscountBase，使用payableAmount而非原单价或原行金额，输出保持输入顺序。
- 无匹配SKU返回空候选集合，后续业务层必须拒绝当前券或明确返回不可用；不能把空集合解释成全商品，也不能向要求至少一行的分摊器继续传空集合。
- 指定券只参与的行才可用于后续门槛判断和分摊；不匹配行保留原促销后金额，整单汇总时要合并，不能丢掉。
- 当前只实现内部范围模型和筛选内核，不从客户端接受券范围、不接入CLI/HTTP/数据库、不验证会员归属/券状态/有效期/门槛，不代表真实券已可使用。
- 新增4项测试，portal共66项离线检查通过。

## 当前新增：固定金额券门槛与分摊编排（7.2.3）

- CouponAmountRule定义minimumAmount和discountAmount：门槛非负、优惠正数，均精确到分且不超金额上限；支持零门槛。
- CouponPricingService.preview先筛范围，再检查参与行金额，合计促销后参与金额，compareTo判门槛，最后按固定优惠额分摊一次。
- 无匹配商品明确拒绝；参与金额刚好门槛可用、差0.01不可用；不适用商品不能帮忙凑门槛，原价不能替代促销后金额。
- 校验阶段调用allocator.allocate(bases,0)复用金额精度和总额检查，不扣优惠；通过门槛后再以实际优惠额计算，结果只使用最后一次分摊，不重复扣减。
- 优惠大于参与总额时拒绝，不自动截断；优惠等于总额允许计价为零，但零元支付仍未实现。
- CouponPricingResult只返回参与行和券金额，不包含未参与商品、运费或最终整单总额；后续编排须保留未参与行。
- 本节仍是内部计价：未接真实券记录、会员/归属、状态/有效期、Bean/main/HTTP；门槛通过不代表有权用券。
- 新增6项测试，portal共72项离线检查通过。

## 当前新增：启用与有效期检查（7.2.4）

- CouponValidity保存服务器规则的enabled、startsAt、expiresAt，起止非空且开始早于结束；只表示模板启用及有效期，不表示会员归属/未使用/未占用。
- CouponPricingService构造器新增Clock，preview强制接收CouponValidity；每次先requireUsable(clock.instant())，再筛范围、校验门槛和分摊。
- 时间范围为[startsAt,expiresAt)：开始时刻允许，结束时刻拒绝；停用始终拒绝，不能由客户端提交now来绕过。
- Instant表示绝对时间点，Z表示UTC；示例02:00Z对应北京时间10:00。未来数据库时间类型和时区映射需明确，当前未改数据库。
- Clock.fixed用于离线测试，生产组装时应提供真实时钟；当前未注册Bean、接main/HTTP或读取真实券记录。
- 新增3项测试，含入口优先拒绝过期及边界检查；原金额测试补上有效时间窗口，portal共75项离线检查通过。

## 当前新增：个人领取记录归属与可用状态（7.2.7）

- MemberCoupon保存领取记录id、归属memberId、模板couponId和AVAILABLE/HELD/USED枚举；它是服务器内部读取快照，不是客户端请求DTO。
- CouponPricingService.preview新增必填领取记录及可信currentMemberId，先校验归属和AVAILABLE状态，再检查启用/时间、范围、门槛和分摊。
- 这里只比较内部传入身份与记录，没有实现登录认证或数据库状态迁移；currentMemberId未来必须来自会员认证上下文，不开放客户端任意填写。
- 范围/金额/有效期仍为内部独立参数，未来必须由领取记录关联的couponId统一读取，当前内核不能证明这些参数属于该模板。
- 检查不占券、不写库，AVAILABLE快照检查不能替代下单条件UPDATE；HELD/USED为新模型语义，尚未对应数据库状态码，不照搬原项目0/1。
- 测试中的会员8、领取记录501仅为内存样例，不是固定生产会员身份。新增4项测试，portal共79项离线检查通过。

## 当前新增：领取记录与模板关联（7.2.8）

- CouponDefinition统一保存模板id、scope、amountRule和validity，缺失规则拒绝构造。
- preview最新签名为(lines,memberCoupon,currentMemberId,definition)；归属/状态通过后要求memberCoupon.couponId()==definition.id()，再使用definition中的规则计价。
- 旧的范围/金额/有效期分散参数入口已移除。这里检查内部模板编号一致性，不能证明规则来自真实数据库，未来必须通过可信数据层统一读取，不接收客户端自填模板规则。
- 当前无新Bean/main/HTTP/迁移，不使用真实券；领取记录、模板和会员认证读取仍待实现。
- 新增3项测试，portal共82项离线检查通过。

## 当前新增：券后整笔商品汇总（7.2.9）

- preview保留为参与行计价入口；新增previewCheckout先调用preview，再合并所有原商品行，返回CouponCheckoutResult。
- 参与行按SKU关联已有分摊额，未参与行优惠0并保留促销后金额；保持输入顺序，不再次分摊或扣减。
- 所有行金额用零优惠分摊检查精度及总额范围，包括未参与券的行；sum(行券额)=本券优惠，券前商品总额=券额+券后商品总额。
- promotionPayableAmount是商品活动之后、用券之前的金额，不是商品原价；payableAmount是用券后的商品金额，尚不含积分/运费或完整支付账单。
- 内部同类调用不依赖事务代理，当前均为纯计价，未接Bean/main/HTTP、真实认证或数据库。
- 新增3项测试，portal共85项离线检查通过。

## 已确认并编码：积分抵扣（7.2.10）

- 学习者确认100积分抵1元、最低100、步进100，可叠加优惠券，最多抵扣券后商品金额20%，不抵运费。请求0表示不用积分。
- IntegrationPricingService.preview接收券后全部商品结果、服务器可用余额与请求积分；先检查最低量/步进/余额，再按确认比例换算，比较精确20%上限，最后复用DiscountAllocator按券后行金额分摊。
- 超过余额或上限明确拒绝，不截断请求、不多扣积分；53.73元的20%为10.746，1000积分抵10元可用，1100积分抵11元拒绝。4.99元的20%为0.998元，不能把上限舍入为1元放行100积分。
- 当前政策为服务器代码中的显式常量，不是客户端参数；未来可改为经过校验的配置。setScale(2)换算无额外舍入，因为已检查100积分步进且兑换比例100:1。
- 校验全部券后行金额和声明合计一致，积分分摊后金额守恒；不修改原券后对象，结果不包含运费/支付。
- 仍为内部计价，未注册Bean或接入main/HTTP，真实余额认证读取和数据库占用/扣减/返还未实现。
- 新增6项测试，portal共91项离线检查通过。

## 暂定并编码：运费及最终金额（7.2.11）

- 学习者在选择问题后回复继续，尚未明确选项；为继续学习暂按建议A实现：统一6元，券后商品满99元包邮，积分不影响门槛，不区分地区。此规则不是已明确确认的生产政策，可后续调整。
- FreightPricingService.calculate同时接收券后与积分后结果；检查两个金额阶段一致，按券后商品金额判断包邮，最终金额为积分后商品金额加运费。
- 券/积分不抵运费，运费不计入积分20%上限；券后100抵20积分仍包邮，最终80；券后90抵10积分则最终86。
- 金额仍检查精确到分、非负及DECIMAL(18,2)上限；金额合计一致并不能证明输入来自同一真实订单，未来可信编排须传同一条计算链的结果。
- 按暂定规则，零元商品总额不满99仍收6元运费；此行为已明确测试，不代表完整零元或实物配送流程已支持。
- CheckoutAmountResult保留积分后商品明细及运费/最终金额，不创建订单、不支付、不校验地址可配送性。
- 新增5项测试，portal共96项离线检查通过；尚未接Bean/main/HTTP/地址/数据库。

## 当前新增：选择一张券的统一报价编排（7.2.12）

- CouponCheckoutFacade.quoteWithCoupon依次调用商品促销、券后整笔汇总、积分、暂定运费，CouponCheckoutQuote保存每个阶段结果。
- CheckoutPricingConfig注册Clock.systemUTC、分摊器、券范围/计价、积分、运费和Facade Bean；原main仍未调用该报价入口，原CLI行为不变。
- 第一版入口要求一张有效选中券，未实现不选券分支，不用null券规则或虚构零元券冒充。
- selections与requestedPoints代表用户选择；会员身份、领取记录、模板、可用积分必须由未来可信读取层提供，内部Facade不做登录认证，不可直接把这些内部参数绑定客户端请求。
- 现有商品Mapper在真实调用时会读取SKU及活动，券/积分仍无真实存储适配；Facade不是@Transactional下单，也不占权益或生成订单。
- 新增2项编排测试，扩展原Bean组装检查，portal共98项离线检查通过；编排测试使用内存Mapper，未运行真实完整报价。

## 当前新增：有券/无券两个明确报价分支（7.2.13）

- CouponCheckoutFacade更名CheckoutQuoteFacade，CouponCheckoutQuote更名CheckoutQuote，测试相应更名CheckoutQuoteFacadeTest，配置Bean名改为checkoutQuoteFacade。
- quoteWithCoupon保留完整券校验；新增quoteWithoutCoupon，不接受个人券或模板，不调用券服务，不创建虚构零元券。
- 无券时构造零券额的金额阶段快照，商品促销后金额完整保留，再由finishQuote复用积分与暂定运费；CheckoutQuote.couponSelected区分是否选券。
- 两个入口先检查currentMemberId正数；这只是内部参数校验，不是会员登录认证。真实身份与余额仍必须由未来服务器可信读取。
- 有券失败不会自动切无券；请求积分0与不选券互相独立。不选券仍可使用积分。
- 新增3项测试、保留原2项编排测试及Bean组装检查，portal共101项离线检查通过；main/HTTP及真实数据接入仍未完成。

## 真实读取第一步：会员账号存储与只读Mapper（7.2.15）

- V007新增ums_member_account结构，未创建样例账号、不执行真实迁移；会员与管理员表分开。
- MemberAccountMapper.selectCredentialsByUsername读取内部密码哈希用于后续凭据核验；selectAccountById读取不含密码的账号/积分快照，SQL参数均绑定。
- integration_points是当前账户积分字段，尚无积分占用模型，不能宣称已计算并发可用余额；auth_version用于后续会话失效策略，与积分字段分开，尚未写更新规则。
- 当前没有密码匹配、会员Token、注册接口、账号创建、状态更新或积分变更；不能认为已有会员登录。
- 新增2项XML合约检查，portal共103项离线检查通过；真实V007及读取结果待学习者执行确认。

## 会员内部凭据核验（7.2.16）

- portal加入spring-security-crypto；MemberPasswordConfig以@Bean提供BCryptPasswordEncoder(10)，自有MemberCredentialService使用@Service与单构造器注入，编码器用Qualifier明确Bean名。
- verify先检查输入，trim用户名但不trim密码；按用户名读凭据，以matches核验哈希，检查启用状态，返回不含密码/Token的MemberIdentity，loginType固定member。
- 用户不存在也执行一次虚拟哈希匹配；不存在/密码错误/停用使用同一拒绝异常。不是恒定时延保证，也未实现限流或登录风控。
- 不重新encode输入密码再与库中字符串相等比较；真实创建账号和哈希写入仍未实现，本节不创建账号、不输出真实密码或哈希。
- 尚无会员HTTP入口、内部RPC防护、Sa-Token会员会话或账号初始化；密码通过只表示凭据核验，不等于签发Token。
- 新增6项测试，portal共109项离线检查通过，V007真实迁移和登录运行仍待确认。

## 会员账号状态与身份版本重查（7.2.17）

- MemberAccountService.requireActiveAccount接收可信内部MemberIdentity，先检查member类型/id/版本，再按id读取MemberAccount；要求账号仍启用且authVersion一致。
- 读取当前integrationPoints，不使用旧身份缓存里的余额，不重新查密码；该字段仍不是含占用扣除的并发可用余额。
- 内部身份必须来自未来真实认证，不能直接把请求体反序列化成MemberIdentity后信任；此服务不解析Token、不建立登录会话。
- 版本不一致拒绝本次调用，不自动修改版本或注销Redis会话；所有受保护入口未来需调用对应校验，当前未接HTTP/报价。
- 新增4项测试，portal共113项离线检查通过，V007真实迁移和账号运行仍待确认。

## 内部修改密码及版本推进（7.2.18）

- MemberPasswordService.changePassword先检查新密码、重查可信会员账号、核验旧密码和版本，再BCrypt生成新哈希。
- MemberAccountMapper.changePasswordAndAdvanceVersion以id/status=1/expectedVersion为条件，一条UPDATE同时写密码哈希和auth_version+1，检查影响行数必须1，冲突拒绝。
- 新密码不trim；不创建账号、不返回或记录密码哈希，不签发新Token。返回新版本不表示自动更新旧身份，旧身份重查将被拒绝。
- 当前仅一条业务写SQL，未假装已具备多表事务/Redis注销；后续增写审计或其他表需重新设计事务与失败处理。
- 新增4项服务测试和1项SQL合约检查，旧只读测试增加禁止意外写入的Mapper桩，portal共118项离线检查通过；没有修改任何真实账号或执行真实SQL。

## 内部会员账号创建（7.2.19）

- MemberRegistrationService.register规范化用户名、校验密码、BCrypt生成哈希，再调用insertAccount；不接受客户端积分/状态/版本参数。
- INSERT仅写username/password_hash，其余由V007默认启用、积分0、版本0；重复用户名由唯一键拒绝，不使用覆盖式插入。
- @Transactional包围插入及读取身份；必须通过Spring代理及事务管理器生效，读取失败抛RuntimeException应回滚。当前内存测试不能证明真实事务回滚。
- 返回MemberIdentity，不返回密码/哈希、不签发Token；没有注册Controller、默认账号、启动初始化器或真实SQL执行。
- 新增4项服务测试和1项INSERT合约检查，portal共123项离线检查通过。V007真实迁移与账号初始化仍待确认。

## 会员会话准备：独立登录类型与Bean选择（7.2.20）

- mall-auth新增MemberSessionConfig，提供memberStpLogic Bean，内部StpLogic登录类型member；现有adminStpLogic保留admin。
- auth中adminStpLogic加Primary维持默认选择，AuthSessionService构造器再用Qualifier明确admin Bean。没有改管理员接口路径或portal会员核验逻辑。
- 只注册两类会话逻辑，没有调用member.login，没有会员HTTP入口、Feign核验客户端或会员Token签发/解析；不把Bean存在当作登录链完成。
- auth新增1项离线组装测试，portal123项回归通过。测试用内存DAO且不执行Boot ApplicationRunner，不连接Redis、不真实登录；生产Redis启动检查保持不变。

## auth侧会员核验契约与返回值检查（7.2.21）

- 新增MemberAccountClient，目标mall-portal、POST /internal/member/accounts/verify；portal接收端尚未实现，不能真实调用成功。
- 原AdminClientConfig更名InternalAccountClientConfig，管理员和会员客户端共用内部凭据头、TraceId和NEVER_RETRY，不改变管理员目标地址或接口。
- MemberAccountVerifier校验输入后调用客户端，401拒绝登录，空响应/非200/缺失或错误member身份视为服务不可用；不记录请求体、凭据头或原始Feign异常。
- MemberPrincipal只含id/username/loginType/authVersion，不含密码、哈希或积分；MemberLoginCommand不生成字段打印toString。
- 不签发Token、不新增会员Controller；真实内部接口鉴权、portal Web/发现及超时配置、认证会话业务尚待完成。
- 新增4项auth离线测试，auth共5项、portal123项回归通过，无网络/Redis/数据库调用。

## portal会员内部核验接收端（7.2.22）

- 新增独立MemberApiApplication与member-api配置，Servlet模式默认127.0.0.1:18003；原MallPortalApplication仍为非Web商品CLI。
- MemberApiConfiguration只扫描会员包与会员Mapper，注册全路径内部凭据过滤器；MALL_INTERNAL_CREDENTIAL不合规则拒绝启动，不记录或输出真实值。
- POST /internal/member/accounts/verify检查内部头后调用MemberCredentialService，成功返回MemberIdentity及traceId，字段匹配auth MemberPrincipal契约。
- 内部凭据失败403，与会员账号核验401分开；错误JSON400、服务器失败通用500。TraceId复用合法请求值或生成，不将原异常/密码输出响应。
- 尚无注册/改密/会员Token接口；接口依旧只读核验，数据库与V007/账号存在性仍需实际确认。没有Nacos发现或网关转发配置，本阶段可由auth明确指向本机18003。
- 新增3项过滤器与3项MockMvc测试，portal129项通过，auth5项原回归通过；没有真实端口/数据库/Feign端到端运行。

## auth会员登录与退出编排（7.2.23）

- MemberAuthController新增POST /auth/member/login与/logout；登录正文只有用户名/密码，身份由MemberAccountVerifier远程核验，不接受客户端自填principal。
- MemberSessionService先verify再调用MemberSessionGateway；生产SaTokenMemberSessionGateway明确注入memberStpLogic，login后保存username/authVersion标量快照并返回Token信息。
- MemberLoginTokenView含tokenName/tokenHead/token/expiresIn及MemberPrincipal；不是JWT改造，不返回密码或密码哈希。
- logout使用member逻辑checkLogin后logout；管理员Controller/会话逻辑保持不变。尚无会员/me、业务Token解析与数据库版本重查接线，网关会员路由/白名单也未更新。
- 新增4项编排桩测试，auth9项/portal129项通过；真实Sa-Token Redis创建、退出与跨登录类型拒绝未端到端验收，未实际登录。

## 会员Token会话快照读取（7.2.26）

- MemberSessionGateway/Service新增currentSnapshot，生产适配器checkLogin后取得当前会员ID并读取当前TokenSession(false)，缺失快照拒绝，不自动创建新会话。
- username必须为非空字符串，authVersion必须为非负Long/Integer，拒绝字符串或小数版本；loginType由会员逻辑固定为member。
- 该方法只还原登录时快照，不查数据库状态/版本，不替代MemberAccountService.requireActiveAccount，不对客户端自填身份建立信任。
- 尚未新增会员/me、Token到portal的状态重查RPC或报价Controller，当前无新HTTP入口。
- 新增4项离线检查，auth共13项/portal129项通过；未使用真实Token/Redis，读取适配器运行仍待端到端验收。

## 会员/me与数据库身份重查接线（7.2.27）

- GET /auth/member/me调用MemberSessionService.current，先从member Token会话取得快照，再通过MemberAccountStateVerifier及独立Feign客户端重查状态。
- portal新增受内部过滤器保护的POST /internal/member/accounts/current，调用MemberAccountService.requireActiveAccount后只返回当前身份，不返回余额/哈希。
- portal版本变化/停用拒绝401；auth映射未登录，不用旧快照降级；远程不可用/异常或错ID/版本响应拒绝为服务不可用。
- MemberAccountStateClient使用独立contextId与原同服务核验客户端共存，复用内部头/TraceId/禁止自动重试。公开/me不接受客户端memberId或身份正文。
- currentSnapshot内部方法仍只读快照，current才包含重查；未把该校验自动推广到所有业务接口，也未删除失效Redis会话。
- 新增auth3项返回检查与2项编排测试、portal2项MockMvc测试，auth18项/portal131项离线通过；真实Token/Redis/HTTP联调仍未执行。

## 会员内部无券报价接线（7.2.28）

- 新增POST /internal/member/checkout/quote-without-coupon，仅内部凭据调用；内部DTO包括可信identity、items、requestedPoints，不接收客户端价格/积分余额/总金额。
- MemberCheckoutService先校验requestedPoints存在且非负，再requireActiveAccount检查状态/版本，使用数据库MemberAccount.integrationPoints作为当前报价余额，调用CheckoutQuoteFacade.quoteWithoutCoupon。
- 内部API配置Import CheckoutPricingConfig并补扫商品/活动Mapper；不改变CLI主函数仍只调用原预览的行为。
- 报价沿用商品→活动→无券金额→积分→运费规则。仅预览，不扣积分、不占库存、不建单；当前余额尚未减冻结积分，也不保证多次SQL读取的同一时刻快照。
- 过滤器拒绝403；旧身份401；购买条件/格式400；服务错误500，失败data=null。独立Advice不改变账号接口处理。
- 新增9项内存Mapper/真实定价链与MockMvc检查，portal140项通过；auth未修改，上一节18项。新内部接口尚无auth公开报价客户端、网关入口或真实数据库HTTP联调；不能让前端提交此identity作为可信会员身份。

## auth公开无券报价接线（7.2.29）

- 新增POST /auth/member/checkout/quote-without-coupon；公开MemberCheckoutCommand仅items与requestedPoints，嵌套Bean Validation检查1..100行、SKU正数、数量1..999、积分非负且必填。
- auth MemberCheckoutService从MemberSessionGateway.currentSnapshot取得member身份，创建独立MemberInternalCheckoutCommand；客户端多余的身份/余额/价格字段不会成为服务端报价输入。
- MemberCheckoutClient使用独立contextId=memberCheckoutClient，沿用portal-url和内部凭据/TraceId/禁止自动重试配置，调用上一节portal内部报价接口。无需先调用/me重复查询，portal报价业务自身重查账号状态/版本和积分余额。
- auth MemberCheckoutQuoteView为远程返回契约，BigDecimal保存所有金额，保留活动/券/积分/运费明细；auth不计算优惠，不直接依赖portal实现模块。
- 远程HTTP或业务401映射未登录；400映射报价条件拒绝；其他远程失败/不完整或错误分支响应映射503。复用AuthUnavailableException，当前503文案仍为登录服务暂不可用。
- 新增10项离线检查，auth28项通过，portal本节未改，上一节140项。未进行真实Token/Redis/MySQL/Feign联调，尚未改网关会员路径放行/转发；不是所有入口运行已验收。报价仍不锁库存、不扣积分/建单。

## 网关会员入口（7.2.30）

- application.properties新增member-session与member-checkout两条路由，分别仅匹配会员login/me/logout和无券报价路径；均转发lb://mall-auth并StripPrefix=1。
- 网关外部前缀/mall-auth剥去后，公开报价变为/auth/member/checkout/quote-without-coupon；Authorization、POST正文和查询串保留。
- 既有default-filter继续移除外部X-Internal-Credential，auth Feign再用服务器配置添加真实内部凭据；网关不开放portal内部接口，也未开放注册/有券报价/任意auth路径。
- 路由匹配不等于免登录；网关不读取Redis鉴权，登录核验账号密码，me/退出/报价由auth的memberStpLogic检查Token，报价另在portal检查账号版本/余额。
- 新增2项实际配置/过滤器离线检查，网关23项通过；auth28、portal140为前节结果。本节无真实Nacos/网络/Token/数据库操作，未完成实际链路验收。默认discovery关闭，真实lb路由需原Discovery profile/Nacos及mall-auth可用实例；auth到portal需单独配置URL或有效服务发现。

## 会员优惠券可信读取层（7.2.31）

- V008新增sms_coupon_template、sms_member_coupon、sms_coupon_sku三表，分别存规则、归属/状态、指定SKU。文件已编写但未执行迁移，也无种子数据/发券写入。
- MemberCouponMapper.selectOwnedCoupon使用领券记录ID和当前可信会员ID双条件，读取后再检查AVAILABLE；不凭模板ID代表领券。
- MemberCouponReadService.loadOwnedAvailable返回LoadedCoupon(MemberCoupon,CouponDefinition)。模板与SKU范围来自数据库，校验类型/金额/时间区间等结构；无券/他人券/HELD/USED拒绝，错误模板/空SKU范围等视为服务器错误，不扩大为ALL。
- DATETIME(6)列名starts_at_utc/expires_at_utc明确约定存UTC；CouponTemplateRow用LocalDateTime，服务显式toInstant(ZoneOffset.UTC)，不依赖JVM默认时区。写入方未来也必须遵守UTC约定，数据库不会仅凭列名自动转换。
- 读取不保证最终可用：停用/当前时间/门槛/范围等仍须原CouponPricingService在报价中检查。不占用、不消耗券；多SQL未加一致性事务，不保证并发修改下的同一时刻快照。
- 新增8项内存读取与XML契约检查，portal148项通过。尚未接有券报价Service/HTTP/auth/网关，原无券报价不变；此读取方法要求调用者提供已认证的当前会员ID，不是独立认证接口。

## portal内部有券报价接线（7.2.32）

- 新增MemberCouponCheckoutCommand和POST /internal/member/checkout/quote-with-coupon，只新增memberCouponId选择领券记录，不接券金额/范围/归属字段。
- portal MemberCheckoutService构造器新增MemberCouponReadService依赖；quoteWithCoupon先查当前账号，再loadOwnedAvailable(memberCouponId, account.id())，用读取结果和数据库积分余额调用原CheckoutQuoteFacade.quoteWithCoupon。
- 原定价链继续校验启用/当前有效期/适用范围/门槛，再算券分摊、积分、运费；无效券不自动变无券，失败不返回半成品报价。
- 原内部过滤器及Controller Advice覆盖新方法，无需新增扫描/配置，原无券方法仍不读券数据。
- 新增8项业务链与MockMvc检查，portal156项通过，auth28/gateway23为此前结果。V008未执行，真实账号/券/数据库HTTP未验证；auth公开有券DTO/Feign和网关路径尚未开放。此处依然仅预览，不占券、不扣积分、不锁库存/建单。

## auth公开有券报价接线（7.2.33）

- 新增POST /auth/member/checkout/quote-with-coupon及公开MemberCouponCheckoutCommand（items/requestedPoints/memberCouponId），不接受可信身份/余额/规则输入；@Valid校验领券ID必填且正数和原商品/积分约束。
- 新增MemberInternalCouponCheckoutCommand由auth会话身份组装，MemberCouponCheckoutClient调用上一节portal内部有券接口，沿用内部凭据/TraceId/不重试配置。
- auth MemberCheckoutService新增有券入口，两入口委托私有quote复用会话/参数检查及错误映射；仅无券入口内部传null，有券入口缺领券ID直接拒绝，不默默变无券。
- 返回MemberCheckoutQuoteView复用原金额契约，有券要求couponSelected=true，无券要求false；auth不重新查券或计算优惠，portal仍查账号/归属/模板/范围和积分余额。
- 新增7项离线检查，auth35项通过，portal156/gateway23为此前结果。网关有券路径仍未配置，V008及真实链路未验收；代码已接auth公开入口，不代表浏览器访问网关已能使用优惠券。

## 网关有券报价入口（7.2.34，2026-11-02）

- member-checkout原路由增加明确Path=/mall-auth/auth/member/checkout/quote-with-coupon，与无券路径共用lb://mall-auth和StripPrefix=1，总路由数仍4条；未开放checkout/**通配符。
- 扩展路由测试允许新公开路径、排除有券内部路径/多余后缀；新增有券POST过滤器测试，检查memberCouponId、正文、Token和查询串保留、外来X-Internal-Credential删除。gateway24项通过，auth35/portal156为此前结果。
- 外部18000/mall-auth/auth/member/checkout/quote-with-coupon→auth /auth/member/checkout/quote-with-coupon→portal /internal/member/checkout/quote-with-coupon；会员ID从会话获取，规则和余额从portal数据库读取代码获取。
- Nacos发现/实际HTTP、Redis、数据库迁移及真实券数据仍未联调；代码接齐不等于实际报价已验收，仍仅预览、不占券/扣积分/锁库存/建单。

## portal我的优惠券分页（7.2.35，2026-11-02）

- 新增POST /internal/member/coupons/list，MemberCouponListCommand携带可信identity及可选pageNum/pageSize；先重查账号状态/版本，再查询账号ID对应的领券记录。
- MemberCouponQueryMapper分别countOwned与selectOwnedPage，两条SQL均限定当前member_id；分页明细JOIN模板，返回领券ID、模板ID、名称、状态、范围类型、门槛/优惠、启用值及UTC有效期，不返回余额/密码或自行生成券。
- 页码默认1、每页默认20，pageNum>=1，pageSize在1..100；offset=((long)pageNum-1)*pageSize，避免int乘法溢出；按mc.id DESC稳定排序。MemberCouponPage复制items，空券返回空列表。
- 查询展示全部状态，AVAILABLE仅代表领券状态，非保证适用当前商品；报价仍须重新查归属/状态/时效/范围/门槛，不直接信任列表返回数据。
- 新增9项离线检查，portal165项通过；auth35/gateway24为此前结果。本节仅内部查询，auth公开查询与网关尚未接；V008/真实数据/HTTP未验证。count与page两次读取未保证并发下同一快照。

## 我的券公开查询接线（7.2.36，2026-11-02）

- 记录规范：此后每次新增代码，都在对应小节提供新增/改动文件关系图和请求执行流程图，标明已有组件、请求/响应DTO及依赖用途，并保留完整代码与解释。
- 新增auth POST /auth/member/coupons/list，公开MemberCouponListQuery只有分页参数，缺省1/20，每页1..100；身份从MemberSessionGateway读取，不接收客户端memberId。
- MemberCouponQueryService构造MemberInternalCouponListCommand，MemberCouponQueryClient调用portal既有内部列表；MemberCouponPageView以BigDecimal/UTC LocalDateTime承载展示结果。校验响应分页/结构后复制列表，不计算当前商品适用性。
- 新增CouponQueryRejectedException及AuthExceptionHandler对应400分支；401复用未登录，其余远程错误/坏分页响应503，不返回伪造空列表兜底。
- 网关新增member-coupons明确路由，仅开放/mall-auth/auth/member/coupons/list；共5条路由，继续StripPrefix=1和清除外来内部凭据，不开放claim等路径。
- 新增auth8项/gateway1项离线检查，auth43项/gateway25项通过；portal未修改，上一节165项。V008/真实券数据、Nacos/Redis/HTTP链路仍未验收；查询与报价只读，不发券/占券/核销。

## 购物车已勾选SKU读取基础（7.2.37，2026-11-02）

- V009新增oms_cart_item，会员+SKU唯一，数量1..999、checked为0/1，保存version但尚未实现版本条件更新；无价格列，不预留库存。
- CartSelectionService.loadSelected先requireActiveAccount，再MemberCartMapper.selectChecked(account.id())，只取本会员勾选记录；检查归属/数量/版本/重复SKU，返回不可修改List<SkuSelection>。
- SQL ORDER BY id LIMIT 101，以多读1条识别超过现有100种SKU报价上限，超过则拒绝，不默默只报价前100条；无勾选商品拒绝，不构造0元报价。
- 新增7项离线检查，portal172项通过，auth43/gateway25为此前结果。V009未执行，暂无购物车写入/列表HTTP或购物车报价入口；已存在的手动items报价不变。
- portal数据源仍只读，尚未改变写入策略；SKU价格/可售状态/库存须后续交原CheckoutService重查，本读取不保证商品仍可买或后续下单一定成功。

## portal购物车报价接线（7.2.38，2026-11-02）

- 新增内部POST /internal/member/checkout/cart/quote-without-coupon及/cart/quote-with-coupon，请求没有items，由服务器读已勾选购物车。两种请求仍明确分开，有券必须memberCouponId，不自动降级。
- 新增CartCheckoutSnapshot(account,items)，CartSelectionService.loadSnapshot一次账号重查后读取/校验购物车；原loadSelected委托它返回items，保持原契约。
- portal MemberCheckoutService构造器新增CartSelectionService；新购物车方法用snapshot账号余额、SKU列表和（有券时）数据库券规则调用原Facade，不重复读账号。
- 快照只供内部编排，不对外返回账号余额，不代表同一数据库事务或库存/券预占；原手动items报价保留，不自动改成读购物车。
- 新增8项业务链/MockMvc检查，portal180项通过；auth43/gateway25为此前结果。auth及网关购物车报价入口尚未接，V009未执行，无购物车增改删，portal只读配置不变，真实HTTP/数据库未验收。

## 购物车报价公开入口（7.2.39，2026-11-02）

- 新增auth /auth/member/checkout/cart/quote-without-coupon及/quote-with-coupon，公开DTO仅积分意愿/有券领券ID，无items/身份/价格/余额。
- 新增两种内部DTO和MemberCartCheckoutClient，auth读member会话后补identity，portal复用CartCheckoutSnapshot读取勾选项与余额、原定价链重查商品与券规则。
- MemberCheckoutService构造器新增cartClient，currentMember共用会话检查，execute(Supplier,expectedCoupon)共用远程错误/成功分支检查；Supplier由request.get同步调用，不开线程/不自动重试。
- 网关member-checkout明确路径列表追加两种cart路径，不开放checkout/**；总路由仍5条，StripPrefix及外来内部凭据清除策略不变。
- 新增auth8项/gateway2项离线检查，auth51项/gateway27项通过，portal未改，前节180项。代码公开接线已齐，真实Nacos/Token/Redis/数据库/购物车记录/V009未验收；仍无加购/改量/勾选/删除写入接口，不占库存/券或扣积分。

## 购物车改数量的条件更新（7.2.40，2026-11-02）

- 新增CartQuantityService.change(identity,cartItemId,quantity,expectedVersion)，明确设置目标数量1..999，账号重查后执行单条条件UPDATE；不是数量累加。
- MemberCartWriteMapper/XML在UPDATE内同时限定行ID/会员归属、购物车version、账号status/auth_version，成功quantity修改且cart version+1；0行抛CartConflictException，不透露是否属于其他人，异常行数视服务器错误。
- CartQuantityChange返回行ID/接受的数量/新购物车版本，账号authVersion与购物车version是两套版本，不互相比大小。Long.MAX_VALUE提前拒绝并由SQL再保护。
- 单条业务写SQL，不新增@Transactional；连接/外层事务决定提交，本节未接运行写连接，默认portal read-only不变。异常类尚未接HTTP，不宣称已返回409。
- 新增7项离线检查，portal187项通过，auth51/gateway27为此前结果。未真实执行UPDATE/迁移或验证MySQL锁与并发，仍无写HTTP/加购/勾选/删除，也不检查或占用库存；报价继续重查库存。

## 独立购物车写API配置与内部HTTP（7.2.41，2026-11-02）

- 新增CartWriteApiApplication/Configuration及cart-write-api profile，启动设计为127.0.0.1:18004、mall-cart-write、独立进程连接池read-only=false；旧member-api/CLI保持原只读配置。配置文件已写，未启动或连接数据库。
- 写配置显式Import账号/数量Service、写Controller/Advice，通过MapperFactoryBean注册账号和写Mapper代理，复用内部凭据Filter；不扫描整个member Web包暴露查询/核验接口。
- 新增PATCH /internal/member/cart/items/{id}/quantity，内部CartQuantityCommand包含identity/quantity/version；缺字段400、旧身份401、无内部凭据403、条件冲突409、服务器500，成功返回CartQuantityChange及TraceId。
- 新增6项MockMvc/无连接Mapper代理检查，portal193项通过。未验证完整Boot容器/18004端口/真实JDBC权限和UPDATE，auth/网关公开修改入口尚未接，V009真实数据仍待准备。

## 原项目优先的学习约定（7.2.42，2026-11-02）

- 用户未要求合并启动入口，先前解释性合并建议暂停，不自动实施；此前中断步骤仅只读检查，源代码/端口/profile未改变。
- 后续先读projects/mall-swarm对应Controller、Service/Impl、Mapper/XML和配置，讲原调用链，再区分重建改进，新增代码继续给文件关系/执行图。
- 原MallPortalApplication使用SpringBootApplication扫描com.macro.mall，MyBatisConfig统一MapperScan；原购物车读写同portal，配置8085，无独立购物车写启动类。
- 原updateQuantity走Controller→当前会员→Service/Impl→Example归属/未删除条件→生成Mapper/XML；当前重建PATCH/version/authVersion JOIN/409及独立18004均是另行设计，不能称为原实现。
- 新profile沿用DB_URL/DB_USERNAME/DB_PASSWORD与内部凭据占位，未写入密码或执行GRANT；read-only=false不代替数据库授权。业务仍单条条件写，没有新增多写事务或库存/券/积分操作。

# SmartLedger 关键逻辑说明

> 维护者：liujunjie  
> 最近核对：2026-07-29  
> 本文记录当前代码的真实业务规则。采集、过滤、解析、入账、去重、分类、统计、安全或大模型 Prompt 调整时，必须同步更新本文。

## 1. 总体数据流

自动数据的主链路是：

```text
系统通知 / SMS 广播 / 无障碍页面
  → 来源与开关校验
  → 非支付及广告过滤
  → 原始样本 AES-GCM 加密落库
  → 大模型优先或本地规则解析
  → 通知与无障碍跨来源关联
  → 分类解析
  → 外部交易号 / 模糊去重
  → Room 正式账单
  → 单次“已入账”系统通知
```

金额在数据库和领域模型中统一使用 `Long` 类型的“分”；界面输入和展示使用“元”。金额不可为 0。资金方向为 `EXPENSE` 或 `INCOME`，业务类型为 `PURCHASE / REFUND / TRANSFER / FEE / OTHER`。

核心入口：

- `ExpenseNotificationListenerService`：系统通知。
- `SmsReceiver`：`SMS_RECEIVED` 广播。
- `ExpenseAccessibilityService`：支付成功页面。
- `ExpenseIngestPipeline`：统一过滤、加密、解析和分发。
- `ExpenseRepository`：最终分类、去重和持久化。

## 2. 自动采集规则

### 2.1 通知

只处理 `CollectorPackages.isMonitored()` 接受的包名，包括支付、电商、银行及常见短信 App。通知标题、正文、展开正文和 ticker 合并后进入管线。通知 key 是同来源防抖标识；没有 key 时使用文本哈希。

短信 App 发出的通知优先按短信规则解析，失败后再按普通通知解析。

### 2.2 SMS

接收短信广播后合并 multipart 短信，以发送方、正文、接收时间进入管线。银行、支付宝和微信专用规则优先；没有命中时才使用宽松短信解析。

验证码/校验码短信若没有明确扣款语义会被拒绝。

### 2.3 无障碍页面

必须同时满足：

1. App 内“无障碍采集”开关已开启。
2. 包名属于 `ACCESSIBILITY_PACKAGES`。
3. 事件是 `TYPE_WINDOW_CONTENT_CHANGED` 或 `TYPE_WINDOW_STATE_CHANGED`。
4. 页面文字通过 `PaymentSuccessDetector`。

成功页面当前要求同时具备：

- 明确成功状态，例如“支付成功、付款成功、交易成功、收款成功、转账成功、已支付”等；
- 规范交易金额，例如 `¥28.60`、`28.60元`、`实付：28.60`；
- 至少一个交易详情字段，例如“支付方式、交易单号、订单号、商户、收款方、付款给、交易时间、返回商家、查看账单”；
- 不得命中强营销特征。

此门槛有意偏保守：宁可漏掉信息非常少的成功页，也不把普通广告弹窗写成消费。

## 3. 非支付和广告过滤

`PaymentPrivacyFilter` 在原始样本落库和大模型请求之前执行，因此被拒绝的内容不会进入原始采集表，也不会发送给模型。

### 3.1 强营销特征

包含下列动作词时直接拒绝：

```text
立即领取、点击领取、免费领取、新人专享、开通会员、邀请好友、
限时抢、抽奖、砍价、领券、去逛逛、下单立减、红包雨、广告、推广
```

同时拒绝典型模式：

- `满 N 元减 N`
- `最高/可领/瓜分 N 元`

### 3.2 明显无关内容

验证码、登录提醒、快递、日程、天气、点赞评论、身份验证、密码重置和健康码等属于 hard-drop 内容。文本仍需至少包含支付、付款、收款、转账、到账、扣款、消费、退款、金额、币种等支付线索才能继续。

主要实现：`PaymentPrivacyFilter.kt`、`PaymentSuccessDetector.kt`。

## 4. 原始数据与隐私

通过过滤的通知、短信和无障碍内容先组成 JSON，再由 `PayloadCrypto.encryptAtRest()` 使用 AES/GCM/NoPadding 加密，格式前缀为 `ENC1:`，之后写入 `raw_transactions`。12 字节随机 IV 与密文一起 Base64 保存。

发送大模型前，`PrivacyRedactor` 会处理：

- 手机号：保留前 3 后 4；
- 身份证：保留前 6 后 4；
- 银行卡长号：保留前 4 后 4；
- 文本最长 4000 字符，模型文档入口另受 `MAX_TEXT_CHARS` 限制。

当前模型主链路发送的是“已脱敏的可读文本 Prompt”，不是把文本 Base64 后要求模型解码。图片会压缩为 JPEG，再按模型协议使用 data URL 或 Base64 图片块传输。

模型 API Key 由 `LlmSecretStore` 使用 Android Keystore 中不可导出的 AES-GCM 密钥加密；普通 SharedPreferences 只保存配置元数据和密文。错误信息会移除当前 API Key。

## 5. 解析策略与本地规则

`ParseStrategySettings` 默认为 `LLM`。只有默认模型配置同时具有 API Key、Base URL 和模型名时才调用模型；模型调用失败或配置不完整时回落本地规则。选择 `RULE` 时直接使用本地规则。

本地解析顺序：

- 通知：微信专用 → 支付宝专用 → 美团/京东平台专用 → 宽松兜底。
- 短信：银行专用 → 支付宝专用 → 微信专用 → 宽松兜底。
- 无障碍：先通过成功页门槛，再复用通知解析并将来源改为 `ACCESSIBILITY`。

金额识别支持 `¥/￥`、`RMB`、`人民币`、`N元`，以及“金额/消费/支出/扣款/交易：N”等格式。方向使用关键词计分；收入分高于支出分才记为收入，否则默认支出。

宽松兜底只要能抽出正金额即可生成候选记录，置信度较低；因此广告过滤必须发生在它之前。

## 6. 大模型配置、请求与 Prompt

### 6.1 协议

支持三种协议：

- `OPENAI_RESPONSES`：`/responses`，Bearer 鉴权，文本为 `input_text`，图片为 `input_image`。
- `OPENAI_CHAT_COMPATIBLE`：`/chat/completions`，Bearer 鉴权，使用 user message。
- `ANTHROPIC_MESSAGES`：`/messages`，`x-api-key` 与 `anthropic-version: 2023-06-01`，temperature 为 0。

账单解析最多输出 4096 token；连接测试 Prompt 固定为 `Reply exactly OK.`，最多 32 token、15 秒超时。

### 6.2 账单结构化 Prompt

运行时会插入文档类型提示、图片规则和脱敏文本。核心模板如下：

```text
你是账单结构化引擎，不是聊天助手。输入可能是单次消费截图、短信、通知弹窗、连续流水、月账单、PDF、CSV 或 XLSX 提取文本。
文档提示：{documentHint}。{有图片则同时核对图片；无图片则禁止猜测}

只输出一个合法 JSON 对象，不要 Markdown、解释或代码围栏。结构必须是：
{
  "document_kind":"SINGLE_TRANSACTION|TRANSACTION_LIST|STATEMENT|SMS|NOTIFICATION|OTHER",
  "period":{"start":"yyyy-MM-dd或null","end":"yyyy-MM-dd或null"},
  "transactions":[{
    "source_ref":"原始行号/页码/可定位片段",
    "occurred_at":"ISO-8601日期时间或null",
    "date_precision":"EXACT|DATE_ONLY|MONTH_ONLY|UNKNOWN",
    "amount_minor":1234,
    "currency":"CNY",
    "direction":"EXPENSE|INCOME",
    "transaction_type":"PURCHASE|REFUND|TRANSFER|FEE|OTHER",
    "merchant":"交易对方，没有则未知对方",
    "item":"商品或服务，没有则空字符串",
    "payment_method":{"code":"WECHAT|ALIPAY|HUABEI|BANK_CARD|CASH|OTHER","label":"原文支付方式或空"},
    "category_hint":"分类提示或空",
    "external_id":"交易号或null",
    "note":"必要补充或空",
    "confidence":0,
    "uncertain_fields":[]
  }],
  "declared_totals":{"expense_minor":null,"income_minor":null,"currency":"CNY"},
  "warnings":[]
}

规则：
1. amount_minor 始终为正整数且单位为分；方向单独表达，不使用负数。
2. 每一笔真实流水都单独输出，保持原始顺序，绝不能只返回第一笔。
3. 汇总、小计、余额、优惠前金额不能伪造成交易；月账单的明细与声明总额分开。
4. 退款=INCOME+REFUND；转入=INCOME+TRANSFER；转出=EXPENSE+TRANSFER；手续费=EXPENSE+FEE。
5. 日期缺失必须为 null，不得用今天代替；只有年月时标 MONTH_ONLY，并加入 uncertain_fields。
6. 无法确定的字段保守填写并记录 uncertain_fields；不要捏造商户、交易号、支付方式。
7. 验证明细之和与声明总额，差异写入 warnings。完全没有交易时 transactions=[]。

已在设备上脱敏的提取文本：
{text}
```

模型响应必须能提取出 JSON 对象。金额必须为正；缺失时间在导入审阅中保持待补充，不允许静默用当前时间代替。

### 6.3 消费分析 Prompt

发送内容只包含本地聚合后的脱敏统计，Prompt 为：

```text
你是谨慎的个人财务分析师。仅根据下方脱敏统计，用中文输出 4-6 句纯文本：
1. 收支和结构；2. 时间/商户异常；3. 可执行的节省建议；4. 明确说明数据不足处。
不要臆测身份、收入来源或健康状况，不要使用 Markdown。
数据：{本地汇总}
```

主要实现：`LlmReceiptClient.kt`、`LlmProtocol.kt`、`LlmSettings.kt`、`LlmSecretStore.kt`。

## 7. 跨来源关联和去重

### 7.1 通知/无障碍关联

`TransactionCorrelationCoordinator` 在正式入账前暂存通知与无障碍结果：

- 同一 package + sourceKey 在 8 秒内重复出现：丢弃。
- 同 package、不同来源、金额和方向相同、交易时间相差不超过 20 秒：视为关联候选。
- 外部交易号相同：合并一笔；外部交易号明确不同：保留两笔。
- 两边都有可信商户且相似：合并；明确不同：保留两笔。
- 商户无法判断：不进入首页和统计，发系统通知让用户选择“合并为一笔/保留为两笔”。
- 20 秒内没有另一来源：Worker 到时将单条候选正式入账。

合并时选置信度更高的一条作为账单，另一原始样本关联到同一个 expenseId。正式入账只发一次系统提醒。

### 7.2 数据库去重

正式持久化前执行：

1. 有外部交易号且数据库已存在相同 ID：合并。
2. 否则查询交易时间前后 5 分钟、金额相同的记录。
3. 只有方向一致且商户相似才模糊合并。
4. 合并字段主要采用置信度更高的数据；已有非 `other` 分类优先保留，缺失商品可由新数据补齐。

批量账单导入关闭模糊去重，避免同一账单中两笔同额同商户流水被折叠；外部交易号去重仍保留。

## 8. 手动录入、明细编辑和批量导入

### 8.1 手动录入

- 金额由元转分，必须大于 0。
- 商户必填。
- 默认分类 `food`、支付方式现金、方向支出。
- 手动记录置信度为 100，来源为 `MANUAL`。

### 8.2 明细保存

- 金额必须大于 0，商户不能为空。
- 保存会覆盖金额、商户、商品、分类、支付方式、方向、备注和交易时间，置信度提升为 100。
- 同时保存“商户 → 分类”的用户规则。
- 成功后触发 60ms 系统震动，显示成功提示约 750ms，然后弹出明细页返回进入详情前的页面：首页进入则回首页，统计页进入则回到原日期统计；如果没有来源页面才新建首页。

### 8.3 文件/图片账单导入

流程固定为“选择文件 → 显式解析 → 批次概览 → 逐项修正 → 原子确认入库”。用户确认前不得写正式账单。

- 图片：可用模型视觉；无模型时使用本地 OCR/规则。
- PDF：最多处理前 12 页，并限制总渲染像素，避免 OOM。
- CSV/XLSX：本地表头映射金额、日期、商户、商品、方向、类型、支付方式、分类、交易号、备注。
- 汇总行或无法解析金额的行不生成账单。
- 所有草稿先校验；Room 单事务写入，任一失败整批回滚。
- 导入时间缺失必须由用户补齐，不能伪造当前时间。

## 9. 分类规则

分类优先级：

1. 解析结果的 `categoryHint`；
2. 用户历史纠正的精确商户规则；
3. 内置商户关键词；
4. `other`。

内置关键词覆盖餐饮、交通、商超、购物、医疗、娱乐、住房和数码。用户在明细页修改分类后，商户规则计数加一，后续相同商户优先采用该分类。

## 10. 统计口径

所有统计先按方向拆分收入和支出。支出用于分类、支付方式、商户、商品、时段和金额层次分析。

- 时段：夜间 23:00–06:00；清晨 06:00–09:00；工作 09:00–18:00；晚间 18:00–23:00。
- 金额层次：小额 `<¥50`；中额 `¥50–200`；大额 `¥200–1,000`；高额 `≥¥1,000`。
- 高频商户/商品先按次数降序，再按金额降序，最多 5 项。
- 本地洞察包括主要分类、消费高峰、主要支付来源、高频商户、千元以上支出和支出高于收入提醒。
- 日趋势会补齐选定范围内没有支出的日期为 0。
- 选择“按日”并选定日期后，“当日明细”中的每笔账单都可点击进入统一详情页编辑；保存后返回原日期统计，Room Flow 自动刷新金额、分类和各项分析。

## 11. 数据库与安全约束

- Room 当前 schema 为 v5，迁移链为 1→2→3→4→5。
- 禁止 `fallbackToDestructiveMigration`；升级必须写保数据迁移。
- API Key 不得写日志、错误消息或明文 SharedPreferences。
- 生物识别开启时冷启动验证；App 真正进入后台满 3 分钟后再次验证。短暂系统弹窗和旋转屏幕不应重复验证。
- 旧 PIN UI 已停用；历史 PIN 数据会迁移清理，当前锁定能力以系统生物识别为准。

## 12. 开发维护约定

- Kotlin 新文件或实质重构必须带 `@author liujunjie`。
- 用户通过 Android Studio 连接真机实时 Debug。日常开发完成后只运行必要单测或编译检查，不自动执行 `assembleDebug`、复制 APK 或生成安装包；仅在用户明确要求时打包。
- 修改本文所列逻辑时，同一次任务必须同步更新本文，避免文档与实现漂移。

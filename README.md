# SmartLedger

本地智能记账 App。包名 `com.smartledger.app`，当前版本 **1.5.0**（versionCode 8）。

数据默认仅存本机；可选接入公网大模型做结构化解析与消费分析。金额在库内以「分」(Long) 存储，界面以「元」展示。覆盖安装保留数据。

## 技术栈

Kotlin / Jetpack Compose / MVVM / Room / Hilt / Coroutines / WorkManager / Material3

## 功能一览

### 自动采集

- **通知监听**：支付类通知自动入账
- **无障碍服务**：覆盖 30+ 支付/银行类 App，按成功关键词识别支付完成页
- **短信解析**：银行/微信/支付宝等短信规则解析
- **隐私过滤**：`PaymentPrivacyFilter` 过滤明显非支付的短信、通知、无障碍文本
- **图片导入**：压缩识图 + 结构化解析（原 OCR 入口语义已改为图片导入）

### 智能解析

- 过滤后默认走大模型结构化解析；一次可返回多条 `transactions`，或 `null`
- 送大模型前脱敏，再 Base64 传输；未配置 API 时回落本地规则解析
- 原始采集内容本地 **AES-GCM** 加密落库（`PayloadCrypto`）
- 商户优先解析收款方/商家/店铺；微信、支付宝等支付渠道不作商户兜底
- 商品/服务可为空，可在明细页补充

### 双来源关联与去重

- 通知与无障碍各自 **8 秒** 防抖
- 同金额、同方向、同 App 的跨来源采集在 **20 秒** 内关联
- 商户一致自动合并；商户不同保留两笔；无法判断时保持「待确认」
- 待确认记录不进入首页与统计，并提供通知操作：**合并为一笔 / 保留为两笔**

### 入账提醒

- 仅在最终正式入账时发送一次系统提醒
- 提醒展示金额、商户；商品缺失时提示补充

### 首页

- 展示已确认收支流水
- 支持首页 / 统计 / 设置 **左右滑动** 切换

### 明细编辑

- 交易凭证式金额强调区
- 商户（收款方/商家）、商品、日期/时间选择器
- 分类下拉、支付方式下拉（含 `payMethodLabel` 回显，可配置）
- 商品为空时给出补全提示
- 保存后返回首页

### 统计

- 默认日报；支持月 / 季 / 年
- `DateRangePicker` 自定义区间
- 收支汇总
- 种类 / 习惯 / 时间 / 层次 / 商户 / 商品等多维分析
- **大模型深度分析**按钮（需配置 API）

### 设置

- 解析策略开关（默认大模型）
- 采集相关权限状态回显与开关
- 分类、支付方式可增删或启停，下拉项即时刷新
- 大模型 API 配置

### 数据库

- Room **v4**（含 `payMethodLabel`）
- 提供 `MIGRATION_1_2` / `2_3` / `3_4`
- 禁止破坏性清库（发版不得使用 `fallbackToDestructiveMigration`）

## 模块结构

```
app/                 # 应用层（采集、解析、LLM、UI）
core/common/         # 公共能力
core/database/       # Room 数据库与仓库
core/model/          # 领域模型
```

关键代码路径：

- `privacy/`：`PayloadCrypto`、`PrivacyRedactor`
- `collector/`：隐私过滤、入账管线、双来源关联、待确认决策
- `llm/`：`LlmReceiptClient`（解析 + 消费摘要）
- `ui/detail/`、`ui/stats/`、`ui/settings/`、`ui/importreceipt/`

完整的采集门槛、解析规则、入账/去重算法、统计口径及大模型 Prompt，见 [`docs/KEY_LOGIC.md`](docs/KEY_LOGIC.md)。

## 环境要求

- JDK 17
- Android SDK（compileSdk / targetSdk 35，minSdk 29）
- Android Studio 或命令行 Gradle

## 编译安装包

```bash
./gradlew :app:assembleDebug
```

产物复制到：

```text
dist/SmartLedger-1.5.0-debug.apk
```

Debug 包可直接安装到设备（需允许未知来源）。

## 版本记录

| 版本 | 说明 |
|------|------|
| 1.2.1 | 无障碍扩包、Room 兼容迁移 |
| 1.3.0 | 隐私过滤 / 策略 / productName 初版 |
| 1.4.0 | 加密落库、明细/统计/设置补齐 |
| 1.5.0 | 双来源关联与待确认、入账提醒、商户语义、凭证明细、三页滑动 |

## 原则

- 数据本地优先；公网大模型可选
- 宁多勿漏（采集），再靠关联与人工确认收敛
- 覆盖安装必须保留用户数据

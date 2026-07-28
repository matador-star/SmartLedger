# SmartLedger 项目记忆（新对话请 @ 本文件）

## 基本信息
- 路径: `/Users/liujunjie/Projects/SmartLedger`
- 包名: `com.smartledger.app`
- 当前版本: **1.5.0**（versionCode 8）
- 安装包: `dist/SmartLedger-1.5.0-debug.apk`
- 技术栈: Kotlin / Compose / MVVM / Room / Hilt / Coroutines / WorkManager / Material3
- 金额: 库内「分」Long，界面「元」
- 原则: 数据本地；可选公网大模型；宁多勿漏；覆盖安装保数据

## 已完成（对照 2026/7/22 用户清单）
1. **隐私过滤**：`PaymentPrivacyFilter` 过滤明显非支付短信/通知/无障碍文本
2. **大模型结构化解析**：过滤后默认 LLM；`transactions` 多条或 `null`；送出前脱敏+Base64；图片压缩识图；未配 API 回落规则；原始采集 **AES-GCM 落库加密**（`PayloadCrypto`）
3. **无障碍**：30+ App + 成功关键词 + 设置扁平化（此前已完成）
4. **明细**：金额强调区、商户、商品、日期/时间选择器、分类下拉、支付方式下拉与 **payMethodLabel 回显**（可配置）
5. **统计**：默认日报；月/季/年；**DateRangePicker 自定义区间**；收支汇总；种类/习惯/时间/层次/商户/商品；**大模型深度分析**按钮
6. **设置**：策略开关（默认大模型）；权限状态回显开关；去掉 OCR 入口语义（改为图片导入）；分类/支付方式可维护
7. Room **v4**（`payMethodLabel`）；`MIGRATION_1_2/2_3/3_4`；禁止破坏性清库
8. **双来源入账关联**：通知与无障碍各自 8 秒防抖；同金额、同方向、同 App 的跨来源采集在 20 秒内关联。商户一致自动合并，商户不同保留两笔，商户无法判断时保持“待确认”且不进入首页或统计，并由通知提供“合并为一笔 / 保留为两笔”。
9. **入账提醒**：仅在最终正式入账时发送一次系统提醒；提醒展示金额、商户，商品缺失时提示补充。
10. **商户语义**：微信/支付宝等支付渠道不再作为商户兜底；商户优先解析收款方、商家或店铺，商品/服务为空可在明细补充。
11. **明细体验**：采用交易凭证式金额卡；商户明确为收款方/商家，商品为空给补全提示；保存后返回首页。
12. **主页切换**：首页、统计、设置可左右滑动切换，并有淡入淡出的横向过渡；顶部栏压缩为 40dp。
13. **首页删除确认**：左滑账单不再直接删除；弹出确认框（展示商户与金额），确认后才删，取消则复位。
14. **设置架构**：设置首页只保留外观、智能解析与导入、自动采集、分类、支付方式、生物识别六个入口；每项进入独立配置页，避免功能堆叠。
15. **可配置目录**：手动记账、图片账单导入和账单明细编辑均使用分类/支付方式下拉；菜单底部可直接新增，新增后立即选中。所有已配置支付方式都可用，不再给用户显示开关。
16. **采集与安全**：自动采集改为单一连续引导，按需要请求短信权限、无障碍与通知使用权；PIN UI 已移除，应用仅可选用系统指纹/面容验证。

## 关键代码
- `privacy/PayloadCrypto`、`PrivacyRedactor`
- `collector/PaymentPrivacyFilter`、`ExpenseIngestPipeline`、`TransactionCorrelationCoordinator`、`PendingExpenseDecisionReceiver`
- `llm/LlmReceiptClient`（parse + summarizeSpend）
- `ui/detail/`、`ui/stats/`、`ui/settings/`、`ui/importreceipt/`、`ui/home/HomeScreen`（左滑删除确认）
- `DatabaseMigrations`、`CatalogRepository`

## 约定
- 送大模型：脱敏 + Base64 编码传输（模型需可读，无法端到端密文计算）；本地 raw **AES 加密**
- 发版禁止 `fallbackToDestructiveMigration`
- 方法注释按 liujunjie 模板
- **署名规范**：后续新增或实质重构的 Kotlin 源文件，必须包含 `@author liujunjie` 的著作署名；该约定适用于此项目后续所有开发。

## 待完善
- 无障碍体验细节（用户再提）
- 诊断页解密展示原始样本可读性

## Agent 指令
1. 根目录工作；做完更新本文件版本。
2. assembleDebug → `dist/SmartLedger-x.y.z-debug.apk`
3. 未要求不 commit；禁止清库。

## 变更日志
- 1.2.1: 无障碍扩包、Room 兼容迁移
- 1.3.0: 隐私过滤/策略/productName 初版
- 1.4.0: 按需求补齐加密落库、明细/统计/设置缺口（日期选择、LLM 分析、支付方式回显）
- 1.5.0: 双来源 20 秒关联与待确认决策、一次性入账提醒、商户语义纠正、交易凭证明细、保存回首页与三页左右切换
- 1.5.0+（未升版）: 首页左滑删除增加确认弹窗（`HomeScreen.ExpenseRow`）
- 1.5.0+（未升版）: 采用「流光玻璃」视觉；首页/统计/设置及二级页统一背景与色彩分区；设置支持相册或文件选择背景图及透明度持久化。
- 1.5.0+（未升版）: 设置改为可扩展的二级配置中心；完成动态分类/支付方式联动、图片导入下拉配置、自动采集连续授权与生物识别迁移。

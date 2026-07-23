package com.smartledger.app.llm

/**
 * 方法描述:大模型服务商预设
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.2.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.2.0      新增枚举
 */
enum class LlmProviderPreset(
    val label: String,
    val baseUrl: String,
    val defaultModel: String,
    val supportsVision: Boolean,
    val hint: String
) {
    CUSTOM(
        label = "自定义 OpenAI 兼容",
        baseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        supportsVision = true,
        hint = "自行填写 Base URL / Model / API Key"
    ),
    DOUBAO_ARK(
        label = "豆包（火山方舟）",
        baseUrl = "https://ark.cn-beijing.volces.com/api/v3",
        defaultModel = "doubao-1.5-vision-pro-32k",
        supportsVision = true,
        hint = "Model 填方舟「推理接入点 ID」；网页免费版无法直接对接，需方舟 API Key"
    ),
    DEEPSEEK(
        label = "DeepSeek",
        baseUrl = "https://api.deepseek.com",
        defaultModel = "deepseek-v4-flash",
        supportsVision = false,
        hint = "官方 API 目前仅文本；默认本地 OCR 后再抽字段。网页版识图不能直接对接"
    )
}

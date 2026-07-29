package com.smartledger.app.llm

/**
 * 按 API 协议而不是厂商品牌建模，兼容自托管和代理服务。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
enum class LlmProtocol(
    val label: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val supportsVision: Boolean,
    val hint: String
) {
    OPENAI_RESPONSES(
        label = "OpenAI Responses",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-5.6-luna",
        supportsVision = true,
        hint = "使用 /responses，支持 OpenAI 原生多模态输入"
    ),
    OPENAI_CHAT_COMPATIBLE(
        label = "OpenAI Chat Compatible",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        supportsVision = true,
        hint = "使用 /chat/completions，适合兼容 OpenAI Chat 的服务"
    ),
    ANTHROPIC_MESSAGES(
        label = "Anthropic Messages",
        defaultBaseUrl = "https://api.anthropic.com/v1",
        defaultModel = "claude-haiku-4-5",
        supportsVision = true,
        hint = "使用 /messages 和 x-api-key；Gemini 协议后续加入"
    )
}

package com.smartledger.app.parser

/**
 * 方法描述:从通知 Extra 拼出尽量完整的可读文本（宁多勿漏）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/21
 * @version: v1.0.1
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/21    liujunjie   v1.0.1      新增工具
 */
object NotificationTextExtractor {

    private val EXTRA_KEYS = listOf(
        "android.title",
        "android.text",
        "android.bigText",
        "android.subText",
        "android.infoText",
        "android.summaryText",
        "android.title.big",
        "android.conversationTitle"
    )

    /**
     * 方法描述:从通知 Bundle 提取合并文本
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/21 java.lang.String
     * @version: v1.0.1
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/21    liujunjie   v1.0.1      新增方法
     */
    fun extract(extras: android.os.Bundle?): Triple<String, String, String> {
        if (extras == null) return Triple("", "", "")
        val parts = linkedSetOf<String>()
        for (key in EXTRA_KEYS) {
            extras.getCharSequence(key)?.toString()?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        }
        val lines = extras.getCharSequenceArray("android.textLines")
        lines?.forEach { line ->
            line?.toString()?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
        }
        @Suppress("DEPRECATION")
        val messages = extras.getParcelableArray("android.messages")
        messages?.forEach { msg ->
            if (msg is android.os.Bundle) {
                msg.getCharSequence("text")?.toString()?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
            }
        }
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val text = extras.getCharSequence("android.text")?.toString().orEmpty()
        val bigText = parts.joinToString("\n")
        return Triple(title, text, bigText)
    }
}

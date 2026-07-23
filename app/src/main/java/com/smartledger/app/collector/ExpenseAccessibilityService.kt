package com.smartledger.app.collector

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.smartledger.app.settings.CollectorSettings
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 方法描述:无障碍服务，检测常用支付 App 付款/收款成功页
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.2.1
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增服务
 * 2026/7/22    liujunjie   v1.2.1      扩大监听包名与成功关键词
 */
@AndroidEntryPoint
class ExpenseAccessibilityService : AccessibilityService() {

    @Inject
    lateinit var pipeline: ExpenseIngestPipeline

    @Inject
    lateinit var collectorSettings: CollectorSettings

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * 方法描述:窗口内容变化时检测支付成功页
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.2.1
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     * 2026/7/22    liujunjie   v1.2.1      使用包名集合与成功检测器
     */
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!collectorSettings.isAccessibilityCollectorEnabled()) return
        val pkg = event.packageName?.toString() ?: return
        if (!CollectorPackages.isAccessibilityTarget(pkg)) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        ) {
            return
        }
        val root = rootInActiveWindow ?: return
        val text = collectNodeText(root)
        if (!PaymentSuccessDetector.isPaymentSuccessPage(text)) return
        scope.launch {
            pipeline.ingestAccessibility(pkg, text)
        }
    }

    /**
     * 方法描述:无障碍服务中断回调
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    override fun onInterrupt() = Unit

    private fun collectNodeText(node: AccessibilityNodeInfo): String {
        val builder = StringBuilder()
        if (!node.text.isNullOrBlank()) builder.append(node.text).append('\n')
        if (!node.contentDescription.isNullOrBlank()) {
            builder.append(node.contentDescription).append('\n')
        }
        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { builder.append(collectNodeText(it)) }
        }
        return builder.toString()
    }
}

package com.smartledger.app.collector

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.smartledger.app.parser.NotificationParseInput
import com.smartledger.app.parser.NotificationTextExtractor
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 方法描述:通知监听服务，采集支付/短信类通知
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/21
 * @version: v1.0.1
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增服务
 * 2026/7/21    liujunjie   v1.0.1      增强字段提取
 */
@AndroidEntryPoint
class ExpenseNotificationListenerService : NotificationListenerService() {

    @Inject
    lateinit var pipeline: ExpenseIngestPipeline

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        @Volatile
        var isConnected: Boolean = false
            private set
    }

    /**
     * 方法描述:监听服务已连接系统
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/21
     * @version: v1.0.1
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/21    liujunjie   v1.0.1      新增方法
     */
    override fun onListenerConnected() {
        super.onListenerConnected()
        isConnected = true
    }

    /**
     * 方法描述:监听服务断开
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/21
     * @version: v1.0.1
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/21    liujunjie   v1.0.1      新增方法
     */
    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        isConnected = false
    }

    /**
     * 方法描述:收到新通知时触发解析入库
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/21
     * @version: v1.0.1
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     * 2026/7/21    liujunjie   v1.0.1      增强文本提取
     */
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        if (!CollectorPackages.isMonitored(pkg)) return
        val (title, text, bigText) = NotificationTextExtractor.extract(sbn.notification.extras)
        val ticker = sbn.notification.tickerText?.toString().orEmpty()
        val mergedBig = listOf(bigText, ticker).filter { it.isNotBlank() }.joinToString("\n")
        val input = NotificationParseInput(
            packageName = pkg,
            notificationKey = sbn.key.orEmpty(),
            title = title,
            text = text,
            bigText = mergedBig.ifBlank { text },
            postedAt = sbn.postTime
        )
        scope.launch {
            pipeline.ingestNotification(input)
        }
    }
}

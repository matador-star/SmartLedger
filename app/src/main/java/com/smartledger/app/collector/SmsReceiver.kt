package com.smartledger.app.collector

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.smartledger.app.di.CollectorEntryPoint
import com.smartledger.app.parser.SmsParseInput
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 方法描述:短信广播接收器，采集银行/支付短信
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增接收器
 */
class SmsReceiver : BroadcastReceiver() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * 方法描述:接收 SMS_RECEIVED 广播并解析入库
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
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val body = messages.joinToString("") { it.displayMessageBody.orEmpty() }
        val sender = messages.firstOrNull()?.displayOriginatingAddress.orEmpty()
        val receivedAt = System.currentTimeMillis()
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            CollectorEntryPoint::class.java
        )
        val pipeline = entryPoint.expenseIngestPipeline()
        val pendingResult = goAsync()
        scope.launch {
            try {
                pipeline.ingestSms(SmsParseInput(sender, body, receivedAt))
            } finally {
                pendingResult.finish()
            }
        }
    }
}

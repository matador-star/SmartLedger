package com.smartledger.app

import android.app.Application
import com.smartledger.app.work.KeepAliveWorker
import com.smartledger.app.collector.LedgerNotifications
import dagger.hilt.android.HiltAndroidApp

/**
 * 方法描述:SmartLedger Application 入口
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增入口
 */
@HiltAndroidApp
class SmartLedgerApp : Application() {

    /**
     * 方法描述:应用启动时调度保活 Worker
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
    override fun onCreate() {
        super.onCreate()
        LedgerNotifications.create(this)
        // 后续接入 SQLCipher 加密 Room 数据库
        KeepAliveWorker.schedule(this)
    }
}

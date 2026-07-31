package com.smartledger.app.collector

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

object LedgerNotifications {
    const val ENTRY_CHANNEL = "ledger_entry"
    const val CONFIRM_CHANNEL = "ledger_confirmation"
    private const val PREFS = "ledger_notification_migrations"
    private const val STABLE_ENTRY_IDS_DONE = "stable_entry_ids_v1"

    fun create(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(NotificationChannel(ENTRY_CHANNEL, "入账提醒", NotificationManager.IMPORTANCE_HIGH))
            manager.createNotificationChannel(NotificationChannel(CONFIRM_CHANNEL, "待确认交易", NotificationManager.IMPORTANCE_HIGH))
        }
        clearLegacyEntryNotificationsOnce(context, manager)
    }

    /** 新版提醒使用账单 ID 生成稳定通知 ID，删除账单时可以精确撤回。 @author liujunjie */
    fun entryNotificationId(expenseId: String): Int = expenseId.hashCode()

    /** 撤回指定账单对应的入账提醒。 @author liujunjie */
    fun cancelEntry(context: Context, expenseId: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.cancel(entryNotificationId(expenseId))
    }

    /** 升级后一次性撤回旧随机 ID 提醒，之后不影响正常的新提醒。 @author liujunjie */
    private fun clearLegacyEntryNotificationsOnce(
        context: Context,
        manager: NotificationManager
    ) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(STABLE_ENTRY_IDS_DONE, false)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            manager.activeNotifications
                .filter { it.notification.channelId == ENTRY_CHANNEL }
                .forEach { manager.cancel(it.id) }
        }
        prefs.edit().putBoolean(STABLE_ENTRY_IDS_DONE, true).apply()
    }
}

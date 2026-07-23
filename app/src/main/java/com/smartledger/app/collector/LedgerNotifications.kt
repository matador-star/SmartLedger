package com.smartledger.app.collector

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

object LedgerNotifications {
    const val ENTRY_CHANNEL = "ledger_entry"
    const val CONFIRM_CHANNEL = "ledger_confirmation"
    fun create(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(ENTRY_CHANNEL, "入账提醒", NotificationManager.IMPORTANCE_HIGH))
        manager.createNotificationChannel(NotificationChannel(CONFIRM_CHANNEL, "待确认交易", NotificationManager.IMPORTANCE_HIGH))
    }
}
